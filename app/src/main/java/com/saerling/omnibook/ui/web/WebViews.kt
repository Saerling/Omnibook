package com.saerling.omnibook.ui.web

import android.view.ContextThemeWrapper
import com.saerling.omnibook.R
import androidx.compose.ui.graphics.toArgb
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import com.saerling.omnibook.data.Network

/** El administrador de webs de la pantalla actual (null en pruebas sin web). */
val LocalWebViews = staticCompositionLocalOf<WebViews?> { null }

/**
 * Las webs oficiales de Threads, Instagram, X y TikTok, cada una en su propio WebView que vive
 * mientras la app está abierta: al cambiar de pestaña no se recargan ni pierden el scroll.
 * Las sesiones quedan en las cookies del WebView, solo en este teléfono.
 *
 * Reglas: lo que es de la red se queda adentro; los enlaces a otros sitios se abren en tu
 * navegador; el inicio de sesión con Google no se intenta (Google lo bloquea en apps).
 */
@Stable
class WebViews(private val context: Context) {
    private val views = HashMap<Network, WebView>()
    private val darkOf = HashMap<Network, Boolean>()
    private val owners = HashMap<Network, Any>()
    private var desktop: Set<Network> = emptySet()

    val progress = mutableStateMapOf<Network, Int>()
    val canGoBack = mutableStateMapOf<Network, Boolean>()

    /** Cambia cuando un WebView se reemplaza (por ejemplo si su proceso se cerró). */
    val generation = mutableStateMapOf<Network, Int>()

    /** Video a pantalla completa que pidió alguna web. */
    var fullscreen by mutableStateOf<View?>(null)
        private set
    private var fullscreenCallback: WebChromeClient.CustomViewCallback? = null

    /** AppContent conecta esto con el selector de archivos del sistema (para subir fotos desde la web). */
    var fileChooser: ((Intent, (Array<Uri>?) -> Unit) -> Unit)? = null
    var onExternal: (String) -> Unit = {}
    var onMessage: (String) -> Unit = {}

    fun view(n: Network): WebView = views.getOrPut(n) {
        darkOf[n] = com.saerling.omnibook.ui.theme.Nord.isDark
        create(n)
    }

    /** El WebView listo para ponerlo en pantalla; si estaba en otro lado, se mueve. */
    fun attach(n: Network, owner: Any): WebView {
        if (n !in owners) themeChanged()
        val v = view(n)
        (v.parent as? ViewGroup)?.removeView(v)
        owners[n] = owner
        v.onResume()
        return v
    }

    /** Cuando su lugar en pantalla desaparece: se pausa (y se callan los videos), pero no se cierra. */
    fun release(n: Network, owner: Any) {
        if (owners[n] !== owner) return
        owners.remove(n)
        views[n]?.let { pause(it) }
    }

    fun load(n: Network, url: String) = view(n).loadUrl(url)
    fun reload(n: Network) = views[n]?.reload()
    fun home(n: Network) = view(n).loadUrl(n.web)

    fun back(n: Network): Boolean {
        val v = views[n] ?: return false
        if (!v.canGoBack()) return false
        v.goBack()
        return true
    }

    fun setDesktop(networks: Set<Network>) {
        val changed = (networks - desktop) + (desktop - networks)
        desktop = networks
        changed.forEach { n ->
            views[n]?.let { v ->
                v.settings.userAgentString = userAgent(n)
                v.reload()
            }
        }
    }

    /** Al cambiar de tema, las webs que no están en pantalla se cierran y vuelven a nacer con el tema nuevo. */
    fun themeChanged() {
        val dark = com.saerling.omnibook.ui.theme.Nord.isDark
        views.filter { (n, _) -> n !in owners && darkOf[n] != dark }.forEach { (n, v) ->
            views.remove(n)
            canGoBack.remove(n)
            v.destroy()
        }
    }

    fun pauseAll() = views.values.forEach { pause(it) }

    fun resumeVisible() = owners.keys.forEach { views[it]?.onResume() }

    private var timersPaused = false

    /**
     * App en segundo plano: se congelan los temporizadores de JavaScript de todas las webs
     * (X, Instagram, TikTok y Threads siguen consultando novedades si no). Ahorra batería y datos.
     */
    fun sleep() {
        val v = views.values.firstOrNull() ?: return
        v.pauseTimers()
        timersPaused = true
    }

    fun wake() {
        if (!timersPaused) return
        timersPaused = false
        val v = views.values.firstOrNull()
        if (v != null) {
            v.resumeTimers()
        } else {
            // Los temporizadores son de todo el proceso: sin web abierta, se reanudan con una temporal.
            runCatching { WebView(context).apply { resumeTimers(); destroy() } }
        }
    }

