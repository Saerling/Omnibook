package com.saerling.omnibook.ui.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.width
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
    val shape = RoundedCornerShape(if (compact) 16.dp else 20.dp)
    val pad = if (compact) 12.dp else 16.dp
    var revealed by remember(post.id) { mutableStateOf(false) }
    val hidden = blur && post.sensitive && !revealed
    val swipe = rememberSwipe(
        // A la derecha guarda; a la izquierda responde.
        onRight = { actions.toggleSave(post) },
        onLeft = { if (post.network.isWeb) onReply(post) else pages.post(post) },
    )
    Column(
        modifier
            .fillMaxWidth()
            .then(if (detail || compact) Modifier else Modifier.swipeActions(swipe, if (saved) Ic.BookmarkFilled else Ic.Bookmark, Ic.Reply))
            .clip(shape)
            .background(Nord.Surface)
            .then(if (detail) Modifier else Modifier.clickable(onClickLabel = "Abrir publicación") { pages.post(post) })
            .padding(start = pad, end = pad, top = if (compact) 12.dp else 16.dp),
    ) {
        val reposter = post.repostedBy
        if (reposter != null) RepostLine(reposter, compact)
        Header(post, actions, showBadge, compact, saved, onReply)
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
private fun Header(post: Post, actions: Actions, showBadge: Boolean, compact: Boolean, saved: Boolean, onReply: (Post) -> Unit) {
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
        MoreMenu(post, actions, saved, onReply)
    }
}

/** Lo que se puede hacer con una publicación: lo más usado en botones redondos arriba y el resto en lista. */
@Composable
private fun MoreMenu(post: Post, actions: Actions, saved: Boolean, onReplyWeb: (Post) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconBtn(Ic.Dots, "Más opciones", { open = true }, modifier = Modifier.offset(x = 14.dp), tint = Nord.Muted, iconSize = 18.dp)
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            shape = RoundedCornerShape(20.dp),
            containerColor = Nord.Surface,
            border = androidx.compose.foundation.BorderStroke(1.dp, Nord.Hairline),
        ) { MenuContent(post, actions, saved, onReplyWeb) { open = false } }
    }
}

