package com.saerling.omnibook.data

/** Cómo llega cada red a Omnibook: por su API oficial o abriendo su web con tu sesión. */
enum class Kind { API, WEB }

/** Texto para poner en una dirección web (los espacios como %20, que todas las redes entienden). */
private fun enc(s: String): String = java.net.URLEncoder.encode(s, "UTF-8").replace("+", "%20")

/**
 * Las redes que reúne Omnibook. Los colores salen de la paleta Nord y el monograma
 * (th, ig, x…) reemplaza al logo de cada red, así nunca se distinguen solo por color.
 *
 * Bluesky y YouTube entran por su API (feed mezclado, búsqueda, me gusta…). Threads, Instagram,
 * X y TikTok no le dan el feed a apps externas, así que se abren con su web oficial dentro
 * de la app, con tu sesión.
 */
enum class Network(
    val mono: String,
    val label: String,
    val color: Long,
    val onColor: Long,
    val kind: Kind,
    val charLimit: Int,
    val appPackage: String,
    /** Página que se abre en la web de la red (su feed). */
    val web: String,
    /** Dominios que se quedan dentro de la web de la red; el resto de enlaces se abre afuera. */
    val hosts: List<String>,
    val videoLabel: String,
    val defaultWeight: Int,
) {
    THREADS(
        "th", "Threads", 0xFFEDE8DF, 0xFF141310, Kind.WEB, 500, "com.instagram.barcelona",
        "https://www.threads.com/", listOf("threads.com", "threads.net", "instagram.com", "facebook.com", "meta.com"), "Threads", 30,
    ),
    INSTAGRAM(
        "ig", "Instagram", 0xFFD79BC4, 0xFF141310, Kind.WEB, 2200, "com.instagram.android",
        "https://www.instagram.com/", listOf("instagram.com", "facebook.com", "meta.com"), "Reels · Instagram", 30,
    ),
    X(
        "x", "X", 0xFFBDB7AC, 0xFF141310, Kind.WEB, 280, "com.twitter.android",
        "https://x.com/home", listOf("x.com", "twitter.com"), "X", 35,
    ),
    BLUESKY(
        "bs", "Bluesky", 0xFF8AB4F0, 0xFF141310, Kind.API, 300, "xyz.blueskyweb.app",
        "https://bsky.app", listOf("bsky.app"), "Bluesky", 55,
    ),
    TIKTOK(
        "tt", "TikTok", 0xFF7FD6C8, 0xFF141310, Kind.WEB, 2200, "com.zhiliaoapp.musically",
        "https://www.tiktok.com/", listOf("tiktok.com", "tiktokv.com"), "TikTok", 20,
    ),
    YOUTUBE(
        "yt", "YouTube", 0xFFF07A6A, 0xFF141310, Kind.API, 10000, "com.google.android.youtube",
        "https://www.youtube.com", listOf("youtube.com"), "Shorts · YouTube", 45,
    );

    val isWeb: Boolean get() = kind == Kind.WEB
    val isApi: Boolean get() = kind == Kind.API

    /** Dominio corto para mostrar («threads.com»). */
    val domain: String get() = web.removePrefix("https://").removePrefix("www.").substringBefore('/')

    /** Búsqueda dentro de la web de la red. */
    fun searchUrl(q: String): String = when (this) {
        THREADS -> "https://www.threads.com/search?q=${enc(q)}&serp_type=default"
        INSTAGRAM -> "https://www.instagram.com/explore/search/keyword/?q=${enc(q)}"
        X -> "https://x.com/search?q=${enc(q)}&src=typed_query"
        TIKTOK -> "https://www.tiktok.com/search?q=${enc(q)}"
        BLUESKY -> "https://bsky.app/search?q=${enc(q)}"
        YOUTUBE -> "https://www.youtube.com/results?search_query=${enc(q)}"
    }

    /** Editor de la red con el texto ya puesto (sus «web intents» oficiales); null si no tiene. */
    fun composeUrl(text: String): String? = when (this) {
        THREADS -> "https://www.threads.com/intent/post?text=${enc(text)}"
        X -> "https://x.com/intent/tweet?text=${enc(text)}"
        else -> null
    }

    companion object {
        fun fromMono(m: String?): Network? = entries.firstOrNull { it.mono == m }
        val apis: List<Network> get() = entries.filter { it.isApi }
        val webs: List<Network> get() = entries.filter { it.isWeb }
    }
}

