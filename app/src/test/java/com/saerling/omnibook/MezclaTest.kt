package com.saerling.omnibook

import com.saerling.omnibook.data.ActivityItem
import com.saerling.omnibook.data.ActivityKind
import com.saerling.omnibook.data.Author
import com.saerling.omnibook.data.CustomFeed
import com.saerling.omnibook.data.FeedFilter
import com.saerling.omnibook.data.FeedOrder
import com.saerling.omnibook.data.MixSettings
import com.saerling.omnibook.data.Mixer
import com.saerling.omnibook.data.Network
import com.saerling.omnibook.data.Post
import com.saerling.omnibook.data.Updater
import com.saerling.omnibook.data.bluesky.RichText
import com.saerling.omnibook.data.youtube.YouTubeSource
import com.saerling.omnibook.ui.AppState
import com.saerling.omnibook.ui.isConnected
import com.saerling.omnibook.ui.screens.highlight
import com.saerling.omnibook.ui.screens.normalizeHandle
import com.saerling.omnibook.ui.screens.searchWords
import com.saerling.omnibook.ui.videos
import com.saerling.omnibook.ui.visible
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** La lógica que no se ve: la mezcla, la unión de repetidos, la actividad agrupada, los hilos y las direcciones web. */
class MezclaTest {
    private val now = 1_765_000_000_000L
    private val bs = Muestra.bluesky(now)
    private val yt = Muestra.youtube(now)
    private val pools = mapOf(Network.BLUESKY to bs, Network.YOUTUBE to yt)
    private val apis = Network.apis.toSet()

    private fun hace(horas: Double) = now - (horas * 3_600_000).toLong()

    private val canalEnBluesky = Author("Navegadores Hoy", "@navegadoreshoy.bsky.social")
    private val titulo = "Zen, Floorp y LibreWolf: ¿cuál se queda en mi laptop?"

    /** El mismo canal avisa en Bluesky del video que subió a YouTube, con el mismo texto. */
    private val repetidos = mapOf(
        Network.BLUESKY to bs + Post("bs:aviso", Network.BLUESKY, canalEnBluesky, titulo, hace(2.9), likes = 30, reposts = 4),
        Network.YOUTUBE to yt,
    )

    @Test
    fun uneLaMismaPublicacionDeDosRedes() {
        val feed = Mixer.mix(repetidos, MixSettings(), apis, FeedFilter.All, now)
        val iguales = feed.filter { it.text == titulo }
        assertEquals(1, iguales.size)
        // Queda la que tiene más interacción (el video) y se anota que también está en Bluesky.
        assertEquals(Network.YOUTUBE, iguales.first().network)
        assertEquals(listOf(Network.BLUESKY), iguales.first().alsoOn)
    }

    @Test
    fun sinUnirSeVenLasDos() {
        val feed = Mixer.mix(repetidos, MixSettings(dedupe = false), apis, FeedFilter.All, now)
        assertEquals(2, feed.count { it.text == titulo })
    }

    @Test
    fun nuncaMuestraPatrocinados() {
        val conAnuncio = pools + (Network.BLUESKY to bs + bs.first().copy(id = "bs:anuncio", sponsored = true))
        val feed = Mixer.mix(conAnuncio, MixSettings(), apis, FeedFilter.All, now)
        assertFalse(feed.any { it.sponsored })
    }

    @Test
    fun ocultaRepublicaciones() {
        val con = Mixer.mix(pools, MixSettings(), apis, FeedFilter.All, now)
        assertTrue(con.any { it.repostedBy != null })
        val sin = Mixer.mix(pools, MixSettings(hideReposts = true), apis, FeedFilter.All, now)
        assertFalse(sin.any { it.repostedBy != null })
    }

    @Test
    fun equilibradoIntercalaLasRedes() {
        val feed = Mixer.mix(pools, MixSettings(order = FeedOrder.BALANCED), apis, FeedFilter.All, now)
        assertEquals(bs.size + yt.size, feed.size)
        // Bluesky pesa 55 y YouTube 45: van alternadas mientras haya de las dos.
        assertEquals(
            listOf(Network.BLUESKY, Network.YOUTUBE, Network.BLUESKY, Network.YOUTUBE, Network.BLUESKY, Network.YOUTUBE),
            feed.take(6).map { it.network },
        )
    }

