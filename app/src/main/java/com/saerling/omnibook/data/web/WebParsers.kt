package com.saerling.omnibook.data.web

import com.saerling.omnibook.data.Author
import com.saerling.omnibook.data.Media
import com.saerling.omnibook.data.Network
import com.saerling.omnibook.data.Picture
import com.saerling.omnibook.data.Post
import com.saerling.omnibook.data.arr
import com.saerling.omnibook.data.bool
import com.saerling.omnibook.data.colorFor
import com.saerling.omnibook.data.num
import com.saerling.omnibook.data.obj
import com.saerling.omnibook.data.objs
import com.saerling.omnibook.data.str
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Convierte lo que cargan las webs de Threads, Instagram, X y TikTok (las mismas respuestas
 * que usa su página, con tu sesión) en publicaciones de Omnibook. Se busca por la forma de
 * los datos y no por la ruta exacta, así que aguanta que las webs reorganicen sus respuestas.
 */
object WebParsers {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun parse(n: Network, text: String): List<Post> {
        val body = text.trimStart().removePrefix("for (;;);")
        val roots = runCatching { listOf(json.parseToJsonElement(body)) }.getOrElse {
            // Algunas respuestas llegan como varias líneas JSON seguidas.
            body.lineSequence().mapNotNull { l -> l.trim().takeIf { it.startsWith("{") }?.let { runCatching { json.parseToJsonElement(it) }.getOrNull() } }.toList()
        }
        val out = ArrayList<Post>()
        for (root in roots) {
            when (n) {
                Network.X -> parseX(root, out)
                Network.INSTAGRAM -> parseInstagram(root, out)
                Network.THREADS -> parseThreads(root, out)
                Network.TIKTOK -> parseTikTok(root, out)
                else -> Unit
            }
        }
        return out.distinctBy { it.id }
    }

    private fun roots(text: String): List<JsonElement> {
        val body = text.trimStart().removePrefix("for (;;);")
        return runCatching { listOf(json.parseToJsonElement(body)) }.getOrElse {
            body.lineSequence().mapNotNull { l -> l.trim().takeIf { it.startsWith("{") }?.let { runCatching { json.parseToJsonElement(it) }.getOrNull() } }.toList()
        }
    }

    /**
     * Comentarios de Instagram y TikTok (llegan con otra forma que las publicaciones).
     * En Threads y X las respuestas son publicaciones normales y ya las lee [parse].
     */
    fun comments(n: Network, text: String): List<Post> {
        val out = ArrayList<Post>()
        for (root in roots(text)) walk(root) { o ->
            when (n) {
                Network.INSTAGRAM -> {
                    if (!o.present("comment_like_count") && !o.present("child_comment_count")) return@walk
                    val t = o.str("text") ?: return@walk
                    val u = o.obj("user")?.let { metaAuthor(it) } ?: return@walk
                    val id = o.str("pk") ?: o.str("id") ?: return@walk
                    out += Post(
                        id = "igc:$id", network = n, author = u, text = t,
                        createdAt = (o.num("created_at") ?: 0L) * 1000,
                        likes = o.num("comment_like_count")?.toInt() ?: 0,
                        replies = o.num("child_comment_count")?.toInt() ?: 0,
                        isReply = true,
                    )
                }
                Network.TIKTOK -> {
                    val cid = o.str("cid") ?: return@walk
                    val t = o.str("text") ?: return@walk
                    val u = o.obj("user") ?: return@walk
                    val unique = u.str("unique_id") ?: u.str("uniqueId") ?: return@walk
                    val avatar = u.obj("avatar_thumb")?.arr("url_list")?.firstOrNull()?.let { (it as? JsonPrimitive)?.content }
                    out += Post(
                        id = "ttc:$cid", network = n,
                        author = Author(u.str("nickname")?.takeIf { it.isNotBlank() } ?: unique, "@$unique", colorFor(unique), avatar),
                        text = t,
                        createdAt = (o.num("create_time") ?: 0L) * 1000,
                        likes = o.num("digg_count")?.toInt() ?: 0,
                        replies = o.num("reply_comment_total")?.toInt() ?: 0,
                        isReply = true,
                    )
                }
                else -> Unit
            }
        }
        return out.distinctBy { it.id }
    }