@Composable
private fun MenuContent(post: Post, actions: Actions, saved: Boolean, onReplyWeb: (Post) -> Unit, close: () -> Unit) {
    val pages = LocalPageNav.current
    val clipboard = LocalClipboardManager.current
    val buzz = rememberBuzz()
    val bluesky = post.network == Network.BLUESKY
    val url = post.url
    fun then(f: () -> Unit): () -> Unit = {
        close()
        f()
    }
    fun copy(text: String, note: String) {
        clipboard.setText(AnnotatedString(text))
        buzz.save()
        actions.toast(note)
    }
    Column(Modifier.width(296.dp).padding(horizontal = 8.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Avatar(post.author, 36.dp)
            Column(Modifier.weight(1f)) {
                Text(post.author.name, style = Ty.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(post.author.handle, style = Ty.meta, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (url != null) IconBtn(Ic.Copy, "Copiar enlace", then { copy(url, "Enlace copiado") })
        }
        val round = buildList {
            add(Round(Ic.Reply, "Responder") { if (post.network.isWeb) onReplyWeb(post) else pages.post(post) })
            if (!post.network.isWeb && post.network != Network.YOUTUBE) add(Round(Ic.Repost, if (post.reposted) "Quitar" else "Republicar", post.reposted) {
                if (!post.reposted) buzz.on()
                actions.toggleRepost(post)
            })
            if (bluesky && post.ref != null) add(Round(Ic.Quote, "Citar") { pages.quote(post) })
            add(Round(if (saved) Ic.BookmarkFilled else Ic.Bookmark, if (saved) "Guardado" else "Guardar", saved) { buzz.save(); actions.toggleSave(post) })
            add(Round(Ic.Share, "Compartir") { actions.share(post) })
            add(Round(if (post.liked) Ic.HeartFilled else Ic.Heart, "Me gusta", post.liked) { buzz.choose(); actions.toggleLike(post) })
            add(Round(Ic.User, "Perfil") { pages.profile(post.author, post.network) })
            add(Round(Ic.External, "Abrir") { actions.open(post) })
        }
        round.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { r -> RoundAction(r, Modifier.weight(1f)) { close(); r.run() } }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        Box(Modifier.padding(horizontal = 8.dp, vertical = 6.dp).fillMaxWidth().height(1.dp).background(Nord.Hairline))
        MenuRow("Ver publicación", then { pages.post(post) })
        MenuRow("Publicar en mis redes", then { pages.compose(url?.let { "\n\n$it" }.orEmpty()) })
        if (post.text.isNotBlank()) MenuRow("Copiar texto", then { copy(post.text, "Texto copiado") })
        if (bluesky && !post.mine && post.author.did != null) {
            MenuRow("Enviar mensaje a ${post.author.name}", then { pages.chat(post.author, null) })
            MenuRow("Silenciar a ${post.author.name}", then { actions.mute(post.author, post.network) })
        }
        if (bluesky && post.mine) MenuRow("Borrar publicación", then { actions.deletePost(post) }, Nord.Red)
    }
}

private class Round(val icon: ImageVector, val label: String, val on: Boolean = false, val run: () -> Unit)

@Composable
private fun RoundAction(r: Round, modifier: Modifier, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    Column(
        modifier.clickable(src, null, role = Role.Button, onClick = onClick).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(Modifier.pressBounce(src).size(48.dp).clip(CircleShape).background(if (r.on) Nord.Snow else Nord.Raised), contentAlignment = Alignment.Center) {
            Icon(r.icon, null, tint = if (r.on) Nord.Bg else Nord.Snow, modifier = Modifier.size(20.dp))
        }
        Text(r.label, style = Ty.metaSmall.copy(color = Nord.Snow3), maxLines = 1)
    }
}

@Composable
private fun MenuRow(label: String, onClick: () -> Unit, color: Color = Nord.Snow) {
    Box(
        Modifier.fillMaxWidth().height(46.dp).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) { Text(label, style = Ty.label.copy(color = color), maxLines = 1, overflow = TextOverflow.Ellipsis) }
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
                    .background(Color(0xD9101012))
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
            .clip(RoundedCornerShape(16.dp))
            .background(Nord.Raised)
            .padding(horizontal = 12.dp, vertical = 6.dp),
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
    val src = remember { MutableInteractionSource() }
    Row(
        Modifier
            .height(48.dp)
            .pressBounce(src, 0.88f)
            .clip(RoundedCornerShape(24.dp))
            .clickable(src, null, onClickLabel = description, role = Role.Button, onClick = onClick)
            .padding(horizontal = if (compact) 6.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 6.dp),
    ) {
        Icon(icon, description, tint = tint, modifier = Modifier.size(if (compact) 16.dp else 19.dp))
        RollingText(count, Ty.count.copy(color = tint, fontSize = if (compact) 12.sp else 13.sp))
    }
}

@Composable
private fun ActionRow(post: Post, actions: Actions, saved: Boolean, compact: Boolean, onReplyWeb: (Post) -> Unit) {
    val pages = LocalPageNav.current
    // En las redes por API, «responder» abre la publicación con sus comentarios; en las web, su web.
    val onReply: (Post) -> Unit = { if (it.network.isWeb) onReplyWeb(it) else pages.post(it) }
    val buzz = rememberBuzz()
    val like = {
        if (!post.liked) buzz.on()
        actions.toggleLike(post)
    }
    Row(Modifier.fillMaxWidth().bleed(8.dp).padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        val heartFirst = post.network == Network.INSTAGRAM || post.network == Network.TIKTOK || post.network == Network.YOUTUBE
        val likeTint = if (post.liked) Nord.Red else Nord.Muted
        val likeIcon = if (post.liked) Ic.HeartFilled else Ic.Heart
        if (heartFirst) {
            CountButton(likeIcon, fmt(post.likes), "Me gusta, ${post.likes}", likeTint, compact) { like() }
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
            CountButton(likeIcon, fmt(post.likes), "Me gusta, ${post.likes}", likeTint, compact) { like() }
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
                Modifier.height(48.dp).clip(RoundedCornerShape(24.dp)).clickable(role = Role.Button) { pages.post(post) }.padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("Ver hilo · $thread", style = Ty.label.copy(color = Nord.Frost, fontSize = 12.sp))
            }
        } else {
            IconBtn(
                if (saved) Ic.BookmarkFilled else Ic.Bookmark,
                if (saved) "Quitar de guardados" else "Guardar",
                {
                    if (!saved) buzz.save()
                    actions.toggleSave(post)
                },
                tint = if (saved) Nord.Frost else Nord.Muted,
                iconSize = if (compact) 16.dp else 19.dp,
            )
            if (!compact) IconBtn(Ic.Share, "Compartir", { actions.share(post) }, tint = Nord.Muted, iconSize = 19.dp)
        }
    }
}
