package com.saerling.omnibook.data.bluesky

import com.saerling.omnibook.data.Author
import com.saerling.omnibook.data.arr
import com.saerling.omnibook.data.colorFor
import com.saerling.omnibook.data.int
import com.saerling.omnibook.data.obj
import com.saerling.omnibook.data.objs
import com.saerling.omnibook.data.str
import kotlinx.serialization.json.JsonObject

/** Una conversación de mensajes directos: con quién, el último mensaje y cuántos sin leer. */
data class Convo(
    val id: String,
    val with: Author,
    val lastText: String,
    val lastAt: Long,
    val lastMine: Boolean,
    val unread: Int,
)

data class ChatMessage(val id: String, val text: String, val mine: Boolean, val at: Long)

/** Una página de mensajes (del más nuevo al más viejo) y por dónde seguir hacia atrás. */
data class ChatPage(val messages: List<ChatMessage>, val cursor: String?)

/**
 * Mensajes directos de Bluesky (chat.bsky). Para usarlos, la contraseña de app tiene que tener
 * marcado «Permitir acceso a tus mensajes directos».
 */
class BlueskyChat(private val api: BlueskyClient) {
    private fun me(): String? = api.session?.did

    suspend fun convos(): List<Convo> =
        api.listConvos().arr("convos")?.objs().orEmpty().mapNotNull { convo(it) }.sortedByDescending { it.lastAt }

    suspend fun messages(convoId: String, cursor: String? = null): ChatPage {
        val o = api.getMessages(convoId, cursor)
        val me = me()
        val list = o.arr("messages")?.objs().orEmpty().mapNotNull { m ->
            // Los mensajes borrados llegan como «deletedMessageView», sin texto.
            val text = m.str("text") ?: return@mapNotNull null
            ChatMessage(
                id = m.str("id") ?: return@mapNotNull null,
                text = text,
                mine = m.obj("sender")?.str("did") == me,
                at = BlueskySource.parseTime(m.str("sentAt")),
            )
        }
        return ChatPage(list, o.str("cursor"))
    }

    suspend fun send(convoId: String, text: String): ChatMessage {
        val m = api.sendMessage(convoId, text)
        return ChatMessage(m.str("id") ?: "local:${System.nanoTime()}", m.str("text") ?: text, true, BlueskySource.parseTime(m.str("sentAt")))
    }

    suspend fun markRead(convoId: String) {
        runCatching { api.updateRead(convoId) }
    }

    /** La conversación con alguien (la crea si no existe). */
    suspend fun convoWith(did: String): Convo? = api.convoFor(did).obj("convo")?.let { convo(it) }

    private fun convo(c: JsonObject): Convo? {
        val id = c.str("id") ?: return null
        val me = me()
        val other = c.arr("members")?.objs().orEmpty().firstOrNull { it.str("did") != me } ?: return null
        val handle = other.str("handle") ?: ""
        val last = c.obj("lastMessage")
        return Convo(
            id = id,
            with = Author(
                name = other.str("displayName")?.takeIf { it.isNotBlank() } ?: handle,
                handle = "@$handle",
                avatarColor = colorFor(handle),
                avatarUrl = other.str("avatar"),
                did = other.str("did"),
            ),
            lastText = last?.str("text") ?: "",
            lastAt = last?.str("sentAt")?.let { BlueskySource.parseTime(it) } ?: 0L,
            lastMine = last?.obj("sender")?.str("did") == me,
            unread = c.int("unreadCount") ?: 0,
        )
    }
}
