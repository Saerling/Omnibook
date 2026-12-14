package com.saerling.omnibook.data.bluesky

import com.saerling.omnibook.data.ActivityItem
import com.saerling.omnibook.data.ActivityKind
import com.saerling.omnibook.data.Author
import com.saerling.omnibook.data.FeedTab
import com.saerling.omnibook.data.ImageData
import com.saerling.omnibook.data.Media
import com.saerling.omnibook.data.Network
import com.saerling.omnibook.data.Person
import com.saerling.omnibook.data.Picture
import com.saerling.omnibook.data.Post
import com.saerling.omnibook.data.PostRef
import com.saerling.omnibook.data.ProfileInfo
import com.saerling.omnibook.data.ThreadNode
import com.saerling.omnibook.data.TextLink
import com.saerling.omnibook.data.SearchResult
import com.saerling.omnibook.data.SocialSource
import com.saerling.omnibook.data.arr
import com.saerling.omnibook.data.bool
import com.saerling.omnibook.data.colorFor
import com.saerling.omnibook.data.int
import com.saerling.omnibook.data.obj
import com.saerling.omnibook.data.objs
import com.saerling.omnibook.data.str
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.net.URI
import java.time.Instant
import java.time.OffsetDateTime

/** Bluesky de verdad: tu timeline, tus feeds fijados, búsqueda, notificaciones y publicar. */
class BlueskySource(private val api: BlueskyClient) : SocialSource {
    override val network: Network = Network.BLUESKY

    @Volatile
    private var tabsCache: List<FeedTab>? = null

    /** Dónde sigue cada feed al bajar (Bluesky lo llama «cursor»). */
    private val cursors = java.util.concurrent.ConcurrentHashMap<String, String>()

    override fun clearCache() {
        tabsCache = null
        cursors.clear()
    }

    override suspend fun tabs(): List<FeedTab> {
        tabsCache?.let { return it }
        val prefs = runCatching { api.preferences() }.getOrNull()
        val saved = prefs?.arr("preferences")?.objs()
            ?.firstOrNull { it.str("\$type") == "app.bsky.actor.defs#savedFeedsPrefV2" }
            ?.arr("items")?.objs().orEmpty()
        val pinned = saved.filter { it.bool("pinned") == true }
        val feedUris = pinned.filter { it.str("type") == "feed" }.mapNotNull { it.str("value") }
        val names: Map<String, String> = if (feedUris.isEmpty()) emptyMap() else runCatching {
            api.feedGenerators(feedUris).arr("feeds")?.objs()
                ?.associate { (it.str("uri") ?: "") to (it.str("displayName") ?: "Feed") }
        }.getOrNull().orEmpty()
        val tabs = ArrayList<FeedTab>()
        for (item in pinned) {
            when (item.str("type")) {
                "timeline" -> if (tabs.none { it.id == FOLLOWING }) tabs.add(FeedTab(FOLLOWING, "Siguiendo"))
                "feed" -> item.str("value")?.let { uri -> names[uri]?.let { tabs.add(FeedTab(uri, it)) } }
            }
        }
        if (tabs.none { it.id == FOLLOWING }) tabs.add(0, FeedTab(FOLLOWING, "Siguiendo"))
        if (tabs.size == 1) tabs.add(FeedTab(DISCOVER, "Descubrir"))
        tabsCache = tabs
        return tabs
    }

    override suspend fun feed(tabId: String?): List<Post> = page(tabId, null)

    override suspend fun more(tabId: String?): List<Post> {
        val key = tabId ?: FOLLOWING
        val c = cursors[key] ?: return emptyList()
        return page(tabId, c)
    }

    private suspend fun page(tabId: String?, cursor: String?): List<Post> {
        val following = tabId == null || tabId == FOLLOWING
        val key = tabId ?: FOLLOWING
        val o = if (following) api.timeline(cursor) else api.feed(tabId!!, cursor)
        val next = o.str("cursor")
        if (next != null && next != cursor) cursors[key] = next else cursors.remove(key)
        return o.arr("feed")?.objs()?.mapNotNull { feedItem(it, following) }.orEmpty()
    }

