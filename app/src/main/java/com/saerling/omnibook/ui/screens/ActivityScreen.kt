package com.saerling.omnibook.ui.screens

import androidx.compose.material3.minimumInteractiveComponentSize
import com.saerling.omnibook.ui.components.Selector
import com.saerling.omnibook.ui.components.Refreshable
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saerling.omnibook.data.ActivityItem
import com.saerling.omnibook.data.ActivityKind
import com.saerling.omnibook.data.Author
import com.saerling.omnibook.data.Network
import com.saerling.omnibook.ui.Actions
import com.saerling.omnibook.ui.AppState
import com.saerling.omnibook.ui.Nav
import com.saerling.omnibook.ui.ReplyTarget
import com.saerling.omnibook.ui.components.FollowPill
import com.saerling.omnibook.ui.components.IconBtn
import com.saerling.omnibook.ui.components.InitialAvatar
import com.saerling.omnibook.ui.components.NetBadge
import com.saerling.omnibook.ui.components.ScreenHeader
import com.saerling.omnibook.ui.components.SectionTitle
import com.saerling.omnibook.ui.components.TitleText
import com.saerling.omnibook.ui.components.ago
import com.saerling.omnibook.ui.hasNewActivity
import com.saerling.omnibook.ui.isConnected
import com.saerling.omnibook.ui.theme.Ic
import com.saerling.omnibook.ui.theme.Nord
import com.saerling.omnibook.ui.theme.Ty
import java.time.Instant
import java.time.ZoneId

private val Kinds = listOf(
    "all" to "Todo",
    "mentions" to "Menciones",
    "follows" to "Seguidores",
    "reactions" to "Reacciones",
)

private fun matches(kind: String, item: ActivityItem): Boolean = when (kind) {
    "mentions" -> item.kind == ActivityKind.MENTION || item.kind == ActivityKind.REPLY || item.kind == ActivityKind.QUOTE
    "follows" -> item.kind == ActivityKind.FOLLOW
    "reactions" -> item.kind == ActivityKind.LIKE || item.kind == ActivityKind.REPOST
    else -> true
}

/** «Hoy», «Esta semana» o «Antes», según el día de la notificación. */
private fun sectionOf(t: Long, now: Long): String {
    val zone = ZoneId.systemDefault()
    val day = Instant.ofEpochMilli(t).atZone(zone).toLocalDate()
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    return when {
        !day.isBefore(today) -> "Hoy"
        day.isAfter(today.minusDays(7)) -> "Esta semana"
        else -> "Antes"
    }
}

private val Sections = listOf("Hoy", "Esta semana", "Antes")

