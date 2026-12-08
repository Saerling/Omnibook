package com.saerling.omnibook.ui.screens

import android.graphics.Color as AndroidColor
import android.net.Uri
import android.webkit.CookieManager
import com.saerling.omnibook.data.web.WebSession
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.saerling.omnibook.data.Network
import com.saerling.omnibook.data.Post
import com.saerling.omnibook.ui.Actions
import com.saerling.omnibook.ui.AppState
import com.saerling.omnibook.ui.Nav
import com.saerling.omnibook.ui.Tab
import com.saerling.omnibook.ui.components.IconBtn
import com.saerling.omnibook.ui.components.LinkText
import com.saerling.omnibook.ui.components.InitialAvatar
import com.saerling.omnibook.ui.components.NetBadge
import com.saerling.omnibook.ui.components.Pic
import com.saerling.omnibook.ui.components.PlayBadge
import com.saerling.omnibook.ui.components.YouTubePlayer
import com.saerling.omnibook.ui.components.FollowPill
import com.saerling.omnibook.ui.components.ago
import com.saerling.omnibook.ui.components.fmt
import com.saerling.omnibook.ui.components.glass
import com.saerling.omnibook.ui.isConnected
import com.saerling.omnibook.ui.visible
import com.saerling.omnibook.ui.isSaved
import com.saerling.omnibook.ui.theme.Ic
import com.saerling.omnibook.ui.theme.Nord
import com.saerling.omnibook.ui.theme.Ty
import com.saerling.omnibook.ui.videos
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Videos: TikTok, Reels, Shorts y los videos de Bluesky en un solo reproductor vertical. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VideosScreen(state: AppState, actions: Actions, nav: Nav, startId: String?) {
    val all = remember(state.pools, state.settings, state.account, state.youtube) { state.videos() }
    var filter by rememberSaveable { mutableStateOf("all") }
    val firstFilter = remember { filter }
    val list = remember(all, filter) { all.filter { filter == "all" || it.network.mono == filter } }
    val startIndex = remember { list.indexOfFirst { it.id == startId }.coerceAtLeast(0) }
    val pager = rememberPagerState(initialPage = startIndex) { list.size }
    val scope = rememberCoroutineScope()
    var playing by remember { mutableStateOf(true) }
    var progress by remember { mutableFloatStateOf(0f) }
    var timeLabel by remember { mutableStateOf("") }
    val current = list.getOrNull(pager.currentPage)

    LaunchedEffect(filter) { if (filter != firstFilter && list.isNotEmpty()) pager.scrollToPage(0) }
    LaunchedEffect(current?.id) {
        progress = current?.video?.progress ?: 0f
        timeLabel = ""
        playing = true
    }

    val filters = buildList {
        add("all" to "Todo")
        if (state.isConnected(Network.BLUESKY)) add("bs" to "Bluesky")
        if (state.isConnected(Network.YOUTUBE)) add("yt" to "Shorts")
        if (state.isConnected(Network.TIKTOK)) add("tt" to "TikTok")
        if (state.isConnected(Network.INSTAGRAM)) add("ig" to "Reels")
        if (state.isConnected(Network.X)) add("x" to "X")
        if (state.isConnected(Network.THREADS)) add("th" to "Threads")
    }
    val youtube = current?.video?.youtubeId != null

    Box(Modifier.fillMaxSize().background(Nord.Ink)) {
        if (list.isEmpty()) {
            Column(
                Modifier.align(Alignment.Center).padding(horizontal = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    if (state.visible().isEmpty()) {
                        "Aquí salen los videos de Bluesky y los Shorts de tus suscripciones de YouTube. Los de TikTok y los Reels de Instagram están en Redes, en su web."
                    } else {
                        "No hay videos con este filtro."
                    },
                    style = Ty.body.copy(color = Nord.Muted, fontSize = 14.sp, lineHeight = 20.sp),
                    textAlign = TextAlign.Center,
                )
                if (!state.isConnected(Network.YOUTUBE)) LinkText("Conectar YouTube", Ic.ArrowRight) { actions.connectYouTube() }
                if (!state.isConnected(Network.BLUESKY)) LinkText("Conectar Bluesky", Ic.ArrowRight) { nav.openLogin() }
                LinkText("Ver TikTok en Redes", Ic.ArrowRight) { nav.openWeb(Network.TIKTOK, null) }
            }
        } else {
            VerticalPager(state = pager, modifier = Modifier.fillMaxSize(), key = { list[it].id }) { page ->
                val p = list[page]
                val active = page == pager.currentPage
                if (p.video?.youtubeId != null) {
                    YouTubePage(p, active, state, actions)
                } else {
                    VideoPage(
                        p,
                        playing = active && playing,
                        onTap = { playing = !playing },
                        onProgress = { f, label ->
                            if (active) {
                                progress = f
                                timeLabel = label
                            }
                        },
                    )
                }
            }
        }

        Row(
            Modifier.align(Alignment.TopStart).fillMaxWidth().statusBarsPadding().padding(start = 12.dp, end = 12.dp, top = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f)) {
                Row(Modifier.glass(26.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 4.dp)) {
                    filters.forEach { (key, label) -> GlassPill(label, filter == key) { filter = key } }
                }
            }
            Box(Modifier.padding(start = 8.dp).size(46.dp).glass(23.dp), contentAlignment = Alignment.Center) {
                IconBtn(Ic.Search, "Buscar videos", { nav.goTab(Tab.SEARCH) }, tint = Nord.Snow)
            }
        }

        if (list.isNotEmpty()) {
            Column(
                Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = 92.dp, end = 12.dp).width(46.dp).glass(23.dp).padding(vertical = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                IconBtn(Ic.ChevronUp, "Video anterior", {
                    scope.launch { pager.animateScrollToPage((pager.currentPage - 1).coerceAtLeast(0)) }
                }, tint = Nord.Snow)
                Text("${pager.currentPage + 1}/${list.size}", style = Ty.metaSmall.copy(fontSize = 10.sp, color = Nord.Snow3))
                IconBtn(Ic.ChevronDown, "Video siguiente", {
                    scope.launch { pager.animateScrollToPage((pager.currentPage + 1).coerceAtMost(list.lastIndex)) }
                }, tint = Nord.Snow)
            }
        }

        if (current != null) {
            val saved = state.isSaved(current)
            Column(
                Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 12.dp, bottom = 104.dp)
                    .width(60.dp)
                    .glass(30.dp)
                    .padding(top = 8.dp, bottom = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                InitialAvatar(
                    current.author.initial,
                    current.author.avatarColor,
                    current.author.avatarUrl,
                    42.dp,
                    Modifier.border(2.dp, Nord.Snow, CircleShape),
                )
                Spacer(Modifier.height(4.dp))
                VideoAction(
                    if (current.liked) Ic.HeartFilled else Ic.Heart,
                    fmt(current.likes),
                    "Me gusta",
                    if (current.liked) Nord.Red else Nord.Snow,
                ) { actions.toggleLike(current) }
                VideoAction(Ic.Reply, fmt(current.replies), "Comentarios", Nord.Snow) {
                    if (current.ref != null) nav.openCompose(replyTarget(current)) else actions.open(current)
                }
                VideoAction(
                    if (saved) Ic.BookmarkFilled else Ic.Bookmark,
                    null,
                    if (saved) "Quitar de guardados" else "Guardar",
                    if (saved) Nord.Frost else Nord.Snow,
                ) { actions.toggleSave(current) }
                VideoAction(Ic.Share, fmt(current.reposts), "Compartir", Nord.Snow) { actions.share(current) }
            }

            // En YouTube el título va debajo del reproductor (no se puede tapar el reproductor oficial).
            if (!youtube) Column(
                Modifier
                    .align(Alignment.BottomStart)
                    .navigationBarsPadding()
                    .padding(start = 12.dp, end = 84.dp, bottom = 104.dp)
                    .fillMaxWidth()
                    .glass(20.dp)
                    .padding(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(current.author.handle, style = Ty.name, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    val following = current.author.key in state.followed
                    FollowPill(following, { actions.follow(current.author, current.network) })
                }
                Text(
                    current.text,
                    style = Ty.body.copy(fontSize = 14.sp, lineHeight = 20.sp),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                val sound = current.sound
                if (sound != null) {
                    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Ic.Music, null, tint = Nord.Snow3, modifier = Modifier.size(13.dp))
                        Text(sound, style = Ty.meta.copy(color = Nord.Snow3), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NetBadge(current.network)
                    Text("${current.network.videoLabel} · ${ago(current.createdAt)}", style = Ty.meta.copy(color = Nord.Snow3), maxLines = 1)
                }
                Box(
                    Modifier.padding(top = 12.dp).fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)).background(Color(0x2EECEFF4)),
                ) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(progress.coerceIn(0f, 1f)).background(Nord.Frost))
                }
                Text(timeLabel, style = Ty.metaSmall.copy(color = Nord.Snow3), modifier = Modifier.padding(top = 6.dp))
            }
        }
    }
}

