package com.saerling.omnibook.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import com.saerling.omnibook.ui.components.Backdrop
import com.saerling.omnibook.ui.components.LocalBackdrop
import com.saerling.omnibook.ui.components.backdropSource
import com.saerling.omnibook.ui.components.liquidGlass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saerling.omnibook.data.FeedFilter
import com.saerling.omnibook.data.Mixer
import com.saerling.omnibook.data.Network
import com.saerling.omnibook.ui.Actions
import com.saerling.omnibook.ui.AppState
import com.saerling.omnibook.ui.Nav
import com.saerling.omnibook.ui.Tab
import com.saerling.omnibook.ui.components.IconBtn
import com.saerling.omnibook.ui.components.InitialAvatar
import com.saerling.omnibook.ui.components.LinkText
import com.saerling.omnibook.ui.components.MixBar
import com.saerling.omnibook.ui.components.NetBadge
import com.saerling.omnibook.ui.components.PillButton
import com.saerling.omnibook.ui.components.PostCard
import com.saerling.omnibook.ui.components.ScreenHeader
import com.saerling.omnibook.ui.components.Wordmark
import com.saerling.omnibook.ui.components.tint
import com.saerling.omnibook.ui.isConnected
import com.saerling.omnibook.ui.isSaved
import com.saerling.omnibook.ui.theme.Ic
import com.saerling.omnibook.ui.theme.Nord
import com.saerling.omnibook.ui.theme.Ty
import com.saerling.omnibook.ui.totalUnread
import com.saerling.omnibook.ui.unread
import com.saerling.omnibook.ui.visible
import com.saerling.omnibook.ui.loadingMore

