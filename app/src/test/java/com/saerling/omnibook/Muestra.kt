package com.saerling.omnibook

import com.saerling.omnibook.data.ActivityItem
import com.saerling.omnibook.data.ActivityKind
import com.saerling.omnibook.data.Art
import com.saerling.omnibook.data.Author
import com.saerling.omnibook.data.FeedTab
import com.saerling.omnibook.data.Media
import com.saerling.omnibook.data.Mixer
import com.saerling.omnibook.data.MixSettings
import com.saerling.omnibook.data.Network
import com.saerling.omnibook.data.Palette
import com.saerling.omnibook.data.Person
import com.saerling.omnibook.data.Picture
import com.saerling.omnibook.data.Post
import com.saerling.omnibook.data.PostRef
import com.saerling.omnibook.data.YouTubeAccount
import com.saerling.omnibook.ui.AppState
import com.saerling.omnibook.ui.BskyAccount
import com.saerling.omnibook.ui.SearchState
import com.saerling.omnibook.ui.tabKey

/**
 * Datos inventados solo para las pruebas y las capturas de pantalla (no viajan en el APK).
 * Imitan lo que llega de Bluesky y de YouTube; las imágenes se dibujan en código.
 */
object Muestra {
    private val lunaris = Author("Lunaris UI", "@lunaris.ui", 0xFF4C6A8F)
    private val nube = Author("Nube Estudio", "@nube.estudio", 0xFF46706F)
    private val mateo = Author("Mateo Ferro", "@ferro.dev", 0xFF8A5A4A)
    private val hifi = Author("Hi-Fi Club", "@hifi.club", 0xFF46706F)
    private val cielo = Author("Cielo Claro", "@cielo.claro", 0xFF4C6A8F)
    private val rust = Author("Rust en Español", "@rust-es.bsky.social", 0xFF5F6B4A)
    private val atelier = Author("Atelier Norte", "@atelier.norte", 0xFF8A5A4A)
    private val bitacora = Author("Bitácora Android", "@bitacoraandroid", 0xFF4C566A, did = "UCbitacora")
    private val navegadores = Author("Navegadores Hoy", "@navegadoreshoy", 0xFF46706F, did = "UCnavegadores")
    private val pluma = Author("Pluma Fina", "@plumafina", 0xFF5F6B4A, did = "UCpluma")
    private val tinta = Author("Tinta y Mapas", "@tintaymapas", 0xFF7B6580, did = "UCtinta")

    private fun land(sky: Long, sun: Long, h1: Long, h2: Long, aspect: Float = 16f / 9f, alt: String = "Ilustración de paisaje") =
        Picture(art = Art.LANDSCAPE, palette = Palette(sky, sun, h1, h2), alt = alt, aspect = aspect)

    private fun bs(
        id: String, a: Author, text: String, t: Long, media: Media? = null,
        replies: Int = 0, reposts: Int = 0, likes: Int = 0, repostedBy: String? = null, threadSize: Int? = null,
    ) = Post(
        id = "bs:$id", network = Network.BLUESKY, author = a, text = text, createdAt = t, media = media,
        replies = replies, reposts = reposts, likes = likes, repostedBy = repostedBy, threadSize = threadSize,
        url = "https://bsky.app/profile/${a.handle.removePrefix("@")}/post/$id",
        ref = PostRef("at://$id", "cid$id", "at://$id", "cid$id"),
    )

    private fun yt(
        id: String, a: Author, title: String, t: Long, cover: Picture, duration: String,
        short: Boolean = false, views: Int = 0, likes: Int = 0, replies: Int = 0,
    ) = Post(
        id = "yt:$id", network = Network.YOUTUBE, author = a, text = title, title = if (short) null else title,
        createdAt = t, media = Media.Video(cover, duration = duration, vertical = short, youtubeId = id),
        views = views, likes = likes, replies = replies,
        url = if (short) "https://www.youtube.com/shorts/$id" else "https://www.youtube.com/watch?v=$id",
        ref = PostRef("yt:$id", "", "yt:$id", ""),
    )

