package com.saerling.omnibook

import com.saerling.omnibook.data.Network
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
}
