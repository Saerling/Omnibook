package com.saerling.omnibook.data.demo

import com.saerling.omnibook.data.ActivityItem
import com.saerling.omnibook.data.ActivityKind
import com.saerling.omnibook.data.Art
import com.saerling.omnibook.data.Author
import com.saerling.omnibook.data.FeedTab
import com.saerling.omnibook.data.Media
import com.saerling.omnibook.data.Mixer
import com.saerling.omnibook.data.Network
import com.saerling.omnibook.data.Palette
import com.saerling.omnibook.data.Person
import com.saerling.omnibook.data.Picture
import com.saerling.omnibook.data.Post
import com.saerling.omnibook.data.SearchResult
import com.saerling.omnibook.data.Trend

/**
 * Contenido de ejemplo para las redes que no dejan leer tu feed desde otra app.
 * Todas las cuentas son inventadas; las imágenes se dibujan en código.
 */
class DemoData(private val now: Long = System.currentTimeMillis()) {

    private fun min(m: Int): Long = now - m * 60_000L
    private fun hours(h: Double): Long = now - (h * 3_600_000).toLong()
    private fun days(d: Int): Long = now - d * 86_400_000L

    companion object {
        val me = Author("Tú", "@tu.usuario", 0xFF4C566A)
        val myPalette = Palette(0xFF434C5E, 0xFFEBCB8B, 0xFF5E81AC, 0xFF3B4252)

        private val lunaris = Author("Lunaris UI", "@lunaris.ui", 0xFF4C6A8F)
        private val nube = Author("Nube Estudio", "@nube.estudio", 0xFF46706F)
        private val mateo = Author("Mateo Ferro", "@ferro_dev", 0xFF8A5A4A)
        private val atelier = Author("Atelier Norte", "@atelier.norte", 0xFF8A5A4A)
        private val tinta = Author("Tinta y Mapas", "@tinta.y.mapas", 0xFF7B6580)
        private val setup = Author("Setup Minimal", "@setup.minimal", 0xFF7B6580)
        private val git = Author("Git Tendencias", "@gittendencias", 0xFF5F6B4A)
        private val rust = Author("Rust en Español", "@rust_es", 0xFF46706F)
        private val operador = Author("Operador Móvil", "@operadormovil", 0xFF4C566A)
        private val hifi = Author("Hi-Fi Club", "@hifi.club", 0xFF46706F)
        private val estrella = Author("Estrella Polar", "@estrellapolar", 0xFF7B6580)
        private val andino = Author("Dev Andino", "@devandino", 0xFF4C566A)
        private val pluma = Author("Pluma Fina", "@pluma.fina", 0xFF5F6B4A)
        private val cielo = Author("Cielo Claro", "@cielo.claro", 0xFF4C6A8F)
        private val orden = Author("Orden en Casa", "@ordenencasa", 0xFF4C6A8F)
        private val bitacora = Author("Bitácora Android", "@bitacoraandroid", 0xFF4C566A)
        private val ruido = Author("Ruido Blanco", "@ruidoblanco", 0xFF8A5A4A)
        private val navegadores = Author("Navegadores Hoy", "@navegadoreshoy", 0xFF46706F)

        private const val BROWSERS = "Una semana con cada navegador basado en Firefox. Lo que más cambió mi día no fue la velocidad: fueron los espacios por proyecto."

        data class Story(val name: String, val initial: String, val color: Long, val seen: Boolean)

        val stories = listOf(
            Story("atelier.norte", "A", 0xFF8A5A4A, false),
            Story("tinta.y.mapas", "T", 0xFF7B6580, false),
            Story("nube.estudio", "N", 0xFF46706F, false),
            Story("pluma.fina", "P", 0xFF5F6B4A, true),
            Story("setup.minimal", "S", 0xFF7B6580, true),
        )

        val trends = listOf(
            Trend("Zen Browser", "tecnología · 3 redes", listOf(Network.X, Network.BLUESKY, Network.THREADS)),
            Trend("Cerros orientales", "Bogotá · 2 redes", listOf(Network.X, Network.TIKTOK)),
            Trend("Jetpack Compose", "desarrollo · 2 redes", listOf(Network.BLUESKY, Network.YOUTUBE)),
            Trend("Tema Nord", "diseño · 3 redes", listOf(Network.THREADS, Network.INSTAGRAM, Network.BLUESKY)),
            Trend("Plumas fuente", "papelería · 2 redes", listOf(Network.TIKTOK, Network.INSTAGRAM)),
        )

        private val people = listOf(
            Person("p:zen", "Zen Browser", "zen.browser", 0xFF4C6A8F, null, listOf(Network.X, Network.BLUESKY, Network.THREADS), "misma cuenta en 3 redes", null),
            Person("p:mateo", "Mateo Ferro", "@ferro_dev", 0xFF8A5A4A, null, listOf(Network.X, Network.BLUESKY, Network.THREADS), "reseñas de browsers", null),
            Person("p:navegadores", "Navegadores Hoy", "@navegadoreshoy", 0xFF46706F, null, listOf(Network.YOUTUBE, Network.TIKTOK), "canal sobre browsers", null),
            Person("p:lunaris", "Lunaris UI", "@lunaris.ui", 0xFF4C6A8F, null, listOf(Network.THREADS, Network.BLUESKY), "widgets y diseño minimal", null),
            Person("p:tinta", "Tinta y Mapas", "@tinta.y.mapas", 0xFF7B6580, null, listOf(Network.INSTAGRAM), "mapas de fantasía", null),
            Person("p:hifi", "Hi-Fi Club", "@hifi.club", 0xFF46706F, null, listOf(Network.BLUESKY), "música sin pérdidas", null),
            Person("p:pluma", "Pluma Fina", "@pluma.fina", 0xFF5F6B4A, null, listOf(Network.TIKTOK, Network.INSTAGRAM), "papelería y plumas", null),
            Person("p:bitacora", "Bitácora Android", "@bitacoraandroid", 0xFF4C566A, null, listOf(Network.YOUTUBE, Network.TIKTOK), "reseñas de celulares", null),
        )
    }

