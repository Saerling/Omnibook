package com.saerling.omnibook

import com.saerling.omnibook.data.FeedFilter
import com.saerling.omnibook.data.FeedOrder
import com.saerling.omnibook.data.MixSettings
import com.saerling.omnibook.data.Mixer
import com.saerling.omnibook.data.Network
import com.saerling.omnibook.data.bluesky.RichText
import com.saerling.omnibook.data.demo.DemoData
import com.saerling.omnibook.ui.screens.highlight
import com.saerling.omnibook.ui.screens.normalizeHandle
import com.saerling.omnibook.ui.screens.searchWords
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** La lógica que no se ve: la mezcla, la unión de repetidos, la actividad agrupada y los hilos. */
class MezclaTest {
    private val now = 1_765_000_000_000L
    private val demo = DemoData(now)
    private val pools = Network.entries.associateWith { demo.posts(it) }
    private val all = Network.entries.toSet()

    @Test
    fun uneLaMismaPublicacionDeVariasRedes() {
        val feed = Mixer.mix(pools, MixSettings(), all, FeedFilter.All, now)
        val mateo = feed.filter { it.author.name == "Mateo Ferro" && it.text.startsWith("Una semana con cada navegador") }
        assertEquals(1, mateo.size)
        assertEquals(Network.X, mateo.first().network)
        assertEquals(listOf(Network.THREADS, Network.BLUESKY), mateo.first().alsoOn)
    }

    @Test
    fun sinUnirSeVenLasTres() {
        val feed = Mixer.mix(pools, MixSettings(dedupe = false), all, FeedFilter.All, now)
        assertEquals(3, feed.count { it.text.startsWith("Una semana con cada navegador") })
    }

    @Test
    fun ocultaPatrocinados() {
        val sin = Mixer.mix(pools, MixSettings(), all, FeedFilter.All, now)
        assertFalse(sin.any { it.sponsored })
        val con = Mixer.mix(pools, MixSettings(hideSponsored = false), all, FeedFilter.All, now)
        assertTrue(con.any { it.id == "x:demo:ad1" })
    }

    @Test
    fun equilibradoIntercalaLasRedes() {
        val feed = Mixer.mix(pools, MixSettings(order = FeedOrder.BALANCED), all, FeedFilter.All, now)
        assertEquals(6, feed.take(6).map { it.network }.toSet().size)
    }

    @Test
    fun cronologicoVaDeLoNuevoALoViejo() {
        val feed = Mixer.mix(pools, MixSettings(), all, FeedFilter.All, now)
        assertEquals(feed.sortedByDescending { it.createdAt }, feed)
    }

    @Test
    fun apagarUnaRedLaSaca() {
        val feed = Mixer.mix(pools, MixSettings(enabled = all - Network.X), all, FeedFilter.All, now)
        assertFalse(feed.any { it.network == Network.X })
    }

    @Test
    fun agrupaLosMeGustaDeVariasRedes() {
        val grouped = Mixer.groupActivity(Network.entries.flatMap { demo.activity(it) })
        val g = grouped.single { it.id.startsWith("grupo:") }
        assertEquals(41, g.actorCount)
        assertEquals(setOf(Network.THREADS, Network.X, Network.BLUESKY), g.networks.toSet())
        assertEquals("41 me gusta en", g.meta)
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
}