/** Inicio: todas las redes mezcladas en un solo feed. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(state: AppState, actions: Actions, nav: Nav) {
    val visible = state.visible()
    var feedSel by rememberSaveable { mutableStateOf("all") }
    var off by rememberSaveable { mutableStateOf(listOf<String>()) }
    var creating by remember { mutableStateOf(false) }
    val sources = visible.filter { it.mono !in off }.toSet()
    val filter: FeedFilter = when (feedSel) {
        "all" -> FeedFilter.All
        "following" -> FeedFilter.Following
        else -> state.settings.customFeeds.firstOrNull { it.id == feedSel }?.let { FeedFilter.Custom(it) } ?: FeedFilter.All
    }
    val feed = remember(state.pools, state.settings, sources, filter) {
        Mixer.mix(state.pools, state.settings, sources, filter, System.currentTimeMillis())
    }
    val pages = com.saerling.omnibook.ui.LocalPageNav.current
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    // El encabezado flota en cristal líquido y el feed pasa por debajo.
    val homeBackdrop = remember { Backdrop() }
    var headerPx by remember { mutableIntStateOf(0) }
    val headerDp = with(LocalDensity.current) { headerPx.toDp() }
    val ptr = rememberPullToRefreshState()
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    EndReached(listState, sources to filter) { actions.loadMore(null, null) }

    Box(Modifier.fillMaxSize()) {
        PullToRefreshBox(
            isRefreshing = state.loading,
            onRefresh = { actions.refresh() },
            modifier = Modifier.fillMaxSize(),
            state = ptr,
            indicator = {
                PullToRefreshDefaults.Indicator(
                    state = ptr,
                    isRefreshing = state.loading,
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = headerDp),
                )
            },
        ) {
            LazyColumn(
                Modifier.fillMaxSize().backdropSource(homeBackdrop),
                state = listState,
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = headerDp + 10.dp, bottom = 128.dp + navBottom),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val nueva = state.update.available
                if (nueva != null) {
                    item(key = "actualizacion") {
                        InfoBanner("Omnibook ${nueva.version} está lista para instalar.", "Actualizar") { actions.openUpdate() }
                    }
                }
                if (visible.isNotEmpty() && state.account == null) {
                    item(key = "conectar-bs") {
                        InfoBanner("Conecta Bluesky para sumar tu timeline a la mezcla.", "Conectar") { nav.openLogin() }
                    }
                }
                if (visible.isNotEmpty() && state.youtube == null) {
                    item(key = "conectar-yt") {
                        InfoBanner("Conecta YouTube para sumar los videos nuevos de tus suscripciones.", "Conectar", Network.YOUTUBE.tint) {
                            actions.connectYouTube()
                        }
                    }
                }
                val sinSesion = listOf(Network.THREADS, Network.INSTAGRAM, Network.X).filter { !state.isConnected(it) }
                if (sinSesion.isNotEmpty()) {
                    item(key = "webs-sin-sesion") {
                        InfoBanner("Entra a ${sinSesion.joinToString(", ") { it.label }} desde Redes para sumarlas a tu feed.", "Entrar") {
                            nav.openWeb(sinSesion.first(), null)
                        }
                    }
                }
                state.errors.forEach { (n, msg) ->
                    item(key = "error-${n.mono}") { ErrorBanner(n, msg) { actions.refresh() } }
                }
                items(feed, key = { it.id }) { p ->
                    PostCard(
                        p, actions, state.isSaved(p), state.settings.blurSensitive,
                        onReply = { nav.openCompose(replyTarget(it)) },
                        onVideo = { nav.openVideos(it.id) },
                    )
                }
                item(key = "fin") {
                    when {
                        visible.isEmpty() -> Welcome(state, actions, nav)
                        state.loading && feed.isEmpty() -> EmptyState("Cargando tus redes…", null) {}
                        feed.isEmpty() -> EmptyState("Nada por aquí con estos filtros.", null) {}
                        else -> Text(
                            if (state.loadingMore(null, null)) "Cargando más…" else "estás al día · ${sources.size} de ${visible.size} redes",
                            style = Ty.meta,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        )
                    }
                }
            }
        }

        CompositionLocalProvider(LocalBackdrop provides homeBackdrop) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .onSizeChanged { headerPx = it.height }
                    .statusBarsPadding()
                    .padding(start = 10.dp, end = 10.dp, top = 6.dp, bottom = 4.dp)
                    .liquidGlass(30.dp)
                    .padding(bottom = 4.dp),
            ) {
                ScreenHeader(
                    insets = false,
                    subtitle = if (visible.isEmpty()) "conecta una red para empezar" else "${visible.size} ${if (visible.size == 1) "red" else "redes"} · ${state.totalUnread()} sin leer",
                    title = { Wordmark() },
                    actions = {
                        IconBtn(Ic.Bookmark, "Guardados", { pages.saved() }, iconSize = 21.dp)
                        AccountButton(state) { nav.openMix() }
                    },
                )

                if (visible.isNotEmpty()) Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PillButton("Todo", feedSel == "all", { feedSel = "all" })
                    PillButton("Siguiendo", feedSel == "following", { feedSel = "following" })
                    state.settings.customFeeds.forEach { f -> PillButton(f.name, feedSel == f.id, { feedSel = f.id }) }
                    PillButton("Feed", false, { creating = true }, leading = Ic.Plus, dashed = true)
                }

                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    visible.forEach { n ->
                        SourceChip(n, state.unread(n), n.mono !in off) {
                            off = if (n.mono in off) off - n.mono else off + n.mono
                        }
                    }
                }
                val parts = visible.filter { it in sources && it in state.settings.enabled }.map { it.tint to (state.settings.weights[it] ?: 0) }
                if (visible.isNotEmpty()) MixBar(parts, Modifier.padding(horizontal = 16.dp).padding(top = 2.dp))
                if (visible.isNotEmpty()) Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${orderLabel(state.settings.order)} · ${sources.size}/${visible.size} fuentes",
                        style = Ty.meta,
                        maxLines = 1,
                        modifier = Modifier.weight(1f),
                    )
                    LinkText("Ajustar mezcla", Ic.Sliders) { nav.openMix() }
                }

            }
        }
    }
    if (creating) {
        NewFeedDialog(
            onDismiss = { creating = false },
            onCreate = { name, keywords ->
                actions.addCustomFeed(name, keywords)
                creating = false
            },
        )
    }
}

/** Primera vez: qué redes se conectan por API y dónde quedan las demás. */
@Composable
private fun Welcome(state: AppState, actions: Actions, nav: Nav) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Tu feed mezclado sale de las redes que tienen API abierta.", style = Ty.title.copy(fontSize = 17.sp))
        WelcomeRow(Network.BLUESKY, "Timeline, feeds fijados, notificaciones y publicar.", "Conectar") { nav.openLogin() }
        WelcomeRow(
            Network.YOUTUBE,
            "Videos nuevos de tus suscripciones y Shorts.",
            if (state.youtubeBusy) "Conectando…" else "Conectar",
        ) { actions.connectYouTube() }
        Text(
            "Threads, Instagram, X y TikTok no le dan tu feed a otras apps: están en Redes, con su web oficial y tu sesión.",
            style = Ty.small.copy(color = Nord.Snow3, fontSize = 13.sp, lineHeight = 18.sp),
        )
        LinkText("Ir a Redes", Ic.ArrowRight) { nav.goTab(Tab.NETWORKS) }
    }
}

@Composable
private fun WelcomeRow(n: Network, text: String, action: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(Nord.Surface).border(1.dp, Nord.Hairline, shape).padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        NetBadge(n, size = 28.dp, corner = 8.dp, fontSize = 11.sp)
        Column(Modifier.weight(1f)) {
            Text(n.label, style = Ty.name)
            Text(text, style = Ty.small)
        }
        Box(
            Modifier.height(44.dp).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(action, style = Ty.label.copy(color = Nord.Frost, fontWeight = FontWeight.SemiBold))
        }
    }
}

/** Botón de cuenta: tu avatar de Bluesky si está conectada; abre Mezcla. */
@Composable
fun AccountButton(state: AppState, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).clickable(onClickLabel = "Cuentas y mezcla", onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        val acc = state.account
        if (acc != null) {
            InitialAvatar(
                (acc.displayName ?: acc.handle).take(1).uppercase(),
                0xFF4C566A,
                acc.avatar,
                32.dp,
                Modifier.border(1.dp, Nord.Line, CircleShape),
            )
        } else {
            Box(Modifier.size(32.dp).clip(CircleShape).background(Nord.Slate), contentAlignment = Alignment.Center) {
                Icon(Ic.User, null, tint = Nord.Snow, modifier = Modifier.size(17.dp))
            }
        }
    }
}