    fun bluesky(now: Long): List<Post> {
        fun h(x: Double) = now - (x * 3_600_000).toLong()
        return listOf(
            bs("nube1", nube, "Pregunta seria: ¿dock abajo y centrado también en el celular? Lo estoy probando en una app de notas y no vuelvo atrás.", h(0.4), replies = 38, reposts = 6, likes = 254),
            bs(
                "lunaris1", lunaris, "Rediseñé mi widget de calendario: menos color, más ritmo. ¿Se entiende que el índice de horas de la derecha se puede tocar?", h(1.6),
                Media.Images(
                    listOf(
                        Picture(art = Art.CALENDAR, alt = "Captura: widget de calendario minimal", aspect = 150f / 188f),
                        Picture(art = Art.SCHEDULE, alt = "Captura: agenda del día", aspect = 150f / 188f),
                    ),
                ),
                12, 4, 186,
            ),
            bs(
                "hifi1", hifi, "Armamos una lista para programar de noche: todo en FLAC, nada de voces. Hilo con cada álbum y por qué está ahí.", h(2.3),
                Media.Link("https://hifi.club/listas/noche", "Para programar de noche", "hifi.club", Picture(art = Art.WAVEFORM, alt = "Onda de sonido", aspect = 2f)),
                9, 16, 71, threadSize = 5,
            ),
            bs(
                "cielo1", cielo, "Anoche la luna salió naranja sobre los cerros. Sin filtro, solo paciencia y trípode.", h(3.4),
                Media.Images(listOf(Picture(art = Art.MOON, alt = "Luna naranja sobre cerros", aspect = 4f / 3f))), 21, 33, 412,
            ),
            bs("mateo1", mateo, "Una semana con cada navegador basado en Firefox. Lo que más cambió mi día no fue la velocidad: fueron los espacios por proyecto.", h(4.0), replies = 9, reposts = 16, likes = 71, repostedBy = "Rust en Español"),
            bs(
                "atelier1", atelier, "Paleta de la semana: azules fríos y un solo acento cálido.", h(5.5),
                Media.Images(listOf(land(0xFF3B4252, 0xFFEBCB8B, 0xFF5E81AC, 0xFF81A1C1, aspect = 1f, alt = "Paleta de azules con un sol amarillo"))), 21, 3, 156,
            ),
            bs("rust1", rust, "Si vienes de Kotlin, los traits de Rust se sienten como interfaces con superpoderes. Mañana hilo con ejemplos.", h(7.0), replies = 4, reposts = 8, likes = 64),
            bs(
                "cielo2", cielo, "Timelapse de las nubes bajando por los cerros orientales esta mañana.", h(0.6),
                Media.Video(land(0xFF4C566A, 0xFFD8DEE9, 0xFF5E81AC, 0xFF3B4252, aspect = 9f / 16f, alt = "Nubes sobre cerros"), duration = "0:42", vertical = true, progress = 0.38f),
                7, 12, 140,
            ),
        )
    }

    fun youtube(now: Long): List<Post> {
        fun h(x: Double) = now - (x * 3_600_000).toLong()
        return listOf(
            yt("vB1", bitacora, "Probé 5 celulares de gama media por un mes: el que menos esperaba ganó", h(1.9), Picture(art = Art.PHONE, alt = "Celulares sobre una mesa", aspect = 16f / 9f), "18:24", views = 48_200, likes = 3_100, replies = 412),
            yt("vN1", navegadores, "Zen, Floorp y LibreWolf: ¿cuál se queda en mi laptop?", h(3.0), land(0xFF2E3440, 0xFF88C0D0, 0xFF434C5E, 0xFF3B4252), "12:07", views = 21_900, likes = 1_400, replies = 230),
            yt("sP1", pluma, "Tres plumas fuente baratas que escriben como si costaran diez veces más", h(0.9), Picture(art = Art.PEN, alt = "Pluma fuente", aspect = 9f / 16f), "0:41", short = true, views = 96_000, likes = 8_200, replies = 301),
            yt("sT1", tinta, "Así pinto un río en un mapa de fantasía en un minuto", h(6.0), Picture(art = Art.MAP, alt = "Mapa de fantasía", aspect = 9f / 16f), "0:58", short = true, views = 31_500, likes = 2_900, replies = 88),
            yt("vT2", tinta, "Cómo diseño la tipografía de un mapa (y por qué casi nunca uso cursivas)", h(20.0), Picture(art = Art.MAP, alt = "Mapa de fantasía", aspect = 16f / 9f), "22:51", views = 12_400, likes = 990, replies = 77),
        )
    }

