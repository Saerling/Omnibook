package com.saerling.omnibook.data.youtube

import com.saerling.omnibook.data.Http
import com.saerling.omnibook.data.arr
import com.saerling.omnibook.data.obj
import com.saerling.omnibook.data.objs
import com.saerling.omnibook.data.str
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder

class YouTubeException(message: String, val code: Int = 0, val reason: String? = null) : Exception(message)

/** Un canal: nombre, @handle, foto y la lista donde quedan sus subidas. */
data class YtChannel(val id: String, val title: String, val handle: String?, val avatar: String?, val uploads: String?)

/**
 * Cliente mínimo de la YouTube Data API v3. Cada llamada gasta «cuota» del proyecto de Google
 * Cloud (10.000 unidades al día gratis): leer cuesta 1, buscar 100, dar me gusta o comentar 50.
 */
class YouTubeClient(private val auth: YouTubeAuth) {
    /** Con una clave de API se lee YouTube sin iniciar sesión (no hay suscripciones, me gusta ni comentarios). */
    @Volatile
    var apiKey: String? = null

    val keyOnly: Boolean get() = apiKey != null

    private val http = Http.client
    private val json = Json { ignoreUnknownKeys = true }

    private suspend fun call(
        method: String,
        path: String,
        query: List<Pair<String, String>>,
        body: JsonObject? = null,
    ): JsonObject = withContext(Dispatchers.IO) {
        val key = apiKey
        if (key != null) {
            if (method != "GET" || query.any { it.first == "mine" || it.first == "myRating" }) {
                throw YouTubeException("Con la clave de API solo se puede ver. Para esto, conecta YouTube con tu cuenta de Google.", 403, "keyOnly")
            }
            return@withContext raw(method, path, query + ("key" to key), body, null)
        }
        try {
            raw(method, path, query, body, auth.token())
        } catch (e: YouTubeException) {
            if (e.code == 401 && e.reason != YouTubeAuth.NEEDS_CONSENT) {
                auth.invalidate()
                raw(method, path, query, body, auth.token())
            } else {
                throw e
            }
        }
    }

    private fun raw(method: String, path: String, query: List<Pair<String, String>>, body: JsonObject?, token: String?): JsonObject {
        val url = buildString {
            append(BASE).append(path)
            if (query.isNotEmpty()) {
                append('?')
                append(query.joinToString("&") { (k, v) -> k + "=" + URLEncoder.encode(v, "UTF-8") })
            }
        }
        val rb = Request.Builder().url(url)
        if (token != null) rb.header("Authorization", "Bearer $token")
        when {
            method == "GET" -> rb.get()
            body != null -> rb.method(method, body.toString().toRequestBody(JSON_TYPE))
            // videos/rate va sin cuerpo.
            else -> rb.method(method, ByteArray(0).toRequestBody(null))
        }
        http.newCall(rb.build()).execute().use { r ->
            val text = r.body?.string().orEmpty()
            val o = runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull() ?: JsonObject(emptyMap())
            if (!r.isSuccessful) {
                val err = o.obj("error")
                val reason = err?.arr("errors")?.objs()?.firstOrNull()?.str("reason")
                throw YouTubeException(err?.str("message") ?: "YouTube respondió ${r.code}", r.code, reason)
            }
            return o
        }
    }

    /** Tu canal (para mostrar tu nombre y foto en Mezcla). */
    suspend fun myChannel(): YtChannel? =
        call("GET", "channels", listOf("part" to "snippet,contentDetails", "mine" to "true", "fields" to CHANNEL_FIELDS))
            .arr("items")?.objs()?.firstOrNull()?.let { channelOf(it) }

    /** Tus suscripciones (hasta 500 canales). */
    suspend fun subscriptions(): List<String> {
        val out = ArrayList<String>()
        var page: String? = null
        for (i in 0 until 10) {
            val q = mutableListOf("part" to "snippet", "mine" to "true", "maxResults" to "50", "fields" to "nextPageToken,items/snippet/resourceId/channelId")
            page?.let { q += "pageToken" to it }
            val o = call("GET", "subscriptions", q)
            o.arr("items")?.objs()?.forEach { item ->
                item.obj("snippet")?.obj("resourceId")?.str("channelId")?.let { out += it }
            }
            page = o.str("nextPageToken") ?: break
        }
        return out
    }

    /** @handle, foto y lista de subidas de varios canales (50 por llamada). */
    suspend fun channels(ids: List<String>): List<YtChannel> = ids.distinct().chunked(50).flatMap { chunk ->
        call("GET", "channels", listOf("part" to "snippet,contentDetails", "id" to chunk.joinToString(","), "maxResults" to "50", "fields" to CHANNEL_FIELDS))
            .arr("items")?.objs()?.map { channelOf(it) }.orEmpty()
    }

    /** Los últimos videos de una lista (la de subidas de un canal). */
    suspend fun playlistVideoIds(playlistId: String, max: Int): List<String> = playlistPage(playlistId, max, null).first

    /** Una página de la lista y el token de la siguiente (para seguir bajando por videos más viejos). */
    suspend fun playlistPage(playlistId: String, max: Int, pageToken: String?): Pair<List<String>, String?> {
        val q = mutableListOf("part" to "contentDetails", "playlistId" to playlistId, "maxResults" to "$max", "fields" to "nextPageToken,items/contentDetails/videoId")
        pageToken?.let { q += "pageToken" to it }
        val o = call("GET", "playlistItems", q)
        return o.arr("items")?.objs()?.mapNotNull { it.obj("contentDetails")?.str("videoId") }.orEmpty() to o.str("nextPageToken")
    }