    private fun feedItem(o: JsonObject, following: Boolean): Post? {
        val post = o.obj("post") ?: return null
        val reason = o.obj("reason")
        val by = if (reason?.str("\$type")?.contains("reasonRepost") == true) {
            reason.obj("by")?.let { it.str("displayName")?.takeIf { n -> n.isNotBlank() } ?: it.str("handle") }
        } else {
            null
        }
        return postView(post)?.copy(repostedBy = by, following = following)
    }

    private fun author(a: JsonObject): Author {
        val handle = a.str("handle") ?: ""
        return Author(
            name = a.str("displayName")?.takeIf { it.isNotBlank() } ?: handle,
            handle = "@$handle",
            avatarColor = colorFor(handle),
            avatarUrl = a.str("avatar"),
            did = a.str("did"),
        )
    }

    fun postView(p: JsonObject): Post? {
        val uri = p.str("uri") ?: return null
        val cid = p.str("cid") ?: return null
        val a = p.obj("author") ?: return null
        val rec = p.obj("record") ?: JsonObject(emptyMap())
        val handle = a.str("handle") ?: ""
        val root = rec.obj("reply")?.obj("root")
        val labels = (p.arr("labels")?.objs().orEmpty() + rec.obj("labels")?.arr("values")?.objs().orEmpty())
            .mapNotNull { it.str("val") }
        val viewer = p.obj("viewer")
        return Post(
            id = "bs:$uri",
            network = Network.BLUESKY,
            author = author(a),
            text = rec.str("text") ?: "",
            createdAt = parseTime(rec.str("createdAt") ?: p.str("indexedAt")),
            media = embed(p.obj("embed")),
            replies = p.int("replyCount") ?: 0,
            reposts = (p.int("repostCount") ?: 0) + (p.int("quoteCount") ?: 0),
            likes = p.int("likeCount") ?: 0,
            liked = viewer?.str("like") != null,
            reposted = viewer?.str("repost") != null,
            likeUri = viewer?.str("like"),
            mine = a.str("did") != null && a.str("did") == api.session?.did,
            repostUri = viewer?.str("repost"),
            isReply = rec.obj("reply") != null,
            sensitive = labels.any { it in SENSITIVE },
            url = "https://bsky.app/profile/$handle/post/${uri.substringAfterLast('/')}",
            ref = PostRef(uri, cid, root?.str("uri") ?: uri, root?.str("cid") ?: cid),
            links = links(rec.str("text") ?: "", rec.arr("facets")?.objs().orEmpty()),
        )
    }

    /** Los «facets» de Bluesky vienen en bytes UTF-8: se pasan a posiciones de caracteres. */
    private fun links(text: String, facets: List<JsonObject>): List<TextLink> {
        if (facets.isEmpty()) return emptyList()
        val byteToChar = IntArray(text.toByteArray(Charsets.UTF_8).size + 1)
        var b = 0
        text.forEachIndexed { i, ch ->
            val n = ch.toString().toByteArray(Charsets.UTF_8).size.let { if (Character.isSurrogate(ch)) 2 else it }
            repeat(n) { k -> if (b + k < byteToChar.size) byteToChar[b + k] = i }
            b += n
        }
        if (b < byteToChar.size) byteToChar[b] = text.length
        return facets.mapNotNull { f ->
            val idx = f.obj("index") ?: return@mapNotNull null
            val bs = idx.int("byteStart") ?: return@mapNotNull null
            val be = idx.int("byteEnd") ?: return@mapNotNull null
            if (bs < 0 || be > byteToChar.size - 1 || bs >= be) return@mapNotNull null
            val feat = f.arr("features")?.objs()?.firstOrNull() ?: return@mapNotNull null
            val target = when {
                feat.str("uri") != null -> feat.str("uri")
                feat.str("did") != null -> "@" + feat.str("did")
                feat.str("tag") != null -> "#" + feat.str("tag")
                else -> null
            } ?: return@mapNotNull null
            TextLink(byteToChar[bs], if (be >= byteToChar.size - 1) text.length else byteToChar[be], target)
        }
    }

    private fun aspect(o: JsonObject?, fallback: Float): Float {
        val w = o?.int("width") ?: return fallback
        val h = o.int("height") ?: return fallback
        return if (w > 0 && h > 0) w.toFloat() / h else fallback
    }

