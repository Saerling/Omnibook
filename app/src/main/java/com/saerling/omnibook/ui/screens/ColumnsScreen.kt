package com.saerling.omnibook.ui.screens

import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.sp
import com.saerling.omnibook.data.FeedFilter
import com.saerling.omnibook.data.Mixer
import com.saerling.omnibook.data.Network
import com.saerling.omnibook.data.Post
import com.saerling.omnibook.ui.Actions
import com.saerling.omnibook.ui.AppState
import com.saerling.omnibook.ui.Nav
import com.saerling.omnibook.ui.Tab
import com.saerling.omnibook.ui.components.IconBtn
import com.saerling.omnibook.ui.components.NetBadge
import com.saerling.omnibook.ui.components.PostCard
import com.saerling.omnibook.ui.components.Wordmark
import com.saerling.omnibook.ui.components.dashedBorder
import com.saerling.omnibook.ui.isSaved
import com.saerling.omnibook.ui.theme.Ic
import com.saerling.omnibook.ui.theme.Nord
import com.saerling.omnibook.ui.theme.Ty
import com.saerling.omnibook.ui.totalUnread
import com.saerling.omnibook.ui.unread
import com.saerling.omnibook.ui.isConnected
import com.saerling.omnibook.ui.visible
import com.saerling.omnibook.ui.web.LocalWebViews
import com.saerling.omnibook.ui.web.WebPane

/** Tablet: la mezcla «Todo» y una columna por red, lado a lado. */
@Composable
fun ColumnsScreen(state: AppState, actions: Actions, nav: Nav, covered: Boolean = false) {
    val s = state.settings
    val visible = state.visible()
    // Columnas: las redes conectadas por API y las webs, menos las que quitaste.
    val available = (visible + Network.webs).distinct()
    val columns = available.filter { it !in s.hiddenColumns }
    val hidden = available.filter { it in s.hiddenColumns }
    var query by rememberSaveable { mutableStateOf("") }
    val all = remember(state.pools, s, visible) {
        Mixer.mix(state.pools, s, visible.toSet(), FeedFilter.All, System.currentTimeMillis())
    }

    Column(Modifier.fillMaxSize().background(Nord.Bg).statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().height(76.dp).padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Column(Modifier.width(230.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Wordmark()
                Text("${columns.size + 1} columnas · ${state.totalUnread()} sin leer", style = Ty.meta, maxLines = 1)
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                SearchField(
                    value = query,
                    onChange = { query = it },
                    onSearch = {
                        if (query.isNotBlank()) {
                            actions.search(query)
                            actions.addRecent(query)
                            nav.goTab(Tab.SEARCH)
                        }
                    },
                    placeholder = "Buscar en todas tus redes",
                    modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth(),
                    height = 48.dp,
                    radius = 24.dp,
                    background = Nord.Surface,
                    border = Nord.Line,
                )
            }
            Row(
                Modifier.width(230.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
            ) {
                Box(
                    Modifier.height(48.dp).clickable(role = Role.Button, onClickLabel = "Publicar en varias redes") { nav.openCompose(null) },
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        Modifier.clip(RoundedCornerShape(24.dp)).background(Nord.Snow).padding(horizontal = 18.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Icon(Ic.Pencil, null, tint = Nord.Bg, modifier = Modifier.size(16.dp))
                        Text("Publicar", style = Ty.label.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Nord.Bg))
                    }
                }
                AccountButton(state) { nav.openMix() }
            }
        }

        run {
            LazyRow(
                Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (visible.isNotEmpty()) item(key = "todo") {
                    FeedColumn(
                        name = "Todo",
                        sub = "mezclado · ${orderLabel(s.order)}",
                        icon = { MixIcon() },
                        posts = all,
                        state = state,
                        actions = actions,
                        nav = nav,
                        showBadge = true,
                        covered = covered,
                        onRemove = null,
                    )
                }
                items(columns, key = { it.mono }) { n ->
                    if (n.isWeb && !state.isConnected(n)) {
                        WebColumn(n) { actions.setColumnHidden(n, true) }
                    } else {
                        val tab = state.tabs[n]?.firstOrNull()?.label ?: when (n) {
                            Network.YOUTUBE -> "Suscripciones"
                            Network.BLUESKY -> "Siguiendo"
                            else -> "Inicio"
                        }
                        FeedColumn(
                            name = n.label,
                            sub = "$tab · ${state.unread(n)} nuevos",
                            icon = { NetBadge(n, size = 22.dp, corner = 6.dp, fontSize = 9.5.sp) },
                            posts = state.pools[n].orEmpty(),
                            state = state,
                            actions = actions,
                            nav = nav,
                            showBadge = false,
                            covered = covered,
                            onRemove = { actions.setColumnHidden(n, true) },
                        )
                    }
                }
                item(key = "añadir") {
                    AddColumn(hidden.firstOrNull()) { actions.setColumnHidden(it, false) }
                }
            }
        }
    }
}