/** Actividad: menciones, respuestas, seguidores y reacciones de todas tus redes, agrupadas. */
@Composable
fun ActivityScreen(state: AppState, actions: Actions, nav: Nav) {
    var kind by rememberSaveable { mutableStateOf("all") }
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val now = remember(state.activity) { System.currentTimeMillis() }
    val filtered = state.activity.filter { matches(kind, it) }
    val grouped = Sections.map { s -> s to filtered.filter { sectionOf(it.createdAt, now) == s } }.filter { it.second.isNotEmpty() }
    val newCount = if (state.activityRead) 0 else state.activity.count { it.isNew }

    // Al salir de la pantalla, lo nuevo pasa a leído (y Bluesky se entera).
    val latest by rememberUpdatedState(state)
    DisposableEffect(Unit) {
        onDispose { if (latest.hasNewActivity()) actions.markActivityRead() }
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            subtitle = when {
                !state.isConnected(Network.BLUESKY) -> "menciones, respuestas y seguidores"
                newCount > 0 -> "$newCount nuevas en Bluesky"
                else -> "todo leído en Bluesky"
            },
            title = { TitleText("Actividad") },
            actions = {
                if (state.isConnected(Network.BLUESKY)) {
                    val pages = com.saerling.omnibook.ui.LocalPageNav.current
                    val unreadDm = state.inbox.convos.sumOf { it.unread }
                    Box {
                        IconBtn(Ic.Message, if (unreadDm > 0) "Mensajes, $unreadDm sin leer" else "Mensajes", { pages.inbox() }, iconSize = 22.dp)
                        if (unreadDm > 0) Box(Modifier.align(Alignment.TopEnd).padding(top = 10.dp, end = 10.dp).size(8.dp).clip(CircleShape).background(Nord.Orange))
                    }
                }
                IconBtn(Ic.CheckAll, "Marcar todo como leído", { actions.markActivityRead() }, iconSize = 22.dp)
            },
        )
        Selector(
            Kinds.map { it.second },
            Kinds.indexOfFirst { it.first == kind },
            { kind = Kinds[it].first },
            Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 4.dp),
        )

        Refreshable(
            refreshing = state.activityLoading,
            onRefresh = { actions.loadActivity() },
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 4.dp, bottom = 128.dp + navBottom),
            ) {
                // Threads, Instagram y X no dejan leer sus notificaciones desde otras apps: se abren en su web, aquí mismo.
                val webs = WebActivity.filter { (n, _) -> state.isConnected(n) }
                if (webs.isNotEmpty()) {
                    item(key = "webs") {
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            webs.forEach { (n, url) ->
                                Box(
                                    Modifier.minimumInteractiveComponentSize().height(40.dp).clip(RoundedCornerShape(20.dp)).background(Nord.Surface)
                                        .clickable(role = Role.Button) { actions.openWebAt(n, url) }.padding(horizontal = 14.dp),
                                    contentAlignment = Alignment.Center,
                                ) { Text("Notificaciones de ${n.label}", style = Ty.label) }
                            }
                        }
                    }
                }
                if (kind == "all" && state.activity.isNotEmpty()) item(key = "reparto") { Split(state.activity) }
                grouped.forEach { (title, list) ->
                    item(key = "seccion-$title") {
                        SectionTitle(title, Modifier.padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 6.dp))
                    }
                    items(list, key = { it.id }) { item ->
                        ActivityRow(
                            item,
                            isNew = item.isNew && !state.activityRead,
                            now = now,
                            following = item.following || item.id in state.followed,
                            onFollow = { actions.followBack(item) },
                            onReply = {
                                val n = item.network
                                if (n != null) nav.openCompose(ReplyTarget(item.replyTo, n, item.actors.firstOrNull()?.name ?: item.who, item.quote ?: ""))
                            },
                        )
                    }
                }
                if (grouped.isEmpty()) {
                    item(key = "vacio") {
                        Text(
                            when {
                                !state.isConnected(Network.BLUESKY) ->
                                    "Conecta Bluesky para ver aquí tus notificaciones. Las de Threads, Instagram, X y TikTok están en su web, en Redes."
                                state.activityLoading -> "Cargando tu actividad…"
                                else -> "Nada de este tipo por ahora."
                            },
                            style = Ty.body.copy(color = Nord.Muted, fontSize = 14.sp, lineHeight = 20.sp),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 48.dp),
                        )
                    }
                }
            }
        }
    }
}

