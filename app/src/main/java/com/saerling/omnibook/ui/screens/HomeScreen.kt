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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.saerling.omnibook.data.FeedFilter
import com.saerling.omnibook.data.Mixer
import com.saerling.omnibook.ui.Actions
import com.saerling.omnibook.ui.AppState
import com.saerling.omnibook.ui.Nav
import com.saerling.omnibook.ui.components.IconBtn
import com.saerling.omnibook.ui.components.InitialAvatar
import com.saerling.omnibook.ui.components.LinkText
import com.saerling.omnibook.ui.components.MixBar
import com.saerling.omnibook.ui.components.PillButton
import com.saerling.omnibook.ui.components.PostCard
import com.saerling.omnibook.ui.components.ScreenHeader
import com.saerling.omnibook.ui.components.Wordmark
import com.saerling.omnibook.ui.components.tint
import com.saerling.omnibook.ui.isSaved
import com.saerling.omnibook.ui.theme.Ic
import com.saerling.omnibook.ui.theme.Nord
import com.saerling.omnibook.ui.theme.Ty
import com.saerling.omnibook.ui.totalUnread
import com.saerling.omnibook.ui.unread
import com.saerling.omnibook.ui.visible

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
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            subtitle = "${visible.size} redes · ${state.totalUnread()} sin leer",
            title = { Wordmark() },
            actions = {
                IconBtn(Ic.Pencil, "Publicar en varias redes", { nav.openCompose(null) }, iconSize = 21.dp)
                AccountButton(state) { nav.openMix() }
            },
        )

        Row(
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
        MixBar(parts, Modifier.padding(horizontal = 16.dp).padding(top = 2.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${orderLabel(state.settings.order)} · ${sources.size}/${visible.size} fuentes",
                style = Ty.meta,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            LinkText("Ajustar mezcla", Ic.Sliders) { nav.openMix() }
        }

        PullToRefreshBox(
            isRefreshing = state.loading,
            onRefresh = { actions.refresh() },
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 128.dp + navBottom),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (state.account == null && state.settings.demoMode) {
                    item(key = "demo") {
                        InfoBanner("Estás viendo contenido de ejemplo. Conecta tu Bluesky para ver tu feed real.", "Conectar") { nav.openLogin() }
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
                        visible.isEmpty() -> EmptyState("Conecta Bluesky o activa el modo demostración en Mezcla.", "Abrir Mezcla") { nav.openMix() }
                        feed.isEmpty() -> EmptyState("Nada por aquí con estos filtros.", null) {}
                        else -> Text(
                            "estás al día · ${sources.size} de ${visible.size} redes",
                            style = Ty.meta,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        )
                    }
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
