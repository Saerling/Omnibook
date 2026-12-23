package com.saerling.omnibook.ui.components

import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebViewClient
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import android.annotation.SuppressLint
import android.graphics.Color
import android.net.Uri
import android.view.View
import android.webkit.WebChromeClient
import android.webkit.WebView
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.saerling.omnibook.ui.web.LocalWebViews

/**
 * El reproductor oficial de YouTube (embed) en un WebView. YouTube pide que la app se identifique
 * con el encabezado Referer: por eso la página se carga con la dirección https://com.saerling.omnibook.
 * Nada de Omnibook se dibuja encima del reproductor (también es regla de YouTube).
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YouTubePlayer(videoId: String, modifier: Modifier = Modifier, loop: Boolean = false) {
    val web = LocalWebViews.current
    val origin = "https://" + LocalContext.current.packageName
    var player by remember { mutableStateOf<WebView?>(null) }
    var crashed by remember(videoId) { mutableStateOf(false) }
    // Al salir de la app el video se calla (y YouTube así lo pide); al volver, sigue donde iba.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { player?.onPause() }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { player?.onResume() }
    if (crashed) return
    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                player = this
                webViewClient = object : WebViewClient() {
                    // «Ver en YouTube» y los demás enlaces se abren afuera; el reproductor no navega.
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                        if (!request.isForMainFrame) return false
                        web?.onExternal?.invoke(request.url.toString())
                        return true
                    }

                    override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail?): Boolean {
                        crashed = true
                        return true
                    }
                }
                setBackgroundColor(Color.BLACK)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                webChromeClient = object : WebChromeClient() {
                    override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                        web?.showFullscreen(view, callback) ?: callback.onCustomViewHidden()
                    }

                    override fun onHideCustomView() {
                        web?.hideFullscreen()
                    }
                }
                val q = buildString {
                    append("autoplay=1&playsinline=1&rel=0")
                    if (loop) append("&loop=1&playlist=").append(videoId)
                    append("&widget_referrer=").append(Uri.encode(origin))
                }
                val html = """
                    <!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1">
                    <style>html,body{margin:0;height:100%;background:#000;overflow:hidden}iframe{position:absolute;top:0;left:0;width:100%;height:100%;border:0}</style>
                    </head><body><iframe src="https://www.youtube.com/embed/$videoId?$q"
                    allow="autoplay; encrypted-media; picture-in-picture; fullscreen" allowfullscreen
                    referrerpolicy="strict-origin-when-cross-origin"></iframe></body></html>
                """.trimIndent()
                loadDataWithBaseURL(origin, html, "text/html", "utf-8", null)
            }
        },
        modifier = modifier,
        onRelease = {
            player = null
            it.destroy()
        },
    )
}