    /** Título, duración, estadísticas y proporción (vertical u horizontal) de hasta 50 videos por llamada. */
    suspend fun videos(ids: List<String>): List<JsonObject> = ids.distinct().chunked(50).flatMap { chunk ->
        call(
            "GET",
            "videos",
            listOf(
                "part" to "snippet,contentDetails,statistics,player",
                "id" to chunk.joinToString(","),
                "maxHeight" to "1000",
                "maxWidth" to "1000",
                "fields" to VIDEO_FIELDS,
            ),
        ).arr("items")?.objs().orEmpty()
    }

    /** Cuáles de estos videos ya tienen tu me gusta. */
    suspend fun ratings(ids: List<String>): Map<String, String> = ids.distinct().chunked(50).flatMap { chunk ->
        call("GET", "videos/getRating", listOf("id" to chunk.joinToString(","), "fields" to "items(videoId,rating)"))
            .arr("items")?.objs()?.mapNotNull { o -> o.str("videoId")?.let { it to (o.str("rating") ?: "none") } }.orEmpty()
    }.toMap()

    /** Búsqueda de videos y canales (100 unidades por llamada). */
    suspend fun search(q: String): JsonObject =
        call("GET", "search", listOf("part" to "snippet", "q" to q, "type" to "video,channel", "maxResults" to "20"))

    /** Los videos más vistos ahora en un país (el feed cuando solo hay clave de API). */
    suspend fun popular(region: String = "CO"): List<String> =
        call("GET", "videos", listOf("part" to "id", "chart" to "mostPopular", "regionCode" to region, "maxResults" to "50", "fields" to "items/id"))
            .arr("items")?.objs()?.mapNotNull { it.str("id") }.orEmpty()

    suspend fun commentThreads(videoId: String): JsonObject =
        call("GET", "commentThreads", listOf("part" to "snippet,replies", "videoId" to videoId, "maxResults" to "40", "order" to "relevance", "textFormat" to "plainText"))

    suspend fun rate(videoId: String, like: Boolean) {
        call("POST", "videos/rate", listOf("id" to videoId, "rating" to if (like) "like" else "none"))
    }

    /** Comentario nuevo en un video. Devuelve el id del hilo. */
    suspend fun comment(videoId: String, text: String): String {
        val body = buildJsonObject {
            putJsonObject("snippet") {
                put("videoId", videoId)
                putJsonObject("topLevelComment") {
                    putJsonObject("snippet") { put("textOriginal", text) }
                }
            }
        }
        return call("POST", "commentThreads", listOf("part" to "snippet"), body).str("id") ?: ""
    }

    suspend fun subscribe(channelId: String) {
        val body = buildJsonObject {
            putJsonObject("snippet") {
                putJsonObject("resourceId") {
                    put("kind", "youtube#channel")
                    put("channelId", channelId)
                }
            }
        }
        try {
            call("POST", "subscriptions", listOf("part" to "snippet"), body)
        } catch (e: YouTubeException) {
            if (e.reason != "subscriptionDuplicate") throw e
        }
    }

    /** Quita el permiso en Google (al desconectar YouTube). */
    suspend fun revoke() = withContext(Dispatchers.IO) {
        val t = runCatching { auth.token() }.getOrNull() ?: return@withContext
        runCatching {
            val req = Request.Builder()
                .url("https://oauth2.googleapis.com/revoke")
                .post(FormBody.Builder().add("token", t).build())
                .build()
            http.newCall(req).execute().close()
        }
        auth.invalidate()
    }

    private fun channelOf(o: JsonObject): YtChannel {
        val sn = o.obj("snippet")
        return YtChannel(
            id = o.str("id") ?: "",
            title = sn?.str("title") ?: "",
            handle = sn?.str("customUrl")?.let { if (it.startsWith("@")) it else "@$it" },
            avatar = sn?.let { thumb(it) },
            uploads = o.obj("contentDetails")?.obj("relatedPlaylists")?.str("uploads"),
        )
    }

    companion object {
        private const val BASE = "https://www.googleapis.com/youtube/v3/"

        /**
         * Solo los campos que Omnibook usa: YouTube deja de mandar descripciones, etiquetas y
         * traducciones de cada video (la respuesta pesa una fracción; la cuota es la misma).
         */
        private const val VIDEO_FIELDS =
            "items(id,snippet(title,channelId,channelTitle,publishedAt,liveBroadcastContent,thumbnails)," +
                "contentDetails/duration,statistics(viewCount,likeCount,commentCount),player(embedWidth,embedHeight))"
        private const val CHANNEL_FIELDS = "items(id,snippet(title,customUrl,thumbnails),contentDetails/relatedPlaylists/uploads)"
        private val JSON_TYPE = "application/json; charset=utf-8".toMediaType()

        /** La mejor miniatura disponible de un snippet. */
        fun thumb(sn: JsonObject, sizes: List<String> = listOf("medium", "high", "default")): String? {
            val th = sn.obj("thumbnails") ?: return null
            return sizes.firstNotNullOfOrNull { th.obj(it)?.str("url") }
        }
    }
}
