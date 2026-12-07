package com.saerling.omnibook.data

/**
 * Las redes que reúne Omnibook. Los colores salen de la paleta Nord y el monograma
 * (th, ig, x…) reemplaza al logo de cada red, así nunca se distinguen solo por color.
 */
enum class Network(
    val mono: String,
    val label: String,
    val color: Long,
    val onColor: Long,
    val charLimit: Int,
    val videoOnly: Boolean,
    val needsMedia: Boolean,
    val appPackage: String,
    val web: String,
    val videoLabel: String,
    val defaultWeight: Int,
    val demoUnread: Int,
    val demoTabs: List<String>,
) {
    THREADS("th", "Threads", 0xFFECEFF4, 0xFF242933, 500, false, false, "com.instagram.barcelona", "https://www.threads.com", "Threads", 22, 24, listOf("Para ti", "Siguiendo", "Diseño", "Tecnología")),
    INSTAGRAM("ig", "Instagram", 0xFFB48EAD, 0xFF242933, 2200, false, true, "com.instagram.android", "https://www.instagram.com", "Reels · Instagram", 20, 31, listOf("Inicio", "Siguiendo", "Favoritos", "Reels")),
    X("x", "X", 0xFF5B677F, 0xFFECEFF4, 280, false, false, "com.twitter.android", "https://x.com", "X", 18, 18, listOf("Para ti", "Siguiendo", "Lista · Dev", "Lista · Bogotá")),
    BLUESKY("bs", "Bluesky", 0xFF88C0D0, 0xFF242933, 300, false, false, "xyz.blueskyweb.app", "https://bsky.app", "Bluesky", 16, 12, listOf("Siguiendo", "Descubrir", "Ciencia", "Developers", "Arte")),
    TIKTOK("tt", "TikTok", 0xFFEBCB8B, 0xFF242933, 2200, true, true, "com.zhiliaoapp.musically", "https://www.tiktok.com", "TikTok", 14, 27, listOf("Para ti", "Siguiendo", "Amigos", "Explorar")),
    YOUTUBE("yt", "YouTube", 0xFFD08770, 0xFF242933, 5000, true, true, "com.google.android.youtube", "https://www.youtube.com", "Shorts · YouTube", 10, 16, listOf("Suscripciones", "Inicio", "Shorts", "Ver más tarde"));

    companion object {
        fun fromMono(m: String?): Network? = entries.firstOrNull { it.mono == m }
    }
}

/** Ilustraciones dibujadas en código para el contenido de demostración (no hay fotos reales de nadie). */
enum class Art { LANDSCAPE, MOON, MAP, CALENDAR, SCHEDULE, WAVEFORM, PEN, PHONE }

data class Palette(val sky: Long, val sun: Long, val hill1: Long, val hill2: Long, val ground: Long = hill2)

/** Una imagen: si tiene url se descarga; si no, se dibuja [art] con [palette]. */
data class Picture(
    val url: String? = null,
    val art: Art? = null,
    val palette: Palette? = null,
    val alt: String = "",
    val aspect: Float = 1f,
)

sealed interface Media {
    data class Images(val items: List<Picture>) : Media
    data class Video(
        val cover: Picture,
        val playlist: String? = null,
        val duration: String? = null,
        val vertical: Boolean = true,
        val progress: Float = 0f,
    ) : Media
    data class Link(val url: String, val title: String, val domain: String, val cover: Picture? = null) : Media
    data class Quote(val author: Author, val text: String) : Media
}

data class Author(
    val name: String,
    val handle: String,
    val avatarColor: Long = 0xFF4C566A,
    val avatarUrl: String? = null,
    val did: String? = null,
) {
    val initial: String get() = name.trim().firstOrNull()?.uppercase() ?: "?"
    val key: String get() = handle.lowercase()
}

/** Referencia a una publicación de Bluesky (para responder, dar me gusta o republicar). */
data class PostRef(val uri: String, val cid: String, val rootUri: String, val rootCid: String)

