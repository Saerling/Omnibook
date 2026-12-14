package com.saerling.omnibook.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saerling.omnibook.data.Mixer
import com.saerling.omnibook.data.Author
import com.saerling.omnibook.data.Network
import com.saerling.omnibook.data.Person
import com.saerling.omnibook.data.Post
import com.saerling.omnibook.ui.Actions
import com.saerling.omnibook.ui.AppState
import com.saerling.omnibook.ui.Nav
import com.saerling.omnibook.ui.components.Avatar
import com.saerling.omnibook.ui.components.DurationLabel
import com.saerling.omnibook.ui.components.IconBtn
import com.saerling.omnibook.ui.components.InitialAvatar
import com.saerling.omnibook.ui.components.NetBadge
import com.saerling.omnibook.ui.components.Pic
import com.saerling.omnibook.ui.components.ScreenHeader
import com.saerling.omnibook.ui.components.SectionTitle
import com.saerling.omnibook.ui.components.TitleText
import com.saerling.omnibook.ui.components.UnderlineTab
import com.saerling.omnibook.ui.components.ago
import com.saerling.omnibook.ui.components.fmt
import com.saerling.omnibook.ui.theme.Ic
import com.saerling.omnibook.ui.theme.Nord
import com.saerling.omnibook.ui.theme.Ty
import com.saerling.omnibook.ui.videos
import com.saerling.omnibook.ui.visible
import java.text.Normalizer

/** Palabras de búsqueda sin tildes ni mayúsculas (las de una letra no cuentan). */
fun searchWords(q: String): List<String> = Mixer.normalize(q).split(' ').filter { it.length > 1 }

/** Igual que el texto, letra por letra, pero sin tildes y en minúsculas: así los índices coinciden. */
private fun fold(s: String): String {
    val sb = StringBuilder(s.length)
    for (ch in s) sb.append(Normalizer.normalize(ch.toString(), Normalizer.Form.NFD).first().lowercaseChar())
    return sb.toString()
}

private val Highlight: SpanStyle get() = SpanStyle(background = Nord.Frost.copy(alpha = 0.22f), color = Nord.Snow)

/** Resalta las palabras buscadas aunque el texto tenga tildes («diseño» coincide con «diseno»). */
fun highlight(text: String, words: List<String>): AnnotatedString {
    if (words.isEmpty() || text.isEmpty()) return AnnotatedString(text)
    val folded = fold(text)
    val marks = BooleanArray(text.length)
    for (w in words) {
        var i = folded.indexOf(w)
        while (i >= 0) {
            for (k in i until (i + w.length).coerceAtMost(text.length)) marks[k] = true
            i = folded.indexOf(w, i + w.length)
        }
    }
    return buildAnnotatedString {
        var i = 0
        while (i < text.length) {
            val hit = marks[i]
            var j = i
            while (j < text.length && marks[j] == hit) j++
            if (hit) withStyle(Highlight) { append(text, i, j) } else append(text, i, j)
            i = j
        }
    }
}

/** Raya fina bajo una fila de lista. */
fun Modifier.bottomLine(color: Color = Nord.Hairline): Modifier = drawBehind {
    val y = size.height - 0.5.dp.toPx()
    drawLine(color, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
}

/** Campo de búsqueda con lupa y botón para borrar. */
@Composable
fun SearchField(
    value: String,
    onChange: (String) -> Unit,
    onSearch: () -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    height: Dp = 50.dp,
    radius: Dp = 16.dp,
    background: Color = Nord.Surface,
    border: Color = Nord.Frost.copy(alpha = 0.55f),
    trailing: (@Composable () -> Unit)? = null,
) {
    val shape = RoundedCornerShape(radius)
    val focus = LocalFocusManager.current
    Row(
        modifier.height(height).clip(shape).background(background).border(1.dp, border, shape).padding(start = 14.dp, end = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Ic.Search, null, tint = Nord.Muted, modifier = Modifier.size(18.dp))
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            textStyle = Ty.body.copy(color = Nord.Snow, fontSize = 15.sp, fontWeight = FontWeight.Medium),
            cursorBrush = SolidColor(Nord.Frost),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = {
                onSearch()
                focus.clearFocus()
            }),
            modifier = Modifier.weight(1f).semantics { contentDescription = "Buscar en todas tus redes" },
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) {
                        Text(placeholder, style = Ty.body.copy(color = Nord.Muted, fontSize = 15.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    inner()
                }
            },
        )
        if (value.isNotEmpty()) {
            IconBtn(Ic.Close, "Borrar búsqueda", { onChange("") }, tint = Nord.Muted, iconSize = 16.dp)
        } else if (trailing != null) {
            trailing()
        }
    }
}