    /** Bio y cifras de un perfil cuya cuenta es [handle] (sin @), si vienen en esta respuesta. */
    fun profile(handle: String, text: String): ProfileBits? {
        val h = handle.removePrefix("@").lowercase()
        var found: ProfileBits? = null
        for (root in roots(text)) walk(root) { o ->
            if (found != null) return@walk
            for (c in listOfNotNull(o, o.obj("legacy"), o.obj("user"))) {
                val name = c.str("username") ?: c.str("screen_name") ?: c.str("uniqueId") ?: continue
                if (name.lowercase() != h) continue
                val stats = o.obj("stats") ?: o.obj("statsV2")
                fun n(vararg k: String): Int? = k.firstNotNullOfOrNull { (c.num(it) ?: stats?.num(it))?.coerceAtMost(Int.MAX_VALUE.toLong())?.toInt() }
                val followers = n("follower_count", "followers_count", "followerCount")
                val bio = c.str("biography") ?: c.str("description") ?: c.str("signature")
                if (followers == null && bio == null) continue
                found = ProfileBits(
                    name = c.str("full_name") ?: c.str("name") ?: c.str("nickname"),
                    bio = bio.orEmpty(),
                    followers = followers,
                    following = n("following_count", "friends_count", "followingCount"),
                    posts = n("media_count", "statuses_count", "videoCount"),
                    avatar = c.str("profile_pic_url_hd") ?: c.str("profile_pic_url") ?: c.str("profile_image_url_https")?.replace("_normal", "_400x400") ?: c.str("avatarLarger"),
                    banner = c.str("profile_banner_url"),
                )
                break
            }
        }
        return found
    }

    data class ProfileBits(val name: String?, val bio: String, val followers: Int?, val following: Int?, val posts: Int?, val avatar: String?, val banner: String?)

    /** Recorre todo el JSON y llama a [f] con cada objeto. */
    private fun walk(e: JsonElement, f: (JsonObject) -> Unit) {
        when (e) {
            is JsonObject -> {
                f(e)
                e.values.forEach { walk(it, f) }
            }
            is JsonArray -> e.forEach { walk(it, f) }
            else -> Unit
        }
    }

    private fun clock(seconds: Long): String {
        val s = seconds.coerceAtLeast(0)
        val h = s / 3600
        val m = (s % 3600) / 60
        val ss = s % 60
        return if (h > 0) "%d:%02d:%02d".format(Locale.ROOT, h, m, ss) else "%d:%02d".format(Locale.ROOT, m, ss)
    }

    private fun JsonObject.present(k: String): Boolean = this[k].let { it != null && it !is kotlinx.serialization.json.JsonNull }

    // ------------------------------------------------------------------ X

    private val X_DATE = DateTimeFormatter.ofPattern("EEE MMM dd HH:mm:ss Z yyyy", Locale.ENGLISH)

    private fun parseX(root: JsonElement, out: MutableList<Post>) {
        walk(root) { o ->
            if (o.str("itemType") != "TimelineTweet") return@walk
            val res = o.obj("tweet_results")?.obj("result") ?: return@walk
            tweet(res, sponsored = o.present("promotedMetadata"))?.let(out::add)
        }
    }

    private fun xUser(r: JsonObject): Author? {
        val u = r.obj("core")?.obj("user_results")?.obj("result") ?: return null
        val core = u.obj("core")
        val legacy = u.obj("legacy")
        val screen = core?.str("screen_name") ?: legacy?.str("screen_name") ?: return null
        return Author(
            name = core?.str("name") ?: legacy?.str("name") ?: screen,
            handle = "@$screen",
            avatarColor = colorFor(screen),
            avatarUrl = (u.obj("avatar")?.str("image_url") ?: legacy?.str("profile_image_url_https"))?.replace("_normal.", "_bigger."),
            did = u.str("rest_id"),
        )
    }