/** Ilustraciones dibujadas en código (para las capturas de prueba y miniaturas que faltan). */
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
        /** Id del video de YouTube: se reproduce con su reproductor oficial (embed). */
        val youtubeId: String? = null,
    ) : Media
    data class Link(val url: String, val title: String, val domain: String, val cover: Picture? = null) : Media
    data class Quote(val author: Author, val text: String) : Media
}

data class Author(
    val name: String,
    val handle: String,
    val avatarColor: Long = 0xFF4A463F,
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
    /** Enlaces, menciones y etiquetas dentro de [text] (rangos en caracteres). */
    val links: List<TextLink> = emptyList(),
) {
    val video: Media.Video? get() = media as? Media.Video
}

/** Un tramo del texto que se puede tocar: una web («https://…»), una mención («@did» o «@handle») o una etiqueta («#tag»). */
data class TextLink(val start: Int, val end: Int, val target: String)

/** Una respuesta de un hilo, con las respuestas que le cuelgan (un nivel más). */
data class ThreadNode(val post: Post, val children: List<Post> = emptyList())

/** Perfil de una persona: lo que su red cuenta de ella y sus últimas publicaciones. */
data class ProfileInfo(
    val author: Author,
    val bio: String = "",
    val followers: Int? = null,
    val following: Int? = null,
    val postsCount: Int? = null,
    val banner: String? = null,
    val followed: Boolean = false,
    val posts: List<Post> = emptyList(),
)

/** Publicación guardada: una copia ligera, para verla aunque ya no esté en el feed. */
data class SavedItem(val post: Post, val collection: String? = null, val savedAt: Long = 0L)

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
    val customFeeds: List<CustomFeed> = CustomFeed.defaults,
    val recents: List<String> = emptyList(),
    /** Redes que no se muestran como columna en tablet. */
    val hiddenColumns: Set<Network> = emptySet(),
    /** Webs abiertas en modo escritorio (útil si la versión móvil insiste en mandarte a la app). */
    val desktopWeb: Set<Network> = Network.webs.toSet(),
    val saved: Set<String> = emptySet(),
    val savedItems: List<SavedItem> = emptyList(),
    val collections: List<String> = listOf("Leer luego"),
    val affinity: Map<String, Int> = emptyMap(),
    /** Claro, oscuro o lo que diga el sistema. */
    val theme: ThemeMode = ThemeMode.SYSTEM,
    /** Cuánto se nota el cristal líquido de las barras y botones flotantes. */
    val glass: GlassLevel = GlassLevel.NORMAL,
    /** Por red, la fecha de lo más nuevo que ya habías visto al cerrar la app: lo posterior está sin leer. */
    val seenAt: Map<Network, Long> = emptyMap(),
    /** Lo que ya viste por encima de esa fecha. */
    val readIds: Set<String> = emptySet(),
)

enum class ThemeMode(val label: String) { SYSTEM("Sistema"), LIGHT("Claro"), DARK("Negro"), NORD("Nord") }

enum class GlassLevel(val label: String) { OFF("Sin cristal"), SUBTLE("Sutil"), NORMAL("Normal"), STRONG("Intenso") }

private val AvatarColors = longArrayOf(0xFF6B5A45, 0xFF5E4B5C, 0xFF4E5E4A, 0xFF7A5446, 0xFF5A5F3E, 0xFF4A463F)

/** Color de avatar estable para quien no tiene foto. */
fun colorFor(seed: String): Long = AvatarColors[(seed.hashCode() and 0x7fffffff) % AvatarColors.size]