@Composable
private fun GlassPill(label: String, selected: Boolean, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    Box(
        Modifier.height(46.dp).selectable(selected = selected, interactionSource = src, indication = null, role = Role.Tab, onClick = onClick).padding(horizontal = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = Ty.label.copy(fontWeight = FontWeight.SemiBold, color = if (selected) Nord.Bg else Nord.Snow3),
            modifier = Modifier
                .clip(RoundedCornerShape(18.dp))
                .background(if (selected) Nord.Snow else Color.Transparent)
                .padding(horizontal = 11.dp, vertical = 7.dp),
        )
    }
}

@Composable
private fun VideoAction(icon: ImageVector, count: String?, description: String, tint: Color, onClick: () -> Unit) {
    Column(
        Modifier
            .width(56.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClickLabel = description, role = Role.Button, onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Icon(icon, description, tint = tint, modifier = Modifier.size(24.dp))
        if (count != null) Text(count, style = Ty.metaSmall.copy(color = Nord.Snow, fontWeight = FontWeight.Medium))
    }
}

/**
 * Un Short de YouTube con su reproductor oficial. Nada de Omnibook queda encima del reproductor
 * (es una regla de YouTube): los botones van al lado y el título debajo.
 */
@Composable
private fun YouTubePage(p: Post, active: Boolean, state: AppState, actions: Actions) {
    val v = p.video ?: return
    val id = v.youtubeId ?: return
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(start = 12.dp, end = 84.dp, top = 84.dp, bottom = 104.dp + navBottom),
    ) {
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Box(Modifier.fillMaxHeight().aspectRatio(9f / 16f, matchHeightConstraintsFirst = true).clip(RoundedCornerShape(16.dp))) {
                Pic(v.cover, Modifier.fillMaxSize())
                if (active) YouTubePlayer(id, Modifier.fillMaxSize(), loop = true) else PlayBadge(Modifier.align(Alignment.Center), size = 56.dp)
            }
        }
        Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(p.author.name, style = Ty.name, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            val did = p.author.did
            if (did != null && !p.following) {
                FollowPill(p.author.key in state.followed, { actions.follow(p.author, p.network) }, label = "Suscribirme")
            }
        }
        Text(p.text, style = Ty.body.copy(fontSize = 14.sp, lineHeight = 19.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
        Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NetBadge(p.network)
            val views = p.views
            Text(
                listOfNotNull(views?.let { "${fmt(it)} vistas" }, ago(p.createdAt)).joinToString(" · "),
                style = Ty.meta.copy(color = Nord.Snow3),
                maxLines = 1,
            )
        }
    }
}