    @Test
    fun cronologicoVaDeLoNuevoALoViejo() {
        val feed = Mixer.mix(pools, MixSettings(), apis, FeedFilter.All, now)
        assertEquals(feed.sortedByDescending { it.createdAt }, feed)
    }

    @Test
    fun apagarUnaRedLaSaca() {
        val feed = Mixer.mix(pools, MixSettings(enabled = Network.entries.toSet() - Network.YOUTUBE), apis, FeedFilter.All, now)
        assertTrue(feed.isNotEmpty())
        assertFalse(feed.any { it.network == Network.YOUTUBE })
    }

    @Test
    fun pesoCeroTambienLaSaca() {
        val pesos = MixSettings().weights + (Network.BLUESKY to 0)
        val feed = Mixer.mix(pools, MixSettings(weights = pesos), apis, FeedFilter.All, now)
        assertTrue(feed.all { it.network == Network.YOUTUBE })
    }

    @Test
    fun soloEntranLasRedesConectadas() {
        val feed = Mixer.mix(pools, MixSettings(), setOf(Network.BLUESKY), FeedFilter.All, now)
        assertEquals(bs.size, feed.size)
    }

    @Test
    fun feedPropioPorPalabras() {
        val dev = CustomFeed.defaults.first { it.id == "dev" }
        val feed = Mixer.mix(pools, MixSettings(), apis, FeedFilter.Custom(dev), now)
        assertTrue(feed.isNotEmpty())
        assertTrue(feed.all { Mixer.matchesKeywords(it, dev.keywords) })
        assertTrue(feed.any { it.network == Network.YOUTUBE && it.text.startsWith("Zen, Floorp") })
    }

    @Test
    fun agrupaLosMeGustaDeUnaPublicacion() {
        val agrupada = Muestra.estado(now).activity
        val g = agrupada.single { it.id.startsWith("grupo:") }
        assertEquals(3, g.actorCount)
        assertEquals("Hi-Fi Club, Rust en Español y 1 más", g.who)
        assertEquals("3 me gusta en", g.meta)
        assertEquals(Network.BLUESKY, g.network)
        assertTrue(g.isNew)
        // Los demás avisos no se tocan, y todo queda de lo nuevo a lo viejo.
        assertEquals(5, agrupada.size)
        assertEquals(agrupada.sortedByDescending { it.createdAt }, agrupada)
    }

    @Test
    fun unSoloMeGustaQuedaComoVino() {
        val solo = ActivityItem("x", ActivityKind.LIKE, Network.BLUESKY, listOf(canalEnBluesky), 1, "Navegadores Hoy", "le gustó tu publicación", null, "Hola", now, true)
        assertEquals(listOf(solo), Mixer.groupActivity(listOf(solo)))
    }

    @Test
    fun videosJuntaBlueskyYShorts() {
        val s = Muestra.estado(now)
        val v = s.videos()
        assertEquals(Network.BLUESKY, v.first().network)
        assertTrue(v.all { it.network == Network.BLUESKY || it.video?.vertical == true })
        assertEquals(3, v.size)
    }

    @Test
    fun soloCuentanLasRedesConCuenta() {
        val s = AppState(youtube = Muestra.estado(now).youtube)
        assertEquals(listOf(Network.YOUTUBE), s.visible())
        assertFalse(s.isConnected(Network.BLUESKY))
        // Las redes web nunca cuentan como conectadas: se ven en su web.
        assertFalse(Network.webs.any { Muestra.estado(now).isConnected(it) })
    }

    @Test
    fun partePublicacionesLargasEnHilo() {
        val text = (1..120).joinToString(" ") { "palabra$it" }
        val parts = RichText.split(text, 300)
        assertTrue(parts.size > 1)
        parts.forEachIndexed { i, p ->
            assertTrue(RichText.graphemes(p) <= 300)
            assertTrue(p.endsWith("(${i + 1}/${parts.size})"))
        }
        assertEquals(parts.size, RichText.threadSize(text, 300))
        assertEquals(1, RichText.threadSize("corto", 300))
    }

    @Test
    fun enlacesYEtiquetasClicables() = runBlocking {
        val facets = RichText.facets("Mira https://bsky.app y #nord, saludos a @alguien.bsky.social") { null }
        assertEquals(2, facets.size)
    }

