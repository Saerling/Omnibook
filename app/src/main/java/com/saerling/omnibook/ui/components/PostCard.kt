package com.saerling.omnibook.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saerling.omnibook.data.Media
import com.saerling.omnibook.data.Network
import com.saerling.omnibook.data.Post
import com.saerling.omnibook.ui.Actions
import com.saerling.omnibook.ui.LocalPageNav
import com.saerling.omnibook.ui.theme.Ic
import com.saerling.omnibook.ui.theme.Nord
import com.saerling.omnibook.ui.theme.Ty

/**
 * Tarjeta única para cualquier red: cabecera con insignia, cuerpo según el tipo de contenido
 * (carrusel de Instagram, video vertical, miniatura de YouTube, enlace, cita) y acciones.
 */
@Composable
fun PostCard(
    post: Post,
    actions: Actions,
    saved: Boolean,
    blur: Boolean,
    modifier: Modifier = Modifier,
    showBadge: Boolean = true,
    compact: Boolean = false,
    onReply: (Post) -> Unit = {},
    onVideo: (Post) -> Unit = {},
    /** En la pantalla de la publicación la tarjeta ya está abierta: no se vuelve a abrir al tocarla. */
    detail: Boolean = false,
) {
    val pages = LocalPageNav.current
    val shape = RoundedCornerShape(if (compact) 16.dp else 24.dp)
    val pad = if (compact) 12.dp else 16.dp
    var revealed by remember(post.id) { mutableStateOf(false) }
    val hidden = blur && post.sensitive && !revealed
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Nord.Surface)
            .then(if (detail) Modifier else Modifier.clickable(onClickLabel = "Abrir publicación") { pages.post(post) })
            .padding(start = pad, end = pad, top = if (compact) 12.dp else 16.dp),
    ) {
        val reposter = post.repostedBy
        if (reposter != null) RepostLine(reposter, compact)
        Header(post, actions, showBadge, compact)
        Spacer(Modifier.height(8.dp))
        PostBody(post, actions, compact, hidden, { revealed = true }, pad, onVideo)
        if (post.alsoOn.isNotEmpty()) AlsoOn(post.alsoOn)
        ActionRow(post, actions, saved, compact, onReply)
    }
}

