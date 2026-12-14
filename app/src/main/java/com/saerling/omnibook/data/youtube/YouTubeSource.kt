package com.saerling.omnibook.data.youtube

import com.saerling.omnibook.data.ActivityItem
import com.saerling.omnibook.data.Author
import com.saerling.omnibook.data.FeedTab
import com.saerling.omnibook.data.ImageData
import com.saerling.omnibook.data.Media
import com.saerling.omnibook.data.Network
import com.saerling.omnibook.data.Person
import com.saerling.omnibook.data.Picture
import com.saerling.omnibook.data.Post
import com.saerling.omnibook.data.PostRef
import com.saerling.omnibook.data.SearchResult
import com.saerling.omnibook.data.SocialSource
import com.saerling.omnibook.data.ThreadNode
import com.saerling.omnibook.data.int
import com.saerling.omnibook.data.arr
import com.saerling.omnibook.data.bluesky.BlueskySource
import com.saerling.omnibook.data.colorFor
import com.saerling.omnibook.data.num
import com.saerling.omnibook.data.obj
import com.saerling.omnibook.data.objs
import com.saerling.omnibook.data.str
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.json.JsonObject
import java.util.Locale

/**
 * YouTube de verdad: los últimos videos de tus suscripciones, Shorts aparte, búsqueda,
 * me gusta, comentarios y suscribirte. Los videos se reproducen con el reproductor oficial.
 */
class YouTubeSource(private val api: YouTubeClient) : SocialSource {
    override val network: Network = Network.YOUTUBE
    override val expensiveSearch: Boolean = true
    override val canRepost: Boolean = false

    /** Tus suscripciones (se piden de nuevo cada 6 horas). */
    @Volatile
    private var subscribed: List<YtChannel> = emptyList()

    @Volatile
    private var subscribedIds: Set<String> = emptySet()

    @Volatile
    private var channelsAt = 0L

    /** Foto y @usuario de cualquier canal ya visto (suscrito o no). */
    @Volatile
    private var info: Map<String, YtChannel> = emptyMap()

    @Volatile
    private var cache: List<Post> = emptyList()

    @Volatile
    private var cacheAt = 0L

    /** Siguiente página de subidas de cada canal (para cargar videos más viejos al bajar). */
    private val pageTokens = java.util.concurrent.ConcurrentHashMap<String, String>()

    override fun clearCache() {
        pageTokens.clear()
        subscribed = emptyList()
        subscribedIds = emptySet()
        channelsAt = 0
        info = emptyMap()
        cache = emptyList()
        cacheAt = 0
    }

    override fun expire() {
        cacheAt = 0
    }

    override suspend fun tabs(): List<FeedTab> = listOf(
        FeedTab(SUBS, "Suscripciones"),
        FeedTab(SHORTS, "Shorts"),
        FeedTab(LONG, "Videos"),
    )

    override suspend fun feed(tabId: String?): List<Post> {
        val fresh = System.currentTimeMillis() - cacheAt < CACHE_MS
        val all = if (tabId != null && fresh && cache.isNotEmpty()) cache else load()
        return when (tabId) {
            SHORTS -> all.filter { it.video?.vertical == true }
            LONG -> all.filter { it.video?.vertical != true }
            else -> all
        }
    }

    /** Suscripciones (cada 6 horas) → últimas subidas de cada canal → detalles de los videos. */
    private suspend fun load(): List<Post> = coroutineScope {
        if (api.keyOnly) {
            val posts = postsFor(api.popular())
            cache = posts
            cacheAt = System.currentTimeMillis()
            return@coroutineScope posts
        }
        val subs = subscribedChannels().take(MAX_CHANNELS)
        val gate = Semaphore(8)
        pageTokens.clear()
        val ids = subs.mapNotNull { it.uploads }.map { playlist ->
            async { gate.withPermit { page(playlist, null) } }
        }.awaitAll().flatten()
        val posts = postsFor(ids)
        cache = posts
        cacheAt = System.currentTimeMillis()
        posts
    }

    private suspend fun page(playlist: String, token: String?): List<String> =
        runCatching { api.playlistPage(playlist, PER_CHANNEL, token) }.getOrNull()?.let { (ids, next) ->
            if (next != null) pageTokens[playlist] = next else pageTokens.remove(playlist)
            ids
        }.orEmpty()

