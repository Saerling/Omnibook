package com.saerling.omnibook.ui.screens

import androidx.compose.ui.draw.drawBehind
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.exoplayer.DefaultLoadControl
import com.saerling.omnibook.ui.components.Selector
import androidx.compose.runtime.key
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.blur
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.activity.compose.BackHandler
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
    val pages = com.saerling.omnibook.ui.LocalPageNav.current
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

    var chrome by remember { mutableStateOf(true) }
    var sheet by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }
    var fitMode by rememberSaveable { mutableStateOf(0) } // 0 automático, 1 llenar, 2 completo
    var speed by rememberSaveable { mutableFloatStateOf(1f) }
    var muted by rememberSaveable { mutableStateOf(false) }
    var autoNext by rememberSaveable { mutableStateOf(false) }
    var boost by remember { mutableStateOf(false) }
    var hearts by remember { mutableStateOf(0) }
    val control = remember { VideoControl() }
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    // Los controles se esconden solos mientras el video corre; tocar los vuelve a mostrar.
    LaunchedEffect(chrome, playing, current?.id, sheet) {
        if (chrome && playing && !sheet && !youtube) {
            delay(3200)
            chrome = false
        }
    }
    LaunchedEffect(chrome) { pages.immersive(!chrome) }
    DisposableEffect(Unit) { onDispose { pages.immersive(false) } }
    LaunchedEffect(current?.id) { expanded = false }
    val bottomPad = if (chrome) 84.dp + navBottom else 18.dp + navBottom

    Box(Modifier.fillMaxSize().background(Color.Black)) {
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
                        fitMode = fitMode,
                        speed = if (boost) 2f else speed,
                        muted = muted,
                        loop = !autoNext,
                        control = if (active) control else null,
                        onTap = {
                            if (chrome || !playing) playing = !playing
                            chrome = true
                        },
                        onDoubleTap = {
                            if (!p.liked) actions.toggleLike(p)
                            hearts++
                        },
                        onBoost = { boost = it },
                        onEnded = {
                            if (active && autoNext) scope.launch { pager.animateScrollToPage((pager.currentPage + 1).coerceAtMost(list.lastIndex)) }
                        },
                        onPaused = { if (active) playing = false },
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

        // Corazón al dar doble toque.
        if (hearts > 0) key(hearts) {
            var show by remember { mutableStateOf(true) }
            LaunchedEffect(Unit) { delay(650); show = false }
            androidx.compose.animation.AnimatedVisibility(show, Modifier.align(Alignment.Center), enter = androidx.compose.animation.scaleIn() + fadeIn(), exit = fadeOut()) {
                Icon(Ic.HeartFilled, null, tint = Nord.Red, modifier = Modifier.size(110.dp))
            }
        }
        if (boost) {
            Text(
                "2× velocidad",
                style = Ty.label.copy(color = Nord.Snow),
                modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 80.dp)
                    .clip(RoundedCornerShape(14.dp)).background(Color(0x99000000)).padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }

        // Degradado abajo para que el texto se lea sin tapar el video con tarjetas.
        if (chrome && current != null && !youtube) {
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(300.dp)
                    .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000)))),
            )
        }

        androidx.compose.animation.AnimatedVisibility(chrome, Modifier.align(Alignment.TopStart), enter = fadeIn(), exit = fadeOut()) {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(start = 12.dp, end = 12.dp, top = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f)) {
                    Row(Modifier.glass(24.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 4.dp)) {
                        filters.forEach { (key, label) -> GlassPill(label, filter == key) { filter = key } }
                    }
                }
                Box(Modifier.padding(start = 8.dp).size(48.dp).glass(24.dp), contentAlignment = Alignment.Center) {
                    IconBtn(Ic.Search, "Buscar videos", { nav.goTab(Tab.SEARCH) }, tint = Nord.Snow)
                }
            }
        }

        if (current != null) {
            val saved = state.isSaved(current)
            androidx.compose.animation.AnimatedVisibility(chrome, Modifier.align(Alignment.BottomEnd), enter = fadeIn(), exit = fadeOut()) {
                Column(
                    Modifier.padding(end = 8.dp, bottom = bottomPad).width(60.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    InitialAvatar(
                        current.author.initial,
                        current.author.avatarColor,
                        current.author.avatarUrl,
                        44.dp,
                        Modifier.border(2.dp, Nord.Snow, CircleShape).clip(CircleShape).clickable(onClickLabel = "Ver perfil") { pages.profile(current.author, current.network) },
                    )
                    Spacer(Modifier.height(6.dp))
                    VideoAction(if (current.liked) Ic.HeartFilled else Ic.Heart, fmt(current.likes), "Me gusta", if (current.liked) Nord.Red else Nord.Snow) { actions.toggleLike(current) }
                    VideoAction(Ic.Reply, fmt(current.replies), "Comentarios", Nord.Snow) { pages.post(current) }
                    VideoAction(if (saved) Ic.BookmarkFilled else Ic.Bookmark, null, if (saved) "Quitar de guardados" else "Guardar", if (saved) Nord.Frost else Nord.Snow) { actions.toggleSave(current) }
                    VideoAction(Ic.Share, null, "Compartir", Nord.Snow) { actions.share(current) }
                    VideoAction(Ic.Sliders, null, "Opciones del video", Nord.Snow) { sheet = true }
                }
            }

            if (!youtube) androidx.compose.animation.AnimatedVisibility(chrome, Modifier.align(Alignment.BottomStart), enter = fadeIn(), exit = fadeOut()) {
                Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 84.dp, bottom = bottomPad)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            current.author.handle.ifBlank { current.author.name },
                            style = Ty.name.copy(fontSize = 15.sp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false).clickable { pages.profile(current.author, current.network) },
                        )
                        val following = current.author.key in state.followed
                        FollowPill(following, { actions.follow(current.author, current.network) })
                    }
                    if (current.text.isNotBlank()) {
                        Text(
                            current.text,
                            style = Ty.body.copy(fontSize = 14.sp, lineHeight = 20.sp, color = Nord.Snow),
                            maxLines = if (expanded) 12 else 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 4.dp).clickable(onClickLabel = if (expanded) "Ver menos" else "Ver más") { expanded = !expanded },
                        )
                    }
                    val sound = current.sound
                    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NetBadge(current.network, size = 16.dp, corner = 4.dp, fontSize = 8.sp)
                        Text(
                            listOfNotNull(sound, current.network.videoLabel + " · " + ago(current.createdAt)).joinToString(" · "),
                            style = Ty.meta.copy(color = Nord.Snow3),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    TimeText({ timeLabel }, style = Ty.metaSmall.copy(color = Nord.Snow3), modifier = Modifier.padding(top = 8.dp))
                }
            }

            // Barra de avance: siempre visible (fina), se toca o arrastra para adelantar.
            if (!youtube) {
                Box(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(bottom = if (chrome) bottomPad - 16.dp else 4.dp + navBottom)
                        .height(28.dp)
                        .pointerInput(current.id) {
                            detectTapGestures { o -> control.seek(o.x / size.width); chrome = true }
                        }
                        .pointerInput(current.id) {
                            detectHorizontalDragGestures(onDragEnd = {}) { change, _ -> control.seek(change.position.x / size.width); chrome = true }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(if (chrome) 4.dp else 2.dp).clip(RoundedCornerShape(2.dp)).background(Color(0x40FFFFFF))) {
                        // El avance solo vuelve a dibujar esta raya, no toda la pantalla.
                        val ink = Nord.Frost
                        Box(Modifier.fillMaxSize().drawBehind { drawRect(ink, size = size.copy(width = size.width * progress.coerceIn(0f, 1f))) })
                    }
                }
            }
        }

        if (sheet && current != null) {
            VideoOptions(
                fitMode, { fitMode = it }, speed, { speed = it }, muted, { muted = it }, autoNext, { autoNext = it },
                onComments = { sheet = false; pages.post(current) },
                onOpen = { sheet = false; actions.open(current) },
                onClose = { sheet = false },
            )
        }
    }
}

