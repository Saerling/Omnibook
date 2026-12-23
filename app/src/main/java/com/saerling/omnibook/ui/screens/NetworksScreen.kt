package com.saerling.omnibook.ui.screens

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.saerling.omnibook.ui.components.Refreshable
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.sp
import com.saerling.omnibook.data.Network
import com.saerling.omnibook.ui.Actions
import com.saerling.omnibook.ui.AppState
import com.saerling.omnibook.ui.Nav
import com.saerling.omnibook.ui.components.IconBtn
import com.saerling.omnibook.ui.components.NetBadge
import com.saerling.omnibook.ui.components.PostCard
import com.saerling.omnibook.ui.components.PrimaryButton
import com.saerling.omnibook.ui.components.PillButton
import com.saerling.omnibook.ui.isConnected
import com.saerling.omnibook.ui.isSaved
import com.saerling.omnibook.ui.tabKey
import com.saerling.omnibook.ui.loadingMore
import com.saerling.omnibook.ui.theme.Ic
import com.saerling.omnibook.ui.theme.Nord
import com.saerling.omnibook.ui.theme.Ty
import com.saerling.omnibook.ui.unread
import com.saerling.omnibook.ui.web.LocalWebViews
import com.saerling.omnibook.ui.web.WebBar
import com.saerling.omnibook.ui.web.WebPane
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

/** Lo que deja libre el dock flotante al pie de la pantalla. */
val DockSpace = 72.dp

/**
 * Redes: cada red por separado. Bluesky y YouTube con su feed en el orden original;
 * Threads, Instagram, X y TikTok con su web oficial y tu sesión.
 */
@Composable
fun NetworksScreen(
    state: AppState,
    actions: Actions,
    nav: Nav,
    selected: Network,
    webMode: Boolean,
    onWebMode: (Boolean) -> Unit,
    onSelect: (Network) -> Unit,
) {
    val connected = state.isConnected(selected)
    // Las redes sin API muestran su web mientras no hay sesión, o si pides verla.
    val showWeb = selected.isWeb && (webMode || !connected)
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    // Primero las que entran por API, después las webs. La elegida siempre queda a la vista.
    val order = remember { Network.apis + Network.webs }
    val pills = rememberLazyListState()
    LaunchedEffect(selected) {
        snapshotFlow { pills.layoutInfo.visibleItemsInfo.isNotEmpty() }.first { it }
        val index = order.indexOf(selected) + 1
        val info = pills.layoutInfo
        val item = info.visibleItemsInfo.firstOrNull { it.index == index }
        val end = info.viewportEndOffset - info.afterContentPadding
        when {
            item == null -> pills.animateScrollToItem(index)
            item.offset < 0 -> pills.animateScrollBy(item.offset.toFloat())
            item.offset + item.size > end -> pills.animateScrollBy((item.offset + item.size - end).toFloat())
        }
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            LazyRow(
                Modifier.weight(1f),
                state = pills,
                contentPadding = PaddingValues(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                item(key = "titulo") {
                    Text("Redes", style = Ty.heading, modifier = Modifier.padding(start = 6.dp, end = 6.dp))
                }
                items(order, key = { it.mono }) { n ->
                    NetPill(n, n == selected, if (n.isApi) state.unread(n) else 0) { onSelect(n) }
                }
            }
            if (selected.isApi) IconBtn(Ic.External, "Abrir la app de ${selected.label}", { actions.openNetworkApp(selected) })
            if (selected.isWeb && connected) {
                IconBtn(
                    if (webMode) Ic.Layers else Ic.Globe,
                    if (webMode) "Ver el feed de ${selected.label} en Omnibook" else "Abrir la web de ${selected.label}",
                    { onWebMode(!webMode) },
                )
            }
        }
        if (showWeb) {
            val web = LocalWebViews.current
            if (!connected) {
                // Mientras entras, se revisa la sesión: apenas exista, aparece tu feed aquí y en Todo.
                val lifecycle = LocalLifecycleOwner.current.lifecycle
                LaunchedEffect(selected) {
                    lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                        while (true) {
                            delay(2000)
                            actions.checkWebSessions()
                        }
                    }
                }
                Box(Modifier.padding(start = 12.dp, end = 12.dp, top = 6.dp)) {
                    InfoBanner("Inicia sesión en ${selected.label} aquí. Cuando entres, tu feed aparece en Omnibook y en Todo.", null) {}
                }
            }
            BackHandler(enabled = web?.canGoBack?.get(selected) == true) { web?.back(selected) }
            WebBar(selected, state, actions, Modifier.padding(top = 2.dp))
            // Con el teclado abierto, la web se achica hasta su borde (así se ve dónde escribes).
            val imeBottom = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
            WebPane(
                selected,
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(bottom = max(DockSpace + navBottom, imeBottom))
                    .clip(RoundedCornerShape(bottomStart = 18.dp, bottomEnd = 18.dp)),
            )
        } else if (!connected) {
            ConnectCard(selected, state, actions, nav, Modifier.weight(1f))
        } else {
            NativeFeed(selected, state, actions, nav, Modifier.weight(1f))
        }
    }
}

