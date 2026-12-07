package com.saerling.omnibook.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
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
import com.saerling.omnibook.ui.components.ToastPill
import com.saerling.omnibook.ui.screens.ActivityScreen
import com.saerling.omnibook.ui.screens.ColumnsScreen
import com.saerling.omnibook.ui.screens.ComposeScreen
import com.saerling.omnibook.ui.screens.HomeScreen
import com.saerling.omnibook.ui.screens.LoginSheet
import com.saerling.omnibook.ui.screens.MixScreen
import com.saerling.omnibook.ui.screens.NetworksScreen
import com.saerling.omnibook.ui.screens.SearchScreen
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
    AppContent(state, vm, startOverlay = sharedText?.takeIf { it.isNotBlank() }?.let { Overlay.Publish(it) })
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
) {
    var tab by rememberSaveable { mutableStateOf(startTab) }
    var showMix by rememberSaveable { mutableStateOf(startOverlay is Overlay.Mix) }
    var publishOpen by remember { mutableStateOf(startOverlay is Overlay.Publish) }
    var publishArgs by remember { mutableStateOf(startOverlay as? Overlay.Publish ?: Overlay.Publish()) }
    var publishKey by remember { mutableIntStateOf(0) }
    var videoId by remember { mutableStateOf(videoStart) }
    var loginOpen by rememberSaveable { mutableStateOf(false) }
    var lastToast by remember { mutableStateOf("") }

    val nav = remember {
        Nav(
            openCompose = { reply ->
                publishArgs = Overlay.Publish("", reply)
                publishKey++
                publishOpen = true
            },
            openMix = { showMix = true },
            openVideos = { id ->
                videoId = id
                tab = Tab.VIDEOS
                showMix = false
                publishOpen = false
            },
            goTab = { t ->
                tab = t
                showMix = false
                publishOpen = false
            },
            openLogin = { loginOpen = true },
        )
    }

    LaunchedEffect(state.account) { if (state.account != null) loginOpen = false }

    BackHandler(enabled = publishOpen || showMix || tab != Tab.HOME) {
        when {
            publishOpen -> {
                publishOpen = false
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

    BoxWithConstraints(Modifier.fillMaxSize().background(Nord.Bg)) {
        val wide = forceWide ?: (maxWidth >= 840.dp)

        AnimatedContent(
            targetState = tab,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
            label = "pestañas",
            modifier = Modifier.fillMaxSize(),
        ) { t ->
            when (t) {
                Tab.HOME -> if (wide) ColumnsScreen(state, actions, nav) else HomeScreen(state, actions, nav)
                Tab.NETWORKS -> NetworksScreen(state, actions, nav)
                Tab.VIDEOS -> VideosScreen(state, actions, nav, videoId)
                Tab.SEARCH -> SearchScreen(state, actions, nav)
                Tab.ACTIVITY -> ActivityScreen(state, actions, nav)
            }
        }

        AnimatedVisibility(
            visible = showMix,
            enter = slideInHorizontally { it } + fadeIn(),
            exit = slideOutHorizontally { it } + fadeOut(),
        ) {
            Box(Modifier.fillMaxSize().pointerInput(Unit) {}) {
                MixScreen(state, actions, onBack = { showMix = false }, onConnect = nav.openLogin)
            }
        }

        AnimatedVisibility(
            visible = !publishOpen,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
        ) {
            Dock(
                current = tab,
                onSelect = nav.goTab,
                activityDot = state.hasNewActivity(),
                modifier = Modifier.navigationBarsPadding().padding(bottom = 18.dp),
            )
        }

        AnimatedVisibility(
            visible = publishOpen,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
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

        AnimatedVisibility(visible = loginOpen, enter = fadeIn(), exit = fadeOut()) {
            LoginSheet(state, actions) { loginOpen = false }
        }

        AnimatedVisibility(
            visible = state.toast != null,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut(),
        ) {
            ToastPill(
                state.toast ?: lastToast,
                Modifier.navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = if (publishOpen) 96.dp else 92.dp),
            )
        }
    }
}
