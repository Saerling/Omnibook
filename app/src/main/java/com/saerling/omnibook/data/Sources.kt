package com.saerling.omnibook.data

class ImageData(val bytes: ByteArray, val mime: String, val alt: String = "", val uri: String? = null)

/**
 * Lo que Omnibook necesita de una red que entra por API (hoy Bluesky y YouTube).
 * Para sumar otra red con API abierta (Mastodon, por ejemplo) basta con implementar esto.
 */
interface SocialSource {
    val network: Network
    suspend fun tabs(): List<FeedTab>
    suspend fun feed(tabId: String?): List<Post>

    /**
     * Publicaciones más viejas que las ya cargadas en [tabId] (al llegar al final del feed, como
     * en la app de cada red). Vacío quiere decir que no hay más.
     */
    suspend fun more(tabId: String?): List<Post> = emptyList()
    suspend fun search(query: String): SearchResult
    suspend fun activity(): List<ActivityItem>

    /** Publica (o comenta, si [replyTo] apunta a una publicación de esta red). Devuelve el id creado. */
    suspend fun publish(text: String, images: List<ImageData>, replyTo: PostRef?): String
    suspend fun setLike(post: Post, like: Boolean): Post
    suspend fun setRepost(post: Post, repost: Boolean): Post

    /** Seguir (Bluesky) o suscribirse (YouTube). [id] es el DID o el id del canal. */
    suspend fun follow(id: String): Boolean
    suspend fun markSeen()

    /** Respuestas de una publicación (comentarios en YouTube). */
    suspend fun thread(post: Post): List<ThreadNode> = emptyList()

    /** Perfil de un autor de esta red. */
    suspend fun profile(author: Author): ProfileInfo? = null

    /** Olvida lo que tenga en caché (al cambiar de cuenta). */
    fun clearCache() {}

    /** Da por vieja la última carga: la próxima va a la red (al tirar hacia abajo para refrescar). */
    fun expire() {}

    /** Si la búsqueda gasta cuota (YouTube), se espera a que dejes de escribir un poco más. */
    val expensiveSearch: Boolean get() = false
    val canRepost: Boolean get() = true
}
