package com.saerling.omnibook.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saerling.omnibook.data.Post
import com.saerling.omnibook.data.ThreadNode
import com.saerling.omnibook.ui.Actions
import com.saerling.omnibook.ui.AppState
import com.saerling.omnibook.ui.LocalPageNav
import com.saerling.omnibook.ui.Nav
import com.saerling.omnibook.ui.components.Avatar
import com.saerling.omnibook.ui.components.IconBtn
import com.saerling.omnibook.ui.components.PostCard
import com.saerling.omnibook.ui.components.ago
import com.saerling.omnibook.ui.components.tint
import com.saerling.omnibook.ui.components.fmt
import com.saerling.omnibook.ui.findPost
import com.saerling.omnibook.ui.isConnected
import com.saerling.omnibook.ui.theme.Ic
import com.saerling.omnibook.ui.theme.Nord
import com.saerling.omnibook.ui.theme.Ty
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Una publicación abierta: la tarjeta completa, sus comentarios en hilo y una caja para responder. */
@Composable
fun PostScreen(state: AppState, actions: Actions, nav: Nav, initial: Post, onBack: () -> Unit) {
    val post = state.findPost(initial.id) ?: initial
    val pages = LocalPageNav.current
    LaunchedEffect(initial.id) {
        actions.noteOpened(initial)
        actions.loadThread(initial)
    }
    var sort by remember { mutableStateOf(0) }
    var draft by remember(initial.id) { mutableStateOf("") }
    var replyTo by remember(initial.id) { mutableStateOf<Post?>(null) }
    var sheet by remember { mutableStateOf(false) }
    val open = remember(initial.id) { mutableStateMapOf<String, Boolean>() }
    val th = state.thread.takeIf { it.postId == initial.id }
    val nodes = th?.nodes.orEmpty().let { n -> if (sort == 0) n.sortedByDescending { it.post.likes + it.children.size * 2 } else n.sortedByDescending { it.post.createdAt } }
    val canReply = post.network.isApi && state.isConnected(post.network)
    val saved = post.id in state.settings.saved

    BackHandler(enabled = sheet) { sheet = false }

    Box(Modifier.fillMaxSize().background(Nord.Bg)) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 0.dp, bottom = if (canReply || post.network.isWeb) 120.dp else 40.dp),
        ) {
            item {
                Row(
                    Modifier.fillMaxWidth().statusBarsPadding().padding(start = 6.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconBtn(Ic.ChevronLeft, "Volver", onBack, iconSize = 22.dp)
                    Text("Publicación", style = Ty.title.copy(fontSize = 16.sp), modifier = Modifier.weight(1f))
                    NetChip(post)
                    IconBtn(Ic.External, "Abrir en ${post.network.label}", { actions.open(post) }, iconSize = 19.dp)
                }
            }
            item {
                PostCard(post, actions, saved, state.settings.blurSensitive, Modifier.padding(horizontal = 12.dp), detail = true, onReply = { nav.openCompose(replyTarget(it)) })
            }
            item {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(fullDate(post.createdAt) + " · desde " + post.network.label, style = Ty.meta, modifier = Modifier.weight(1f))
                    Row(
                        Modifier.height(36.dp).clip(RoundedCornerShape(18.dp)).background(if (saved) Nord.Slate else Nord.Surface)
                            .clickable(role = Role.Button) { sheet = true }.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(if (saved) Ic.BookmarkFilled else Ic.Bookmark, null, tint = if (saved) Nord.Frost else Nord.Snow3, modifier = Modifier.size(16.dp))
                        Text(if (saved) "Guardado" else "Guardar en…", style = Ty.label)
                    }
                }
            }
            item {
                Spacer(Modifier.fillMaxWidth().height(8.dp).background(Nord.Raised))
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Comentarios", style = Ty.title.copy(fontSize = 17.sp))
                    Text("  " + fmt(post.replies), style = Ty.count, modifier = Modifier.weight(1f))
                    Segmented(listOf("Destacados", "Recientes"), sort) { sort = it }
                }
            }
            when {
                th == null || (th.loading && nodes.isEmpty()) -> item {
                    Notice(if (post.network.isWeb) "Leyendo los comentarios desde ${post.network.label}…" else "Cargando comentarios…", null) {}
                }
                th.error != null && nodes.isEmpty() -> item {
                    Notice("No se pudieron cargar: ${th.error}", "Reintentar") { actions.loadThread(post, force = true) }
                }
                nodes.isEmpty() && post.network.isWeb -> item {
                    Notice(
                        if (state.isConnected(post.network)) "No llegaron comentarios desde ${post.network.label}." else "Inicia sesión en ${post.network.label} desde Redes para leer sus comentarios aquí.",
                        "Ver en ${post.network.label}",
                    ) { actions.open(post) }
                }
                nodes.isEmpty() -> item {
                    Notice(if (state.isConnected(post.network)) "Todavía no hay comentarios. Sé el primero." else "Conecta ${post.network.label} para ver los comentarios.", null) {}
                }
                else -> items(nodes, key = { it.post.id }) { node ->
                    CommentItem(
                        node = node,
                        expanded = open[node.post.id] ?: (node.children.size <= 2),
                        onToggle = { open[node.post.id] = !(open[node.post.id] ?: (node.children.size <= 2)) },
                        onLike = { actions.toggleLike(it) },
                        onReply = if (canReply) ({ replyTo = it }) else null,
                        onProfile = { pages.profile(it.author, it.network) },
                    )
                }
            }
        }

        if (post.network.isWeb) {
            Box(
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 16.dp)
                    .clip(RoundedCornerShape(27.dp)).background(Nord.Snow).clickable(role = Role.Button) { actions.open(post) }
                    .padding(horizontal = 22.dp).height(52.dp),
                contentAlignment = Alignment.Center,
            ) { Text("Comentar en ${post.network.label}", style = Ty.label.copy(color = Nord.Ink, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)) }
        }

        if (canReply) {
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Nord.Bg).navigationBarsPadding().imePadding()
                    .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 12.dp),
            ) {
                val target = replyTo
                if (target != null) {
                    Row(Modifier.fillMaxWidth().padding(start = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Respondiendo a ", style = Ty.small)
                        Text(target.author.name, style = Ty.small.copy(color = Nord.Frost, fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        IconBtn(Ic.Close, "Cancelar respuesta", { replyTo = null }, iconSize = 16.dp, tint = Nord.Muted)
                    }
                }
                val send = {
                    if (draft.isNotBlank()) {
                        val text = draft
                        actions.reply(target ?: post, text) { }
                        draft = ""
                        replyTo = null
                    }
                }
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 54.dp).clip(RoundedCornerShape(27.dp)).background(Nord.Raised)
                        .border(1.dp, Nord.Line, RoundedCornerShape(27.dp)).padding(start = 18.dp, end = 7.dp, top = 7.dp, bottom = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f)) {
                        if (draft.isEmpty()) Text(if (target != null) "Tu respuesta…" else "Responder a ${post.author.name}…", style = Ty.body.copy(color = Nord.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        BasicTextField(
                            draft,
                            { draft = it },
                            textStyle = Ty.body.copy(color = Nord.Snow),
                            cursorBrush = SolidColor(Nord.Frost),
                            maxLines = 5,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { send() }),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    val on = draft.isNotBlank()
                    Box(
                        Modifier.size(40.dp).clip(CircleShape).background(if (on) Nord.Frost else Nord.Slate)
                            .clickable(enabled = on, onClickLabel = "Enviar", role = Role.Button) { send() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Ic.ChevronUp, "Enviar", tint = if (on) Nord.Ink else Nord.Dim, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }

        SaveSheet(sheet, state, actions, post) { sheet = false }
    }
}

@Composable
private fun NetChip(post: Post) {
    Row(
        Modifier.clip(RoundedCornerShape(999.dp)).background(Nord.Surface).padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(post.network.tint))
        Text(post.network.label, style = Ty.meta.copy(color = Nord.Snow3))
    }
}

@Composable
fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.clip(RoundedCornerShape(12.dp)).background(Nord.Surface).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        options.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                Modifier.height(34.dp).clip(RoundedCornerShape(9.dp)).background(if (on) Nord.Slate else Color.Transparent)
                    .clickable(role = Role.Tab) { onSelect(i) }.padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, style = Ty.label.copy(color = if (on) Nord.Snow else Nord.Muted))
            }
        }
    }
}

