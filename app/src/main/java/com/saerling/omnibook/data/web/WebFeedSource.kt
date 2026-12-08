package com.saerling.omnibook.data.web

import com.saerling.omnibook.data.ActivityItem
import com.saerling.omnibook.data.FeedTab
import com.saerling.omnibook.data.ImageData
import com.saerling.omnibook.data.Network
import com.saerling.omnibook.data.Post
import com.saerling.omnibook.data.PostRef
import com.saerling.omnibook.data.SearchResult
import com.saerling.omnibook.data.SocialSource

/**
 * Threads, Instagram, X o TikTok sin API: su feed se lee de su web (con tu sesión) y se muestra
 * en Omnibook como cualquier otra red. Dar me gusta, responder o seguir se hace en su web.
 */
class WebFeedSource(override val network: Network, private val harvester: Harvester) : SocialSource {
    override val canRepost: Boolean get() = false

    @Volatile
    private var cache: List<Post> = emptyList()

    @Volatile
    private var cacheAt = 0L

    private val home: String = when (network) {
        Network.TIKTOK -> "https://www.tiktok.com/foryou"
        Network.INSTAGRAM -> "https://www.instagram.com/"
        Network.THREADS -> "https://www.threads.com/"
        else -> "https://x.com/home"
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
        if (posts.isNotEmpty()) {
            cache = posts
            cacheAt = System.currentTimeMillis()
        }
        return posts
    }

    override suspend fun search(query: String): SearchResult = SearchResult()
    override suspend fun activity(): List<ActivityItem> = emptyList()

    override suspend fun publish(text: String, images: List<ImageData>, replyTo: PostRef?): String =
        throw IllegalStateException("En ${network.label} se publica desde su editor.")

    override suspend fun setLike(post: Post, like: Boolean): Post =
        throw IllegalStateException("Dale me gusta desde la web de ${network.label}.")

    override suspend fun setRepost(post: Post, repost: Boolean): Post =
        throw IllegalStateException("${network.label} no deja republicar desde aquí.")

    override suspend fun follow(id: String): Boolean = false
    override suspend fun markSeen() {}

    companion object {
        const val HOME = "home"
        private const val CACHE_MS = 5 * 60_000L
    }
}
