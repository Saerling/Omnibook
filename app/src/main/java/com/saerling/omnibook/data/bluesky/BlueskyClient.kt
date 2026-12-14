package com.saerling.omnibook.data.bluesky

import com.saerling.omnibook.data.Http
import com.saerling.omnibook.data.BskySession
import com.saerling.omnibook.data.SessionStore
import com.saerling.omnibook.data.arr
import com.saerling.omnibook.data.obj
import com.saerling.omnibook.data.objs
import com.saerling.omnibook.data.str
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder
import java.time.Instant

class BlueskyException(message: String, val code: Int = 0, val error: String? = null) : Exception(message)

/**
 * Cliente mínimo del protocolo AT (la API abierta de Bluesky). Inicia sesión con una
 * contraseña de app, renueva el token solo y habla con el servidor (PDS) de la cuenta.
 */
class BlueskyClient(private val store: SessionStore) {
    private val http = Http.client
    private val json = Json { ignoreUnknownKeys = true }
    private val mutex = Mutex()

    @Volatile
    var session: BskySession? = null
        private set

    suspend fun restore(): BskySession? {
        if (session == null) session = store.load()
        return session
    }

    suspend fun login(identifier: String, password: String): BskySession = withContext(Dispatchers.IO) {
        val id = identifier.trim().removePrefix("@")
        val body = buildJsonObject {
            put("identifier", id)
            put("password", password.trim())
        }
        val o = raw(ENTRYWAY, "com.atproto.server.createSession", token = null, body = body, post = true)
        val bad = BlueskyException("Bluesky respondió algo inesperado. Intenta de nuevo.")
        val s = BskySession(
            did = o.str("did") ?: throw bad,
            handle = o.str("handle") ?: id,
            accessJwt = o.str("accessJwt") ?: throw bad,
            refreshJwt = o.str("refreshJwt") ?: throw bad,
            pds = pdsOf(o) ?: ENTRYWAY,
        )
        session = s
        store.save(s)
        s
    }

    suspend fun logout() {
        session = null
        store.save(null)
    }

    private fun pdsOf(o: JsonObject): String? =
        o.obj("didDoc")?.arr("service")?.objs()
            ?.firstOrNull { it.str("id")?.endsWith("atproto_pds") == true }
            ?.str("serviceEndpoint")?.trimEnd('/')

    private fun raw(
        base: String,
        nsid: String,
        token: String?,
        query: List<Pair<String, String>> = emptyList(),
        body: JsonObject? = null,
        bytes: ByteArray? = null,
        mime: String? = null,
        post: Boolean = false,
        proxy: String? = null,
    ): JsonObject {
        val url = buildString {
            append(base).append("/xrpc/").append(nsid)
            if (query.isNotEmpty()) {
                append('?')
                append(query.joinToString("&") { (k, v) -> k + "=" + URLEncoder.encode(v, "UTF-8") })
            }
        }
        val rb = Request.Builder().url(url)
        if (token != null) rb.header("Authorization", "Bearer $token")
        // Los mensajes directos los atiende el servicio de chat de Bluesky, a través de tu servidor.
        if (proxy != null) rb.header("atproto-proxy", proxy)
        when {
            bytes != null -> rb.post(bytes.toRequestBody((mime ?: "application/octet-stream").toMediaType()))
            body != null -> rb.post(body.toString().toRequestBody(JSON_TYPE))
            post -> rb.post(ByteArray(0).toRequestBody(null))
        }
        http.newCall(rb.build()).execute().use { r ->
            val text = r.body?.string().orEmpty()
            val o = runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull() ?: JsonObject(emptyMap())
            if (!r.isSuccessful) throw BlueskyException(o.str("message") ?: "Bluesky respondió ${r.code}", r.code, o.str("error"))
            return o
        }
    }

    private suspend fun call(
        nsid: String,
        query: List<Pair<String, String>> = emptyList(),
        body: JsonObject? = null,
        bytes: ByteArray? = null,
        mime: String? = null,
        post: Boolean = body != null || bytes != null,
        proxy: String? = null,
    ): JsonObject = withContext(Dispatchers.IO) {
        val s = session ?: throw BlueskyException("Conecta tu cuenta de Bluesky.", 401, NO_SESSION)
        try {
            raw(s.pds, nsid, s.accessJwt, query, body, bytes, mime, post, proxy)
        } catch (e: BlueskyException) {
            if (e.error == "ExpiredToken" || (e.code == 401 && e.error != NO_SESSION && e.error != "InvalidToken")) {
                val fresh = refresh(s)
                raw(fresh.pds, nsid, fresh.accessJwt, query, body, bytes, mime, post, proxy)
            } else {
                throw e
            }
        }
    }