    internal fun tweet(r0: JsonObject, sponsored: Boolean = false): Post? {
        val r = if (r0.str("__typename") == "TweetWithVisibilityResults") r0.obj("tweet") ?: return null else r0
        val legacy = r.obj("legacy") ?: return null
        val id = r.str("rest_id") ?: legacy.str("id_str") ?: return null
        val author = xUser(r) ?: return null
        legacy.obj("retweeted_status_result")?.obj("result")?.let { inner ->
            val p = tweet(inner, sponsored) ?: return null
            return p.copy(repostedBy = author.name)
        }
        var text = r.obj("note_tweet")?.obj("note_tweet_results")?.obj("result")?.str("text") ?: legacy.str("full_text").orEmpty()
        legacy.obj("entities")?.arr("urls")?.objs()?.forEach { u ->
            val short = u.str("url") ?: return@forEach
            text = text.replace(short, u.str("expanded_url") ?: u.str("display_url") ?: short)
        }
        val mediaList = legacy.obj("extended_entities")?.arr("media")?.objs().orEmpty()
        mediaList.forEach { m -> m.str("url")?.let { text = text.replace(it, "") } }
        text = text.replace(Regex("^(@\\w+\\s+)+"), "").trim()

        val pics = mediaList.filter { it.str("type") == "photo" }.mapNotNull { m ->
            val url = m.str("media_url_https") ?: return@mapNotNull null
            val w = m.obj("original_info")?.num("width") ?: 1L
            val h = m.obj("original_info")?.num("height") ?: 1L
            Picture(url = "$url?name=medium", alt = m.str("ext_alt_text") ?: "Imagen", aspect = w.toFloat() / h.coerceAtLeast(1))
        }
        val video = mediaList.firstOrNull { it.str("type") == "video" || it.str("type") == "animated_gif" }?.let { m ->
            val info = m.obj("video_info")
            val mp4s = info?.arr("variants")?.objs().orEmpty().filter { it.str("content_type") == "video/mp4" }
            val best = mp4s.filter { (it.num("bitrate") ?: 0L) <= 2_500_000 }.maxByOrNull { it.num("bitrate") ?: 0L } ?: mp4s.minByOrNull { it.num("bitrate") ?: 0L }
            val w = m.obj("original_info")?.num("width") ?: 16L
            val h = m.obj("original_info")?.num("height") ?: 9L
            Media.Video(
                cover = Picture(url = m.str("media_url_https"), alt = "Video", aspect = w.toFloat() / h.coerceAtLeast(1)),
                playlist = best?.str("url"),
                duration = info?.num("duration_millis")?.let { clock(it / 1000) },
                vertical = h > w,
            )
        }
        val quote = r.obj("quoted_status_result")?.obj("result")?.let { tweet(it) }
        val media: Media? = when {
            video != null -> video
            pics.isNotEmpty() -> Media.Images(pics)
            quote != null -> Media.Quote(quote.author, quote.text)
            else -> null
        }
        val handle = author.handle.removePrefix("@")
        return Post(
            id = "x:$id",
            network = Network.X,
            author = author,
            text = text,
            createdAt = runCatching { ZonedDateTime.parse(legacy.str("created_at"), X_DATE).toInstant().toEpochMilli() }.getOrDefault(0L),
            media = media,
            replies = legacy.num("reply_count")?.toInt() ?: 0,
            reposts = ((legacy.num("retweet_count") ?: 0L) + (legacy.num("quote_count") ?: 0L)).toInt(),
            likes = legacy.num("favorite_count")?.toInt() ?: 0,
            views = r.obj("views")?.num("count")?.coerceAtMost(Int.MAX_VALUE.toLong())?.toInt(),
            liked = legacy.bool("favorited") == true,
            reposted = legacy.bool("retweeted") == true,
            isReply = legacy.present("in_reply_to_status_id_str"),
            sensitive = legacy.bool("possibly_sensitive") == true,
            sponsored = sponsored,
            url = "https://x.com/$handle/status/$id",
        )
    }

