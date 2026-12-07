package com.saerling.omnibook.ui

import android.net.Uri
import com.saerling.omnibook.data.ActivityItem
import com.saerling.omnibook.data.Author
import com.saerling.omnibook.data.FeedOrder
import com.saerling.omnibook.data.FeedTab
import com.saerling.omnibook.data.MixSettings
import com.saerling.omnibook.data.Mixer
import com.saerling.omnibook.data.Network
import com.saerling.omnibook.data.Person
import com.saerling.omnibook.data.Post
import com.saerling.omnibook.data.PostRef
import com.saerling.omnibook.data.demo.DemoData

data class BskyAccount(val did: String, val handle: String, val displayName: String?, val avatar: String?)

data class SearchState(
    val query: String = "zen browser",
    val loading: Boolean = false,
    val people: List<Person> = emptyList(),
    val posts: List<Post> = emptyList(),
)

data class AppState(
    val settings: MixSettings = MixSettings(),
    val account: BskyAccount? = null,
    val pools: Map<Network, List<Post>> = emptyMap(),
    val loading: Boolean = false,
    val errors: Map<Network, String> = emptyMap(),
    val seen: Set<Network> = emptySet(),
    val tabs: Map<Network, List<FeedTab>> = emptyMap(),
    val tabFeeds: Map<String, List<Post>> = emptyMap(),
    val tabLoading: Set<String> = emptySet(),
    val activity: List<ActivityItem> = emptyList(),
    val activityLoading: Boolean = false,
    val activityRead: Boolean = false,
    val followed: Set<String> = emptySet(),
    val search: SearchState = SearchState(),
    val toast: String? = null,
    val loginBusy: Boolean = false,
    val loginError: String? = null,
)

fun AppState.isReal(n: Network): Boolean = n == Network.BLUESKY && account != null
fun AppState.isDemo(n: Network): Boolean = !isReal(n)
fun AppState.visible(): List<Network> = Network.entries.filter { isReal(it) || settings.demoMode }
fun AppState.unread(n: Network): Int = when {
    n in seen -> 0
    isReal(n) -> (pools[n]?.size ?: 0).coerceAtMost(99)
    else -> n.demoUnread
}
fun AppState.totalUnread(): Int = visible().sumOf { unread(it) }
fun AppState.hasNewActivity(): Boolean = !activityRead && activity.any { it.isNew }
fun AppState.isSaved(p: Post): Boolean = p.id in settings.saved
fun tabKey(n: Network, tabId: String?): String = "${n.mono}|${tabId ?: ""}"

/** Videos verticales de todas las redes visibles (TikTok, Reels, Shorts y los videos de Bluesky). */
fun AppState.videos(): List<Post> = visible()
    .flatMap { pools[it].orEmpty() }
    .filter { p -> val v = p.video; v != null && (v.vertical || p.network == Network.BLUESKY) }
    .sortedByDescending { it.createdAt }

enum class Tab(val label: String) { HOME("Inicio"), NETWORKS("Redes"), VIDEOS("Videos"), SEARCH("Buscar"), ACTIVITY("Actividad") }

enum class Pref { DEDUPE, HIDE_REPOSTS, BLUR, HIDE_SPONSORED, DEMO }

data class ReplyTarget(val ref: PostRef?, val network: Network, val who: String, val text: String)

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
    val openLogin: () -> Unit = {},
)

/** Todo lo que la interfaz le pide a la app. Las pruebas de capturas usan [NoActions]. */
interface Actions {
    fun refresh() {}
    fun loadTabs(n: Network) {}
    fun loadTab(n: Network, tabId: String?, force: Boolean = false) {}
    fun markSeen(n: Network) {}
    fun toggleLike(p: Post) {}
    fun toggleRepost(p: Post) {}
    fun toggleSave(p: Post) {}
    fun open(p: Post) {}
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
    fun setPref(p: Pref, on: Boolean) {}
    fun addCustomFeed(name: String, keywords: List<String>) {}
    fun removeCustomFeed(id: String) {}
    fun setColumnHidden(n: Network, hidden: Boolean) {}
    fun login(handle: String, password: String) {}
    fun logout() {}
    fun toast(msg: String) {}
    fun consumeToast() {}
}

object NoActions : Actions

/** Estado completo de demostración, armado sin red ni disco (para las capturas). */
object DemoState {
    fun build(now: Long = System.currentTimeMillis()): AppState {
        val d = DemoData(now)
        val pools = Network.entries.associateWith { d.posts(it) }
        val tabs = Network.entries.associateWith { d.tabs(it) }
        val tabFeeds = Network.entries.associate { n -> tabKey(n, tabs.getValue(n).first().id) to d.posts(n) }
        val activity = Mixer.groupActivity(Network.entries.flatMap { d.activity(it) })
        val found = d.searchAll("zen browser")
        return AppState(
            pools = pools,
            tabs = tabs,
            tabFeeds = tabFeeds,
            activity = activity,
            search = SearchState("zen browser", false, found.people, found.posts),
        )
    }
}
