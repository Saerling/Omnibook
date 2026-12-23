package com.saerling.omnibook.ui.screens

import androidx.compose.material3.minimumInteractiveComponentSize
import com.saerling.omnibook.ui.components.Selector
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.saerling.omnibook.data.Author
import com.saerling.omnibook.data.Media
import com.saerling.omnibook.data.Network
import com.saerling.omnibook.data.Post
import com.saerling.omnibook.data.SavedItem
import com.saerling.omnibook.ui.Actions
import com.saerling.omnibook.ui.AppState
import com.saerling.omnibook.ui.LocalPageNav
import com.saerling.omnibook.ui.Nav
import com.saerling.omnibook.ui.components.Avatar
import com.saerling.omnibook.ui.components.FollowPill
import com.saerling.omnibook.ui.components.IconBtn
import com.saerling.omnibook.ui.components.PostCard
import com.saerling.omnibook.ui.components.ago
import com.saerling.omnibook.ui.components.tint
import com.saerling.omnibook.ui.components.fmt
import com.saerling.omnibook.ui.theme.Ic
import com.saerling.omnibook.ui.theme.Nord
import com.saerling.omnibook.ui.theme.Ty

private fun Post.cover(): String? = when (val m = media) {
    is Media.Images -> m.items.firstOrNull()?.url
    is Media.Video -> m.cover.url
    is Media.Link -> m.cover?.url
    else -> null
}

/** Perfil de una persona en una red: portada, bio, cifras, seguir y sus publicaciones o medios. */
@Composable
fun ProfileScreen(state: AppState, actions: Actions, nav: Nav, author: Author, network: Network, onBack: () -> Unit) {
    val key = network.mono + ":" + author.key
    LaunchedEffect(key) { actions.loadProfile(author, network) }
    val ps = state.profile.takeIf { it.key == key }
    val info = ps?.info
    val a = info?.author ?: author
    var tab by remember { mutableStateOf(0) }
    var followed by remember(key, info?.followed) { mutableStateOf(info?.followed ?: false) }
    val posts = info?.posts.orEmpty()
    val media = posts.filter { it.cover() != null }

    LazyColumn(Modifier.fillMaxSize().background(Nord.Bg), contentPadding = PaddingValues(bottom = 130.dp)) {
        item {
            Box(Modifier.fillMaxWidth().height(170.dp).background(Color(a.avatarColor))) {
                val banner = info?.banner
                if (banner != null) AsyncImage(banner, null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
                Box(Modifier.matchParentSize().background(Color(0x33111110)))
                Box(Modifier.statusBarsPadding().padding(8.dp).clip(CircleShape).background(Color(0x99111110))) {
                    IconBtn(Ic.ChevronLeft, "Volver", onBack, iconSize = 22.dp, tint = Nord.OnMedia)
                }
            }
        }
        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Row(Modifier.fillMaxWidth().offset(y = (-36).dp), verticalAlignment = Alignment.Bottom) {
                    Box(Modifier.clip(RoundedCornerShape(28.dp)).background(Nord.Bg).padding(4.dp)) { Avatar(a, 80.dp, Modifier.clip(RoundedCornerShape(24.dp))) }
                    Spacer(Modifier.weight(1f))
                    if (network.isWeb) {
                        Box(
                            Modifier.minimumInteractiveComponentSize().height(42.dp).clip(RoundedCornerShape(21.dp)).border(1.dp, Nord.Dim, RoundedCornerShape(21.dp))
                                .clickable(role = Role.Button) { actions.follow(a, network) }.padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center,
                        ) { Text("Abrir en ${network.label}", style = Ty.label) }
                    } else if (a.did != null) {
                        if (network == Network.BLUESKY) {
                            val pages = com.saerling.omnibook.ui.LocalPageNav.current
                            Box(
                                Modifier.padding(end = 8.dp).size(42.dp).clip(CircleShape).border(1.dp, Nord.Dim, CircleShape)
                                    .clickable(role = Role.Button, onClickLabel = "Enviar mensaje") { pages.chat(a, null) },
                                contentAlignment = Alignment.Center,
                            ) { Icon(Ic.Message, "Enviar mensaje", tint = Nord.Snow, modifier = Modifier.size(19.dp)) }
                        }
                        FollowPill(followed, { if (!followed) { followed = true; actions.follow(a, network) } })
                    }
                }
                Column(Modifier.offset(y = (-24).dp)) {
                    Text(a.name, style = Ty.wordmark.copy(fontSize = 26.sp, lineHeight = 30.sp))
                    Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.size(7.dp).clip(CircleShape).background(network.tint))
                        Text(listOf(a.handle, network.label).filter { it.isNotBlank() }.joinToString(" · "), style = Ty.meta)
                    }
                    val bio = info?.bio.orEmpty()
                    if (bio.isNotBlank()) Text(bio, style = Ty.body.copy(color = Nord.Snow2), modifier = Modifier.padding(top = 10.dp))
                    Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        info?.followers?.let { Stat(fmt(it), "seguidores") }
                        info?.following?.let { Stat(fmt(it), "siguiendo") }
                        info?.postsCount?.let { Stat(fmt(it), "publicaciones") }
                    }
                }
            }
        }
        if (ps?.loading == true && posts.isNotEmpty()) item { Text("Actualizando desde ${network.label}…", style = Ty.meta, modifier = Modifier.padding(start = 20.dp, bottom = 8.dp)) }
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                listOf("Publicaciones", "Medios").forEachIndexed { i, label ->
                    val on = tab == i
                    Box(Modifier.weight(1f).height(48.dp).clickable(role = Role.Tab) { tab = i }, contentAlignment = Alignment.Center) {
                        Text(label, style = Ty.label.copy(color = if (on) Nord.Snow else Nord.Muted, fontSize = 14.sp))
                        if (on) Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth(0.5f).height(2.dp).background(Nord.Frost))
                    }
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(Nord.Hairline))
        }
        when {
            ps?.loading == true && posts.isEmpty() -> item { Hint(if (network.isWeb) "Leyendo el perfil desde ${network.label}…" else "Cargando…") }
            ps?.error != null && posts.isEmpty() -> item { Hint("No se pudo cargar: ${ps.error}") }
            tab == 0 && posts.isEmpty() -> item { Hint(if (network.isWeb) "Sus publicaciones están en ${network.label}." else "Sin publicaciones todavía.") }
            tab == 0 -> items(posts, key = { it.id }) { p ->
                PostCard(
                    p, actions, p.id in state.settings.saved, state.settings.blurSensitive,
                    Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    onReply = { nav.openCompose(replyTarget(it)) },
                )
            }
            media.isEmpty() -> item { Hint("Sin fotos ni videos.") }
            else -> items(media.chunked(3)) { row -> MediaRow(row) }
        }
    }
}