@Composable
private fun Notice(text: String, action: String?, onAction: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 36.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text, style = Ty.body.copy(color = Nord.Muted), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        if (action != null) {
            Spacer(Modifier.height(14.dp))
            Box(
                Modifier.height(44.dp).clip(RoundedCornerShape(22.dp)).background(Nord.Snow).clickable(role = Role.Button, onClick = onAction).padding(horizontal = 18.dp),
                contentAlignment = Alignment.Center,
            ) { Text(action, style = Ty.label.copy(color = Nord.Ink, fontWeight = FontWeight.SemiBold)) }
        }
    }
}

@Composable
private fun CommentItem(
    node: ThreadNode,
    expanded: Boolean,
    onToggle: () -> Unit,
    onLike: (Post) -> Unit,
    onReply: ((Post) -> Unit)?,
    onProfile: (Post) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        Comment(node.post, 36, onLike, onReply, onProfile)
        val extra = node.post.replies - node.children.size
        if (node.children.isNotEmpty()) {
            Row(
                Modifier.padding(start = 48.dp).height(36.dp).clickable(role = Role.Button, onClick = onToggle),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.width(22.dp).height(1.dp).background(Nord.Dim))
                Spacer(Modifier.width(10.dp))
                val n = node.children.size
                Text(if (expanded) "Ocultar respuestas" else if (n == 1) "Ver 1 respuesta" else "Ver $n respuestas", style = Ty.label.copy(color = Nord.Frost))
            }
            if (expanded) Column(Modifier.padding(start = 48.dp)) {
                node.children.forEach { Comment(it, 28, onLike, onReply, onProfile) }
            }
        } else if (extra > 0) {
            Text("$extra ${if (extra == 1) "respuesta" else "respuestas"} más en ${node.post.network.label}", style = Ty.small, modifier = Modifier.padding(start = 48.dp, bottom = 6.dp))
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Nord.Hairline))
    }
}