@Composable
private fun NetPill(n: Network, selected: Boolean, unread: Int, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Box(Modifier.height(48.dp).selectable(selected = selected, role = Role.Tab, onClick = onClick), contentAlignment = Alignment.Center) {
        Row(
            Modifier
                .clip(shape)
                .background(if (selected) Nord.Snow else Nord.Surface)
                .padding(start = 6.dp, end = 11.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            NetBadge(n, size = 22.dp, corner = 7.dp, fontSize = 9.5.sp)
            Text(
                n.label,
                style = Ty.name.copy(fontSize = 13.sp, lineHeight = 16.sp, color = if (selected) Nord.Bg else Nord.Snow),
                maxLines = 1,
            )
            if (unread > 0) {
                Text("$unread", style = Ty.metaSmall.copy(color = if (selected) Nord.Bg.copy(alpha = 0.7f) else Nord.Frost, fontWeight = FontWeight.Bold))
            }
        }
    }
}

/** Bluesky o YouTube sin cuenta: qué ganas al conectarla y el botón para hacerlo. */
@Composable
private fun ConnectCard(n: Network, state: AppState, actions: Actions, nav: Nav, modifier: Modifier) {
    Box(modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = DockSpace), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            NetBadge(n, size = 48.dp, corner = 14.dp, fontSize = 18.sp)
            Text("Conecta ${n.label}", style = Ty.title)
            Text(
                if (n == Network.BLUESKY) {
                    "Con una contraseña de app verás tu timeline, tus feeds fijados, tus notificaciones y podrás publicar."
                } else {
                    "Verás los videos nuevos de tus suscripciones, los Shorts en Videos, y podrás buscar, dar me gusta y comentar. " +
                        "Necesita un proyecto de Google Cloud con la API de YouTube activada (los pasos están en el README)."
                },
                style = Ty.small.copy(color = Nord.Snow3, fontSize = 13.5.sp, lineHeight = 19.sp),
                textAlign = TextAlign.Center,
            )
            val busy = n == Network.YOUTUBE && state.youtubeBusy
            PrimaryButton(
                if (busy) "Conectando…" else "Conectar ${n.label}",
                Modifier.fillMaxWidth(),
                enabled = !busy,
            ) { if (n == Network.BLUESKY) nav.openLogin() else actions.connectYouTube() }
        }
    }
}

@Composable
private fun NativeFeed(net: Network, state: AppState, actions: Actions, nav: Nav, modifier: Modifier) {
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    LaunchedEffect(net) { actions.loadTabs(net) }
    val tabs = state.tabs[net].orEmpty()
    var tabSel by rememberSaveable(net) { mutableStateOf<String?>(null) }
    val tabId = tabSel ?: tabs.firstOrNull()?.id
    LaunchedEffect(net, tabId, tabs.size) { if (tabs.isNotEmpty()) actions.loadTab(net, tabId) }
    val key = tabKey(net, tabId)
    val posts = state.tabFeeds[key] ?: state.pools[net].orEmpty()
    val loadingTab = key in state.tabLoading
    val listState = remember(key) { androidx.compose.foundation.lazy.LazyListState() }
    ReadOnScreen(listState) { actions.markRead(it) }
    EndReached(listState, key) { actions.loadMore(net, tabId) }

    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            tabs.forEach { t -> PillButton(t.label, t.id == tabId, { tabSel = t.id }) }
        }
        Row(
            Modifier.padding(start = 18.dp, end = 18.dp, top = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Ic.Info, null, tint = Nord.Muted, modifier = Modifier.size(13.dp))
            Text("Orden original de ${net.label}, ${state.unread(net)} sin leer", style = Ty.meta, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }

        Refreshable(
            refreshing = loadingTab,
            onRefresh = {
                actions.loadTab(net, tabId, true)
                actions.markSeen(net)
            },
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
            LazyColumn(
                Modifier.fillMaxSize(),
                state = listState,
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 128.dp + navBottom),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val err = state.errors[net]
                if (err != null) item(key = "error") { ErrorBanner(net, err) { actions.loadTab(net, tabId, true) } }
                items(posts, key = { it.id }) { p ->
                    PostCard(
                        p, actions, state.isSaved(p), state.settings.blurSensitive,
                        onReply = { nav.openCompose(replyTarget(it)) },
                        onVideo = { nav.openVideos(it.id) },
                    )
                }
                item(key = "fin") {
                    Text(
                        when {
                            loadingTab && posts.isEmpty() -> "Cargando ${net.label}…"
                            posts.isEmpty() -> "No hay publicaciones aquí."
                            state.loadingMore(net, tabId) -> "Cargando más de ${net.label}…"
                            else -> "desliza hacia abajo para actualizar ${net.label}"
                        },
                        style = Ty.meta,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    )
                }
            }
        }
    }
}