    /** Pantalla completa pedida desde otro WebView (el reproductor de YouTube). */
    fun showFullscreen(view: View, callback: WebChromeClient.CustomViewCallback) {
        fullscreenCallback?.onCustomViewHidden()
        fullscreen = view
        fullscreenCallback = callback
    }

    fun hideFullscreen() {
        fullscreen = null
        fullscreenCallback = null
    }

    fun exitFullscreen() {
        fullscreenCallback?.onCustomViewHidden()
        fullscreenCallback = null
        fullscreen = null
    }

    /** Hay una sesión guardada (según la cookie que cada red usa para eso). */
    fun hasSession(n: Network): Boolean = runCatching {
        val cookies = CookieManager.getInstance().getCookie(n.web).orEmpty()
        val names = cookies.split(';').map { it.substringBefore('=').trim() }
        SESSION_COOKIES[n].orEmpty().any { it in names }
    }.getOrDefault(false)

    /** Cierra la sesión de una red borrando sus cookies (y vuelve a su inicio). */
    fun clearSession(n: Network) {
        runCatching {
            val cm = CookieManager.getInstance()
            for (h in n.hosts) {
                for (u in listOf("https://$h", "https://www.$h")) {
                    val names = cm.getCookie(u).orEmpty().split(';').map { it.substringBefore('=').trim() }.filter { it.isNotEmpty() }
                    for (name in names) {
                        cm.setCookie(u, "$name=; Max-Age=0; Path=/; Secure")
                        cm.setCookie(u, "$name=; Max-Age=0; Path=/; Domain=$h; Secure")
                    }
                }
            }
            cm.flush()
        }
        views[n]?.let {
            it.clearCache(false)
            it.loadUrl(n.web)
        }
    }

    /** Cierra todas las sesiones web a la vez. */
    fun clearAll() {
        runCatching {
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
            WebStorage.getInstance().deleteAllData()
        }
        views.forEach { (n, v) ->
            v.clearCache(true)
            v.loadUrl(n.web)
        }
    }

    fun destroy() {
        // Que la próxima pantalla (o el reproductor de YouTube) no herede los temporizadores congelados.
        if (timersPaused) views.values.firstOrNull()?.resumeTimers()
        timersPaused = false
        views.values.forEach { v ->
            (v.parent as? ViewGroup)?.removeView(v)
            v.destroy()
        }
        views.clear()
        owners.clear()
    }

    private fun pause(v: WebView) {
        v.evaluateJavascript(PAUSE_MEDIA, null)
        v.onPause()
    }

    /**
     * El de Chrome para Android, sin la marca «wv» de WebView: con ella algunas redes insisten
     * más en mandarte a su app. (Google igual bloquea su inicio de sesión aquí; eso no cambia.)
     */
    private val mobileUa: String? by lazy {
        runCatching {
            WebSettings.getDefaultUserAgent(context).replace("; wv", "").replace(Regex("Version/[\\d.]+ "), "")
        }.getOrNull()
    }

    private fun userAgent(n: Network): String? = if (n in desktop) DESKTOP_UA else mobileUa