    @Test
    fun busquedaSinTildes() {
        assertEquals(listOf("diseno", "nord"), searchWords("Diseño NORD a"))
        val marked = highlight("Un diseño en Nord", searchWords("diseno"))
        assertEquals("Un diseño en Nord", marked.text)
        assertEquals(1, marked.spanStyles.size)
        assertEquals(3, marked.spanStyles.first().start)
        assertEquals(9, marked.spanStyles.first().end)
    }

    @Test
    fun usuarioDeBluesky() {
        assertEquals("ana.bsky.social", normalizeHandle(" @ana "))
        assertEquals("ana.com", normalizeHandle("ana.com"))
        assertEquals("ana@correo.com", normalizeHandle("ana@correo.com"))
    }

    @Test
    fun duracionesDeYouTube() {
        assertEquals(3723, YouTubeSource.parseDuration("PT1H2M3S"))
        assertEquals(45, YouTubeSource.parseDuration("PT45S"))
        assertEquals(600, YouTubeSource.parseDuration("PT10M"))
        assertEquals(90_000, YouTubeSource.parseDuration("P1DT1H"))
        assertEquals(0, YouTubeSource.parseDuration("P0D"))
        assertEquals(0, YouTubeSource.parseDuration(null))
        assertEquals(0, YouTubeSource.parseDuration("no es una duración"))
        assertEquals("0:45", YouTubeSource.clock(45))
        assertEquals("10:00", YouTubeSource.clock(600))
        assertEquals("1:02:03", YouTubeSource.clock(3723))
    }

    @Test
    fun leeLaUltimaVersionDeGitHub() {
        val json = """
            {"tag_name": "v0.1.9", "html_url": "https://github.com/Saerling/Omnibook/releases/tag/v0.1.9",
             "body": "Actualizar desde la app\n\n- Busca versiones nuevas al abrir\n\nCo-Authored-By: Claude <noreply@anthropic.com>\nClaude-Session: https://claude.ai/code/x",
             "assets": [{"name": "Omnibook-0.1.9.apk", "size": 4328698,
                         "url": "https://api.github.com/repos/Saerling/Omnibook/releases/assets/1",
                         "browser_download_url": "https://github.com/Saerling/Omnibook/releases/download/v0.1.9/Omnibook-0.1.9.apk"}]}
        """.trimIndent()
        val r = Updater.parse(json)!!
        assertEquals(9, r.code)
        assertEquals("0.1.9", r.version)
        assertEquals(4_328_698L, r.size)
        assertEquals("Actualizar desde la app\n\n- Busca versiones nuevas al abrir", r.notes)
        assertTrue(r.apkUrl.endsWith("/v0.1.9/Omnibook-0.1.9.apk"))
        assertEquals("https://api.github.com/repos/Saerling/Omnibook/releases/assets/1", r.apiUrl)
        // Sin APK adjunto o con una respuesta rara no hay nada que instalar.
        assertNull(Updater.parse("""{"tag_name": "v0.1.10", "assets": []}"""))
        assertNull(Updater.parse("no es json"))
        assertEquals("La versión instalada es más nueva que esta.", Updater.explain("INSTALL_FAILED_VERSION_DOWNGRADE"))
    }

    @Test
    fun buscarYPublicarEnLaWebDeCadaRed() {
        assertEquals(listOf(Network.BLUESKY, Network.YOUTUBE), Network.apis)
        assertEquals(listOf(Network.THREADS, Network.INSTAGRAM, Network.X, Network.TIKTOK), Network.webs)
        assertEquals(listOf("threads.com", "instagram.com", "x.com", "tiktok.com"), Network.webs.map { it.domain })
        assertEquals("https://www.threads.com/search?q=dise%C3%B1o%20nord&serp_type=default", Network.THREADS.searchUrl("diseño nord"))
        assertEquals("https://x.com/search?q=%23nord&src=typed_query", Network.X.searchUrl("#nord"))
        assertEquals("https://www.tiktok.com/search?q=plumas%20fuente", Network.TIKTOK.searchUrl("plumas fuente"))
        assertEquals("https://www.instagram.com/explore/search/keyword/?q=nord", Network.INSTAGRAM.searchUrl("nord"))
        assertEquals("https://x.com/intent/tweet?text=hola%20mundo%20%26%20m%C3%A1s", Network.X.composeUrl("hola mundo & más"))
        assertEquals("https://www.threads.com/intent/post?text=hola", Network.THREADS.composeUrl("hola"))
        assertNull(Network.INSTAGRAM.composeUrl("hola"))
        assertNull(Network.TIKTOK.composeUrl("hola"))
    }
}