    private fun embed(e: JsonObject?): Media? {
        if (e == null) return null
        return when (e.str("\$type")) {
            "app.bsky.embed.images#view" -> e.arr("images")?.objs()
                ?.map { img ->
                    Picture(
                        url = img.str("thumb") ?: img.str("fullsize"),
                        alt = img.str("alt") ?: "",
                        aspect = aspect(img.obj("aspectRatio"), 4f / 3f),
                    )
                }
                ?.takeIf { it.isNotEmpty() }
                ?.let { Media.Images(it) }
            "app.bsky.embed.video#view" -> {
                val ar = aspect(e.obj("aspectRatio"), 9f / 16f)
                Media.Video(cover = Picture(url = e.str("thumbnail"), aspect = ar), playlist = e.str("playlist"), vertical = ar < 1f)
            }
            "app.bsky.embed.external#view" -> e.obj("external")?.let { x ->
                val u = x.str("uri") ?: ""
                Media.Link(
                    url = u,
                    title = x.str("title")?.takeIf { it.isNotBlank() } ?: u,
                    domain = runCatching { URI(u).host?.removePrefix("www.") }.getOrNull() ?: "",
                    cover = x.str("thumb")?.let { Picture(url = it, aspect = 1.91f) },
                )
            }
            "app.bsky.embed.record#view" -> quote(e.obj("record"))
            "app.bsky.embed.recordWithMedia#view" -> embed(e.obj("media")) ?: quote(e.obj("record")?.obj("record"))
            else -> null
        }
    }

    private fun quote(r: JsonObject?): Media? {
        if (r == null || r.str("\$type") != "app.bsky.embed.record#viewRecord") return null
        val a = r.obj("author") ?: return null
        val text = r.obj("value")?.str("text") ?: return null
        return Media.Quote(author(a), text)
    }

    override suspend fun search(query: String): SearchResult = coroutineScope {
        val posts = async {
            runCatching { api.searchPosts(query).arr("posts")?.objs()?.mapNotNull { postView(it) } }.getOrNull().orEmpty()
        }
        val people = async {
            runCatching {
                api.searchActors(query).arr("actors")?.objs()?.map { a ->
                    val h = a.str("handle") ?: ""
                    Person(
                        id = "bs:" + (a.str("did") ?: h),
                        name = a.str("displayName")?.takeIf { it.isNotBlank() } ?: h,
                        handle = "@$h",
                        avatarColor = colorFor(h),
                        avatarUrl = a.str("avatar"),
                        networks = listOf(Network.BLUESKY),
                        note = a.str("description")?.lineSequence()?.firstOrNull()?.take(60)?.takeIf { it.isNotBlank() } ?: "en Bluesky",
                        url = "https://bsky.app/profile/$h",
                    )
                }
            }.getOrNull().orEmpty()
        }
        SearchResult(people.await(), posts.await())
    }

    override suspend fun activity(): List<ActivityItem> {
        val list = api.notifications().arr("notifications")?.objs().orEmpty()
        val subjects = list.mapNotNull { it.str("reasonSubject") }.filter { "app.bsky.feed.post" in it }.distinct().take(25)
        val texts: Map<String, String> = if (subjects.isEmpty()) emptyMap() else runCatching {
            api.posts(subjects).arr("posts")?.objs()?.associate { (it.str("uri") ?: "") to (it.obj("record")?.str("text") ?: "") }
        }.getOrNull().orEmpty()
        return list.mapNotNull { notification(it, texts) }
    }

