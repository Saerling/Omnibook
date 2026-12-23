package com.saerling.omnibook.data.web

import com.saerling.omnibook.data.ActivityItem
import com.saerling.omnibook.data.FeedTab
import com.saerling.omnibook.data.ImageData
import com.saerling.omnibook.data.Network
import com.saerling.omnibook.data.Post
import com.saerling.omnibook.data.PostRef
import com.saerling.omnibook.data.Author
import com.saerling.omnibook.data.ProfileInfo
import com.saerling.omnibook.data.ThreadNode
import com.saerling.omnibook.data.SearchResult
import com.saerling.omnibook.data.Person
import com.saerling.omnibook.data.Relevance
import com.saerling.omnibook.data.SocialSource

/**
 * Threads, Instagram, X o TikTok sin API: su feed se lee de su web (con tu sesión) y se muestra
 * en Omnibook como cualquier otra red. Dar me gusta, responder o seguir se hace en su web.
 */
class WebFeedSource(override val network: Network, private val harvester: Harvester, private val onRead: () -> Unit = {}) : SocialSource {
    override val canRepost: Boolean get() = false

    @Volatile
    private var cache: List<Post> = emptyList()

    private val searches = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, SearchResult>>()

    @Volatile
    private var cacheAt = 0L

    /** Cuándo se pidió «más» y no llegó nada nuevo. */
    @Volatile
    private var dryAt = 0L

    private val home: String = when (network) {
        Network.TIKTOK -> "https://www.tiktok.com/foryou"
        Network.INSTAGRAM -> "https://www.instagram.com/"
        Network.THREADS -> "https://www.threads.com/"
        else -> "https://x.com/home"
    }

    /** Lo guardado en el teléfono sirve de base para «cargar más» sin tener que releer la web. */
    fun seed(posts: List<Post>) {
        if (cache.isEmpty()) cache = posts
    }

    override fun clearCache() {
        cache = emptyList()
        cacheAt = 0
    }

    override fun expire() {
        cacheAt = 0
    }

    override suspend fun tabs(): List<FeedTab> =
        listOf(FeedTab(HOME, if (network == Network.TIKTOK || network == Network.X) "Para ti" else "Inicio"))

    override suspend fun feed(tabId: String?): List<Post> {
        if (tabId != null && cache.isNotEmpty() && System.currentTimeMillis() - cacheAt < CACHE_MS) return cache
        val posts = harvester.harvest(network, home)
        // Una lectura que no trajo nada (web lenta, app en segundo plano) no borra lo que ya tenías.
        if (posts.isEmpty() || (harvester.background && posts.size < cache.size)) return cache
        cache = posts
        if (!harvester.background) onRead()
        cacheAt = System.currentTimeMillis()
        dryAt = 0L
        return posts
    }

    /** Más del feed: la web se abre otra vez y baja más lejos. Solo vuelve lo que no tenías. */
    override suspend fun more(tabId: String?): List<Post> {
        val have = cache
        if (have.isEmpty()) return emptyList()
        // Si hace poco se bajó hasta el fondo y no había nada más, no se abre la web otra vez para nada.
        if (System.currentTimeMillis() - dryAt < DRY_MS) return emptyList()
        val got = harvester.harvest(network, home, want = have.size + 30, maxMs = 30_000, maxScrolls = 14)
        val known = have.mapTo(HashSet()) { it.id }
        val fresh = got.filter { it.id !in known }
        if (fresh.isNotEmpty()) cache = have + fresh else if (!harvester.background) dryAt = System.currentTimeMillis()
        return fresh
    }

    override val expensiveSearch: Boolean get() = true