@Composable
private fun TimeText(text: () -> String, style: androidx.compose.ui.text.TextStyle, modifier: Modifier) = Text(text(), style = style, modifier = modifier)

/** El reproductor activo, para adelantar desde la barra. */
class VideoControl {
    var player: ExoPlayer? = null
    fun seek(f: Float) {
        val p = player ?: return
        val d = p.duration
        if (d > 0) p.seekTo((f.coerceIn(0f, 1f) * d).toLong())
    }
}

@Composable
private fun VideoOptions(
    fitMode: Int, onFit: (Int) -> Unit,
    speed: Float, onSpeed: (Float) -> Unit,
    muted: Boolean, onMuted: (Boolean) -> Unit,
    autoNext: Boolean, onAutoNext: (Boolean) -> Unit,
    onComments: () -> Unit, onOpen: () -> Unit, onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)
    Box(Modifier.fillMaxSize().background(Color(0x99000000)).clickable(onClickLabel = "Cerrar", onClick = onClose))
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(Nord.Surface)
                .clickable(enabled = false) {}.navigationBarsPadding().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(Modifier.align(Alignment.CenterHorizontally).width(40.dp).height(4.dp).clip(CircleShape).background(Nord.Dim))
            Text("Opciones del video", style = Ty.title.copy(fontSize = 18.sp))
            OptionRow("Ajuste", listOf("Auto", "Llenar", "Completo"), fitMode, onFit)
            val speeds = listOf(0.5f, 1f, 1.25f, 1.5f, 2f)
            OptionRow("Velocidad", speeds.map { if (it == 1f) "Normal" else "${it}×".replace(".0×", "×").replace('.', ',') }, speeds.indexOf(speed).coerceAtLeast(1)) { onSpeed(speeds[it]) }
            OptionRow("Sonido", listOf("Con sonido", "Silencio"), if (muted) 1 else 0) { onMuted(it == 1) }
            OptionRow("Al terminar", listOf("Repetir", "Pasar al siguiente"), if (autoNext) 1 else 0) { onAutoNext(it == 1) }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillAction("Comentarios", Modifier.weight(1f), onComments)
                PillAction("Abrir en su red", Modifier.weight(1f), onOpen)
            }
        }
    }
}