    private val calendar = Picture(art = Art.CALENDAR, alt = "Captura: widget de calendario minimal", aspect = 150f / 188f)
    private val schedule = Picture(art = Art.SCHEDULE, alt = "Captura: agenda del día con índice de horas", aspect = 150f / 188f)
    private fun land(sky: Long, sun: Long, h1: Long, h2: Long, ground: Long = h2, alt: String = "Ilustración de paisaje", aspect: Float = 336f / 200f) =
        Picture(art = Art.LANDSCAPE, palette = Palette(sky, sun, h1, h2, ground), alt = alt, aspect = aspect)

    private fun post(
        id: String, n: Network, a: Author, text: String, t: Long,
        media: Media? = null, replies: Int = 0, reposts: Int = 0, likes: Int = 0, views: Int? = null,
        repostedBy: String? = null, threadSize: Int? = null, sponsored: Boolean = false, following: Boolean = true,
        sound: String? = null, title: String? = null,
    ) = Post(
        id = "${n.mono}:demo:$id", network = n, author = a, text = text, createdAt = t, media = media,
        replies = replies, reposts = reposts, likes = likes, views = views, repostedBy = repostedBy,
        threadSize = threadSize, sponsored = sponsored, following = following,
        url = "${n.web}/${a.handle}", sound = sound, title = title,
    )

    private val threads: List<Post> by lazy {
        listOf(
            post("nube1", Network.THREADS, nube, "Pregunta seria: ¿dock abajo y centrado también en el celular? Lo estoy probando en una app de notas y no vuelvo atrás.", hours(1.0), replies = 38, reposts = 6, likes = 254),
            post("lunaris1", Network.THREADS, lunaris, "Rediseñé mi widget de calendario: menos color, más ritmo. ¿Se entiende que el índice de horas de la derecha se puede tocar?", hours(2.0), Media.Images(listOf(calendar, schedule)), 12, 4, 186),
            post("mateo1", Network.THREADS, mateo, BROWSERS, hours(3.1), replies = 9, reposts = 2, likes = 97),
            post("atelier1", Network.THREADS, atelier, "Una paleta fría con un solo acento cálido funciona en casi todo.", hours(4.0), replies = 9, reposts = 2, likes = 131, following = false),
        )
    }

