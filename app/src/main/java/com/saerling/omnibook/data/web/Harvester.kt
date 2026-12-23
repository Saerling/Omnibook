package com.saerling.omnibook.data.web

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import android.annotation.SuppressLint
import android.content.Context
import android.os.SystemClock
import android.view.View
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.saerling.omnibook.data.Network
import com.saerling.omnibook.data.Post
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/** Sesiones de las webs (cookies del WebView, compartidas con las webs que ves en Redes). */
object WebSession {
    /** Escritorio: la misma web que en un computador; insiste menos en mandarte a la app. */
    const val DESKTOP_UA =
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    private val COOKIES = mapOf(
        Network.THREADS to listOf("sessionid"),
        Network.INSTAGRAM to listOf("sessionid"),
        Network.X to listOf("auth_token"),
        Network.TIKTOK to listOf("sessionid", "sid_tt"),
    )

    fun has(n: Network): Boolean = runCatching {
        val cm = CookieManager.getInstance()
        val names = n.hosts.take(1).flatMap { h -> listOf("https://www.$h", "https://$h") }
            .flatMap { u -> cm.getCookie(u).orEmpty().split(';') }
            .map { it.substringBefore('=').trim() }
        COOKIES[n].orEmpty().any { it in names }
    }.getOrDefault(false)

    /** TikTok muestra «Para ti» aunque no hayas iniciado sesión; las demás necesitan tu cuenta. */
    fun usable(n: Network): Boolean = n == Network.TIKTOK || has(n)
}

/** Lo que la página le pasa a Omnibook (tiene que ser una clase pública para el WebView). */
class HarvestBridge(private val onBody: (String) -> Unit) {
    @JavascriptInterface
    fun push(from: String, body: String) {
        onBody(body)
    }
}

/** La web no tiene sesión: hay que entrar desde Redes. */
class NeedsLogin(n: Network) : Exception("Inicia sesión en ${n.label} desde Redes para ver tu feed aquí.")

/**
 * Lee el feed de una red abriendo su web en un WebView invisible, con tu sesión, y escuchando
 * las respuestas que la propia página pide (no hay API pública: es lo mismo que ves en su web).
 */
class Harvester(private val context: Context) {
    // Dos webs escondidas a la vez como mucho: cada una usa el hilo de la pantalla y la batería.
    private val gate = Semaphore(2)

    /** La app no está en pantalla: las lecturas en camino se congelan y siguen al volver. */
    private val background = MutableStateFlow(false)

    /** Pantallas de Omnibook a la vista (al compartir desde otra app puede haber dos). */
    private var screens = 0

    fun enter() {
        screens++
        background.value = false
    }

    fun leave() {
        screens = (screens - 1).coerceAtLeast(0)
        background.value = screens == 0
    }

    @SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
    suspend fun harvest(
        n: Network,
        url: String,
        want: Int = 40,
        maxMs: Long = 22_000,
        /** Cuántas veces baja por la página buscando más (más = más publicaciones, más lento). */
        maxScrolls: Int = 6,
        parse: (String) -> List<Post> = { WebParsers.parse(n, it) },
        /** Cada respuesta tal cual (para leer datos que no son publicaciones, como un perfil). */
        onBody: ((String) -> Unit)? = null,
    ): List<Post> = gate.withPermit {
        val found = ConcurrentHashMap<String, Post>()
        val bridge = HarvestBridge { body ->
            runCatching { parse(body) }.getOrNull()?.forEach { found[it.id] = it }
            if (onBody != null) runCatching { onBody(body) }
        }
        var finished = false
        var landed = ""
        var gone = false
        val view = withContext(Dispatchers.Main) {
            WebView(context.applicationContext).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.userAgentString = WebSession.DESKTOP_UA
                settings.blockNetworkImage = true
                settings.mediaPlaybackRequiresUserGesture = true
                settings.offscreenPreRaster = true
                runCatching { CookieManager.getInstance().setAcceptThirdPartyCookies(this, true) }
                addJavascriptInterface(bridge, "OmnibookBridge")
                if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                    WebViewCompat.addDocumentStartJavaScript(this, HOOK, setOf("*"))
                }
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                        val s = request.url.scheme
                        return s != "http" && s != "https"
                    }

                    /**
                     * Nadie ve esta página: videos, audio y tipografías no se descargan (los datos del
                     * feed llegan igual). Ahorra datos, batería y memoria en cada lectura.
                     */
                    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                        if (heavy(request.url.path.orEmpty())) EMPTY() else null