@Composable
private fun RepostLine(name: String, compact: Boolean) {
    Row(
        Modifier.padding(start = if (compact) 36.dp else 46.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(Ic.Repost, null, tint = Nord.Muted, modifier = Modifier.size(13.dp))
        Text("republicado por $name", style = Ty.meta, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Header(post: Post, actions: Actions, showBadge: Boolean, compact: Boolean) {
    val pages = LocalPageNav.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp)) {
        Avatar(post.author, if (compact) 28.dp else 38.dp, Modifier.clip(CircleShape).clickable(onClickLabel = "Ver perfil") { pages.profile(post.author, post.network) })
        Column(Modifier.weight(1f).clickable(onClickLabel = "Ver perfil") { pages.profile(post.author, post.network) }) {
            Text(
                post.author.name,
                style = if (compact) Ty.name.copy(fontSize = 13.sp, lineHeight = 16.sp) else Ty.name,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (showBadge) {
                    NetBadge(post.network, size = if (compact) 14.dp else 18.dp, corner = if (compact) 4.dp else 5.dp, fontSize = if (compact) 7.5.sp else 9.sp)
                }
                val extra = if (post.sponsored) " · promocionado" else ""
                Text(
                    listOf(post.author.handle, ago(post.createdAt)).filter { it.isNotBlank() }.joinToString(" · ") + extra,
                    style = if (compact) Ty.metaSmall else Ty.meta,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        MoreMenu(post, actions)
    }
}

@Composable
private fun MoreMenu(post: Post, actions: Actions) {
    var open by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    Box {
        IconBtn(Ic.Dots, "Más opciones", { open = true }, modifier = Modifier.offset(x = 12.dp), tint = Nord.Muted, iconSize = 18.dp)
        val pages = LocalPageNav.current
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = Nord.Raised) {
            DropdownMenuItem(text = { Text("Ver publicación") }, onClick = { open = false; pages.post(post) })
            DropdownMenuItem(text = { Text("Ver perfil de ${post.author.name}") }, onClick = { open = false; pages.profile(post.author, post.network) })
            DropdownMenuItem(text = { Text("Publicar en mis redes") }, onClick = {
                open = false
                pages.compose(listOfNotNull(post.url).joinToString("") { "\n\n$it" })
            })
            if (post.network == Network.BLUESKY) {
                if (post.ref != null) DropdownMenuItem(text = { Text("Citar") }, onClick = { open = false; pages.quote(post) })
                val did = post.author.did
                if (!post.mine && did != null) {
                    DropdownMenuItem(text = { Text("Enviar mensaje a ${post.author.name}") }, onClick = { open = false; pages.chat(post.author, null) })
                    DropdownMenuItem(text = { Text("Silenciar a ${post.author.name}") }, onClick = { open = false; actions.mute(post.author, post.network) })
                }
                if (post.mine) DropdownMenuItem(text = { Text("Borrar publicación", color = Nord.Red) }, onClick = { open = false; actions.deletePost(post) })
            }
            DropdownMenuItem(text = { Text("Abrir en ${post.network.label}") }, onClick = { open = false; actions.open(post) })
            DropdownMenuItem(text = { Text("Compartir") }, onClick = { open = false; actions.share(post) })
            if (post.text.isNotBlank()) DropdownMenuItem(text = { Text("Copiar texto") }, onClick = {
                open = false
                clipboard.setText(AnnotatedString(post.text))
                actions.toast("Texto copiado")
            })
            val url = post.url
            if (url != null) {
                DropdownMenuItem(text = { Text("Copiar enlace") }, onClick = {
                    open = false
                    clipboard.setText(AnnotatedString(url))
                    actions.toast("Enlace copiado")
                })
            }
        }
    }
}

@Composable
private fun PostBody(
    post: Post,
    actions: Actions,
    compact: Boolean,
    hidden: Boolean,
    onReveal: () -> Unit,
    pad: Dp,
    onVideo: (Post) -> Unit,
) {
    val pages = LocalPageNav.current
    val m = post.media
    val text = if (compact) Ty.bodySmall else Ty.body
    when {
        post.network == Network.INSTAGRAM && m is Media.Images -> {
            Sensitive(hidden, onReveal) { IgCarousel(m, Modifier.bleed(pad), { if (!post.liked) actions.toggleLike(post) }) }
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = Nord.Snow)) { append(post.author.handle.removePrefix("@")) }
                    append("  ")
                    append(post.text)
                },
                style = text,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        m is Media.Video && !m.vertical -> {
            val title = post.title
            if (title == null && post.text.isNotBlank()) PostText(post, text, Modifier.padding(bottom = 10.dp))
            // Los videos de YouTube se reproducen aquí mismo, con su reproductor oficial.
            val ytId = m.youtubeId
            var inline by remember(post.id) { mutableStateOf(false) }
            Sensitive(hidden, onReveal) {
                if (ytId != null && inline) {
                    YouTubePlayer(ytId, Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(14.dp)))
                } else {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClickLabel = "Reproducir video") {
                                when {
                                    ytId != null -> inline = true
                                    m.playlist != null -> onVideo(post)
                                    else -> pages.post(post)
                                }
                            },
                    ) {
                        Pic(m.cover, Modifier.fillMaxSize())
                        PlayBadge(Modifier.align(Alignment.Center))
                        val d = m.duration
                        if (d != null) DurationLabel(d, Modifier.align(Alignment.BottomEnd).padding(8.dp))
                    }
                }
            }
            if (title != null) Text(title, style = Ty.title, modifier = Modifier.padding(top = 10.dp))
            val views = post.views
            if (views != null && compact) Text("${fmt(views)} vistas", style = Ty.meta, modifier = Modifier.padding(top = 4.dp))
        }
        m is Media.Video -> {
            val h = if (compact) 142.dp else 172.dp
            Row(Modifier.height(h), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Sensitive(hidden, onReveal) {
                    Box(
                        Modifier
                            .size(if (compact) 96.dp else 116.dp, h)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClickLabel = "Reproducir en Videos") { onVideo(post) },
                    ) {
                        Pic(m.cover, Modifier.fillMaxSize())
                        PlayBadge(Modifier.align(Alignment.Center))
                        val d = m.duration
                        if (d != null) DurationLabel(d, Modifier.align(Alignment.BottomStart).padding(8.dp))
                    }
                }
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (post.text.isNotBlank()) PostText(post, text, maxLines = 4)
                    val sound = post.sound
                    if (sound != null) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Ic.Music, null, tint = Nord.Muted, modifier = Modifier.size(13.dp))
                            Text(sound, style = Ty.meta, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    LinkText("Ver en Videos", Ic.ArrowRight) { onVideo(post) }
                }
            }
        }
        else -> {
            if (post.text.isNotBlank()) PostText(post, text)
            when (m) {
                is Media.Images -> Sensitive(hidden, onReveal) { ImagesBlock(m, compact) { if (!post.liked) actions.toggleLike(post) } }
                is Media.Link -> LinkCard(m) { if (post.ref != null) actions.openUrl(m.url) else actions.open(post) }
                is Media.Quote -> QuoteCard(m) { pages.profile(m.author, post.network) }
                else -> Unit
            }
        }
    }
}