    /** Busca en la web de la red (con tu sesión) y lee las publicaciones que devuelve. */
    override suspend fun search(query: String): SearchResult {
        val q = query.trim()
        if (q.isEmpty()) return SearchResult()
        val url = if (network == Network.INSTAGRAM) {
            val tag = q.filter { it.isLetterOrDigit() }.lowercase()
            if (tag.isEmpty()) return SearchResult()
            "https://www.instagram.com/explore/tags/$tag/"
        } else {
            network.searchUrl(q)
        }
        searches[q.lowercase()]?.let { (at, r) -> if (System.currentTimeMillis() - at < CACHE_MS) return r }
        val got = runCatching { harvester.harvest(network, url, want = 24, maxMs = 12_000) }.getOrDefault(emptyList())
        // Las webs devuelven también cosas «parecidas»: solo quedan las que de verdad contienen lo buscado.
        val words = Relevance.words(q)
        val posts = got.filter { Relevance.score(it, words) > 0 }
        val people = got.map { it.author }.distinctBy { it.key }
            .filter { a -> Relevance.matches(a.name + " " + a.handle, words) }
            .map { a -> Person(network.mono + ":" + a.key, a.name, a.handle, a.avatarColor, a.avatarUrl, listOf(network), "", null) }
        val r = SearchResult(people = people, posts = posts)
        searches[q.lowercase()] = System.currentTimeMillis() to r
        return r
    }
    override suspend fun activity(): List<ActivityItem> = emptyList()

    override suspend fun publish(text: String, images: List<ImageData>, replyTo: PostRef?): String =
        throw IllegalStateException("En ${network.label} se publica desde su editor.")

    override suspend fun setLike(post: Post, like: Boolean): Post =
        throw IllegalStateException("Dale me gusta desde la web de ${network.label}.")

    override suspend fun setRepost(post: Post, repost: Boolean): Post =
        throw IllegalStateException("${network.label} no deja republicar desde aquí.")

    /** Abre la publicación en su web, sin mostrarla, y lee las respuestas que carga. */
    override suspend fun thread(post: Post): List<ThreadNode> {
        val url = post.url ?: return emptyList()
        val got = harvester.harvest(network, url, want = 30, maxMs = 16_000, parse = { WebParsers.parse(network, it) + WebParsers.comments(network, it) })
        // En X y Threads la página trae también «más publicaciones» sueltas: solo quedan las respuestas.
        val replies = got.filter { it.id != post.id && it.createdAt >= post.createdAt - 60_000 && (it.isReply || network == Network.INSTAGRAM || network == Network.TIKTOK) }
            .filterNot { it.text == post.text && it.author.key == post.author.key }
        return replies.sortedByDescending { it.likes }.map { ThreadNode(it.copy(isReply = true)) }
    }

    /** Abre el perfil en su web y lee la bio, las cifras y sus publicaciones. */
    override suspend fun profile(author: Author): ProfileInfo? {
        val h = author.handle.removePrefix("@")
        if (h.isBlank()) return null
        val url = when (network) {
            Network.THREADS -> "https://www.threads.com/@$h"
            Network.INSTAGRAM -> "https://www.instagram.com/$h/"
            Network.TIKTOK -> "https://www.tiktok.com/@$h"
            else -> "https://x.com/$h"
        }
        var bits: WebParsers.ProfileBits? = null
        val posts = harvester.harvest(network, url, want = 18, maxMs = 16_000, onBody = { b -> if (bits == null) bits = WebParsers.profile(h, b) })
            .filter { it.author.key == author.key }
        val b = bits
        return ProfileInfo(
            author = author.copy(name = b?.name?.takeIf { it.isNotBlank() } ?: author.name, avatarUrl = author.avatarUrl ?: b?.avatar),
            bio = b?.bio.orEmpty(),
            followers = b?.followers,
            following = b?.following,
            postsCount = b?.posts,
            banner = b?.banner,
            posts = posts,
        )
    }

    override suspend fun follow(id: String): Boolean = false
    override suspend fun markSeen() {}

    companion object {
        const val HOME = "home"
        private const val CACHE_MS = 5 * 60_000L
        private const val DRY_MS = 3 * 60_000L
    }
}