@Composable
private fun OptionRow(label: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = Ty.section)
        Selector(options, selected, onSelect)
    }
}

@Composable
private fun PillAction(label: String, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.height(48.dp).clip(RoundedCornerShape(24.dp)).background(Nord.Raised).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(label, style = Ty.label.copy(fontSize = 14.sp)) }
}

@Composable
private fun GlassPill(label: String, selected: Boolean, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    Box(
        Modifier.height(48.dp).selectable(selected = selected, interactionSource = src, indication = null, role = Role.Tab, onClick = onClick).padding(horizontal = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = Ty.label.copy(fontWeight = FontWeight.SemiBold, color = if (selected) Nord.Bg else Nord.Snow3),
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(if (selected) Nord.Snow else Color.Transparent)
                .padding(horizontal = 12.dp, vertical = 7.dp),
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
            .padding(start = 12.dp, end = 84.dp, top = 84.dp, bottom = 80.dp + navBottom),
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
private fun VideoPage(
    p: Post,
    playing: Boolean,
    fitMode: Int,
    speed: Float,
    muted: Boolean,
    loop: Boolean,
    control: VideoControl?,
    onTap: () -> Unit,
    onDoubleTap: () -> Unit,
    onBoost: (Boolean) -> Unit,
    onEnded: () -> Unit,
    onPaused: () -> Unit,
    onProgress: (Float, String) -> Unit,
) {
    val v = p.video ?: return
    val report by rememberUpdatedState(onProgress)
    val tap by rememberUpdatedState(onTap)
    val double by rememberUpdatedState(onDoubleTap)
    val boost by rememberUpdatedState(onBoost)
    val fit = when (fitMode) {
        1 -> false
        2 -> true
        else -> !v.vertical
    }
    Box(
        Modifier.fillMaxSize().pointerInput(p.id) {
            detectTapGestures(
                onTap = { tap() },
                onDoubleTap = { double() },
                onLongPress = { boost(true) },
                onPress = {
                    tryAwaitRelease()
                    boost(false)
                },
            )
        },
    ) {
        // Fondo: la portada desenfocada, para que un video horizontal no quede sobre negro puro.
        if (fit) Pic(v.cover, Modifier.fillMaxSize().blur(40.dp).graphicsLayer { alpha = 0.55f })
        else Pic(v.cover, Modifier.fillMaxSize())
        val playlist = v.playlist
        if (playlist != null) {
            HlsPlayer(playlist, playing, report, Modifier.fillMaxSize(), fit = fit, speed = speed, muted = muted, loop = loop, control = control, onEnded = onEnded, onPaused = onPaused)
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

private val VideoAudio = AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build()

/** Reproductor real (HLS o MP4) con velocidad, silencio, repetir y ajuste a pantalla. */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun HlsPlayer(
    url: String,
    playing: Boolean,
    onProgress: (Float, String) -> Unit,
    modifier: Modifier,
    fit: Boolean = false,
    speed: Float = 1f,
    muted: Boolean = false,
    loop: Boolean = true,
    control: VideoControl? = null,
    onEnded: () -> Unit = {},
    onPaused: () -> Unit = {},
) {
    val context = LocalContext.current
    val report by rememberUpdatedState(onProgress)
    val ended by rememberUpdatedState(onEnded)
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
        ExoPlayer.Builder(context)
            // Respeta la música y las llamadas, y no descarga más de unos segundos por delante.
            .setAudioAttributes(VideoAudio, !muted)
            .setHandleAudioBecomingNoisy(true)
            .setLoadControl(DefaultLoadControl.Builder().setBufferDurationsMs(8_000, 20_000, 1_000, 2_000).build())
            .setMediaSourceFactory(DefaultMediaSourceFactory(DefaultDataSource.Factory(context, http))).build().apply {
            setMediaItem(MediaItem.fromUri(url))
            prepare()
        }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    // En segundo plano (o con la pantalla apagada) el video se detiene: antes seguía sonando y gastando.
    var front by remember { mutableStateOf(true) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { front = false }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { front = true }
    LaunchedEffect(player, playing, front) { player.playWhenReady = playing && front }
    LaunchedEffect(player, speed) { player.setPlaybackSpeed(speed) }
    LaunchedEffect(player, muted) {
        // En silencio no se le quita el sonido a la música que ya venías oyendo.
        player.setAudioAttributes(VideoAudio, !muted)
        player.volume = if (muted) 0f else 1f
    }
    val paused by rememberUpdatedState(onPaused)
    fun tell() {
        val d = player.duration
        if (d > 0) report(player.currentPosition.toFloat() / d, "${clock(player.currentPosition / 1000f)} / ${clock(d / 1000f)}")
    }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            /** Otra app tomó el sonido o se desconectaron los audífonos: la pantalla también queda en pausa. */
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                if (!playWhenReady && reason != Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST) paused()
            }

            /** Adelantar en pausa también mueve la barra. */
            override fun onPositionDiscontinuity(old: Player.PositionInfo, new: Player.PositionInfo, reason: Int) = tell()
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }
    LaunchedEffect(player, loop) { player.repeatMode = if (loop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF }
    DisposableEffect(player, control) {
        control?.player = player
        onDispose { if (control?.player === player) control.player = null }
    }
    // El avance se mira solo mientras corre.
    LaunchedEffect(player, playing, front) {
        var endedOnce = false
        while (playing && front) {
            tell()
            if (player.playbackState == Player.STATE_ENDED) {
                if (!endedOnce) ended()
                endedOnce = true
            } else {
                endedOnce = false
            }
            delay(300)
        }
    }
    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                useController = false
                setShutterBackgroundColor(AndroidColor.TRANSPARENT)
                this.player = player
            }
        },
        update = {
            it.keepScreenOn = playing
            it.resizeMode = if (fit) AspectRatioFrameLayout.RESIZE_MODE_FIT else AspectRatioFrameLayout.RESIZE_MODE_ZOOM
        },
        modifier = modifier,
    )
}
