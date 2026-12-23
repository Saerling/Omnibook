package com.saerling.omnibook.ui

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import com.saerling.omnibook.data.ActivityItem
import com.saerling.omnibook.data.AppRelease
import com.saerling.omnibook.data.Author
import com.saerling.omnibook.data.FeedOrder
import com.saerling.omnibook.data.FeedTab
import com.saerling.omnibook.data.MixSettings
import com.saerling.omnibook.data.Network
import com.saerling.omnibook.data.Person
import com.saerling.omnibook.data.Post
import com.saerling.omnibook.data.PostRef
import com.saerling.omnibook.data.ProfileInfo
import com.saerling.omnibook.data.ThreadNode
import com.saerling.omnibook.data.YouTubeAccount

data class BskyAccount(val did: String, val handle: String, val displayName: String?, val avatar: String?)

data class SearchState(
    val query: String = "",
    val loading: Boolean = false,
    val people: List<Person> = emptyList(),
    val posts: List<Post> = emptyList(),
)

/** Versión nueva de Omnibook: la hoja de Actualizar, el aviso de Inicio y la tarjeta de Mezcla. */
data class UpdateState(
    val available: AppRelease? = null,
    val checking: Boolean = false,
    /** La última búsqueda manual no encontró nada nuevo. */
    val upToDate: Boolean = false,
    /** Descargando (0 a 1). */
    val progress: Float? = null,
    val installing: Boolean = false,
    /** Android mostró su ventana para confirmar. */
    val waitingUser: Boolean = false,
    val error: String? = null,
    val sheet: Boolean = false,
    /** Android todavía no deja que Omnibook instale apps (lo pregunta la primera vez). */
    val needsPermission: Boolean = false,
)

/** Respuestas de la publicación abierta. */
data class ThreadState(val postId: String? = null, val loading: Boolean = false, val nodes: List<ThreadNode> = emptyList(), val error: String? = null)

/** Perfil abierto. */
data class ProfileState(val key: String? = null, val loading: Boolean = false, val info: ProfileInfo? = null, val error: String? = null)

/** Mensajes directos de Bluesky: la lista de conversaciones. */
data class InboxState(
    val loading: Boolean = false,
    val convos: List<com.saerling.omnibook.data.bluesky.Convo> = emptyList(),
    val error: String? = null,
)

/** La conversación abierta (mensajes del más nuevo al más viejo). */
data class ChatState(
    val with: Author? = null,
    val convoId: String? = null,
    val loading: Boolean = false,
    val messages: List<com.saerling.omnibook.data.bluesky.ChatMessage> = emptyList(),
    val cursor: String? = null,
    val loadingOlder: Boolean = false,
    val sending: Boolean = false,
    val error: String? = null,
)

data class AppState(
    /** Ya se leyó lo guardado en el teléfono (cuentas y feed). */
    val ready: Boolean = false,
    val settings: MixSettings = MixSettings(),
    val account: BskyAccount? = null,
    val youtube: YouTubeAccount? = null,
    val youtubeBusy: Boolean = false,
    /** Cuando Google necesita mostrar su pantalla de permiso para YouTube. */
    val youtubeConsent: PendingIntent? = null,
    val pools: Map<Network, List<Post>> = emptyMap(),
    val loading: Boolean = false,
    val errors: Map<Network, String> = emptyMap(),
    /** Publicaciones que ya pasaron por la pantalla en esta sesión. */
    val readIds: Set<String> = emptySet(),
    val tabs: Map<Network, List<FeedTab>> = emptyMap(),
    val tabFeeds: Map<String, List<Post>> = emptyMap(),
    val tabLoading: Set<String> = emptySet(),
    /** Listas que están trayendo publicaciones más viejas (al llegar al final). «todo» es Inicio. */
    val moreLoading: Set<String> = emptySet(),
    val activity: List<ActivityItem> = emptyList(),
    val activityLoading: Boolean = false,
    val activityRead: Boolean = false,
    val followed: Set<String> = emptySet(),
    val search: SearchState = SearchState(),
    val toast: String? = null,
    val loginBusy: Boolean = false,
    val loginError: String? = null,
    val update: UpdateState = UpdateState(),
    val thread: ThreadState = ThreadState(),
    val profile: ProfileState = ProfileState(),
    val inbox: InboxState = InboxState(),
    val chat: ChatState = ChatState(),
    /** Webs con sesión (TikTok siempre: muestra «Para ti» sin cuenta). */
    val webSessions: Set<Network> = emptySet(),
    /** Publicación o perfil para abrir en la web de su red, dentro de la app. */
    val webOpen: Pair<Network, String>? = null,
) {
    /** Sin leer por red: lo que llegó después de tu última visita y todavía no has visto. */
    internal val fresh: Map<Network, Int> by lazy(LazyThreadSafetyMode.NONE) {
        pools.mapValues { (n, list) ->
            val since = settings.seenAt[n] ?: 0L
            list.count { it.createdAt > since && it.id !in readIds && com.saerling.omnibook.data.Mixer.shows(it, settings) }
        }
    }
}