private val Types = listOf("top" to "Top", "people" to "Personas", "posts" to "Posts", "videos" to "Videos")

/** Buscar: personas, publicaciones y videos de todas tus redes a la vez. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(state: AppState, actions: Actions, nav: Nav) {
    val visible = state.visible()
    var text by rememberSaveable { mutableStateOf(state.search.query) }
    var net by rememberSaveable { mutableStateOf("all") }
    var type by rememberSaveable { mutableStateOf("top") }
    val words = remember(text) { searchWords(text) }
    val hasQ = words.isNotEmpty()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    val people = state.search.people.filter { p -> net == "all" || p.networks.any { it.mono == net } }
    val results = state.search.posts.filter { net == "all" || it.network.mono == net }
    val posts = results.filter { it.video == null }
    val vids = results.filter { it.video != null }
    val counts = mapOf("top" to people.size + posts.size + vids.size, "people" to people.size, "posts" to posts.size, "videos" to vids.size)
    val showPeople = hasQ && (type == "top" || type == "people") && people.isNotEmpty()
    val showPosts = hasQ && (type == "top" || type == "posts") && posts.isNotEmpty()
    val showVideos = hasQ && (type == "top" || type == "videos") && vids.isNotEmpty()
    val pages = com.saerling.omnibook.ui.LocalPageNav.current
    val searching = hasQ && (state.search.loading || state.search.query.trim() != text.trim())
    val noResults = hasQ && !searching && (counts[type] ?: 0) == 0
    val scope = Network.fromMono(net)?.label ?: "tus redes"
    val videoIds = remember(state.pools, state.settings, state.account) { state.videos().map { it.id }.toSet() }

    fun go(q: String) {
        text = q
        actions.search(q)
        actions.addRecent(q)
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            subtitle = when {
                state.search.loading && hasQ -> "buscando…"
                visible.isEmpty() -> "en la web de cada red"
                else -> "en ${visible.joinToString(" y ") { it.label }} a la vez, y en la web de las demás"
            },
            title = { TitleText("Buscar") },
        )
        SearchField(
            value = text,
            onChange = {
                text = it
                actions.search(it)
            },
            onSearch = { actions.addRecent(text) },
            placeholder = "Personas, temas, videos…",
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp).fillMaxWidth(),
        )
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            NetFilterChip("Todas", null, net == "all") { net = "all" }
            visible.forEach { n -> NetFilterChip(n.label, n, net == n.mono) { net = n.mono } }
        }
        Row(
            Modifier.fillMaxWidth().bottomLine(Nord.Line).horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Types.forEach { (id, label) ->
                UnderlineTab(label, type == id, { type = id }, count = if (hasQ) "${counts[id] ?: 0}" else null)
            }
        }

        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(top = 14.dp, bottom = 128.dp + navBottom),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (hasQ) {
                item(key = "en-la-web") {
                    Column(Modifier.padding(horizontal = 16.dp)) {
                        SectionTitle("Buscar «${text.trim()}» en su web", Modifier.padding(start = 2.dp, bottom = 2.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Network.webs.forEach { n ->
                                WebSearchChip(n) {
                                    actions.addRecent(text)
                                    nav.openWeb(n, n.searchUrl(text.trim()))
                                }
                            }
                        }
                    }
                }
            }
            if (visible.isEmpty() && !hasQ) {
                item(key = "sin-redes") {
                    EmptyState(
                        "Escribe algo para buscarlo en Threads, Instagram, X y TikTok. Si conectas Bluesky o YouTube, sus resultados salen aquí mismo.",
                        null,
                    ) {}
                }
            }
            if (!hasQ) {
                if (state.settings.recents.isNotEmpty()) {
                    item(key = "recientes") {
                        Column(Modifier.padding(horizontal = 16.dp)) {
                            SectionTitle("Recientes", Modifier.padding(start = 2.dp, bottom = 4.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                state.settings.recents.forEach { r -> RecentChip(r) { go(r) } }
                            }
                        }
                    }
                }
            }
            if (showPeople) {
                item(key = "personas") {
                    Column {
                        SectionTitle("Personas", Modifier.padding(start = 18.dp, bottom = 8.dp))
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            people.forEach { p ->
                                PersonCard(p) {
                                    val n = p.networks.firstOrNull()
                                    if (n != null) pages.profile(Author(p.name, p.handle, p.avatarColor, p.avatarUrl, p.id.takeIf { n.isApi }), n)
                                    else p.url?.let { actions.openUrl(it) }
                                }
                            }
                        }
                    }
                }
            }
            if (showPosts) {
                item(key = "posts-titulo") {
                    SectionTitle("Publicaciones", Modifier.padding(start = 18.dp, top = if (showPeople) 12.dp else 0.dp))
                }
                items(posts, key = { "r-" + it.id }) { p -> ResultCard(p, words) { pages.post(p) } }
            }
            if (showVideos) {
                item(key = "videos") {
                    Column(Modifier.padding(top = if (showPeople || showPosts) 12.dp else 0.dp)) {
                        SectionTitle("Videos", Modifier.padding(start = 18.dp, bottom = 8.dp))
                        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            vids.chunked(3).forEach { row ->
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    row.forEach { v ->
                                        VideoTile(v, Modifier.weight(1f)) {
                                            if (v.id in videoIds) nav.openVideos(v.id) else pages.post(v)
                                        }
                                    }
                                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                }
            }
            if (searching && (counts[type] ?: 0) == 0) {
                item(key = "buscando") {
                    Text(
                        "Buscando “${text.trim()}”…",
                        style = Ty.body.copy(color = Nord.Muted, fontSize = 14.sp, lineHeight = 20.sp),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 40.dp),
                    )
                }
            }
            if (noResults && visible.isNotEmpty()) {
                item(key = "nada") {
                    Text(
                        "Sin resultados para “${text.trim()}” en $scope.",
                        style = Ty.body.copy(color = Nord.Muted, fontSize = 14.sp, lineHeight = 20.sp),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 40.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun RecentChip(label: String, onClick: () -> Unit) {
    Box(Modifier.height(44.dp).clickable(role = Role.Button, onClickLabel = "Buscar $label", onClick = onClick), contentAlignment = Alignment.Center) {
        Row(
            Modifier.clip(RoundedCornerShape(14.dp)).background(Nord.Surface).padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Ic.Clock, null, tint = Nord.Muted, modifier = Modifier.size(13.dp))
            Text(label, style = Ty.label, maxLines = 1)
        }
    }
}

/** «Buscar en Threads»: abre la búsqueda de esa red en su web, dentro de la app. */
@Composable
private fun WebSearchChip(n: Network, onClick: () -> Unit) {
    Box(Modifier.height(44.dp).clickable(role = Role.Button, onClickLabel = "Buscar en ${n.label}", onClick = onClick), contentAlignment = Alignment.Center) {
        Row(
            Modifier.clip(RoundedCornerShape(14.dp)).background(Nord.Surface).padding(start = 6.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            NetBadge(n, size = 20.dp, corner = 6.dp)
            Text(n.label, style = Ty.label, maxLines = 1)
            Icon(Ic.External, null, tint = Nord.Muted, modifier = Modifier.size(12.dp))
        }
    }
}

@Composable
private fun PersonCard(p: Person, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier
            .width(148.dp)
            .clip(shape)
            .background(Nord.Surface)
            .border(1.dp, Nord.Hairline, shape)
            .clickable(role = Role.Button, onClickLabel = "Abrir perfil de ${p.name}", onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        InitialAvatar(p.name.trim().firstOrNull()?.uppercase() ?: "?", p.avatarColor, p.avatarUrl, 44.dp)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(p.name, style = Ty.name.copy(fontSize = 13.5.sp, lineHeight = 17.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(p.handle, style = Ty.metaSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { p.networks.forEach { NetBadge(it) } }
        if (p.note.isNotBlank()) Text(p.note, style = Ty.metaSmall.copy(lineHeight = 14.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ResultCard(p: Post, words: List<String>, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier
            .padding(horizontal = 12.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(Nord.Surface)
            .border(1.dp, Nord.Hairline, shape)
            .clickable(onClickLabel = "Abrir publicación", onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Avatar(p.author, 28.dp)
            Text(p.author.name, style = Ty.name.copy(fontSize = 13.5.sp, lineHeight = 17.sp), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            NetBadge(p.network)
            Text(ago(p.createdAt), style = Ty.meta)
        }
        Text(
            highlight(p.text, words),
            style = Ty.body.copy(fontSize = 14.sp, lineHeight = 20.sp),
            maxLines = 6,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp),
        )
        Text("${fmt(p.likes)} me gusta · ${fmt(p.replies)} respuestas", style = Ty.meta, modifier = Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun VideoTile(p: Post, modifier: Modifier, onClick: () -> Unit) {
    val v = p.video ?: return
    val title = p.title ?: p.text
    Column(modifier.clickable(role = Role.Button, onClickLabel = title, onClick = onClick)) {
        Box(Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(14.dp))) {
            Pic(v.cover, Modifier.fillMaxSize())
            NetBadge(p.network, Modifier.align(Alignment.TopStart).padding(6.dp))
            val d = v.duration
            if (d != null) DurationLabel(d, Modifier.align(Alignment.BottomEnd).padding(6.dp))
        }
        Text(
            title,
            style = Ty.bodySmall.copy(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}
