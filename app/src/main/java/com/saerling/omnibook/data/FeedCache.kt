package com.saerling.omnibook.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.io.File

/**
 * El último feed de cada red, guardado en el teléfono. Al abrir la app se muestra al instante
 * (como las apps oficiales) mientras llega lo nuevo por detrás.
 */
class FeedCache(context: Context) {
    private val file = File(context.filesDir, "feed.json")

    suspend fun load(): Map<Network, List<Post>> = withContext(Dispatchers.IO) {
        runCatching { if (file.exists()) decode(file.readText()) else emptyMap() }.getOrDefault(emptyMap())
    }

    /** Hace cuánto se guardó (muchísimo, si no hay nada). */
    fun ageMs(): Long = if (file.exists()) System.currentTimeMillis() - file.lastModified() else Long.MAX_VALUE

    suspend fun save(pools: Map<Network, List<Post>>) = withContext(Dispatchers.IO) {
        runCatching {
            val tmp = File(file.path + ".tmp")
            tmp.writeText(encode(pools))
            if (!tmp.renameTo(file)) {
                file.delete()
                tmp.renameTo(file)
            }
        }
        Unit
    }

    suspend fun clear() = withContext(Dispatchers.IO) { runCatching { file.delete() }; Unit }

    companion object {
        /** Lo suficiente para llenar la pantalla varias veces sin que el archivo crezca de más. */
        private const val PER_NETWORK = 60

        fun encode(pools: Map<Network, List<Post>>): String = buildJsonObject {
            put("v", 1)
            putJsonObject("p") {
                pools.forEach { (n, list) ->
                    putJsonArray(n.mono) { list.take(PER_NETWORK).forEach { add(post(it)) } }
                }
            }
        }.toString()

        fun decode(s: String): Map<Network, List<Post>> {
            val root = Json.parseToJsonElement(s).jsonObject
            if (root.int("v") != 1) return emptyMap()
            val p = root.obj("p") ?: return emptyMap()
            return p.mapNotNull { (k, v) ->
                val n = Network.fromMono(k) ?: return@mapNotNull null
                n to (v as? JsonArray)?.objs().orEmpty().mapNotNull { runCatching { post(it) }.getOrNull() }
            }.toMap()
        }

        private fun JsonObject.float(k: String): Float? = (this[k] as? JsonPrimitive)?.floatOrNull

        private fun picture(p: Picture): JsonObject = buildJsonObject {
            p.url?.let { put("u", it) }
            if (p.alt.isNotEmpty()) put("al", p.alt)
            put("as", p.aspect)
        }

        private fun picture(o: JsonObject?): Picture? =
            o?.let { Picture(url = it.str("u"), alt = it.str("al") ?: "", aspect = it.float("as") ?: 1f) }

        private fun author(a: Author): JsonObject = buildJsonObject {
            put("n", a.name); put("h", a.handle); put("c", a.avatarColor)
            a.avatarUrl?.let { put("a", it) }; a.did?.let { put("d", it) }
        }

        private fun author(o: JsonObject?): Author? =
            o?.let { Author(it.str("n") ?: "", it.str("h") ?: "", it.num("c") ?: 0xFF4A463F, it.str("a"), it.str("d")) }

        private fun media(m: Media): JsonObject = buildJsonObject {
            when (m) {
                is Media.Images -> {
                    put("k", "i")
                    putJsonArray("i") { m.items.forEach { add(picture(it)) } }
                }
                is Media.Video -> {
                    put("k", "v"); put("c", picture(m.cover))
                    m.playlist?.let { put("pl", it) }; m.duration?.let { put("du", it) }
                    put("ve", m.vertical); m.youtubeId?.let { put("yt", it) }
                }
                is Media.Link -> {
                    put("k", "l"); put("u", m.url); put("t", m.title); put("dm", m.domain)
                    m.cover?.let { put("c", picture(it)) }
                }
                is Media.Quote -> {
                    put("k", "q"); put("a", author(m.author)); put("t", m.text)
                }
            }
        }

        private fun media(o: JsonObject?): Media? = when (o?.str("k")) {
            "i" -> Media.Images(o.arr("i")?.objs().orEmpty().mapNotNull { picture(it) })
            "v" -> Media.Video(
                cover = picture(o.obj("c")) ?: Picture(),
                playlist = o.str("pl"),
                duration = o.str("du"),
                vertical = o.bool("ve") ?: true,
                youtubeId = o.str("yt"),
            )
            "l" -> Media.Link(o.str("u") ?: "", o.str("t") ?: "", o.str("dm") ?: "", picture(o.obj("c")))
            "q" -> author(o.obj("a"))?.let { Media.Quote(it, o.str("t") ?: "") }
            else -> null
        }

        private fun post(p: Post): JsonObject = buildJsonObject {
            put("id", p.id); put("n", p.network.mono); put("a", author(p.author)); put("t", p.text); put("at", p.createdAt)
            p.media?.let { put("m", media(it)) }
            put("r", p.replies); put("rp", p.reposts); put("l", p.likes)
            p.views?.let { put("vw", it) }
            if (p.liked) put("lk", true)
            if (p.reposted) put("rd", true)
            p.repostedBy?.let { put("rb", it) }
            if (p.isReply) put("ir", true)
            p.threadSize?.let { put("ts", it) }
            if (p.sensitive) put("se", true)
            if (!p.following) put("f", false)
            p.url?.let { put("u", it) }
            p.sound?.let { put("so", it) }
            p.title?.let { put("ti", it) }
            p.ref?.let { put("ru", it.uri); put("rc", it.cid); put("rru", it.rootUri); put("rrc", it.rootCid) }
            p.likeUri?.let { put("lu", it) }
            p.repostUri?.let { put("pu", it) }
            if (p.mine) put("mi", true)
            if (p.links.isNotEmpty()) {
                putJsonArray("ln") { p.links.forEach { addJsonArray { add(it.start); add(it.end); add(it.target) } } }
            }
        }

        private fun post(o: JsonObject): Post? {
            val ru = o.str("ru")
            return Post(
                id = o.str("id") ?: return null,
                network = Network.fromMono(o.str("n")) ?: return null,
                author = author(o.obj("a")) ?: return null,
                text = o.str("t") ?: "",
                createdAt = o.num("at") ?: 0L,
                media = media(o.obj("m")),
                replies = o.int("r") ?: 0,
                reposts = o.int("rp") ?: 0,
                likes = o.int("l") ?: 0,
                views = o.int("vw"),
                liked = o.bool("lk") == true,
                reposted = o.bool("rd") == true,
                repostedBy = o.str("rb"),
                isReply = o.bool("ir") == true,
                threadSize = o.int("ts"),
                sensitive = o.bool("se") == true,
                following = o.bool("f") ?: true,
                url = o.str("u"),
                sound = o.str("so"),
                title = o.str("ti"),
                ref = ru?.let { PostRef(it, o.str("rc") ?: "", o.str("rru") ?: it, o.str("rrc") ?: "") },
                likeUri = o.str("lu"),
                repostUri = o.str("pu"),
                mine = o.bool("mi") == true,
                links = o.arr("ln")?.mapNotNull { e ->
                    val a = e as? JsonArray ?: return@mapNotNull null
                    val s = (a.getOrNull(0) as? JsonPrimitive)?.content?.toIntOrNull() ?: return@mapNotNull null
                    val t = (a.getOrNull(1) as? JsonPrimitive)?.content?.toIntOrNull() ?: return@mapNotNull null
                    val g = (a.getOrNull(2) as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return@mapNotNull null
                    TextLink(s, t, g)
                }.orEmpty(),
            )
        }
    }
}