    /** Los videos anteriores de tus suscripciones (los 3 siguientes de cada canal). */
    override suspend fun more(tabId: String?): List<Post> = coroutineScope {
        if (api.keyOnly || pageTokens.isEmpty()) return@coroutineScope emptyList()
        val gate = Semaphore(8)
        val ids = pageTokens.entries.toList().map { (playlist, token) ->
            async { gate.withPermit { page(playlist, token) } }
        }.awaitAll().flatten()
        val known = cache.mapTo(HashSet()) { it.id }
        val fresh = postsFor(ids).filter { it.id !in known }
        cache = (cache + fresh).sortedByDescending { it.createdAt }
        when (tabId) {
            SHORTS -> fresh.filter { it.video?.vertical == true }
            LONG -> fresh.filter { it.video?.vertical != true }
            else -> fresh
        }
    }

    private suspend fun subscribedChannels(): List<YtChannel> {
        if (channelsAt > 0 && System.currentTimeMillis() - channelsAt < CHANNELS_MS) return subscribed
        val ids = api.subscriptions()
        val list = api.channels(ids)
        subscribed = list
        subscribedIds = ids.toSet()
        info = info + list.associateBy { it.id }
        channelsAt = System.currentTimeMillis()
        return list
    }

    private suspend fun postsFor(ids: List<String>): List<Post> {
        if (ids.isEmpty()) return emptyList()
        val details = api.videos(ids)
        val ratings = runCatching { api.ratings(details.mapNotNull { it.str("id") }) }.getOrDefault(emptyMap())
        val missing = details.mapNotNull { it.obj("snippet")?.str("channelId") }.distinct().filter { it !in info }
        if (missing.isNotEmpty()) {
            runCatching { api.channels(missing) }.getOrNull()?.let { extra -> info = info + extra.associateBy { it.id } }
        }
        return details.mapNotNull { postOf(it, ratings) }.sortedByDescending { it.createdAt }
    }

    private fun postOf(v: JsonObject, ratings: Map<String, String>): Post? {
        val id = v.str("id") ?: return null
        val sn = v.obj("snippet") ?: return null
        if (sn.str("liveBroadcastContent") == "upcoming") return null
        val seconds = parseDuration(v.obj("contentDetails")?.str("duration"))
        val w = v.obj("player")?.num("embedWidth")
        val h = v.obj("player")?.num("embedHeight")
        val vertical = w != null && h != null && h > w
        val short = vertical && seconds in 1..180
        val st = v.obj("statistics")
        val channelId = sn.str("channelId") ?: ""
        val ch = info[channelId]
        val title = sn.str("title") ?: ""
        val cover = YouTubeClient.thumb(sn, listOf("maxres", "standard", "high", "medium", "default"))
        return Post(
            id = "yt:$id",
            network = Network.YOUTUBE,
            author = Author(
                name = sn.str("channelTitle") ?: ch?.title ?: "YouTube",
                handle = ch?.handle ?: "",
                avatarColor = colorFor(channelId),
                avatarUrl = ch?.avatar,
                did = channelId,
            ),
            text = title,
            title = if (short) null else title,
            createdAt = BlueskySource.parseTime(sn.str("publishedAt")),
            media = Media.Video(
                cover = Picture(url = cover, alt = title, aspect = if (short) 9f / 16f else 16f / 9f),
                duration = if (seconds > 0) clock(seconds) else null,
                vertical = short,
                youtubeId = id,
            ),
            replies = st?.num("commentCount")?.toInt() ?: 0,
            likes = st?.num("likeCount")?.coerceAtMost(Int.MAX_VALUE.toLong())?.toInt() ?: 0,
            views = st?.num("viewCount")?.coerceAtMost(Int.MAX_VALUE.toLong())?.toInt(),
            liked = ratings[id] == "like",
            following = channelId in subscribedIds,
            url = if (short) "https://www.youtube.com/shorts/$id" else "https://www.youtube.com/watch?v=$id",
            ref = PostRef(uri = "yt:$id", cid = "", rootUri = "yt:$id", rootCid = ""),
        )
    }

