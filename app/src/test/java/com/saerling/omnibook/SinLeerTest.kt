package com.saerling.omnibook

import com.saerling.omnibook.data.Mixer
import com.saerling.omnibook.data.Network
import com.saerling.omnibook.ui.totalUnread
import com.saerling.omnibook.ui.unread
import org.junit.Assert.assertEquals
import org.junit.Test

/** «Sin leer» cuenta lo que llegó después de la última visita y todavía no se ha visto. */
class SinLeerTest {
    private val base = Muestra.estado()
    private val posts = base.pools.getValue(Network.BLUESKY).sortedByDescending { it.createdAt }

    @Test fun laPrimeraVezTodoEstaSinLeer() = assertEquals(posts.size, base.unread(Network.BLUESKY))

    @Test fun loVistoYaNoCuenta() =
        assertEquals(posts.size - 2, base.copy(readIds = posts.take(2).map { it.id }.toSet()).unread(Network.BLUESKY))

    @Test fun soloCuentaLoPosteriorALaUltimaVisita() {
        val s = base.copy(settings = base.settings.copy(seenAt = mapOf(Network.BLUESKY to posts[1].createdAt)))
        assertEquals(posts.count { it.createdAt > posts[1].createdAt }, s.unread(Network.BLUESKY))
    }

    @Test fun losAnunciosYLasRedesApagadasNoCuentan() {
        val ads = base.copy(pools = mapOf(Network.BLUESKY to posts.mapIndexed { i, p -> if (i == 0) p.copy(sponsored = true) else p }))
        assertEquals(posts.size - 1, ads.totalUnread())
        assertEquals(0, ads.copy(settings = ads.settings.copy(enabled = emptySet())).totalUnread())
    }

    @Test fun laMismaEnOtraRedSeLeeJunta() {
        val p = posts.first()
        val q = p.copy(id = "x:1", network = Network.X)
        assertEquals(setOf("x:1"), Mixer.twins(listOf(p), mapOf(Network.BLUESKY to posts, Network.X to listOf(q))))
    }
}
