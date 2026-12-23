package com.saerling.omnibook.ui.screens

import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.saerling.omnibook.ui.components.Refreshable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.saerling.omnibook.data.Author
import com.saerling.omnibook.data.Network
import com.saerling.omnibook.ui.Actions
import com.saerling.omnibook.ui.AppState
import com.saerling.omnibook.ui.LocalPageNav
import com.saerling.omnibook.ui.components.Avatar
import com.saerling.omnibook.ui.components.IconBtn
import com.saerling.omnibook.ui.components.ScreenHeader
import com.saerling.omnibook.ui.components.TitleText
import com.saerling.omnibook.ui.components.ago
import com.saerling.omnibook.ui.isConnected
import com.saerling.omnibook.ui.theme.Ic
import com.saerling.omnibook.ui.theme.Nord
import com.saerling.omnibook.ui.theme.Ty
import kotlinx.coroutines.delay

/** Tus conversaciones de Bluesky, la más reciente arriba. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun InboxScreen(state: AppState, actions: Actions, onBack: () -> Unit) {
    val pages = LocalPageNav.current
    LaunchedEffect(Unit) { actions.loadInbox() }
    val inbox = state.inbox
    val unread = inbox.convos.sumOf { it.unread }
    Column(Modifier.fillMaxSize().background(Nord.Bg)) {
        ScreenHeader(
            subtitle = if (unread > 0) "$unread sin leer en Bluesky" else "mensajes directos de Bluesky",
            title = { TitleText("Mensajes") },
            onBack = onBack,
        )
        Refreshable(refreshing = inbox.loading, onRefresh = { actions.loadInbox() }, modifier = Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 8.dp, bottom = 120.dp)) {
                if (!state.isConnected(Network.BLUESKY)) {
                    item { Note("Conecta Bluesky en Mezcla para ver tus mensajes aquí.") }
                }
                inbox.error?.let { item(key = "error") { Note(it) } }
                if (inbox.convos.isEmpty() && !inbox.loading && inbox.error == null && state.isConnected(Network.BLUESKY)) {
                    item(key = "vacio") { Note("Todavía no tienes conversaciones. Abre un perfil o los tres puntos de una publicación y toca «Enviar mensaje».") }
                }
                // Las demás redes no dejan leer sus mensajes desde otras apps: se abren en su web, aquí mismo.
                val webs = WebInbox.filter { (n, _) -> state.isConnected(n) }
                if (webs.isNotEmpty()) {
                    item(key = "webs") {
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            webs.forEach { (n, url) ->
                                Row(
                                    Modifier.minimumInteractiveComponentSize().heightIn(min = 38.dp).clip(RoundedCornerShape(19.dp)).background(Nord.Surface)
                                        .clickable(role = Role.Button) { actions.openWebAt(n, url) }.padding(horizontal = 14.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) { Text("Mensajes de ${n.label}", style = Ty.label) }
                            }
                        }
                    }
                }
                items(inbox.convos, key = { it.id }) { c ->
                    Row(
                        Modifier.fillMaxWidth().clickable(role = Role.Button) { pages.chat(c.with, c.id) }.padding(horizontal = 18.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Avatar(c.with, 48.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(c.with.name, style = Ty.name, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                if (c.lastAt > 0) Text("  · ${ago(c.lastAt)}", style = Ty.meta, maxLines = 1)
                            }
                            val preview = (if (c.lastMine) "Tú: " else "") + c.lastText
                            Text(
                                preview.ifBlank { c.with.handle },
                                style = if (c.unread > 0) Ty.bodySmall.copy(color = Nord.Snow) else Ty.small,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (c.unread > 0) {
                            Spacer(Modifier.width(10.dp))
                            Box(Modifier.size(22.dp).clip(CircleShape).background(Nord.Frost), contentAlignment = Alignment.Center) {
                                Text("${c.unread.coerceAtMost(99)}", style = Ty.count.copy(color = Nord.Ink))
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Una conversación: burbujas (las tuyas a la derecha) y la caja para escribir. */
@Composable
fun ChatScreen(state: AppState, actions: Actions, with: Author, convoId: String?, onBack: () -> Unit) {
    val pages = LocalPageNav.current
    LaunchedEffect(with.did, convoId) { actions.openChat(with, convoId) }
    val chat = state.chat.takeIf { it.with?.did == with.did }
    // Mientras la conversación está en pantalla, lo nuevo llega solo (cada 5 segundos).
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(chat?.convoId) {
        if (chat?.convoId == null) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                delay(5_000)
                actions.refreshChat()
            }
        }
    }
    val list = rememberLazyListState()
    EndReached(list, chat?.convoId) { actions.loadOlderChat() }
    var draft by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize().background(Nord.Bg).imePadding()) {
        ScreenHeader(
            subtitle = with.handle,
            title = { Text(with.name, style = Ty.wordmark.copy(fontSize = ChatTitle), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            onBack = onBack,
            actions = { IconBtn(Ic.User, "Ver perfil", { pages.profile(with, Network.BLUESKY) }, iconSize = 21.dp) },
        )
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            state = list,
            reverseLayout = true,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val msgs = chat?.messages.orEmpty()
            items(msgs, key = { it.id }) { m ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = if (m.mine) Arrangement.End else Arrangement.Start) {
                    Column(
                        Modifier.widthIn(max = 290.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (m.mine) Nord.Snow else Nord.Surface)
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                    ) {
                        Text(m.text, style = Ty.body.copy(color = if (m.mine) Nord.Ink else Nord.Snow))
                        Text(ago(m.at), style = Ty.metaSmall.copy(color = if (m.mine) Nord.Ink.copy(alpha = 0.55f) else Nord.Muted))
                    }
                }
            }
            when {
                chat == null || chat.loading -> item(key = "cargando") { Note("Abriendo la conversación…") }
                chat.error != null -> item(key = "error") { Note(chat.error ?: "") }
                msgs.isEmpty() -> item(key = "vacio") { Note("Escríbele a ${with.name}.") }
                chat.loadingOlder -> item(key = "antes") { Note("Cargando mensajes anteriores…") }
            }
        }
        val send = {
            if (draft.isNotBlank() && chat?.convoId != null) {
                actions.sendChat(draft)
                draft = ""
            }
        }
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 10.dp)
                .heightIn(min = 54.dp).clip(RoundedCornerShape(27.dp)).background(Nord.Raised)
                .border(1.dp, Nord.Line, RoundedCornerShape(27.dp)).padding(start = 18.dp, end = 7.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f)) {
                if (draft.isEmpty()) Text("Mensaje para ${with.name}…", style = Ty.body.copy(color = Nord.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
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
            val on = draft.isNotBlank() && chat?.convoId != null && chat?.sending != true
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

private val WebInbox = listOf(
    Network.X to "https://x.com/messages",
    Network.INSTAGRAM to "https://www.instagram.com/direct/inbox/",
    Network.TIKTOK to "https://www.tiktok.com/messages",
)

private val ChatTitle = androidx.compose.ui.unit.TextUnit(26f, androidx.compose.ui.unit.TextUnitType.Sp)

@Composable
private fun Note(text: String) {
    Text(text, style = Ty.small, modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 14.dp))
}
