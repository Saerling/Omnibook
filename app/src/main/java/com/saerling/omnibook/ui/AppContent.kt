package com.saerling.omnibook.ui

import androidx.compose.ui.graphics.TransformOrigin
import com.saerling.omnibook.ui.components.CoverText
import com.saerling.omnibook.ui.components.LastTouch
import com.saerling.omnibook.ui.components.Portada
import com.saerling.omnibook.ui.components.growIn
import com.saerling.omnibook.ui.components.shrinkOut
import com.saerling.omnibook.ui.components.trackTouch
import androidx.activity.compose.BackHandler
import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.saerling.omnibook.data.Network
import com.saerling.omnibook.ui.web.LocalWebViews
import com.saerling.omnibook.ui.web.WebViews
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saerling.omnibook.ui.components.Dock
import com.saerling.omnibook.ui.components.backdropSource
import com.saerling.omnibook.ui.components.ToastPill
import com.saerling.omnibook.ui.screens.ActivityScreen
import com.saerling.omnibook.ui.screens.ColumnsScreen
import com.saerling.omnibook.ui.screens.ComposeScreen
import com.saerling.omnibook.ui.screens.HomeScreen
import com.saerling.omnibook.ui.screens.LoginSheet
import com.saerling.omnibook.ui.screens.MixScreen
import com.saerling.omnibook.ui.screens.PostScreen
import com.saerling.omnibook.ui.screens.ProfileScreen
import com.saerling.omnibook.ui.screens.SavedScreen
import com.saerling.omnibook.ui.screens.NetworksScreen
import com.saerling.omnibook.ui.screens.SearchScreen
import com.saerling.omnibook.ui.screens.UpdateSheet
import com.saerling.omnibook.ui.screens.VideosScreen
import com.saerling.omnibook.ui.theme.Nord
import kotlinx.coroutines.delay

/** Hojas que se abren encima de las pestañas. */
sealed interface Overlay {
    data object Mix : Overlay
    data class Publish(val text: String = "", val reply: ReplyTarget? = null) : Overlay
}

@Composable
fun OmnibookRoot(vm: OmnibookViewModel, sharedText: String?) {
    val state by vm.state.collectAsStateWithLifecycle()
    val shared = sharedText?.takeIf { it.isNotBlank() }
    AppContent(state, vm, startOverlay = shared?.let { Overlay.Publish(it) }, startCover = shared == null)
}

/**
 * Toda la app: las cinco pestañas del dock, la hoja de Publicar, la pantalla de Mezcla
 * y la hoja para conectar Bluesky (encima de todo, también del dock).
 * En pantallas anchas (tablet) Inicio se vuelve el tablero de columnas.
 */