@Composable
private fun ImagesBlock(m: Media.Images, compact: Boolean, onDoubleTap: () -> Unit) {
    val items = m.items
    val pages = LocalPageNav.current
    fun Modifier.taps(i: Int) = this.pointerInput(m) { detectTapGestures(onTap = { pages.image(items, i) }, onDoubleTap = { onDoubleTap() }) }
    if (items.size == 1) {
        val p = items[0]
        Pic(p, Modifier.padding(top = 10.dp).fillMaxWidth().aspectRatio(p.aspect.coerceIn(0.75f, 1.9f)).clip(RoundedCornerShape(14.dp)).taps(0))
    } else {
        Row(Modifier.padding(top = 12.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val h = if (compact) 150.dp else 188.dp
            items.forEachIndexed { i, p ->
                Pic(p, Modifier.size(h * p.aspect.coerceIn(0.6f, 1.6f), h).clip(RoundedCornerShape(14.dp)).taps(i))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun IgCarousel(m: Media.Images, modifier: Modifier, onDoubleTap: () -> Unit) {
    val pager = rememberPagerState { m.items.size }
    val pages = LocalPageNav.current
    Column(modifier.padding(top = 4.dp)) {
        HorizontalPager(pager, Modifier.fillMaxWidth().aspectRatio(m.items.first().aspect.coerceIn(0.8f, 1.6f))) { page ->
            Pic(m.items[page], Modifier.fillMaxSize().pointerInput(m) { detectTapGestures(onTap = { pages.image(m.items, page) }, onDoubleTap = { onDoubleTap() }) })
        }
        if (m.items.size > 1) {
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.Center) {
                repeat(m.items.size) { i ->
                    Box(
                        Modifier
                            .padding(horizontal = 2.5.dp)
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (i == pager.currentPage) Nord.Frost else Nord.Dim),
                    )
                }
            }
        }
    }
}

@Composable
private fun LinkCard(m: Media.Link, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier
            .padding(top = 12.dp)
            .fillMaxWidth()
            .clip(shape)
            .border(1.dp, Nord.Line, shape)
            .clickable(onClickLabel = "Abrir enlace", onClick = onClick),
    ) {
        val cover = m.cover
        if (cover != null) Pic(cover, Modifier.fillMaxWidth().aspectRatio(cover.aspect.coerceIn(1.2f, 5f)))
        Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 12.dp)) {
            Text(
                m.title,
                style = Ty.bodySmall.copy(fontWeight = FontWeight.SemiBold, color = Nord.Snow),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (m.domain.isNotBlank()) Text(m.domain, style = Ty.meta, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
private fun QuoteCard(m: Media.Quote, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Column(Modifier.padding(top = 10.dp).fillMaxWidth().clip(shape).border(1.dp, Nord.Line, shape).clickable(onClickLabel = "Ver perfil de ${m.author.name}", onClick = onClick).padding(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Avatar(m.author, 20.dp)
            Text(m.author.name, style = Ty.name.copy(fontSize = 13.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(m.author.handle, style = Ty.meta, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(m.text, style = Ty.bodySmall, maxLines = 5, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
    }
}

/** Contenido marcado como sensible por la red: se desenfoca hasta que tocas. */
@Composable
private fun Sensitive(hidden: Boolean, onReveal: () -> Unit, content: @Composable () -> Unit) {
    Box {
        Box(if (hidden) Modifier.blur(28.dp) else Modifier) { content() }
        if (hidden) {
            Column(
                Modifier
                    .matchParentSize()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xE63B4252))
                    .clickable(onClickLabel = "Ver contenido sensible", onClick = onReveal),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(Ic.Info, null, tint = Nord.OnMedia, modifier = Modifier.size(20.dp))
                Text("Contenido sensible", style = Ty.label.copy(color = Nord.OnMedia), modifier = Modifier.padding(top = 6.dp))
                Text("toca para ver", style = Ty.meta.copy(color = Nord.OnMedia.copy(alpha = 0.75f)))
            }
        }
    }
}

@Composable
private fun AlsoOn(nets: List<Network>) {
    Row(
        Modifier
            .padding(top = 10.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(Nord.Raised)
            .padding(start = 7.dp, end = 9.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(Ic.Link, null, tint = Nord.Snow3, modifier = Modifier.size(13.dp))
        Text("unido · también en", style = Ty.meta.copy(color = Nord.Snow3))
        nets.forEach { NetBadge(it) }
    }
}

@Composable
private fun CountButton(icon: ImageVector, count: String, description: String, tint: Color, compact: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClickLabel = description, role = Role.Button, onClick = onClick)
            .padding(horizontal = if (compact) 6.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 6.dp),
    ) {
        Icon(icon, description, tint = tint, modifier = Modifier.size(if (compact) 16.dp else 19.dp))
        Text(count, style = Ty.count.copy(color = tint, fontSize = if (compact) 11.sp else 12.sp))
    }
}

@Composable
private fun ActionRow(post: Post, actions: Actions, saved: Boolean, compact: Boolean, onReplyWeb: (Post) -> Unit) {
    val pages = LocalPageNav.current
    // En las redes por API, «responder» abre la publicación con sus comentarios; en las web, su web.
    val onReply: (Post) -> Unit = { if (it.network.isWeb) onReplyWeb(it) else pages.post(it) }
    Row(Modifier.fillMaxWidth().bleed(8.dp).padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        val heartFirst = post.network == Network.INSTAGRAM || post.network == Network.TIKTOK || post.network == Network.YOUTUBE
        val likeTint = if (post.liked) Nord.Red else Nord.Muted
        val likeIcon = if (post.liked) Ic.HeartFilled else Ic.Heart
        if (heartFirst) {
            CountButton(likeIcon, fmt(post.likes), "Me gusta, ${post.likes}", likeTint, compact) { actions.toggleLike(post) }
            CountButton(Ic.Reply, fmt(post.replies), "Comentar, ${post.replies}", Nord.Muted, compact) { onReply(post) }
        } else {
            CountButton(Ic.Reply, fmt(post.replies), "Responder, ${post.replies}", Nord.Muted, compact) { onReply(post) }
            CountButton(
                Ic.Repost,
                fmt(post.reposts),
                "Republicar, ${post.reposts}",
                if (post.reposted) Nord.Green else Nord.Muted,
                compact,
            ) { actions.toggleRepost(post) }
            CountButton(likeIcon, fmt(post.likes), "Me gusta, ${post.likes}", likeTint, compact) { actions.toggleLike(post) }
        }
        val views = post.views
        if (views != null && !compact) {
            Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Ic.Views, "Vistas", tint = Nord.Muted, modifier = Modifier.size(17.dp))
                Text(fmt(views), style = Ty.count)
            }
        }
        Spacer(Modifier.weight(1f))
        val thread = post.threadSize
        if (thread != null) {
            Box(
                Modifier.height(44.dp).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button) { pages.post(post) }.padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("Ver hilo · $thread", style = Ty.label.copy(color = Nord.Frost, fontSize = 12.sp))
            }
        } else {
            IconBtn(
                if (saved) Ic.BookmarkFilled else Ic.Bookmark,
                if (saved) "Quitar de guardados" else "Guardar",
                { actions.toggleSave(post) },
                tint = if (saved) Nord.Frost else Nord.Muted,
                iconSize = if (compact) 16.dp else 19.dp,
            )
            if (!compact) IconBtn(Ic.Share, "Compartir", { actions.share(post) }, tint = Nord.Muted, iconSize = 19.dp)
        }
    }
}
