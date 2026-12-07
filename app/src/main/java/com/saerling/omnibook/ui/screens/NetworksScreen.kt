package com.saerling.omnibook.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saerling.omnibook.data.Network
import com.saerling.omnibook.data.demo.DemoData
import com.saerling.omnibook.ui.Actions
import com.saerling.omnibook.ui.AppState
import com.saerling.omnibook.ui.Nav
import com.saerling.omnibook.ui.components.IconBtn
import com.saerling.omnibook.ui.components.InitialAvatar
import com.saerling.omnibook.ui.components.NetBadge
import com.saerling.omnibook.ui.components.PostCard
import com.saerling.omnibook.ui.components.ScreenHeader
import com.saerling.omnibook.ui.components.TitleText
import com.saerling.omnibook.ui.components.UnderlineTab
import com.saerling.omnibook.ui.components.dashedBorder
import com.saerling.omnibook.ui.isDemo
import com.saerling.omnibook.ui.isSaved
import com.saerling.omnibook.ui.tabKey
import com.saerling.omnibook.ui.theme.Ic
import com.saerling.omnibook.ui.theme.Nord
import com.saerling.omnibook.ui.theme.Ty
import com.saerling.omnibook.ui.unread
import com.saerling.omnibook.ui.visible

/** Redes: cada red por separado, con sus propios feeds y en su orden original. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NetworksScreen(state: AppState, actions: Actions, nav: Nav) {
    val visible = state.visible()
    var sel by rememberSaveable { mutableStateOf(Network.BLUESKY.mono) }
    val net = Network.fromMono(sel)?.takeIf { it in visible } ?: visible.firstOrNull()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    if (net == null) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(subtitle = "cada feed, tal como lo ordena su red", title = { TitleText("Redes") })
            EmptyState("Conecta Bluesky o activa el modo demostración en Mezcla.", "Abrir Mezcla") { nav.openMix() }
        }
        return
    }

    LaunchedEffect(net) { actions.loadTabs(net) }
    val tabs = state.tabs[net].orEmpty()
    var tabSel by rememberSaveable(net) { mutableStateOf<String?>(null) }
    val tabId = tabSel ?: tabs.firstOrNull()?.id
    LaunchedEffect(net, tabId, tabs.size) { if (tabs.isNotEmpty()) actions.loadTab(net, tabId) }
    val key = tabKey(net, tabId)
    val posts = state.tabFeeds[key] ?: state.pools[net].orEmpty()
    val loadingTab = key in state.tabLoading

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            subtitle = "cada feed, tal como lo ordena su red",
            title = { TitleText("Redes") },
            actions = { IconBtn(Ic.External, "Abrir ${net.label} en su app", { actions.openNetworkApp(net) }) },
        )

        Column(Modifier.padding(horizontal = 16.dp).padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            visible.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { n -> NetTile(n, state.unread(n), n == net, Modifier.weight(1f)) { sel = n.mono } }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }

        Row(
            Modifier.padding(top = 8.dp).fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            tabs.forEach { t -> UnderlineTab(t.label, t.id == tabId, { tabSel = t.id }) }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Nord.Line))
        Row(
            Modifier.padding(start = 18.dp, end = 18.dp, top = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Ic.Info, null, tint = Nord.Muted, modifier = Modifier.size(13.dp))
            val demo = if (state.isDemo(net)) " · ejemplo" else ""
            Text("orden original de ${net.label} · ${state.unread(net)} sin leer$demo", style = Ty.meta, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }

        PullToRefreshBox(
            isRefreshing = loadingTab,
            onRefresh = {
                actions.loadTab(net, tabId, true)
                actions.markSeen(net)
            },
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 128.dp + navBottom),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (net == Network.INSTAGRAM && state.isDemo(net)) item(key = "historias") { Stories() }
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
                        if (posts.isEmpty() && !loadingTab) "No hay publicaciones aquí." else "desliza hacia abajo para actualizar ${net.label}",
                        style = Ty.meta,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun NetTile(n: Network, unread: Int, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier
            .height(50.dp)
            .clip(shape)
            .background(if (selected) Nord.Snow else Nord.Surface)
            .border(1.dp, if (selected) Nord.Snow else Nord.Hairline, shape)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        NetBadge(n, size = 22.dp, corner = 6.dp, fontSize = 9.5.sp)
        Column(Modifier.weight(1f)) {
            Text(
                n.label,
                style = Ty.name.copy(fontSize = 12.sp, lineHeight = 15.sp, color = if (selected) Nord.Bg else Nord.Snow),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text("$unread nuevos", style = Ty.metaSmall.copy(color = if (selected) Nord.Slate else Nord.Muted), maxLines = 1)
        }
    }
}

@Composable
private fun Stories() {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        StoryBubble("tu historia", null, null, seen = false, mine = true)
        DemoData.stories.forEach { s -> StoryBubble(s.name, s.initial, s.color, s.seen) }
    }
}

@Composable
private fun StoryBubble(name: String, initial: String?, color: Long?, seen: Boolean, mine: Boolean = false) {
    Column(Modifier.width(64.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        val ring = if (mine) {
            Modifier.dashedBorder(Nord.Dim, 29.dp)
        } else {
            Modifier.border(2.dp, if (seen) Nord.Dim else Nord.Purple, CircleShape).padding(4.dp)
        }
        Box(Modifier.size(58.dp).clip(CircleShape).then(ring), contentAlignment = Alignment.Center) {
            if (mine) {
                Icon(Ic.Plus, null, tint = Nord.Snow3, modifier = Modifier.size(18.dp))
            } else {
                InitialAvatar(initial ?: "?", color ?: 0xFF4C566A, null, 50.dp)
            }
        }
        Text(name, style = Ty.metaSmall.copy(fontSize = 10.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