/** Columna con la web de una red (su feed real, con tu sesión). */
@Composable
private fun WebColumn(n: Network, onRemove: () -> Unit) {
    val web = LocalWebViews.current
    val shape = RoundedCornerShape(20.dp)
    Column(Modifier.width(340.dp).fillMaxHeight().clip(shape).background(Nord.Bg).border(1.dp, Nord.Hairline, shape)) {
        Row(
            Modifier.fillMaxWidth().height(56.dp).bottomLine(Nord.Line).padding(start = 14.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            NetBadge(n, size = 22.dp, corner = 6.dp, fontSize = 9.5.sp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(n.label, style = Ty.name)
                Text("${n.domain} · tu sesión", style = Ty.metaSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconBtn(Ic.ChevronLeft, "Atrás en ${n.label}", { web?.back(n) }, tint = Nord.Muted, iconSize = 16.dp, enabled = web?.canGoBack?.get(n) == true)
            IconBtn(Ic.Refresh, "Recargar ${n.label}", { web?.reload(n) }, tint = Nord.Muted, iconSize = 16.dp)
            IconBtn(Ic.Close, "Quitar la columna ${n.label}", onRemove, tint = Nord.Muted, iconSize = 16.dp)
        }
        val imeBottom = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
        WebPane(n, Modifier.weight(1f).fillMaxWidth().padding(bottom = max(76.dp, imeBottom)))
    }
}

@Composable
private fun MixIcon() {
    Column(
        Modifier.size(22.dp).clip(RoundedCornerShape(6.dp)).background(Nord.Raised).padding(3.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        listOf(listOf(Nord.Snow, Nord.Purple), listOf(Nord.Frost, Nord.Yellow)).forEach { row ->
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                row.forEach { c -> Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(2.dp)).background(c)) }
            }
        }
    }
}

@Composable
private fun FeedColumn(
    name: String,
    sub: String,
    icon: @Composable () -> Unit,
    posts: List<Post>,
    state: AppState,
    actions: Actions,
    nav: Nav,
    showBadge: Boolean,
    covered: Boolean,
    onRemove: (() -> Unit)?,
) {
    val shape = RoundedCornerShape(20.dp)
    Column(Modifier.width(288.dp).fillMaxHeight().clip(shape).background(Nord.Bg).border(1.dp, Nord.Hairline, shape)) {
        Row(
            Modifier.fillMaxWidth().height(56.dp).bottomLine(Nord.Line).padding(start = 14.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            icon()
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(name, style = Ty.name)
                Text(sub, style = Ty.metaSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (onRemove != null) IconBtn(Ic.Close, "Quitar la columna $name", onRemove, tint = Nord.Muted, iconSize = 16.dp)
        }
        val list = rememberLazyListState()
        ReadOnScreen(list, enabled = !covered) { ids -> actions.markRead(ids) }
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            state = list,
            contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 10.dp, bottom = 90.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(posts, key = { it.id }) { p ->
                PostCard(
                    p, actions, state.isSaved(p), state.settings.blurSensitive,
                    showBadge = showBadge,
                    compact = true,
                    onReply = { nav.openCompose(replyTarget(it)) },
                    onVideo = { nav.openVideos(it.id) },
                )
            }
            if (posts.isEmpty()) {
                item(key = "vacia") {
                    Text("Sin publicaciones por ahora.", style = Ty.meta, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 24.dp))
                }
            }
        }
    }
}

@Composable
private fun AddColumn(next: Network?, onAdd: (Network) -> Unit) {
    Column(Modifier.width(200.dp).padding(top = 2.dp)) {
        if (next != null) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .dashedBorder(Nord.Dim, 20.dp)
                    .clickable(role = Role.Button, onClickLabel = "Añadir la columna ${next.label}") { onAdd(next) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
            ) {
                Icon(Ic.Plus, null, tint = Nord.Snow3, modifier = Modifier.size(20.dp))
                Text("Añadir columna", style = Ty.name.copy(fontSize = 13.5.sp, color = Nord.Snow3))
                Text(next.label, style = Ty.meta)
            }
        } else {
            Spacer(Modifier.height(8.dp))
            Text(
                "todas tus redes están abiertas",
                style = Ty.meta.copy(lineHeight = 16.sp),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 20.dp),
            )
        }
    }
}