private fun parseDuration(d: String?): Float {
    if (d.isNullOrBlank()) return 30f
    val parts = d.split(':').mapNotNull { it.trim().toIntOrNull() }
    return parts.fold(0) { acc, x -> acc * 60 + x }.toFloat().coerceAtLeast(1f)
}

private fun clock(seconds: Float): String {
    val s = seconds.toInt().coerceAtLeast(0)
    return "${s / 60}:${(s % 60).toString().padStart(2, '0')}"
}

@Composable
private fun VideoPage(p: Post, playing: Boolean, onTap: () -> Unit, onProgress: (Float, String) -> Unit) {
    val v = p.video ?: return
    val src = remember { MutableInteractionSource() }
    val report by rememberUpdatedState(onProgress)
    Box(
        Modifier.fillMaxSize().clickable(interactionSource = src, indication = null, onClickLabel = if (playing) "Pausar" else "Reproducir", onClick = onTap),
    ) {
        Pic(v.cover, Modifier.fillMaxSize())
        val playlist = v.playlist
        if (playlist != null) {
            HlsPlayer(playlist, playing, report, Modifier.fillMaxSize(), fit = !v.vertical)
        } else {
            // Sin archivo (solo pasa en las capturas de prueba): el avance se simula.
            val total = remember(p.id) { parseDuration(v.duration) }
            var t by remember(p.id) { mutableFloatStateOf(v.progress * total) }
            LaunchedEffect(p.id) { report(t / total, "${clock(t)} / ${v.duration ?: clock(total)}") }
            LaunchedEffect(p.id, playing) {
                while (playing) {
                    delay(250)
                    t = (t + 0.25f) % total
                    report(t / total, "${clock(t)} / ${v.duration ?: clock(total)}")
                }
            }
        }
        if (!playing) PlayBadge(Modifier.align(Alignment.Center), size = 64.dp)
    }
}