    private fun notification(n: JsonObject, texts: Map<String, String>): ActivityItem? {
        val a = n.obj("author") ?: return null
        val who = author(a)
        val kind = when (n.str("reason")) {
            "like", "like-via-repost" -> ActivityKind.LIKE
            "repost", "repost-via-repost" -> ActivityKind.REPOST
            "follow" -> ActivityKind.FOLLOW
            "mention" -> ActivityKind.MENTION
            "reply" -> ActivityKind.REPLY
            "quote" -> ActivityKind.QUOTE
            else -> return null
        }
        val rec = n.obj("record")
        val subject = n.str("reasonSubject")?.let { texts[it] }?.takeIf { it.isNotBlank() }
        val uri = n.str("uri") ?: ""
        val cid = n.str("cid") ?: ""
        val root = rec?.obj("reply")?.obj("root")
        val canReply = kind == ActivityKind.REPLY || kind == ActivityKind.MENTION || kind == ActivityKind.QUOTE
        return ActivityItem(
            id = "bs:$uri",
            kind = kind,
            network = Network.BLUESKY,
            actors = listOf(who),
            actorCount = 1,
            who = who.name,
            action = actionText(kind, subject),
            quote = if (canReply) rec?.str("text") else null,
            subjectText = subject,
            createdAt = parseTime(n.str("indexedAt")),
            isNew = n.bool("isRead") == false,
            replyTo = if (canReply) PostRef(uri, cid, root?.str("uri") ?: uri, root?.str("cid") ?: cid) else null,
            followDid = if (kind == ActivityKind.FOLLOW) who.did else null,
            following = a.obj("viewer")?.str("following") != null,
        )
    }

    override suspend fun publish(text: String, images: List<ImageData>, replyTo: PostRef?): String = publish(text, images, replyTo, null)

    /** Borra una publicación tuya. */
    suspend fun delete(post: Post) {
        val uri = post.ref?.uri ?: post.id.removePrefix("bs:")
        api.deleteRecord("app.bsky.feed.post", uri.substringAfterLast('/'))
    }

    /** Silencia a alguien: deja de salir en tu feed y tus notificaciones (no se entera). */
    suspend fun mute(did: String) {
        api.muteActor(did)
    }

    /** Publica; con [quote], la primera parte cita esa publicación (como «Citar» en la app de Bluesky). */
    suspend fun publish(text: String, images: List<ImageData>, replyTo: PostRef?, quote: PostRef?): String {
        val chunks = RichText.split(text, network.charLimit)
        val blobs = images.take(4).map { img ->
            val blob = api.uploadBlob(img.bytes, img.mime).obj("blob") ?: throw BlueskyException("No se pudo subir la imagen.")
            blob to img.alt
        }
        var root: PostRef? = replyTo?.let { PostRef(it.rootUri, it.rootCid, it.rootUri, it.rootCid) }
        var parent: PostRef? = replyTo
        var first: String? = null
        for ((i, chunk) in chunks.withIndex()) {
            val facets = RichText.facets(chunk) { h -> runCatching { api.resolveHandle(h).str("did") }.getOrNull() }
            val r = root
            val pa = parent
            val record = buildJsonObject {
                put("\$type", "app.bsky.feed.post")
                put("text", chunk)
                put("createdAt", Instant.now().toString())
                putJsonArray("langs") { add("es") }
                if (facets.isNotEmpty()) put("facets", JsonArray(facets))
                val pics = if (i == 0 && blobs.isNotEmpty()) {
                    buildJsonObject {
                        put("\$type", "app.bsky.embed.images")
                        putJsonArray("images") {
                            blobs.forEach { (blob, alt) ->
                                addJsonObject {
                                    put("alt", alt)
                                    put("image", blob)
                                }
                            }
                        }
                    }
                } else {
                    null
                }
                val quoted = if (i == 0 && quote != null) {
                    buildJsonObject {
                        put("\$type", "app.bsky.embed.record")
                        putJsonObject("record") { put("uri", quote.uri); put("cid", quote.cid) }
                    }
                } else {
                    null
                }
                when {
                    pics != null && quoted != null -> putJsonObject("embed") {
                        put("\$type", "app.bsky.embed.recordWithMedia")
                        put("record", quoted)
                        put("media", pics)
                    }
                    quoted != null -> put("embed", quoted)
                    pics != null -> put("embed", pics)
                }
                if (r != null && pa != null) {
                    putJsonObject("reply") {
                        putJsonObject("root") { put("uri", r.uri); put("cid", r.cid) }
                        putJsonObject("parent") { put("uri", pa.uri); put("cid", pa.cid) }
                    }
                }
            }
            val res = api.createRecord("app.bsky.feed.post", record)
            val u = res.str("uri") ?: ""
            val c = res.str("cid") ?: ""
            val ref = PostRef(u, c, u, c)
            if (root == null) root = ref
            parent = ref
            if (first == null) first = u
        }
        return first ?: ""
    }