    // ------------------------------------------------- Instagram y Threads

    /** La mejor imagen para el teléfono (unos 1080 px). */
    private fun metaPicture(m: JsonObject, alt: String): Picture? {
        val cands = m.obj("image_versions2")?.arr("candidates")?.objs().orEmpty()
        val c = cands.filter { (it.num("width") ?: 0L) <= 1080 }.maxByOrNull { it.num("width") ?: 0L } ?: cands.firstOrNull() ?: return null
        val w = m.num("original_width") ?: c.num("width") ?: 1L
        val h = m.num("original_height") ?: c.num("height") ?: 1L
        return Picture(url = c.str("url"), alt = m.str("accessibility_caption") ?: alt, aspect = w.toFloat() / h.coerceAtLeast(1))
    }

    private fun metaMedia(m: JsonObject, alt: String, clips: Boolean): Media? {
        val type = m.num("media_type")?.toInt()
        return when {
            type == 8 -> {
                val items = m.arr("carousel_media")?.objs().orEmpty().mapNotNull { metaPicture(it, alt) }
                if (items.isEmpty()) null else Media.Images(items)
            }
            type == 2 || m.present("video_versions") && m.arr("video_versions")?.isNotEmpty() == true -> {
                val cover = metaPicture(m, alt) ?: Picture(alt = alt)
                val w = m.num("original_width") ?: 9L
                val h = m.num("original_height") ?: 16L
                Media.Video(
                    cover = cover,
                    playlist = m.arr("video_versions")?.objs()?.firstOrNull()?.str("url"),
                    duration = (m["video_duration"] as? JsonPrimitive)?.content?.toDoubleOrNull()?.let { clock(it.toLong()) },
                    vertical = clips || h > w,
                )
            }
            type == 1 -> metaPicture(m, alt)?.let { Media.Images(listOf(it)) }
            else -> null
        }
    }

    private fun metaAuthor(u: JsonObject): Author? {
        val username = u.str("username") ?: return null
        return Author(
            name = u.str("full_name")?.takeIf { it.isNotBlank() } ?: username,
            handle = "@$username",
            avatarColor = colorFor(username),
            avatarUrl = u.str("profile_pic_url"),
            did = u.str("pk") ?: u.str("id"),
        )
    }

    private fun parseInstagram(root: JsonElement, out: MutableList<Post>) {
        walk(root) { o ->
            val m = o.obj("media") ?: return@walk
            val code = m.str("code") ?: return@walk
            val author = m.obj("user")?.let { metaAuthor(it) } ?: return@walk
            val clips = m.str("product_type") == "clips"
            val text = m.obj("caption")?.str("text").orEmpty()
            out += Post(
                id = "ig:" + (m.str("pk") ?: m.str("id") ?: code),
                network = Network.INSTAGRAM,
                author = author,
                text = text,
                createdAt = (m.num("taken_at") ?: 0L) * 1000,
                media = metaMedia(m, text.take(80).ifBlank { "Publicación" }, clips),
                replies = m.num("comment_count")?.toInt()?.coerceAtLeast(0) ?: 0,
                likes = m.num("like_count")?.toInt()?.coerceAtLeast(0) ?: 0,
                views = m.num("play_count")?.toInt() ?: m.num("view_count")?.toInt(),
                liked = m.bool("has_liked") == true,
                sponsored = o.obj("ad") != null || m.present("ad_id"),
                url = if (clips) "https://www.instagram.com/reel/$code/" else "https://www.instagram.com/p/$code/",
            )
        }
    }