data class Post(
    val id: String,
    val network: Network,
    val author: Author,
    val text: String,
    val createdAt: Long,
    val media: Media? = null,
    val replies: Int = 0,
    val reposts: Int = 0,
    val likes: Int = 0,
    val views: Int? = null,
    val liked: Boolean = false,
    val reposted: Boolean = false,
    val repostedBy: String? = null,
    val isReply: Boolean = false,
    val threadSize: Int? = null,
    val sensitive: Boolean = false,
    val sponsored: Boolean = false,
    val following: Boolean = true,
    val url: String? = null,
    val sound: String? = null,
    val title: String? = null,
    val alsoOn: List<Network> = emptyList(),
    val ref: PostRef? = null,
    val likeUri: String? = null,
    val repostUri: String? = null,
    val mine: Boolean = false,
) {
    val video: Media.Video? get() = media as? Media.Video
}

data class FeedTab(val id: String, val label: String)

enum class ActivityKind { REPLY, MENTION, QUOTE, FOLLOW, LIKE, REPOST }

data class ActivityItem(
    val id: String,
    val kind: ActivityKind,
    val network: Network?,
    val actors: List<Author>,
    val actorCount: Int,
    val who: String,
    val action: String,
    val quote: String?,
    val subjectText: String?,
    val createdAt: Long,
    val isNew: Boolean,
    val networks: List<Network> = emptyList(),
    val meta: String = "",
    val replyTo: PostRef? = null,
    val followDid: String? = null,
    val following: Boolean = false,
)

data class Person(
    val id: String,
    val name: String,
    val handle: String,
    val avatarColor: Long,
    val avatarUrl: String?,
    val networks: List<Network>,
    val note: String,
    val url: String?,
)

data class Trend(val label: String, val meta: String, val networks: List<Network>)

data class SearchResult(val people: List<Person> = emptyList(), val posts: List<Post> = emptyList())

/** Un feed mezclado propio: junta lo que coincide con sus palabras clave en todas las redes. */
data class CustomFeed(val id: String, val name: String, val keywords: List<String>) {
    companion object {
        val defaults = listOf(
            CustomFeed("diseno", "Diseño", listOf("diseño", "ui", "widget", "paleta", "tema", "nord", "minimal", "íconos", "calendario")),
            CustomFeed("dev", "Dev", listOf("compose", "android", "github", "rust", "navegador", "browser", "firefox", "código", "servidor")),
            CustomFeed("arte", "Arte", listOf("mapa", "ilustración", "arte", "pinto", "dibujo", "montaña", "acuarela")),
            CustomFeed("musica", "Música", listOf("música", "flac", "audífonos", "playlist", "hi-fi", "biblioteca musical", "sonido")),
        )
    }
}

enum class FeedOrder { CHRONO, BALANCED, SMART }

data class MixSettings(
    val weights: Map<Network, Int> = Network.entries.associateWith { it.defaultWeight },
    val enabled: Set<Network> = Network.entries.toSet(),
    val order: FeedOrder = FeedOrder.CHRONO,
    val dedupe: Boolean = true,
    val hideReposts: Boolean = false,
    val blurSensitive: Boolean = true,
    val hideSponsored: Boolean = true,
    val demoMode: Boolean = true,
    val customFeeds: List<CustomFeed> = CustomFeed.defaults,
    val recents: List<String> = listOf("zen browser", "tema nord", "jetpack compose", "mapas de fantasía"),
    val hiddenColumns: Set<Network> = setOf(Network.YOUTUBE),
    val saved: Set<String> = emptySet(),
    val affinity: Map<String, Int> = emptyMap(),
)

private val AvatarColors = longArrayOf(0xFF4C6A8F, 0xFF7B6580, 0xFF46706F, 0xFF8A5A4A, 0xFF5F6B4A, 0xFF4C566A)

/** Color de avatar estable para quien no tiene foto. */
fun colorFor(seed: String): Long = AvatarColors[(seed.hashCode() and 0x7fffffff) % AvatarColors.size]