@Composable
fun AppContent(
    state: AppState,
    actions: Actions,
    startTab: Tab = Tab.HOME,
    startOverlay: Overlay? = null,
    videoStart: String? = null,
    forceWide: Boolean? = null,
    startNetwork: Network = Network.BLUESKY,
    startPage: Page? = null,
    startCover: Boolean = false,
) {
    // La portada: sola al abrir la app; después, al tocar el nombre en Inicio.
    var cover by rememberSaveable { mutableStateOf(startCover) }
    var coverAuto by rememberSaveable { mutableStateOf(startCover) }
    var tab by rememberSaveable { mutableStateOf(startTab) }
    var showMix by rememberSaveable { mutableStateOf(startOverlay is Overlay.Mix) }
    var publishOpen by remember { mutableStateOf(startOverlay is Overlay.Publish) }
    var publishArgs by remember { mutableStateOf(startOverlay as? Overlay.Publish ?: Overlay.Publish()) }
    var publishKey by remember { mutableIntStateOf(0) }
    var videoId by remember { mutableStateOf(videoStart) }
    var loginOpen by rememberSaveable { mutableStateOf(false) }
    var lastToast by remember { mutableStateOf("") }
    var netSel by rememberSaveable { mutableStateOf(startNetwork) }
    // En Threads, Instagram, X y TikTok: su feed en Omnibook o su web (para entrar, dar me gusta, responder…).
    var webMode by rememberSaveable { mutableStateOf(false) }

    // Las webs de Threads, Instagram, X y TikTok viven aquí mientras la app está abierta.
    val context = LocalContext.current
    val web = remember { WebViews(context).also { it.setDesktop(state.settings.desktopWeb) } }
    val latestActions by rememberUpdatedState(actions)
    var pendingFiles by remember { mutableStateOf<((Array<Uri>?) -> Unit)?>(null) }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        pendingFiles?.invoke(WebViews.pickedUris(r.resultCode, r.data))
        pendingFiles = null
    }
    val consent = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { r ->
        latestActions.youTubeConsentResult(r.data)
    }
    DisposableEffect(web) {
        web.onExternal = { latestActions.openUrl(it) }
        web.onMessage = { latestActions.toast(it) }
        web.fileChooser = { intent, done ->
            pendingFiles?.invoke(null)
            pendingFiles = done
            runCatching { filePicker.launch(intent) }.onFailure {
                pendingFiles = null
                done(null)
            }
        }
        onDispose { web.destroy() }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, web) {
        val observer = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_PAUSE -> web.pauseAll()
                Lifecycle.Event.ON_STOP -> {
                    web.sleep()
                    latestActions.leaveApp()
                }
                Lifecycle.Event.ON_START -> {
                    web.wake()
                    latestActions.enterApp()
                }
                Lifecycle.Event.ON_RESUME -> {
                    web.resumeVisible()
                    latestActions.checkWebSessions()
                }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(state.settings.desktopWeb) { web.setDesktop(state.settings.desktopWeb) }
    LaunchedEffect(state.youtubeConsent) {
        val pending = state.youtubeConsent ?: return@LaunchedEffect
        actions.consumeYouTubeConsent()
        runCatching { consent.launch(IntentSenderRequest.Builder(pending.intentSender).build()) }
            .onFailure { actions.youTubeConsentResult(null) }
    }

    val pageStack = remember { androidx.compose.runtime.mutableStateListOf<Page>().apply { if (startPage != null) add(startPage) } }
    // De dónde nació cada cosa que se abrió: al cerrarla vuelve allá.
    val origins = remember { HashMap<Any, TransformOrigin>() }
    fun push(p: Page) {
        origins[p] = LastTouch.origin
        pageStack.add(p)
    }
    fun openPublish(args: Overlay.Publish) {
        origins["publicar"] = LastTouch.origin
        publishArgs = args
        publishKey++
        publishOpen = true
    }

    fun goWeb(n: Network, url: String?) {
        pageStack.clear()
        netSel = n
        webMode = true
        tab = Tab.NETWORKS
        showMix = false
        publishOpen = false
        if (url != null) web.load(n, url)
    }

    var viewer by remember { mutableStateOf<Pair<List<com.saerling.omnibook.data.Picture>, Int>?>(null) }
    var immersive by remember { mutableStateOf(false) }
    val pageNav = remember {
        PageNav(
            search = { q ->
                pageStack.clear()
                actions.search(q)
                actions.addRecent(q)
                tab = Tab.SEARCH
            },
            compose = { t ->
                openPublish(Overlay.Publish(t, null))
            },
            immersive = { immersive = it },
            image = { items, i -> if (items.isNotEmpty()) viewer = items to i },
            post = { p -> if (p.network.isWeb && p.url != null && p.media == null && p.text.isBlank()) actions.open(p) else push(Page.Detail(p)) },
            profile = { a, n -> push(Page.Profile(a, n)) },
            saved = { push(Page.Saved) },
            inbox = { push(Page.Inbox) },
            chat = { a, id -> push(Page.Chat(a, id)) },
            quote = { p ->
                openPublish(Overlay.Publish("", com.saerling.omnibook.ui.screens.replyTarget(p).copy(quote = true)))
            },
        )
    }

    val nav = remember {
        Nav(
            openCompose = { reply ->
                if (reply != null && reply.network.isWeb) {
                    // Responder en esas redes se hace en su web, sobre la misma publicación.
                    goWeb(reply.network, reply.url)
                } else {
                    openPublish(Overlay.Publish("", reply))
                }
            },
            openMix = {
                origins["mezcla"] = LastTouch.origin
                showMix = true
            },
            openVideos = { id ->
                videoId = id
                tab = Tab.VIDEOS
                showMix = false
                publishOpen = false
            },
            goTab = { t ->
                pageStack.clear()
                tab = t
                showMix = false
                publishOpen = false
            },
            openLogin = {
                origins["entrar"] = LastTouch.origin
                loginOpen = true
            },
            openCover = {
                coverAuto = false
                cover = true
            },
            openWeb = { n, url -> goWeb(n, url) },
        )
    }

    LaunchedEffect(state.account) { if (state.account != null) loginOpen = false }
    LaunchedEffect(state.webOpen) {
        val (n, url) = state.webOpen ?: return@LaunchedEffect
        actions.consumeWebOpen()
        goWeb(n, url)
    }

    BackHandler(enabled = publishOpen || showMix || pageStack.isNotEmpty() || tab != Tab.HOME) {
        when {
            publishOpen -> {
                publishOpen = false
            }
            pageStack.isNotEmpty() -> {
                pageStack.removeAt(pageStack.lastIndex)
            }
            showMix -> {
                showMix = false
            }
            else -> {
                tab = Tab.HOME
            }
        }
    }

    LaunchedEffect(state.toast) {
        val t = state.toast ?: return@LaunchedEffect
        lastToast = t
        delay(2600)
        actions.consumeToast()
    }

    // Tema: el que eligió la persona; Videos y el visor de fotos siempre van de noche.
    val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
    val userDark = when (state.settings.theme) {
        com.saerling.omnibook.data.ThemeMode.LIGHT -> false
        com.saerling.omnibook.data.ThemeMode.DARK, com.saerling.omnibook.data.ThemeMode.NORD -> true
        com.saerling.omnibook.data.ThemeMode.SYSTEM -> systemDark
    }
    val dark = userDark || viewer != null || (tab == Tab.VIDEOS && pageStack.isEmpty() && !showMix && !publishOpen)
    val nord = state.settings.theme == com.saerling.omnibook.data.ThemeMode.NORD
    remember(dark, nord) { Nord.apply(dark, nord) }
    remember(web, userDark) { web.dark = userDark }
    LaunchedEffect(web, userDark) { web.themeChanged() }
    val hostView = androidx.compose.ui.platform.LocalView.current
    // Sobre la luz de la portada, la hora y la batería van oscuras.
    val lightBars = !dark || cover
    androidx.compose.runtime.SideEffect {
        val activity = hostView.context.findActivity()
        if (activity != null) {
            androidx.core.view.WindowCompat.getInsetsController(activity.window, hostView).apply {
                isAppearanceLightStatusBars = lightBars
                isAppearanceLightNavigationBars = lightBars
            }
        }
    }
    // Lo que se ve a través del dock y de los avisos de cristal. Las webs y los videos se quedan fuera.
    val backdrop = remember { com.saerling.omnibook.ui.components.Backdrop() }
    val glassSource = !(tab == Tab.NETWORKS && webMode) && tab != Tab.VIDEOS && web.fullscreen == null

    CompositionLocalProvider(
        LocalWebViews provides web,
        LocalPageNav provides pageNav,
        com.saerling.omnibook.ui.components.LocalBackdrop provides backdrop,
        com.saerling.omnibook.ui.components.LocalGlass provides state.settings.glass,
    ) {
    BoxWithConstraints(Modifier.fillMaxSize().background(Nord.Bg).trackTouch()) {
        val wide = forceWide ?: (maxWidth >= 840.dp)

        val top = pageStack.lastOrNull()
        Box(Modifier.fillMaxSize().backdropSource(backdrop, glassSource)) {
        AnimatedContent(
            targetState = tab,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
            label = "pestañas",
            modifier = Modifier.fillMaxSize(),
        ) { t ->
            when (t) {
                Tab.HOME -> if (wide) ColumnsScreen(state, actions, nav, covered = cover) else HomeScreen(state, actions, nav, covered = cover)
                Tab.NETWORKS -> NetworksScreen(state, actions, nav, netSel, webMode, { webMode = it }) {
                    netSel = it
                    webMode = false
                }
                Tab.VIDEOS -> VideosScreen(state, actions, nav, videoId)
                Tab.SEARCH -> SearchScreen(state, actions, nav)
                Tab.ACTIVITY -> ActivityScreen(state, actions, nav)
            }
        }

        AnimatedContent(
            targetState = pageStack.size to top,
            transitionSpec = {
                if (targetState.first > initialState.first) {
                    growIn(targetState.second?.let { origins[it] } ?: LastTouch.origin) togetherWith fadeOut(tween(200))
                } else {
                    fadeIn(tween(120)) togetherWith shrinkOut(initialState.second?.let { origins[it] } ?: LastTouch.origin)
                }
            },
            contentKey = { it.second },
            label = "páginas",
            modifier = Modifier.fillMaxSize(),
        ) { (_, pg) ->
            if (pg != null) Box(Modifier.fillMaxSize().background(Nord.Bg).pointerInput(Unit) {}) {
                val back: () -> Unit = { if (pageStack.isNotEmpty()) pageStack.removeAt(pageStack.lastIndex) }
                when (pg) {
                    is Page.Detail -> PostScreen(state, actions, nav, pg.post, back)
                    is Page.Profile -> ProfileScreen(state, actions, nav, pg.author, pg.network, back)
                    Page.Saved -> SavedScreen(state, actions, back)
                    Page.Inbox -> com.saerling.omnibook.ui.screens.InboxScreen(state, actions, back)
                    is Page.Chat -> com.saerling.omnibook.ui.screens.ChatScreen(state, actions, pg.with, pg.convoId, back)
                }
            }
        }

        AnimatedVisibility(
            visible = showMix,
            enter = growIn(origins["mezcla"] ?: LastTouch.origin),
            exit = shrinkOut(origins["mezcla"] ?: LastTouch.origin),
        ) {
            Box(Modifier.fillMaxSize().pointerInput(Unit) {}) {
                MixScreen(state, actions, onBack = { showMix = false }, onConnect = nav.openLogin, onOpenWeb = { nav.openWeb(it, null) })
            }
        }
        }

        AnimatedVisibility(
            visible = !publishOpen && top !is Page.Detail && top !is Page.Chat && !(immersive && tab == Tab.VIDEOS && top == null),
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
        ) {
            Dock(
                current = tab,
                onSelect = nav.goTab,
                activityDot = state.hasNewActivity(),
                onCompose = { nav.openCompose(null) },
                modifier = Modifier.navigationBarsPadding().padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
            )
        }

        AnimatedVisibility(
            visible = publishOpen,
            enter = growIn(origins["publicar"] ?: LastTouch.origin),
            exit = shrinkOut(origins["publicar"] ?: LastTouch.origin),
        ) {
            key(publishKey) {
                Box(Modifier.fillMaxSize().pointerInput(Unit) {}) {
                    ComposeScreen(
                        state,
                        actions,
                        initialText = publishArgs.text,
                        reply = publishArgs.reply,
                        onClose = { publishOpen = false },
                        onSeeFeed = {
                            publishOpen = false
                            showMix = false
                            tab = Tab.HOME
                        },
                    )
                }
            }
        }

        AnimatedVisibility(visible = viewer != null, enter = fadeIn(tween(160)), exit = fadeOut(tween(160))) {
            val v = viewer
            if (v != null) com.saerling.omnibook.ui.components.ImageViewer(v.first, v.second) { viewer = null }
        }

        AnimatedVisibility(visible = loginOpen, enter = fadeIn(), exit = fadeOut()) {
            LoginSheet(state, actions) { loginOpen = false }
        }

        // Versión nueva de Omnibook (se busca al abrir la app y desde Mezcla).
        AnimatedVisibility(visible = state.update.sheet && state.update.available != null, enter = fadeIn(), exit = fadeOut()) {
            UpdateSheet(state, actions)
        }

        AnimatedVisibility(
            visible = state.toast != null,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut(),
        ) {
            ToastPill(
                state.toast ?: lastToast,
                Modifier.navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 76.dp),
            )
        }

        if (cover) Portada(state.coverText(), coverAuto) { cover = false }

        // Video a pantalla completa que pidió una web o el reproductor de YouTube.
        val full = web.fullscreen
        if (full != null) {
            BackHandler { web.exitFullscreen() }
            AndroidView(
                factory = { ctx -> FrameLayout(ctx).apply { setBackgroundColor(android.graphics.Color.BLACK) } },
                update = { box ->
                    if (full.parent !== box) {
                        (full.parent as? ViewGroup)?.removeView(full)
                        box.removeAllViews()
                        box.addView(full, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
                    }
                },
                modifier = Modifier.fillMaxSize().pointerInput(Unit) {},
            )
        }
    }
    }
}

/** El dato de la portada: cuánto hay sin leer, o que ya leíste todo. */
private fun AppState.coverText(): CoverText {
    val nets = visible().size
    val unread = totalUnread()
    return when {
        !ready -> CoverText("Hola", "abriendo tus redes", false)
        nets == 0 -> CoverText("¿Qué hay de nuevo?", "conecta tu primera red y míralo aquí", false)
        unread > 0 -> CoverText("$unread", "sin leer, en $nets ${if (nets == 1) "red" else "redes"}", false)
        loading -> CoverText("Hola", "buscando qué hay de nuevo", false)
        else -> CoverText("Al día", "leíste todo", true)
    }
}

private tailrec fun android.content.Context.findActivity(): android.app.Activity? = when (this) {
    is android.app.Activity -> this
    is android.content.ContextWrapper -> baseContext.findActivity()
    else -> null
}