    private fun parseThreads(root: JsonElement, out: MutableList<Post>) {
        walk(root) { o ->
            val items = o.arr("thread_items") ?: return@walk
            items.objs().forEachIndexed { i, item ->
                val p = item.obj("post") ?: return@forEachIndexed
                val code = p.str("code") ?: return@forEachIndexed
                val author = p.obj("user")?.let { metaAuthor(it) } ?: return@forEachIndexed
                val info = p.obj("text_post_app_info")
                val text = p.obj("caption")?.str("text").orEmpty()
                val link = info?.obj("link_preview_attachment")?.let { l ->
                    val url = l.str("url") ?: return@let null
                    Media.Link(url, l.str("title") ?: url, l.str("display_url") ?: "", l.str("image_url")?.let { Picture(url = it, aspect = 1.91f) })
                }
                out += Post(
                    id = "th:" + (p.str("pk") ?: code),
                    network = Network.THREADS,
                    author = author,
                    text = text,
                    createdAt = (p.num("taken_at") ?: 0L) * 1000,
                    media = metaMedia(p, text.take(80).ifBlank { "Publicación" }, clips = false) ?: link,
                    replies = info?.num("direct_reply_count")?.toInt() ?: 0,
                    reposts = ((info?.num("repost_count") ?: 0L) + (info?.num("quote_count") ?: 0L)).toInt(),
                    likes = p.num("like_count")?.toInt()?.coerceAtLeast(0) ?: 0,
                    liked = p.bool("has_liked") == true,
                    isReply = i > 0 || info?.present("reply_to_author") == true,
                    url = "https://www.threads.com/${author.handle}/post/$code",
                )
            }
        }
    }

    // --------------------------------------------------------------- TikTok

    private fun parseTikTok(root: JsonElement, out: MutableList<Post>) {
        walk(root) { o ->
            val id = o.str("id") ?: return@walk
            val a = o.obj("author") ?: return@walk
            val unique = a.str("uniqueId") ?: return@walk
            val v = o.obj("video") ?: return@walk
            val stats = o.obj("statsV2") ?: o.obj("stats")
            val desc = o.str("desc").orEmpty()
            val images = o.obj("imagePost")?.arr("images")?.objs().orEmpty().mapNotNull { img ->
                val url = img.obj("imageURL")?.arr("urlList")?.firstOrNull()?.let { (it as? JsonPrimitive)?.content } ?: return@mapNotNull null
                val w = img.num("imageWidth") ?: 3L
                val h = img.num("imageHeight") ?: 4L
                Picture(url = url, alt = desc.take(80), aspect = w.toFloat() / h.coerceAtLeast(1))
            }
            val w = v.num("width") ?: 9L
            val h = v.num("height") ?: 16L
            val play = v.str("playAddr")?.takeIf { it.isNotBlank() }
                ?: v.arr("bitrateInfo")?.objs()?.firstOrNull()?.obj("PlayAddr")?.arr("UrlList")?.firstOrNull()?.let { (it as? JsonPrimitive)?.content }
            val media: Media = if (images.isNotEmpty()) {
                Media.Images(images)
            } else {
                Media.Video(
                    cover = Picture(url = v.str("cover") ?: v.str("originCover"), alt = desc.take(80).ifBlank { "Video" }, aspect = w.toFloat() / h.coerceAtLeast(1)),
                    playlist = play,
                    duration = v.num("duration")?.let { clock(it) },
                    vertical = h >= w,
                )
            }
            out += Post(
                id = "tt:$id",
                network = Network.TIKTOK,
                author = Author(
                    name = a.str("nickname")?.takeIf { it.isNotBlank() } ?: unique,
                    handle = "@$unique",
                    avatarColor = colorFor(unique),
                    avatarUrl = a.str("avatarThumb") ?: a.str("avatarMedium"),
                    did = a.str("id"),
                ),
                text = desc,
                createdAt = (o.num("createTime") ?: 0L) * 1000,
                media = media,
                replies = stats?.num("commentCount")?.toInt() ?: 0,
                reposts = stats?.num("shareCount")?.toInt() ?: 0,
                likes = stats?.num("diggCount")?.toInt() ?: 0,
                views = stats?.num("playCount")?.coerceAtMost(Int.MAX_VALUE.toLong())?.toInt(),
                sponsored = o.bool("isAd") == true,
                sound = o.obj("music")?.str("title")?.let { t -> listOfNotNull(t, o.obj("music")?.str("authorName")).joinToString(" · ") },
                following = false,
                url = "https://www.tiktok.com/@$unique/video/$id",
            )
        }
    }
}