    private val instagram: List<Post> by lazy {
        listOf(
            post("tinta1", Network.INSTAGRAM, tinta, "Velmor, tercera versión del mapa. Acepto nombres para el río del norte.", hours(5.0),
                Media.Images(listOf(
                    Picture(art = Art.MAP, alt = "Ilustración: mapa de un reino de fantasía", aspect = 364f / 280f),
                    land(0xFFE5E9F0, 0xFFBF616A, 0xFFA3BE8C, 0xFF4C566A, alt = "Boceto de colinas", aspect = 364f / 280f),
                    land(0xFFD8DEE9, 0xFF5E81AC, 0xFF8FBCBB, 0xFF4C566A, alt = "Boceto del río del norte", aspect = 364f / 280f),
                    land(0xFF3B4252, 0xFFEBCB8B, 0xFF4C566A, 0xFF2E3440, alt = "Boceto nocturno", aspect = 364f / 280f),
                )), replies = 64, reposts = 9, likes = 2100),
            post("atelier2", Network.INSTAGRAM, atelier, "Paleta de la semana: azules fríos y un solo acento cálido.", hours(8.2),
                Media.Images(listOf(land(0xFF3B4252, 0xFFEBCB8B, 0xFF5E81AC, 0xFF81A1C1, alt = "Paleta de azules con un sol amarillo", aspect = 1f))), replies = 21, reposts = 3, likes = 856),
            post("atelier3", Network.INSTAGRAM, atelier, "Pinto la misma montaña con cinco paletas distintas. ¿Con cuál te quedas?", hours(8.0),
                Media.Video(land(0xFFE5E9F0, 0xFFD08770, 0xFF81A1C1, 0xFF5E81AC, 0xFF4C566A, "Video: montaña pintada en tonos azules", 9f / 16f), duration = "0:58", progress = 0.53f),
                replies = 210, reposts = 380, likes = 8420, sound = "audio original · atelier.norte"),
            post("setup1", Network.INSTAGRAM, setup, "Escritorio de la semana: Linux, Zen Browser y todo en Nord.", days(3),
                Media.Images(listOf(land(0xFF2E3440, 0xFF88C0D0, 0xFF434C5E, 0xFF3B4252, alt = "Escritorio en tonos Nord", aspect = 1f))), replies = 27, likes = 1100),
        )
    }

    private val x: List<Post> by lazy {
        listOf(
            post("mateo1", Network.X, mateo, BROWSERS, hours(3.0), replies = 41, reposts = 12, likes = 380, views = 12_400),
            post("git1", Network.X, git, "Lo más estrellado hoy en GitHub: un lanzador minimal para Android y un tema Nord para todo.", hours(4.0), replies = 15, reposts = 88, likes = 640, views = 30_100),
            post("rust1", Network.X, rust, "Nueva guía: tu primer servidor sin pelearte con el compilador.", hours(6.0), replies = 7, reposts = 29, likes = 214, views = 9_800),
            post("ad1", Network.X, operador, "Más datos para tu plan este mes, sin cambiar de número.", hours(2.5), likes = 12, sponsored = true, following = false),
        )
    }

    private val bluesky: List<Post> by lazy {
        listOf(
            post("hifi1", Network.BLUESKY, hifi, "Hilo: cómo ordeno 2 TB de música sin perder la cabeza. Carpetas, etiquetas y el truco de las portadas. (1/5)", hours(6.0),
                Media.Link("https://hificlub.net/guia", "Guía: una biblioteca musical que se mantiene ordenada", "hificlub.net", Picture(art = Art.WAVEFORM, aspect = 336f / 72f)),
                replies = 23, reposts = 57, likes = 412, threadSize = 5),
            post("estrella1", Network.BLUESKY, estrella, "Esta noche la Luna pasa cerca de Saturno. Mira al suroeste apenas oscurezca.", hours(7.0),
                Media.Images(listOf(Picture(art = Art.MOON, palette = Palette(0xFF2E3440, 0xFFEBCB8B, 0xFF434C5E, 0xFF4C566A), alt = "Luna sobre montañas de noche", aspect = 336f / 200f))),
                replies = 18, reposts = 140, likes = 1200),
            post("andino1", Network.BLUESKY, andino, "Tip de Compose: derivedStateOf evita que tu lista se recomponga en cada scroll.", hours(9.0), replies = 12, reposts = 34, likes = 290),
            post("mateo1", Network.BLUESKY, mateo, BROWSERS, hours(3.2), replies = 6, reposts = 8, likes = 71),
            post("lunaris2", Network.BLUESKY, lunaris, "Nuevo set de íconos lineales: 120 glifos con trazo de 1,7 px.", hours(4.5), replies = 4, reposts = 22, likes = 168, repostedBy = "Nube Estudio"),
        )
    }