    override suspend fun search(query: String): SearchResult {
        val o = api.search(query)
        val items = o.arr("items")?.objs().orEmpty()
        val videoIds = items.mapNotNull { it.obj("id")?.str("videoId") }
        val people = items.mapNotNull { item ->
            val cid = item.obj("id")?.str("channelId") ?: return@mapNotNull null
            val sn = item.obj("snippet") ?: return@mapNotNull null
            Person(
                id = "yt:$cid",
                name = sn.str("title") ?: sn.str("channelTitle") ?: "",
                handle = info[cid]?.handle ?: "",
                avatarColor = colorFor(cid),
                avatarUrl = YouTubeClient.thumb(sn),
                networks = listOf(Network.YOUTUBE),
                note = sn.str("description")?.take(80) ?: "",
                url = "https://www.youtube.com/channel/$cid",
            )
        }
        return SearchResult(people = people, posts = postsFor(videoIds))
    }

    override suspend fun activity(): List<ActivityItem> = emptyList()

    /** En YouTube «publicar» solo existe como comentario en un video. */
    override suspend fun publish(text: String, images: List<ImageData>, replyTo: PostRef?): String {
        val videoId = replyTo?.uri?.removePrefix("yt:") ?: throw YouTubeException("En YouTube solo se puede comentar un video.")
        return api.comment(videoId, text)
    }

    override suspend fun setLike(post: Post, like: Boolean): Post {
        api.rate(post.id.removePrefix("yt:"), like)
        return post.copy(liked = like)
    }

    override suspend fun setRepost(post: Post, repost: Boolean): Post = throw YouTubeException("YouTube no tiene republicar.")

    override suspend fun follow(id: String): Boolean {
        api.subscribe(id)
        subscribedIds = subscribedIds + id
        // La próxima carga vuelve a pedir la lista de suscripciones (y trae los videos de este canal).
        channelsAt = 0
        cacheAt = 0
        return true
    }

    override suspend fun markSeen() {}

    override suspend fun thread(post: Post): List<ThreadNode> {
        val vid = post.video?.youtubeId ?: post.id.removePrefix("yt:")
        return api.commentThreads(vid).arr("items")?.objs().orEmpty().mapNotNull { t ->
            val sn = t.obj("snippet") ?: return@mapNotNull null
            val top = sn.obj("topLevelComment")?.let { comment(it, vid) } ?: return@mapNotNull null
            ThreadNode(
                top.copy(replies = sn.int("totalReplyCount") ?: 0),
                t.obj("replies")?.arr("comments")?.objs().orEmpty().mapNotNull { comment(it, vid) }.reversed(),
            )
        }
    }

    private fun comment(c: JsonObject, vid: String): Post? {
        val id = c.str("id") ?: return null
        val s = c.obj("snippet") ?: return null
        val name = s.str("authorDisplayName") ?: return null
        return Post(
            id = "ytc:$id",
            network = Network.YOUTUBE,
            author = Author(name.removePrefix("@"), name.takeIf { it.startsWith("@") } ?: "", colorFor(name), s.str("authorProfileImageUrl")),
            text = s.str("textDisplay") ?: s.str("textOriginal") ?: "",
            createdAt = BlueskySource.parseTime(s.str("publishedAt")),
            likes = s.int("likeCount") ?: 0,
            url = "https://www.youtube.com/watch?v=$vid&lc=$id",
            ref = PostRef(uri = "yt:$vid", cid = "", rootUri = "yt:$vid", rootCid = ""),
        )
    }

    companion object {
        const val SUBS = "subs"
        const val SHORTS = "shorts"
        const val LONG = "videos"
        private const val MAX_CHANNELS = 80
        private const val PER_CHANNEL = 3
        private const val CACHE_MS = 10 * 60_000L
        private const val CHANNELS_MS = 6 * 60 * 60_000L

        /** «PT1H2M3S» → segundos. */
        fun parseDuration(iso: String?): Int {
            if (iso.isNullOrBlank()) return 0
            val m = Regex("P(?:(\\d+)D)?T?(?:(\\d+)H)?(?:(\\d+)M)?(?:(\\d+)S)?").matchEntire(iso) ?: return 0
            val (d, h, min, s) = m.destructured
            return (d.toIntOrNull() ?: 0) * 86400 + (h.toIntOrNull() ?: 0) * 3600 + (min.toIntOrNull() ?: 0) * 60 + (s.toIntOrNull() ?: 0)
        }

        /** Segundos → «1:02:03» o «4:05». */
        fun clock(seconds: Int): String {
            val h = seconds / 3600
            val m = (seconds % 3600) / 60
            val s = seconds % 60
            return if (h > 0) "%d:%02d:%02d".format(Locale.ROOT, h, m, s) else "%d:%02d".format(Locale.ROOT, m, s)
        }
    }
}