@Composable
private fun Comment(p: Post, size: Int, onLike: (Post) -> Unit, onReply: ((Post) -> Unit)?, onProfile: (Post) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Avatar(p.author, size.dp, Modifier.clip(CircleShape).clickable(onClickLabel = "Ver perfil") { onProfile(p) })
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(p.author.name, style = Ty.name, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                Text(" · " + ago(p.createdAt), style = Ty.meta, maxLines = 1)
            }
            com.saerling.omnibook.ui.components.PostText(p, Ty.body.copy(color = Nord.Snow2), Modifier.padding(top = 3.dp))
            Row(Modifier.padding(top = 2.dp).padding(start = 0.dp), verticalAlignment = Alignment.CenterVertically) {
                val likeable = !p.id.startsWith("ytc:") && !p.id.startsWith("igc:") && !p.id.startsWith("ttc:")
                Row(
                    Modifier.height(40.dp).clip(RoundedCornerShape(10.dp)).clickable(enabled = likeable, role = Role.Button) { onLike(p) }.padding(end = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(if (p.liked) Ic.HeartFilled else Ic.Heart, "Me gusta", tint = if (p.liked) Nord.Red else Nord.Muted, modifier = Modifier.size(16.dp))
                    Text(fmt(p.likes), style = Ty.count.copy(color = if (p.liked) Nord.Red else Nord.Muted))
                }
                if (onReply != null) {
                    Box(Modifier.height(40.dp).clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button) { onReply(p) }.padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
                        Text("Responder", style = Ty.label.copy(color = Nord.Muted))
                    }
                }
            }
        }
    }
}