/** Cuánto hay de cada cosa: una barra de tres partes con sus cifras. */
@Composable
private fun Split(items: List<ActivityItem>) {
    val parts = Kinds.drop(1).map { (id, label) -> label to items.filter { matches(id, it) }.sumOf { it.actorCount.coerceAtLeast(1) } }
    val inks = listOf(Nord.Frost, Nord.Snow, Nord.Dim)
    Column(
        Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Nord.Surface).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        com.saerling.omnibook.ui.components.MixBar(parts.mapIndexed { i, p -> inks[i] to p.second }, height = 12.dp, gap = 4.dp, radius = 6.dp)
        Row(Modifier.fillMaxWidth()) {
            parts.forEachIndexed { i, (label, n) ->
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(inks[i]))
                    Column {
                        com.saerling.omnibook.ui.components.RollingText("$n", Ty.name)
                        Text(label, style = Ty.metaSmall, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun ActivityRow(
    item: ActivityItem,
    isNew: Boolean,
    now: Long,
    following: Boolean,
    onFollow: () -> Unit,
    onReply: () -> Unit,
) {
    val single = item.actors.size < 2 || item.actorCount < 2
    val rowBg = if (isNew) lerp(Nord.Bg, Nord.Frost, 0.06f) else Nord.Bg
    val pages = com.saerling.omnibook.ui.LocalPageNav.current
    // Tocar la fila abre la publicación (si hay una) o el perfil de quien actuó.
    val openRow: () -> Unit = {
        val ref = item.replyTo
        val a = item.actors.firstOrNull()
        val n = item.network ?: com.saerling.omnibook.data.Network.BLUESKY
        when {
            ref != null && a != null -> pages.post(
                com.saerling.omnibook.data.Post(
                    id = "bs:" + ref.uri, network = n, author = a,
                    text = item.quote ?: item.subjectText.orEmpty(), createdAt = item.createdAt, ref = ref,
                    url = a.handle.removePrefix("@").let { h -> "https://bsky.app/profile/$h/post/${ref.uri.substringAfterLast('/')}" },
                ),
            )
            a != null -> pages.profile(a, n)
        }
    }
    Box(
        Modifier
            .fillMaxWidth()
            .background(rowBg)
            .clickable(onClickLabel = "Abrir", onClick = openRow)
            .bottomLine(),
    ) {
        if (isNew) {
            Box(Modifier.padding(start = 6.dp, top = 28.dp).size(6.dp).clip(CircleShape).background(Nord.Frost))
        }
        Row(
            Modifier.fillMaxWidth().padding(start = 18.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(Modifier.size(40.dp)) {
                if (single) {
                    val a = item.actors.firstOrNull() ?: Author(item.who, "")
                    InitialAvatar(a.initial, a.avatarColor, a.avatarUrl, 40.dp)
                    val n = item.network
                    if (n != null) {
                        NetBadge(
                            n,
                            Modifier.align(Alignment.BottomEnd).offset(5.dp, 5.dp).border(2.dp, rowBg, RoundedCornerShape(6.dp)),
                            size = 20.dp,
                            corner = 6.dp,
                            fontSize = 8.5.sp,
                        )
                    }
                } else {
                    val a1 = item.actors[0]
                    val a2 = item.actors[1]
                    InitialAvatar(a1.initial, a1.avatarColor, a1.avatarUrl, 28.dp, Modifier.align(Alignment.TopStart))
                    InitialAvatar(
                        a2.initial, a2.avatarColor, a2.avatarUrl, 28.dp,
                        Modifier.align(Alignment.BottomEnd).offset(2.dp, 2.dp).border(2.dp, rowBg, CircleShape),
                    )
                }
            }
            Column(Modifier.weight(1f)) {
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = Nord.Snow)) { append(item.who) }
                        append(" ")
                        append(item.action)
                    },
                    style = Ty.body.copy(fontSize = 14.sp, lineHeight = 20.sp, color = Nord.Snow3),
                )
                val quote = item.quote
                if (!quote.isNullOrBlank()) {
                    Text(
                        quote,
                        style = Ty.bodySmall,
                        maxLines = 4,
                        modifier = Modifier
                            .padding(top = 8.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Nord.Surface)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    )
                }
                Row(
                    Modifier.padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val meta = when {
                        item.networks.isNotEmpty() -> item.meta
                        item.meta.isNotBlank() -> "${item.meta} ${item.network?.label ?: ""}".trim()
                        else -> item.network?.label ?: ""
                    }
                    Text("${ago(item.createdAt, now)} · $meta", style = Ty.meta, maxLines = 1)
                    item.networks.forEach { NetBadge(it, size = 16.dp, corner = 4.dp, fontSize = 8.sp) }
                }
                if (item.kind == ActivityKind.REPLY || item.kind == ActivityKind.MENTION || item.kind == ActivityKind.QUOTE) {
                    Row(
                        Modifier
                            .padding(top = 2.dp)
                            .offset(x = (-2).dp)
                            .height(44.dp)
                            .clickable(role = Role.Button, onClickLabel = "Responder a ${item.who}", onClick = onReply)
                            .padding(horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Ic.Reply, null, tint = Nord.Frost, modifier = Modifier.size(15.dp))
                        Text("Responder desde aquí", style = Ty.label.copy(color = Nord.Frost, fontSize = 12.5.sp))
                    }
                }
            }
            if (item.kind == ActivityKind.FOLLOW) {
                Box(Modifier.align(Alignment.CenterVertically)) {
                    FollowPill(following, { if (!following) onFollow() }, label = if (following) "Siguiendo" else "Seguir también")
                }
            }
        }
    }
}

private val WebActivity = listOf(
    Network.THREADS to "https://www.threads.com/activity",
    Network.INSTAGRAM to "https://www.instagram.com/notifications/",
    Network.X to "https://x.com/notifications",
)