/** Reproductor real para los videos de Bluesky (HLS). */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun HlsPlayer(url: String, playing: Boolean, onProgress: (Float, String) -> Unit, modifier: Modifier, fit: Boolean = false) {
    val context = LocalContext.current
    val report by rememberUpdatedState(onProgress)
    val player = remember(url) {
        // TikTok solo entrega el video con su sesión (cookies) y desde su página (Referer).
        val headers = if (Uri.parse(url).host.orEmpty().contains("tiktok")) {
            mapOf("Referer" to "https://www.tiktok.com/") +
                (runCatching { CookieManager.getInstance().getCookie("https://www.tiktok.com") }.getOrNull()?.let { mapOf("Cookie" to it) } ?: emptyMap())
        } else {
            emptyMap()
        }
        val http = DefaultHttpDataSource.Factory()
            .setUserAgent(WebSession.DESKTOP_UA)
            .setAllowCrossProtocolRedirects(true)
            .setDefaultRequestProperties(headers)
        ExoPlayer.Builder(context).setMediaSourceFactory(DefaultMediaSourceFactory(DefaultDataSource.Factory(context, http))).build().apply {
            setMediaItem(MediaItem.fromUri(url))
            repeatMode = Player.REPEAT_MODE_ONE
            prepare()
        }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    LaunchedEffect(player, playing) { player.playWhenReady = playing }
    LaunchedEffect(player) {
        while (true) {
            val d = player.duration
            if (d > 0) report(player.currentPosition.toFloat() / d, "${clock(player.currentPosition / 1000f)} / ${clock(d / 1000f)}")
            delay(400)
        }
    }
    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                useController = false
                resizeMode = if (fit) AspectRatioFrameLayout.RESIZE_MODE_FIT else AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                setShutterBackgroundColor(AndroidColor.TRANSPARENT)
                this.player = player
            }
        },
        modifier = modifier,
    )
}