    private val tiktok: List<Post> by lazy {
        listOf(
            post("pluma1", Network.TIKTOK, pluma, "Tres plumas fuente baratas que escriben como si costaran diez veces más.", hours(7.0),
                Media.Video(Picture(art = Art.PEN, alt = "Video: pluma fuente sobre el escritorio", aspect = 116f / 172f), duration = "0:42", progress = 0.33f),
                replies = 412, reposts = 508, likes = 31_200, sound = "sonido original · Pluma Fina"),
            post("orden1", Network.TIKTOK, orden, "Ordenar el escritorio en cinco minutos, versión estudiante.", hours(10.0),
                Media.Video(land(0xFFD8DEE9, 0xFFD08770, 0xFF8FBCBB, 0xFF5E81AC, 0xFF4C566A, "Video: escritorio ordenado", 9f / 16f), duration = "1:05", progress = 0.2f),
                replies = 96, reposts = 230, likes = 12_000, sound = "sonido original · Orden en Casa"),
            post("cielo1", Network.TIKTOK, cielo, "Timelapse de nubes sobre los cerros orientales: tres horas en treinta segundos.", hours(11.0),
                Media.Video(land(0xFF81A1C1, 0xFFECEFF4, 0xFF5E81AC, 0xFF4C566A, 0xFF3B4252, "Video: nubes sobre los cerros", 9f / 16f), duration = "0:30", progress = 0.73f),
                replies = 903, reposts = 1_420, likes = 54_000, sound = "sonido original · Cielo Claro"),
        )
    }

    private val youtube: List<Post> by lazy {
        listOf(
            post("bitacora1", Network.YOUTUBE, bitacora, "Un mes con un gama media: lo que nadie te dice de la batería", hours(9.0),
                Media.Video(Picture(art = Art.PHONE, alt = "Miniatura: celular con la batería en verde", aspect = 16f / 9f), duration = "18:07", vertical = false),
                replies = 512, likes = 3_900, views = 48_000, title = "Un mes con un gama media: lo que nadie te dice de la batería"),
            post("bitacora2", Network.YOUTUBE, bitacora, "El ajuste de batería que todo Android debería tener activado.", hours(9.5),
                Media.Video(land(0xFF3B4252, 0xFFA3BE8C, 0xFF434C5E, 0xFF4C566A, 0xFF2E3440, "Short: paisaje nocturno con luna verde", 9f / 16f), duration = "0:34", progress = 0.26f),
                replies = 288, reposts = 175, likes = 3_900, sound = "Bitácora Android"),
            post("ruido1", Network.YOUTUBE, ruido, "Por qué los audífonos baratos suenan mejor que hace cinco años", days(1),
                Media.Video(land(0xFF3B4252, 0xFFB48EAD, 0xFF5E81AC, 0xFF434C5E, alt = "Miniatura de video", aspect = 16f / 9f), duration = "12:44", vertical = false),
                replies = 230, likes = 2_400, views = 31_000, title = "Por qué los audífonos baratos suenan mejor que hace cinco años"),
        )
    }

    /** Publicaciones que solo aparecen al buscar (para que «zen browser» tenga resultados en varias redes). */
    private val searchOnly: List<Post> by lazy {
        listOf(
            post("s-mateo", Network.X, mateo, "Una semana con Zen Browser y otros dos navegadores basados en Firefox. Lo que más cambió mi día fueron los espacios por proyecto.", hours(3.0), replies = 41, likes = 380),
            post("s-andino", Network.BLUESKY, andino, "Mis tres trucos de Zen Browser: espacios por proyecto, pestañas divididas y una barra lateral que se esconde sola.", days(1), replies = 12, likes = 290),
            post("s-nube", Network.THREADS, nube, "¿Zen o Arc? Me quedé con Zen por una razón tonta: el tema Nord le queda perfecto.", days(2), replies = 38, likes = 254),
            post("s-nav", Network.YOUTUBE, navegadores, "Zen Browser en 10 minutos: todo lo que cambia", days(2),
                Media.Video(land(0xFF434C5E, 0xFF88C0D0, 0xFF4C566A, 0xFF3B4252, alt = "Miniatura de video", aspect = 9f / 16f), duration = "10:12"),
                replies = 80, likes = 1_900, title = "Zen Browser en 10 minutos: todo lo que cambia"),
            post("s-nav2", Network.TIKTOK, navegadores, "Personaliza Zen Browser en 60 segundos", days(3),
                Media.Video(land(0xFFD8DEE9, 0xFFD08770, 0xFF81A1C1, 0xFF5E81AC, alt = "Video corto", aspect = 9f / 16f), duration = "0:59"),
                replies = 40, likes = 7_300),
            post("s-setup", Network.INSTAGRAM, setup, "Setup Nord completo con Zen Browser", days(4),
                Media.Video(land(0xFF3B4252, 0xFFEBCB8B, 0xFF5E81AC, 0xFF434C5E, alt = "Reel", aspect = 9f / 16f), duration = "0:45"),
                replies = 33, likes = 2_200),
        )
    }