    private const val ESCRITORIO = "Mi escritorio de esta semana: tema Nord, dock abajo y nada más."

    /** Igual que llegan de Bluesky: un aviso por persona; [Mixer.groupActivity] los junta. */
    private fun megusta(id: String, a: Author, t: Long, nuevo: Boolean) = ActivityItem(
        id, ActivityKind.LIKE, Network.BLUESKY, listOf(a), 1, a.name,
        "le gustó tu publicación «${ESCRITORIO.take(40)}»", null, ESCRITORIO, t, nuevo,
    )

    fun estado(now: Long = System.currentTimeMillis()): AppState {
        val bsPosts = bluesky(now)
        val ytPosts = youtube(now)
        val activity = Mixer.groupActivity(
            listOf(
                ActivityItem("a1", ActivityKind.REPLY, Network.BLUESKY, listOf(nube), 1, "Nube Estudio", "respondió a tu publicación",
                    "Sí, abajo y centrado. Probé arriba y se pierde con el pulgar.", "dock", now - 25 * 60_000L, true),
                ActivityItem("a2", ActivityKind.MENTION, Network.BLUESKY, listOf(mateo), 1, "Mateo Ferro", "te mencionó",
                    "¿Ya probaste los espacios por proyecto que comentabas?", null, now - 2 * 3_600_000L, true),
                megusta("a3", hifi, now - 3 * 3_600_000L, true),
                megusta("a3b", rust, now - 4 * 3_600_000L, true),
                megusta("a3c", cielo, now - 6 * 3_600_000L, false),
                ActivityItem("a4", ActivityKind.FOLLOW, Network.BLUESKY, listOf(atelier), 1, "Atelier Norte", "empezó a seguirte",
                    null, null, now - 5 * 3_600_000L, false, followDid = "did:plc:atelier"),
                ActivityItem("a5", ActivityKind.REPOST, Network.BLUESKY, listOf(lunaris), 1, "Lunaris UI", "republicó tu publicación",
                    null, "Lista para programar de noche", now - 30 * 3_600_000L, false),
            ),
        )
        val people = listOf(
            Person("bs:lunaris", "Lunaris UI", "@lunaris.ui", 0xFF4C6A8F, null, listOf(Network.BLUESKY), "widgets y diseño minimal", null),
            Person("yt:UCnavegadores", "Navegadores Hoy", "@navegadoreshoy", 0xFF46706F, null, listOf(Network.YOUTUBE), "canal sobre navegadores", null),
            Person("bs:atelier", "Atelier Norte", "@atelier.norte", 0xFF8A5A4A, null, listOf(Network.BLUESKY), "paletas y pintura", null),
        )
        val found = (bsPosts + ytPosts).filter { Mixer.matchesKeywords(it, listOf("navegador")) }
        return AppState(
            ready = true,
            settings = MixSettings(recents = listOf("tema nord", "jetpack compose", "plumas fuente")),
            account = BskyAccount("did:plc:muestra", "tu.bsky.social", "Tú", null),
            youtube = YouTubeAccount("UCmuestra", "Tu canal", null),
            pools = mapOf(Network.BLUESKY to bsPosts, Network.YOUTUBE to ytPosts),
            tabs = mapOf(
                Network.BLUESKY to listOf(FeedTab("following", "Siguiendo"), FeedTab("descubrir", "Descubrir"), FeedTab("ciencia", "Ciencia")),
                Network.YOUTUBE to listOf(FeedTab("subs", "Suscripciones"), FeedTab("shorts", "Shorts"), FeedTab("videos", "Videos")),
            ),
            tabFeeds = mapOf(
                tabKey(Network.BLUESKY, "following") to bsPosts,
                tabKey(Network.YOUTUBE, "subs") to ytPosts,
            ),
            activity = activity,
            search = SearchState("navegador", false, people, found),
        )
    }
}
