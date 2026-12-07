package com.saerling.omnibook.data

import com.saerling.omnibook.data.demo.DemoData
import kotlinx.coroutines.delay
import java.util.concurrent.CopyOnWriteArrayList

class ImageData(val bytes: ByteArray, val mime: String, val alt: String = "", val uri: String? = null)

/** Lo que Omnibook necesita de cada red. Para añadir una red nueva basta con implementar esto. */
interface SocialSource {
    val network: Network
    val isDemo: Boolean
    suspend fun tabs(): List<FeedTab>
    suspend fun feed(tabId: String?): List<Post>
    suspend fun search(query: String): SearchResult
    suspend fun activity(): List<ActivityItem>
    suspend fun publish(text: String, images: List<ImageData>, replyTo: PostRef?): String
    suspend fun setLike(post: Post, like: Boolean): Post
    suspend fun setRepost(post: Post, repost: Boolean): Post
    suspend fun follow(did: String): Boolean
    suspend fun markSeen()
}

/**
 * Red en modo demostración: Instagram, Threads, X, TikTok y YouTube no dejan leer tu feed
 * desde apps externas, así que muestran contenido de ejemplo. Lo que publicas aquí se queda
 * en el celular y aparece en tus feeds.
 */
class DemoSource(override val network: Network, private val demo: DemoData) : SocialSource {
    override val isDemo = true
    private val local = CopyOnWriteArrayList<Post>()

    override suspend fun tabs(): List<FeedTab> = demo.tabs(network)

    override suspend fun feed(tabId: String?): List<Post> {
        delay(150)
        return demo.tabFeed(network, tabId, local.toList() + demo.posts(network))
    }

    override suspend fun search(query: String): SearchResult = demo.search(query, network)

    override suspend fun activity(): List<ActivityItem> = demo.activity(network)

    override suspend fun publish(text: String, images: List<ImageData>, replyTo: PostRef?): String {
        delay(400)
        val media = if (images.isEmpty()) null else Media.Images(
            images.map { Picture(url = it.uri, art = Art.LANDSCAPE, palette = DemoData.myPalette, aspect = 4f / 3f) },
        )
        val post = Post(
            id = "${network.mono}:local:${System.nanoTime()}",
            network = network,
            author = DemoData.me,
            text = text,
            createdAt = System.currentTimeMillis(),
            media = media,
            mine = true,
        )
        local.add(0, post)
        return post.id
    }

    override suspend fun setLike(post: Post, like: Boolean): Post = post.copy(liked = like)
    override suspend fun setRepost(post: Post, repost: Boolean): Post = post.copy(reposted = repost)
    override suspend fun follow(did: String): Boolean = true
    override suspend fun markSeen() {}
}