                    override fun onPageStarted(view: WebView, url: String?, favicon: android.graphics.Bitmap?) {
                        if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) view.evaluateJavascript(HOOK, null)
                    }

                    override fun onPageFinished(view: WebView, url: String?) {
                        finished = true
                        landed = url.orEmpty()
                        view.evaluateJavascript(SSR, null)
                    }

                    /** Si a Android le falta memoria y cierra el proceso de la web, se pierde esta lectura y no la app. */
                    override fun onRenderProcessGone(view: WebView, detail: android.webkit.RenderProcessGoneDetail?): Boolean {
                        gone = true
                        return true
                    }
                }
                // Tamaño de teléfono aunque no esté en pantalla: así la página carga y se desplaza.
                val w = 1080
                val h = 2200
                measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
                layout(0, 0, w, h)
                onResume()
                loadUrl(url)
            }
        }
        try {
            var start = SystemClock.elapsedRealtime()
            var scrolls = 0
            var lastScroll = 0L
            var seen = 0
            var lastNew = 0L
            while (true) {
                delay(400)
                if (background.value) {
                    val away = frozen(view)
                    if (gone) break
                    if (away < STALE_MS) {
                        start += away
                    } else {
                        // Volviste mucho después: se lee de nuevo, no lo que había quedado a medias.
                        withContext(Dispatchers.Main) { view.loadUrl(url) }
                        found.clear()
                        finished = false
                        start = SystemClock.elapsedRealtime()
                        scrolls = 0
                        lastScroll = 0L
                        seen = 0
                        lastNew = 0L
                        continue
                    }
                }
                val t = SystemClock.elapsedRealtime() - start
                if (found.size != seen) {
                    seen = found.size
                    lastNew = t
                }
                if (found.size >= want && t > 3_000) break
                // Ya llegó algo y la página dejó de traer más: no hace falta esperar al límite.
                if (finished && found.isNotEmpty() && t - lastNew > 3_500 && scrolls >= 2) break
                if (t > maxMs || gone) break
                if (finished && t - lastScroll > 2_500 && scrolls < maxScrolls) {
                    lastScroll = t
                    scrolls++
                    withContext(Dispatchers.Main) { view.evaluateJavascript(SCROLL, null) }
                }
                if (finished && found.isEmpty() && t > 9_000 && looksLikeLogin(landed)) break
            }
        } finally {
            // También si la búsqueda se canceló (escribiste otra cosa): si no, el WebView quedaba vivo
            // cargando la web en segundo plano.
            withContext(NonCancellable + Dispatchers.Main) {
                if (!gone) {
                    view.stopLoading()
                    view.removeJavascriptInterface("OmnibookBridge")
                }
                view.destroy()
            }
        }
        // Android cerró esa web a mitad de camino: lo que alcanzó a llegar no reemplaza lo que ya tenías.
        if (gone) return@withPermit emptyList()
        if (found.isEmpty() && (looksLikeLogin(landed) || !WebSession.usable(n))) throw NeedsLogin(n)
        found.values.sortedByDescending { it.createdAt }
    }

    /** Congela la web escondida mientras la app no se ve (cero trabajo) y devuelve cuánto duró la pausa. */
    private suspend fun frozen(view: WebView): Long {
        val from = SystemClock.elapsedRealtime()
        withContext(Dispatchers.Main) {
            view.onPause()
            view.pauseTimers()
        }
        try {
            background.first { !it }
        } finally {
            withContext(NonCancellable + Dispatchers.Main) {
                view.resumeTimers()
                view.onResume()
            }
        }
        return SystemClock.elapsedRealtime() - from
    }

    private fun heavy(path: String): Boolean {
        val p = path.lowercase()
        return HEAVY.any { p.endsWith(it) }
    }

    private fun looksLikeLogin(url: String): Boolean =
        listOf("/login", "/accounts/login", "/i/flow/login", "/signup").any { url.contains(it) }

    companion object {
        private const val STALE_MS = 10 * 60_000L
        private val HEAVY = listOf(".mp4", ".m4s", ".m4a", ".webm", ".mp3", ".aac", ".woff", ".woff2", ".ttf", ".otf")

        @Suppress("FunctionName")
        private fun EMPTY() = WebResourceResponse("text/plain", "utf-8", 204, "No Content", emptyMap(), java.io.ByteArrayInputStream(ByteArray(0)))

        /** Copia de lo que la página recibe (feed) y se lo pasa a Omnibook. */
        private const val HOOK = """
(function(){
  if (window.__omnibook) return; window.__omnibook = true;
  var P = /HomeTimeline|HomeLatestTimeline|graphql|item_list|recommend|feed/i;
  function send(u, t){ try { if (t && t.length > 400 && P.test(String(u))) OmnibookBridge.push(String(u).slice(0, 200), t); } catch (e) {} }
  var of = window.fetch;
  if (of) window.fetch = function(){
    var a = arguments;
    return of.apply(this, a).then(function(r){
      try { var u = (a[0] && a[0].url) || String(a[0]); if (P.test(u)) r.clone().text().then(function(t){ send(u, t); }); } catch (e) {}
      return r;
    });
  };
  var oo = XMLHttpRequest.prototype.open, os = XMLHttpRequest.prototype.send;
  XMLHttpRequest.prototype.open = function(m, u){ this.__omniU = u; return oo.apply(this, arguments); };
  XMLHttpRequest.prototype.send = function(){
    var x = this;
    x.addEventListener('load', function(){ try { if (!x.responseType || x.responseType === 'text') send(x.__omniU, x.responseText); } catch (e) {} });
    return os.apply(this, arguments);
  };
})();
"""

        /** El primer bloque de Threads y TikTok viene dentro del HTML. */
        private const val SSR = """
(function(){
  try {
    var s = document.querySelectorAll('script[type="application/json"]');
    for (var i = 0; i < s.length; i++) {
      var t = s[i].textContent || '';
      if (t.length > 400 && (t.indexOf('thread_items') >= 0 || t.indexOf('itemList') >= 0 || t.indexOf('timeline') >= 0)) OmnibookBridge.push('ssr', t);
    }
  } catch (e) {}
})();
"""

        /** Baja por la página (y por la columna con scroll propio, como la de TikTok) para que cargue más. */
        private const val SCROLL = """
(function(){
  try {
    window.scrollBy(0, 4000);
    var all = document.querySelectorAll('div,main,section');
    for (var i = 0; i < all.length; i++) {
      var e = all[i];
      if (e.scrollHeight > e.clientHeight + 200) {
        var o = getComputedStyle(e).overflowY;
        if (o === 'auto' || o === 'scroll') e.scrollTop += e.clientHeight * 2;
      }
    }
    document.dispatchEvent(new KeyboardEvent('keydown', { key: 'ArrowDown', keyCode: 40, bubbles: true }));
  } catch (e) {}
})();
"""
    }
}