    fun posts(n: Network): List<Post> = when (n) {
        Network.THREADS -> threads
        Network.INSTAGRAM -> instagram
        Network.X -> x
        Network.BLUESKY -> bluesky
        Network.TIKTOK -> tiktok
        Network.YOUTUBE -> youtube
    }

    fun tabs(n: Network): List<FeedTab> = n.demoTabs.map { FeedTab(it, it) }

    /** Cada pestaña de ejemplo muestra el mismo contenido filtrado u ordenado distinto. */
    fun tabFeed(n: Network, tabId: String?, all: List<Post>): List<Post> {
        val index = n.demoTabs.indexOf(tabId)
        if (tabId == null || index <= 0) return all
        val label = n.demoTabs[index]
        return when {
            "Siguiendo" in label -> all.filter { it.following }
            label == "Reels" || label == "Shorts" -> all.filter { it.video != null }
            label == "Ver más tarde" -> all.reversed()
            else -> all.sortedByDescending { it.likes }
        }
    }

    private fun item(
        id: String, n: Network, kind: ActivityKind, a: Author, action: String, t: Long,
        quote: String? = null, subject: String? = null, count: Int = 1, isNew: Boolean = false,
    ) = ActivityItem(
        id = "${n.mono}:act:$id", kind = kind, network = n, actors = listOf(a), actorCount = count,
        who = if (count > 1) "${a.name} y ${count - 1} más" else a.name, action = action, quote = quote,
        subjectText = subject, createdAt = t, isNew = isNew,
    )

    fun activity(n: Network): List<ActivityItem> {
        val desk = "Mi escritorio de esta semana"
        return when (n) {
            Network.X -> listOf(
                item("r1", n, ActivityKind.REPLY, mateo, "respondió a tu publicación", min(12), quote = "Totalmente de acuerdo, los espacios cambian todo. ¿Probaste el modo compacto?", isNew = true),
                item("l1", n, ActivityKind.LIKE, rust, "le gustó tu publicación", min(70), subject = desk, count = 8, isNew = true),
                item("m1", n, ActivityKind.MENTION, git, "te mencionó", days(5), quote = "Un tema Nord para Compose entró a la lista de hoy."),
            )
            Network.THREADS -> listOf(
                item("m2", n, ActivityKind.MENTION, nube, "te mencionó en un hilo", hours(2.0), quote = "¿Alguien sabe qué tema usa este escritorio? Creo que es Nord con el dock centrado.", isNew = true),
                item("l2", n, ActivityKind.LIKE, hifi, "le gustó tu publicación", min(65), subject = desk, count = 15, isNew = true),
            )
            Network.BLUESKY -> listOf(
                item("l3", n, ActivityKind.LIKE, nube, "le gustó tu publicación", min(60), subject = desk, count = 18, isNew = true),
                item("rp1", n, ActivityKind.REPOST, hifi, "republicó tu publicación", days(2), quote = "Lista para programar de noche: cuarenta minutos sin letra.", subject = "Lista para programar de noche"),
            )
            Network.INSTAGRAM -> listOf(item("f1", n, ActivityKind.FOLLOW, atelier, "empezó a seguirte", hours(3.0)))
            Network.TIKTOK -> listOf(item("f2", n, ActivityKind.FOLLOW, pluma, "empezó a seguirte", days(3)))
            Network.YOUTUBE -> listOf(
                item("c1", n, ActivityKind.LIKE, bitacora, "marcó tu comentario con un corazón", days(4), quote = "Lo de la batería adaptativa me sirvió muchísimo, gracias.", subject = "comentario batería adaptativa"),
            )
        }
    }

    private fun words(q: String): List<String> = Mixer.normalize(q).split(' ').filter { it.length > 1 }

    private fun matches(text: String, ws: List<String>): Boolean {
        val t = Mixer.normalize(text)
        return ws.any { t.contains(it) }
    }

    fun search(query: String, n: Network): SearchResult {
        val ws = words(query)
        if (ws.isEmpty()) return SearchResult()
        val ppl = people.filter { n in it.networks && matches(it.name + " " + it.handle + " " + it.note, ws) }
        val found = (posts(n) + searchOnly.filter { it.network == n })
            .filter { matches(it.text + " " + it.author.name + " " + it.author.handle + " " + (it.title ?: ""), ws) }
            .distinctBy { it.id }
        return SearchResult(ppl, found)
    }

    fun searchAll(query: String, nets: Collection<Network> = Network.entries): SearchResult {
        val parts = nets.map { search(query, it) }
        return SearchResult(parts.flatMap { it.people }.distinctBy { it.id }, parts.flatMap { it.posts }.distinctBy { it.id }.sortedByDescending { it.createdAt })
    }
}