/** Bluesky o YouTube con cuenta conectada; Threads, Instagram, X y TikTok con su sesión web. */
fun AppState.isConnected(n: Network): Boolean = when (n) {
    Network.BLUESKY -> account != null
    Network.YOUTUBE -> youtube != null
    else -> n in webSessions
}

/** Las redes que aportan publicaciones a Omnibook (feed mezclado, búsqueda, actividad). */
fun AppState.visible(): List<Network> = Network.entries.filter { isConnected(it) }
fun AppState.unread(n: Network): Int = if (!isConnected(n)) 0 else (fresh[n] ?: 0).coerceAtMost(99)
/** Lo que falta por leer en Inicio: las redes apagadas o en cero de la mezcla no cuentan. */
fun AppState.totalUnread(): Int = visible().filter { it in settings.enabled && (settings.weights[it] ?: 0) > 0 }.sumOf { unread(it) }
fun AppState.hasNewActivity(): Boolean = !activityRead && activity.any { it.isNew }
fun AppState.isSaved(p: Post): Boolean = p.id in settings.saved
fun tabKey(n: Network, tabId: String?): String = "${n.mono}|${tabId ?: ""}"

/** Si esa lista está trayendo publicaciones más viejas ([n] null: Inicio). */
fun AppState.loadingMore(n: Network?, tabId: String?): Boolean = (if (n == null) "todo|" else tabKey(n, tabId)) in moreLoading

/** Videos para la pestaña Videos: los de Bluesky y los Shorts de tus suscripciones de YouTube. */
fun AppState.videos(): List<Post> = visible()
    .flatMap { pools[it].orEmpty() }
    .filter { p ->
        val v = p.video
        v != null && (v.vertical || p.network == Network.BLUESKY || (p.network.isWeb && v.playlist != null))
    }
    .sortedByDescending { it.createdAt }

enum class Tab(val label: String) { HOME("Inicio"), NETWORKS("Redes"), VIDEOS("Videos"), SEARCH("Buscar"), ACTIVITY("Actividad") }

enum class Pref { DEDUPE, HIDE_REPOSTS, BLUR }

data class ReplyTarget(
    val ref: PostRef?,
    val network: Network,
    val who: String,
    val text: String,
    val url: String? = null,
    /** Citar en vez de responder (Bluesky). */
    val quote: Boolean = false,
)

data class PublishRequest(
    val text: String,
    val images: List<Uri>,
    val targets: List<Network>,
    val scheduleAt: Long?,
    val reply: ReplyTarget?,
)

