package com.saerling.omnibook.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import android.content.Context
import com.saerling.omnibook.data.bluesky.BlueskyClient
import com.saerling.omnibook.data.bluesky.BlueskySource
import com.saerling.omnibook.data.web.Harvester
import com.saerling.omnibook.data.web.WebFeedSource
import com.saerling.omnibook.data.youtube.YouTubeAuth
import com.saerling.omnibook.data.youtube.YouTubeClient
import com.saerling.omnibook.data.youtube.YouTubeSource
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/** Conecta las piezas: ajustes, cuentas y la fuente de cada red que entra por API. */
class AppContainer(context: Context) {
    val app: Context = context.applicationContext
    val settings = SettingsStore(app)
    val sessions = SessionStore(app)
    val bluesky = BlueskyClient(sessions)
    val blueskySource = BlueskySource(bluesky)
    val blueskyChat = com.saerling.omnibook.data.bluesky.BlueskyChat(bluesky)
    val youtubeStore = YouTubeStore(app)
    val youtubeAuth = YouTubeAuth(app)
    val youtube = YouTubeClient(youtubeAuth)
    val youtubeSource = YouTubeSource(youtube)
    val updater = Updater(app)
    val feedCache = FeedCache(app)
    val webReads = WebReads(app)

    /** Lo que tiene que terminar aunque la pantalla se cierre (guardar ajustes). */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val harvester = Harvester(app)
    val webSources: Map<Network, WebFeedSource> = Network.webs.associateWith { n -> WebFeedSource(n, harvester) { webReads.mark(n) } }

    /** Webs con sesión (o TikTok, que muestra «Para ti» sin cuenta). Lo actualiza el ViewModel. */
    @Volatile
    var webSessions: Set<Network> = emptySet()

    @Volatile
    var youtubeConnected: Boolean = false

    fun isConnected(n: Network): Boolean = when (n) {
        Network.BLUESKY -> bluesky.session != null
        Network.YOUTUBE -> youtubeConnected
        else -> n in webSessions
    }

    /** La fuente de una red conectada por API; null para las que se ven en su web. */
    fun source(n: Network): SocialSource? = when {
        !isConnected(n) -> null
        n == Network.BLUESKY -> blueskySource
        n == Network.YOUTUBE -> youtubeSource
        else -> webSources[n]
    }

    suspend fun publish(
        text: String,
        images: List<ImageData>,
        targets: List<Network>,
        replyTo: PostRef?,
    ): List<Pair<Network, Result<String>>> = coroutineScope {
        targets.map { n ->
            async {
                n to runCatching {
                    val s = source(n) ?: error("${n.label} no está conectada.")
                    s.publish(text, images, replyTo)
                }
            }
        }.awaitAll()
    }
}

/** Cuándo se leyó por última vez cada web: abrir la app otra vez enseguida no las vuelve a cargar. */
class WebReads(context: Context) {
    private val prefs by lazy { context.getSharedPreferences("lecturas", Context.MODE_PRIVATE) }
    fun mark(n: Network) = prefs.edit().putLong(n.mono, System.currentTimeMillis()).apply()
    fun recent(n: Network): Boolean = System.currentTimeMillis() - prefs.getLong(n.mono, 0L) in 0..FRESH_MS

    private companion object {
        const val FRESH_MS = 10 * 60_000L
    }
}