    private suspend fun refresh(old: BskySession): BskySession = mutex.withLock {
        val cur = session ?: throw BlueskyException("Conecta tu cuenta de Bluesky.", 401, NO_SESSION)
        if (cur.accessJwt != old.accessJwt) return@withLock cur
        val o = try {
            raw(cur.pds, "com.atproto.server.refreshSession", cur.refreshJwt, post = true)
        } catch (e: BlueskyException) {
            if (e.code == 400 || e.code == 401) {
                session = null
                store.save(null)
            }
            throw BlueskyException("La sesión de Bluesky venció. Vuelve a conectarla.", 401, "ExpiredSession")
        }
        val fresh = cur.copy(
            accessJwt = o.str("accessJwt") ?: cur.accessJwt,
            refreshJwt = o.str("refreshJwt") ?: cur.refreshJwt,
            handle = o.str("handle") ?: cur.handle,
            pds = pdsOf(o) ?: cur.pds,
        )
        session = fresh
        store.save(fresh)
        fresh
    }

    private fun did(): String = session?.did ?: throw BlueskyException("Conecta tu cuenta de Bluesky.", 401, NO_SESSION)

    suspend fun profile(): JsonObject = call("app.bsky.actor.getProfile", listOf("actor" to did()))
    suspend fun postThread(uri: String): JsonObject = call("app.bsky.feed.getPostThread", listOf("uri" to uri, "depth" to "4", "parentHeight" to "0"))
    suspend fun profileOf(actor: String): JsonObject = call("app.bsky.actor.getProfile", listOf("actor" to actor))
    suspend fun authorFeed(actor: String): JsonObject = call("app.bsky.feed.getAuthorFeed", listOf("actor" to actor, "limit" to "30", "filter" to "posts_no_replies"))
    suspend fun timeline(cursor: String? = null): JsonObject =
        call("app.bsky.feed.getTimeline", listOf("limit" to "50") + listOfNotNull(cursor?.let { "cursor" to it }))
    suspend fun feed(uri: String, cursor: String? = null): JsonObject =
        call("app.bsky.feed.getFeed", listOf("feed" to uri, "limit" to "50") + listOfNotNull(cursor?.let { "cursor" to it }))
    suspend fun preferences(): JsonObject = call("app.bsky.actor.getPreferences")
    suspend fun feedGenerators(uris: List<String>): JsonObject = call("app.bsky.feed.getFeedGenerators", uris.map { "feeds" to it })
    suspend fun searchPosts(q: String): JsonObject = call("app.bsky.feed.searchPosts", listOf("q" to q, "limit" to "25"))
    suspend fun searchActors(q: String): JsonObject = call("app.bsky.actor.searchActors", listOf("q" to q, "limit" to "10"))
    suspend fun notifications(): JsonObject = call("app.bsky.notification.listNotifications", listOf("limit" to "50"))
    suspend fun posts(uris: List<String>): JsonObject = call("app.bsky.feed.getPosts", uris.map { "uris" to it })
    suspend fun resolveHandle(handle: String): JsonObject = call("com.atproto.identity.resolveHandle", listOf("handle" to handle))

    suspend fun updateSeen(): JsonObject =
        call("app.bsky.notification.updateSeen", body = buildJsonObject { put("seenAt", Instant.now().toString()) })

    suspend fun createRecord(collection: String, record: JsonObject): JsonObject =
        call("com.atproto.repo.createRecord", body = buildJsonObject {
            put("repo", did())
            put("collection", collection)
            put("record", record)
        })

    suspend fun deleteRecord(collection: String, rkey: String): JsonObject =
        call("com.atproto.repo.deleteRecord", body = buildJsonObject {
            put("repo", did())
            put("collection", collection)
            put("rkey", rkey)
        })

    // ---------- Mensajes directos (chat.bsky) ----------

    suspend fun listConvos(cursor: String? = null): JsonObject =
        call("chat.bsky.convo.listConvos", listOf("limit" to "50") + listOfNotNull(cursor?.let { "cursor" to it }), proxy = CHAT)

    suspend fun getMessages(convoId: String, cursor: String? = null): JsonObject =
        call("chat.bsky.convo.getMessages", listOf("convoId" to convoId, "limit" to "50") + listOfNotNull(cursor?.let { "cursor" to it }), proxy = CHAT)

    suspend fun sendMessage(convoId: String, text: String): JsonObject =
        call("chat.bsky.convo.sendMessage", body = buildJsonObject {
            put("convoId", convoId)
            put("message", buildJsonObject { put("text", text) })
        }, proxy = CHAT)

    suspend fun updateRead(convoId: String): JsonObject =
        call("chat.bsky.convo.updateRead", body = buildJsonObject { put("convoId", convoId) }, proxy = CHAT)

    suspend fun convoFor(did: String): JsonObject =
        call("chat.bsky.convo.getConvoForMembers", listOf("members" to did), proxy = CHAT)

    // ---------- Más de la app de Bluesky ----------

    suspend fun muteActor(did: String): JsonObject =
        call("app.bsky.graph.muteActor", body = buildJsonObject { put("actor", did) })

    suspend fun uploadBlob(bytes: ByteArray, mime: String): JsonObject =
        call("com.atproto.repo.uploadBlob", bytes = bytes, mime = mime)

    companion object {
        const val ENTRYWAY = "https://bsky.social"
        private const val CHAT = "did:web:api.bsky.chat#bsky_chat"
        private const val NO_SESSION = "NoSession"
        private val JSON_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