/** Navegación entre pantallas (el dock, las hojas de Publicar y Mezcla y la de conectar Bluesky). */
class Nav(
    val openCompose: (ReplyTarget?) -> Unit = {},
    val openMix: () -> Unit = {},
    val openVideos: (String?) -> Unit = {},
    val goTab: (Tab) -> Unit = {},
    /** Vuelve a mostrar la portada (al tocar el nombre en Inicio). */
    val openCover: () -> Unit = {},
    val openLogin: () -> Unit = {},
    /** Abre la web de una red dentro de la app (en Redes), opcionalmente en una dirección dada. */
    val openWeb: (Network, String?) -> Unit = { _, _ -> },
)

/** Todo lo que la interfaz le pide a la app. Las pruebas de capturas usan [NoActions]. */
interface Actions {
    fun refresh() {}
    fun loadTabs(n: Network) {}
    fun loadTab(n: Network, tabId: String?, force: Boolean = false) {}

    fun loadInbox() {}

    /** Abre la web de una red dentro de la app, en esa dirección (por ejemplo sus mensajes). */
    fun openWebAt(n: Network, url: String) {}

    /** Abre la conversación con [with] ([convoId] si ya se conoce; si no, se busca o se crea). */
    fun openChat(with: Author, convoId: String?) {}
    fun refreshChat() {}
    fun loadOlderChat() {}
    fun sendChat(text: String) {}
    fun deletePost(p: Post) {}
    fun mute(a: Author, n: Network) {}

    /** Al llegar al final de una lista: trae lo anterior. [n] null es el feed de Inicio (todas las redes). */
    fun loadMore(n: Network?, tabId: String?) {}
    fun markSeen(n: Network) {}
    /** Estas publicaciones ya se vieron en la pantalla. */
    fun markRead(ids: Collection<String>) {}
    /** Al salir de la app: lo que hay hasta ahora cuenta como visto la próxima vez. */
    fun leaveApp() {}
    fun enterApp() {}
    fun toggleLike(p: Post) {}
    fun toggleRepost(p: Post) {}
    fun toggleSave(p: Post) {}
    fun open(p: Post) {}
    /** Cuenta una publicación abierta dentro de Omnibook (para el orden «lo que más abres»). */
    fun noteOpened(p: Post) {}
    fun loadThread(p: Post, force: Boolean = false) {}
    fun loadProfile(a: Author, n: Network) {}
    fun saveTo(p: Post, collection: String?) {}
    fun addCollection(name: String) {}
    fun reply(to: Post, text: String, onDone: () -> Unit) {}
    fun share(p: Post) {}
    fun openUrl(url: String) {}
    fun openNetworkApp(n: Network) {}
    fun search(q: String) {}
    fun addRecent(q: String) {}
    fun loadActivity() {}
    fun markActivityRead() {}
    fun followBack(item: ActivityItem) {}
    fun follow(author: Author, n: Network) {}
    fun publish(req: PublishRequest, onDone: (String) -> Unit) {}
    fun setWeight(n: Network, w: Int) {}
    fun setEnabled(n: Network, on: Boolean) {}
    fun setOrder(o: FeedOrder) {}
    fun setTheme(t: com.saerling.omnibook.data.ThemeMode) {}
    fun setGlass(g: com.saerling.omnibook.data.GlassLevel) {}
    fun setPref(p: Pref, on: Boolean) {}
    fun addCustomFeed(name: String, keywords: List<String>) {}
    fun removeCustomFeed(id: String) {}
    fun setColumnHidden(n: Network, hidden: Boolean) {}
    fun setDesktopWeb(n: Network, on: Boolean) {}
    fun login(handle: String, password: String) {}
    fun logout() {}
    fun connectYouTube() {}
    fun youTubeConsentResult(data: Intent?) {}
    fun consumeYouTubeConsent() {}
    fun disconnectYouTube() {}
    fun useYouTubeKey(key: String) {}
    fun checkWebSessions() {}
    fun consumeWebOpen() {}
    fun checkUpdate() {}
    fun openUpdate() {}
    fun installUpdate() {}
    fun dismissUpdate() {}
    fun toast(msg: String) {}
    fun consumeToast() {}
}

object NoActions : Actions