/** Hoja «Guardar en…»: elige colección, crea una nueva o quita de guardados. */
@Composable
fun SaveSheet(visible: Boolean, state: AppState, actions: Actions, post: Post, onClose: () -> Unit) {
    val current = state.settings.savedItems.firstOrNull { it.post.id == post.id }
    val saved = post.id in state.settings.saved
    var naming by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    AnimatedVisibility(visible, enter = fadeIn(), exit = fadeOut()) {
        Box(Modifier.fillMaxSize().background(Color(0x99050504)).clickable(onClickLabel = "Cerrar", onClick = onClose))
    }
    AnimatedVisibility(visible, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut(), modifier = Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(Nord.Surface)
                    .clickable(enabled = false) {}.navigationBarsPadding().imePadding().padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 18.dp),
            ) {
                Box(Modifier.align(Alignment.CenterHorizontally).width(40.dp).height(4.dp).clip(CircleShape).background(Nord.Dim))
                Row(Modifier.fillMaxWidth().padding(start = 4.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Guardar en…", style = Ty.title.copy(fontSize = 18.sp), modifier = Modifier.weight(1f))
                    Box(Modifier.height(44.dp).clickable(role = Role.Button, onClick = onClose).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
                        Text("Listo", style = Ty.label.copy(color = Nord.Frost, fontWeight = FontWeight.SemiBold, fontSize = 15.sp))
                    }
                }
                val rows = listOf<String?>(null) + state.settings.collections
                rows.forEach { col ->
                    val on = saved && current?.collection == col
                    val count = state.settings.savedItems.count { it.collection == col }
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 60.dp).clip(RoundedCornerShape(14.dp)).clickable(role = Role.RadioButton) { actions.saveTo(post, col) }.padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(Nord.Raised), contentAlignment = Alignment.Center) {
                            Icon(if (col == null) Ic.Bookmark else Ic.Layers, null, tint = Nord.Snow3, modifier = Modifier.size(19.dp))
                        }
                        Column(Modifier.weight(1f)) {
                            Text(col ?: "Guardados", style = Ty.title)
                            Text(if (col == null) "Sin colección · $count" else "$count guardados", style = Ty.small)
                        }
                        Box(
                            Modifier.size(24.dp).clip(CircleShape).background(if (on) Nord.Frost else Color.Transparent).border(1.5.dp, if (on) Nord.Frost else Nord.Dim, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) { if (on) Icon(Ic.Check, null, tint = Nord.Ink, modifier = Modifier.size(14.dp)) }
                    }
                }
                if (naming) {
                    Row(
                        Modifier.fillMaxWidth().padding(top = 8.dp).height(52.dp).clip(RoundedCornerShape(16.dp)).background(Nord.Raised).padding(start = 16.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.weight(1f)) {
                            if (name.isEmpty()) Text("Nombre de la colección", style = Ty.body.copy(color = Nord.Muted))
                            BasicTextField(name, { name = it }, singleLine = true, textStyle = Ty.body.copy(color = Nord.Snow), cursorBrush = SolidColor(Nord.Frost), modifier = Modifier.fillMaxWidth())
                        }
                        Box(
                            Modifier.height(40.dp).clip(RoundedCornerShape(12.dp)).background(Nord.Frost).clickable(role = Role.Button) {
                                val n = name.trim()
                                if (n.isNotEmpty()) {
                                    actions.addCollection(n)
                                    actions.saveTo(post, n)
                                }
                                name = ""
                                naming = false
                            }.padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center,
                        ) { Text("Crear", style = Ty.label.copy(color = Nord.Ink, fontWeight = FontWeight.SemiBold)) }
                    }
                } else {
                    Box(
                        Modifier.fillMaxWidth().padding(top = 8.dp).height(48.dp).clip(RoundedCornerShape(16.dp)).border(1.dp, Nord.Dim, RoundedCornerShape(16.dp))
                            .clickable(role = Role.Button) { naming = true },
                        contentAlignment = Alignment.Center,
                    ) { Text("+ Nueva colección", style = Ty.label) }
                }
                if (saved) {
                    Box(
                        Modifier.fillMaxWidth().padding(top = 6.dp).height(44.dp).clickable(role = Role.Button) { actions.toggleSave(post); onClose() },
                        contentAlignment = Alignment.Center,
                    ) { Text("Quitar de guardados", style = Ty.label.copy(color = Nord.Rose)) }
                }
            }
        }
    }
}

private fun fullDate(t: Long): String = SimpleDateFormat("HH:mm · d MMM yyyy", Locale("es")).format(Date(t))