    @SuppressLint("SetJavaScriptEnabled")
    private fun create(n: Network): WebView = WebView(ContextThemeWrapper(context, if (com.saerling.omnibook.ui.theme.Nord.isDark) R.style.Web_Oscuro else R.style.Web_Claro)).apply {
        layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        setBackgroundColor(com.saerling.omnibook.ui.theme.Nord.Bg.toArgb())
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.mediaPlaybackRequiresUserGesture = false
        settings.loadWithOverviewMode = true
        settings.useWideViewPort = true
        settings.builtInZoomControls = true
        settings.displayZoomControls = false
        settings.userAgentString = userAgent(n)
        runCatching {
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
        }
        runCatching {
            if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
                WebSettingsCompat.setAlgorithmicDarkeningAllowed(settings, true)
            }
        }
        webViewClient = Client(n)
        webChromeClient = Chrome(n)
        loadUrl(n.web)
    }

    private fun allowed(n: Network, host: String): Boolean =
        (n.hosts + EXTRA_HOSTS).any { host == it || host.endsWith(".$it") }

    private fun launch(intent: Intent): Boolean = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: ActivityNotFoundException) {
        false
    } catch (e: SecurityException) {
        false
    }

    private inner class Client(private val n: Network) : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            val uri = request.url
            when (uri.scheme?.lowercase()) {
                "http", "https" -> {
                    val host = uri.host?.lowercase() ?: return false
                    if (host == "accounts.google.com") {
                        onMessage("Google no deja iniciar sesión dentro de otras apps. Entra a ${n.label} con tu usuario y contraseña.")
                        return true
                    }
                    if (!request.isForMainFrame || allowed(n, host)) return false
                    // Enlaces que tocas hacia otros sitios: a tu navegador. Lo que la web navega sola
                    // (redirecciones de inicio de sesión, verificaciones) se queda adentro.
                    if (request.hasGesture() && !request.isRedirect) {
                        onExternal(uri.toString())
                        return true
                    }
                    return false
                }
                "intent" -> {
                    // «Abrir en la app»: solo si tocaste algo; nunca se salta a la app por su cuenta.
                    if (request.hasGesture()) {
                        val intent = runCatching { Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME) }.getOrNull()
                        if (intent != null) {
                            intent.addCategory(Intent.CATEGORY_BROWSABLE)
                            intent.component = null
                            intent.selector = null
                            if (!launch(intent)) {
                                intent.getStringExtra("browser_fallback_url")?.let { fallback ->
                                    val h = Uri.parse(fallback).host?.lowercase()
                                    if (h != null && allowed(n, h)) view.loadUrl(fallback) else onExternal(fallback)
                                }
                            }
                        }
                    }
                    return true
                }
                else -> {
                    if (request.hasGesture()) launch(Intent(Intent.ACTION_VIEW, uri).addCategory(Intent.CATEGORY_BROWSABLE))
                    return true
                }
            }
        }

        override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
            progress[n] = 5
        }

        override fun onPageFinished(view: WebView, url: String?) {
            progress[n] = 100
            canGoBack[n] = view.canGoBack()
        }

        override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) {
            canGoBack[n] = view.canGoBack()
        }

        /** Si el proceso de la web se cae, se cambia por un WebView nuevo en vez de cerrar la app. */
        override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail?): Boolean {
            if (views[n] === view) {
                views.remove(n)
                owners.remove(n)
                generation[n] = (generation[n] ?: 0) + 1
            }
            (view.parent as? ViewGroup)?.removeView(view)
            view.destroy()
            return true
        }
    }

    private inner class Chrome(private val n: Network) : WebChromeClient() {
        override fun onProgressChanged(view: WebView, newProgress: Int) {
            progress[n] = newProgress
        }

        override fun onShowFileChooser(
            webView: WebView,
            filePathCallback: ValueCallback<Array<Uri>>,
            fileChooserParams: FileChooserParams,
        ): Boolean {
            val chooser = fileChooser ?: return false
            val intent = runCatching { fileChooserParams.createIntent() }.getOrNull() ?: return false
            if (fileChooserParams.mode == FileChooserParams.MODE_OPEN_MULTIPLE) intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            chooser(intent) { uris -> filePathCallback.onReceiveValue(uris) }
            return true
        }

        override fun onShowCustomView(view: View, callback: CustomViewCallback) {
            fullscreenCallback?.onCustomViewHidden()
            fullscreen = view
            fullscreenCallback = callback
        }

        override fun onHideCustomView() {
            fullscreen = null
            fullscreenCallback = null
        }

        override fun onPermissionRequest(request: PermissionRequest) {
            request.deny()
        }

        override fun onGeolocationPermissionsShowPrompt(origin: String?, callback: GeolocationPermissions.Callback) {
            callback.invoke(origin, false, false)
        }
    }

    companion object {
        private const val DESKTOP_UA = com.saerling.omnibook.data.web.WebSession.DESKTOP_UA
        private const val PAUSE_MEDIA =
            "document.querySelectorAll('video,audio').forEach(function(m){try{m.pause()}catch(e){}})"

        /** Inicio de sesión con Apple: funciona dentro de la web de cada red. */
        private val EXTRA_HOSTS = listOf("appleid.apple.com")

        private val SESSION_COOKIES = mapOf(
            Network.THREADS to listOf("sessionid"),
            Network.INSTAGRAM to listOf("sessionid"),
            Network.X to listOf("auth_token"),
            Network.TIKTOK to listOf("sessionid", "sid_tt"),
        )

        /** Lo que devuelve el selector de archivos, con una o varias fotos. */
        fun pickedUris(resultCode: Int, data: Intent?): Array<Uri>? {
            if (resultCode != android.app.Activity.RESULT_OK || data == null) return null
            val clip = data.clipData
            if (clip != null && clip.itemCount > 0) return Array(clip.itemCount) { clip.getItemAt(it).uri }
            return WebChromeClient.FileChooserParams.parseResult(resultCode, data)
        }
    }
}
