package com.saerling.omnibook.data

import android.content.Context
import com.saerling.omnibook.data.bluesky.BlueskyClient
import com.saerling.omnibook.data.bluesky.BlueskySource
import com.saerling.omnibook.data.demo.DemoData
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/** Conecta las piezas: ajustes, sesión de Bluesky y la fuente de cada red. */
class AppContainer(context: Context) {
    val app: Context = context.applicationContext
    val settings = SettingsStore(app)
    val sessions = SessionStore(app)
    val bluesky = BlueskyClient(sessions)
    val demo = DemoData()
    val blueskySource = BlueskySource(bluesky)
    private val demoSources = Network.entries.associateWith { DemoSource(it, demo) }

    /** Bluesky es real cuando hay sesión; el resto de redes funciona en modo demostración. */
    fun isReal(n: Network): Boolean = n == Network.BLUESKY && bluesky.session != null

    fun source(n: Network): SocialSource = if (isReal(n)) blueskySource else demoSources.getValue(n)

    suspend fun publish(
        text: String,
        images: List<ImageData>,
        targets: List<Network>,
        replyTo: PostRef?,
    ): List<Pair<Network, Result<String>>> = coroutineScope {
        targets.map { n ->
            async { n to runCatching { source(n).publish(text, images, if (isReal(n)) replyTo else null) } }
        }.awaitAll()
    }
}