    private fun subject(type: String, ref: PostRef): JsonObject = buildJsonObject {
        put("\$type", type)
        putJsonObject("subject") {
            put("uri", ref.uri)
            put("cid", ref.cid)
        }
        put("createdAt", Instant.now().toString())
    }

    override suspend fun setLike(post: Post, like: Boolean): Post {
        val ref = post.ref ?: return post
        return if (like) {
            val r = api.createRecord(LIKE, subject(LIKE, ref))
            post.copy(liked = true, likeUri = r.str("uri"))
        } else {
            post.likeUri?.let { api.deleteRecord(LIKE, it.substringAfterLast('/')) }
            post.copy(liked = false, likeUri = null)
        }
    }

    override suspend fun setRepost(post: Post, repost: Boolean): Post {
        val ref = post.ref ?: return post
        return if (repost) {
            val r = api.createRecord(REPOST, subject(REPOST, ref))
            post.copy(reposted = true, repostUri = r.str("uri"))
        } else {
            post.repostUri?.let { api.deleteRecord(REPOST, it.substringAfterLast('/')) }
            post.copy(reposted = false, repostUri = null)
        }
    }

    override suspend fun follow(id: String): Boolean {
        val did = id
        api.createRecord("app.bsky.graph.follow", buildJsonObject {
            put("\$type", "app.bsky.graph.follow")
            put("subject", did)
            put("createdAt", Instant.now().toString())
        })
        return true
    }

    override suspend fun thread(post: Post): List<ThreadNode> {
        val uri = post.ref?.uri ?: return emptyList()
        val t = api.postThread(uri).obj("thread") ?: return emptyList()
        return t.arr("replies")?.objs().orEmpty().mapNotNull { r ->
            val p = r.obj("post")?.let { postView(it) } ?: return@mapNotNull null
            ThreadNode(p, r.arr("replies")?.objs().orEmpty().mapNotNull { c -> c.obj("post")?.let { postView(it) } })
        }
    }

    override suspend fun profile(author: Author): ProfileInfo? = coroutineScope {
        val actor = author.did ?: author.handle.removePrefix("@")
        val feed = async { runCatching { api.authorFeed(actor) }.getOrNull() }
        val p = api.profileOf(actor)
        ProfileInfo(
            author = author(p),
            bio = p.str("description") ?: "",
            followers = p.int("followersCount"),
            following = p.int("followsCount"),
            postsCount = p.int("postsCount"),
            banner = p.str("banner"),
            followed = p.obj("viewer")?.str("following") != null,
            posts = feed.await()?.arr("feed")?.objs().orEmpty().mapNotNull { feedItem(it, true) },
        )
    }

    override suspend fun markSeen() {
        api.updateSeen()
    }

    companion object {
        const val FOLLOWING = "following"
        const val DISCOVER = "at://did:plc:z72i7hdynmk6r22z27h6tvur/app.bsky.feed.generator/whats-hot"
        private const val LIKE = "app.bsky.feed.like"
        private const val REPOST = "app.bsky.feed.repost"
        private val SENSITIVE = setOf("porn", "sexual", "nudity", "graphic-media", "gore", "sexual-figurative")

        fun actionText(kind: ActivityKind, subject: String?): String = when (kind) {
            ActivityKind.REPLY -> "respondió a tu publicación"
            ActivityKind.MENTION -> "te mencionó"
            ActivityKind.QUOTE -> "citó tu publicación"
            ActivityKind.FOLLOW -> "empezó a seguirte"
            ActivityKind.LIKE -> "le gustó tu publicación" + (subject?.let { " «${it.take(40)}»" } ?: "")
            ActivityKind.REPOST -> "republicó tu publicación"
        }

        fun parseTime(s: String?): Long {
            if (s.isNullOrBlank()) return System.currentTimeMillis()
            return runCatching { Instant.parse(s).toEpochMilli() }.getOrNull()
                ?: runCatching { OffsetDateTime.parse(s).toInstant().toEpochMilli() }.getOrNull()
                ?: System.currentTimeMillis()
        }
    }
}