@Composable
private fun MediaRow(row: List<Post>) {
    val pages = LocalPageNav.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 1.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        row.forEach { p ->
            Box(Modifier.weight(1f).aspectRatio(1f).background(Nord.Surface).clickable(onClickLabel = "Abrir publicación") { pages.post(p) }) {
                AsyncImage(p.cover(), null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
            }
        }
        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
    }
}

@Composable
private fun Stat(value: String, label: String) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(value, style = Ty.name.copy(fontSize = 15.sp))
        Text(" $label", style = Ty.small)
    }
}

@Composable
private fun Hint(text: String) {
    Text(text, style = Ty.body.copy(color = Nord.Muted), modifier = Modifier.fillMaxWidth().padding(32.dp))
}

/** Guardados de todas las redes, por colección, en lista o cuadrícula. */
@Composable
fun SavedScreen(state: AppState, actions: Actions, onBack: () -> Unit) {
    val pages = LocalPageNav.current
    var col by remember { mutableStateOf<String?>("*") }
    var grid by remember { mutableStateOf(false) }
    val all = state.settings.savedItems
    val shown = if (col == "*") all else all.filter { it.collection == col }

    LazyColumn(Modifier.fillMaxSize().background(Nord.Bg), contentPadding = PaddingValues(bottom = 130.dp)) {
        item {
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 6.dp, end = 12.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconBtn(Ic.ChevronLeft, "Volver", onBack, iconSize = 22.dp)
                Spacer(Modifier.weight(1f))
                Selector(listOf("Lista", "Cuadrícula"), if (grid) 1 else 0, { grid = it == 1 }, Modifier.width(200.dp), container = Nord.Surface)
            }
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 16.dp)) {
                Text("Guardados", style = Ty.wordmark)
                Text("De todas tus redes, en un solo lugar.", style = Ty.small, modifier = Modifier.padding(top = 6.dp))
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val opts = listOf<Pair<String?, String>>("*" to "Todo", null to "Sin colección") + state.settings.collections.map { it to it }
                opts.forEach { (id, label) ->
                    val n = if (id == "*") all.size else all.count { it.collection == id }
                    if (id == null && n == 0) return@forEach
                    val on = col == id
                    Row(
                        Modifier.minimumInteractiveComponentSize().height(38.dp).clip(RoundedCornerShape(19.dp)).background(if (on) Nord.Snow else Nord.Surface).clickable(role = Role.Tab) { col = id }.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Text(label, style = Ty.label.copy(color = if (on) Nord.Ink else Nord.Snow3, fontSize = 14.sp))
                        Text("$n", style = Ty.count.copy(color = if (on) Nord.Ink else Nord.Muted))
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
        if (shown.isEmpty()) {
            item { Hint(if (all.isEmpty()) "Todavía no guardas nada. Toca el marcador de cualquier publicación para guardarla aquí." else "Esta colección está vacía.") }
        } else if (grid) {
            items(shown.chunked(2)) { row ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { SavedTile(it, Modifier.weight(1f)) { pages.post(it.post) } }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        } else {
            items(shown, key = { it.post.id }) { SavedRow(it, { pages.post(it.post) }) { actions.toggleSave(it.post) } }
        }
    }
}

@Composable
private fun Thumb(p: Post, modifier: Modifier) {
    Box(modifier.background(Color(p.author.avatarColor)), contentAlignment = Alignment.Center) {
        val c = p.cover()
        if (c != null) AsyncImage(c, null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
        else Text(p.author.initial, style = Ty.wordmark.copy(fontSize = 22.sp, color = Nord.OnMedia))
    }
}

@Composable
private fun SavedRow(i: SavedItem, onOpen: () -> Unit, onRemove: () -> Unit) {
    val p = i.post
    Row(
        Modifier.fillMaxWidth().clickable(onClickLabel = "Abrir publicación", onClick = onOpen).padding(start = 20.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Thumb(p, Modifier.size(64.dp).clip(RoundedCornerShape(16.dp)))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(p.network.tint))
                Text("${p.network.label} · ${p.author.name}", style = Ty.meta, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text((p.title ?: p.text).ifBlank { "Publicación" }, style = Ty.body.copy(color = Nord.Snow2, fontWeight = FontWeight.Medium), maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp))
            Text(listOfNotNull(i.collection, "guardado " + ago(i.savedAt)).joinToString(" · "), style = Ty.small, modifier = Modifier.padding(top = 2.dp))
        }
        IconBtn(Ic.BookmarkFilled, "Quitar de guardados", onRemove, tint = Nord.Frost, iconSize = 20.dp)
    }
}

@Composable
private fun SavedTile(i: SavedItem, modifier: Modifier, onOpen: () -> Unit) {
    val p = i.post
    Column(modifier.clip(RoundedCornerShape(20.dp)).background(Nord.Surface).clickable(onClickLabel = "Abrir publicación", onClick = onOpen)) {
        Box {
            Thumb(p, Modifier.fillMaxWidth().aspectRatio(0.85f))
            Row(
                Modifier.padding(10.dp).clip(RoundedCornerShape(8.dp)).background(Color(0x99000000)).padding(horizontal = 7.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(Modifier.size(5.dp).clip(CircleShape).background(p.network.tint))
                Text(p.network.label, style = Ty.metaSmall.copy(color = Nord.OnMedia))
            }
        }
        Text((p.title ?: p.text).ifBlank { p.author.name }, style = Ty.bodySmall.copy(fontWeight = FontWeight.Medium), maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(12.dp))
    }
}
