package com.saerling.omnibook.ui

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.saerling.omnibook.BuildConfig
import com.saerling.omnibook.OmnibookApp
import com.saerling.omnibook.data.ActivityItem
import com.saerling.omnibook.data.Author
import com.saerling.omnibook.data.CustomFeed
import com.saerling.omnibook.data.FeedOrder
import com.saerling.omnibook.data.FeedTab
import com.saerling.omnibook.data.ImageData
import com.saerling.omnibook.data.InstallEvent
import com.saerling.omnibook.data.MixSettings
import com.saerling.omnibook.data.Mixer
import com.saerling.omnibook.data.Network
import com.saerling.omnibook.data.Person
import com.saerling.omnibook.data.Post
import com.saerling.omnibook.data.ProfileInfo
import com.saerling.omnibook.data.SavedItem
import com.saerling.omnibook.data.ScheduledPostWorker
import com.saerling.omnibook.data.UpdateException
import com.saerling.omnibook.data.YouTubeAccount
import com.saerling.omnibook.data.bluesky.BlueskyException
import com.saerling.omnibook.data.web.NeedsLogin
import com.saerling.omnibook.data.web.WebSession
import com.saerling.omnibook.data.youtube.YouTubeAuth
import com.saerling.omnibook.data.youtube.YouTubeException
import com.saerling.omnibook.data.youtube.YouTubeGrant
import com.google.android.gms.common.api.ApiException
import com.saerling.omnibook.data.str
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import kotlin.math.max

class OmnibookViewModel(app: Application) : AndroidViewModel(app), Actions {
    private val c = (app as OmnibookApp).container
    private val _state = MutableStateFlow(AppState())
    val state: StateFlow<AppState> = _state.asStateFlow()
    private var searchJob: Job? = null

    /** Ya se leyó lo guardado (antes de eso no se sabe qué hay sin leer ni qué redes están conectadas). */
    private var started = false

    init {
        c.updater.justUpdated()?.let { v -> _state.update { it.copy(toast = "Omnibook se actualizó a la $v") } }
        watchInstall()
        startupUpdateCheck()
        viewModelScope.launch {
            // El feed de la última vez se lee mientras se restauran las cuentas: se ve al instante.
            val cached = async { c.feedCache.load() }
            val first = c.settings.flow.first()
            _state.update { it.copy(settings = first) }
            // Con lo guardado basta para pintar; el nombre y la foto de la cuenta llegan después, sin hacer esperar al feed.
            c.bluesky.restore()?.let { b -> _state.update { it.copy(account = BskyAccount(b.did, b.handle, null, null)) } }
            // Las cookies de las webs despiertan a Chromium: fuera del hilo de la pantalla, para abrir sin tirón.
            val sessions = withContext(Dispatchers.IO) { Network.webs.filter { WebSession.usable(it) }.toSet() }
            applyWebSessions(sessions, load = false)
            c.youtubeStore.key()?.let { c.youtube.apiKey = it }
            c.youtubeStore.load()?.let { yt ->
                c.youtubeConnected = true
                _state.update { it.copy(youtube = yt) }
            }
            val nets = _state.value.visible().toSet()
            val saved = cached.await().filterKeys { it in nets }
            _state.update { s -> s.copy(pools = saved + s.pools, readIds = s.readIds + first.readIds, ready = true) }
            saved.forEach { (n, list) -> c.webSources[n]?.seed(list) }
            started = true
            if (c.bluesky.session != null) launch { loadAccount() }
            // Las webs (lo más pesado) que se leyeron hace un momento no se vuelven a leer solas al abrir.
            refresh(skip = saved.filter { (n, l) -> n.isWeb && l.isNotEmpty() && c.webReads.recent(n) }.keys)
            loadActivity()
            c.settings.flow.drop(1).collect { s -> _state.update { it.copy(settings = s) } }
        }
    }

    // ---------- Carga ----------

    private suspend fun loadAccount() {
        val s = c.bluesky.session ?: return
        val acc = runCatching {
            val p = c.bluesky.profile()
            BskyAccount(s.did, p.str("handle") ?: s.handle, p.str("displayName")?.takeIf { it.isNotBlank() }, p.str("avatar"))
        }.getOrElse { BskyAccount(s.did, s.handle, null, null) }
        // Si mientras tanto se desconectó la cuenta (o venció), no se vuelve a poner.
        if (c.bluesky.session?.did == s.did) _state.update { it.copy(account = acc) }
    }

    /** Si el token de Bluesky ya no sirve, se avisa y hay que volver a conectarla. */
    private fun checkSession() {
        if (c.bluesky.session == null && _state.value.account != null) {
            _state.update { it.copy(account = null, toast = "La sesión de Bluesky venció. Vuelve a conectarla en Mezcla.") }
        }
    }

    private var refreshJob: Job? = null

    /** Cada red se pinta apenas llega (las webs tardan unos segundos más que Bluesky y YouTube). */
    override fun refresh() = refresh(skip = emptySet())

    private fun refresh(skip: Set<Network>) {
        // Una sola actualización a la vez: pedir otra reemplaza la que iba en camino.
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            val nets = _state.value.visible()
            _state.update { s -> s.copy(loading = true, pools = s.pools.filterKeys { it in nets }, errors = s.errors.filterKeys { it in nets }) }
            nets.filter { it !in skip }.map { n ->
                launch { loadPool(n) }
            }.joinAll()
            _state.update { it.copy(loading = false) }
            checkSession()
        }
    }

    private suspend fun loadPool(n: Network) {
        val r = attempt { source(n).feed(null).distinctBy { it.id } }
        if (r.isSuccess) c.webSources[n]?.let { web -> if (web.readAt > 0) readAt[n] = web.readAt }
        _state.update { s ->
            s.copy(
                // Si llega vacío (o falla), se queda lo que ya había en pantalla.
                pools = r.getOrNull()?.takeIf { it.isNotEmpty() || s.pools[n].isNullOrEmpty() }?.let { s.pools + (n to it) } ?: s.pools,
                errors = r.exceptionOrNull()?.let { e -> s.errors + (n to friendly(e)) } ?: (s.errors - n),
            )
        }
        if (r.isSuccess) {
            saveFeedSoon()
            // Si lo que llegó repite algo que ya leíste en otra red, también queda leído.
            readTwins(_state.value.readIds, mapOf(n to _state.value.pools[n].orEmpty()))
        }
    }

    private var saveJob: Job? = null

    /** Cuándo se leyó cada web que ya está en Inicio (se anota al guardar el feed, no antes). */
    private val readAt = HashMap<Network, Long>()

    /** Guarda el feed unos segundos después de la última red que llegó (una escritura, no seis). */
    private fun saveFeedSoon() {
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(4_000)
            c.feedCache.save(_state.value.pools)
            readAt.forEach { (n, at) -> c.webReads.mark(n, at) }
        }
    }

    /** Revisa en qué webs hay sesión (después de entrar o salir desde Redes) y carga las nuevas. */
    override fun checkWebSessions() {
        if (!started) return
        viewModelScope.launch {
            val now = withContext(Dispatchers.IO) { Network.webs.filter { WebSession.usable(it) }.toSet() }
            applyWebSessions(now, load = true)
        }
    }

    private fun applyWebSessions(now: Set<Network>, load: Boolean) {
        val before = _state.value.webSessions
        if (now == before) return
        c.webSessions = now
        (before - now).forEach { c.webSources[it]?.clearCache() }
        val changed = (before - now) + (now - before)
        _state.update { s ->
            s.copy(
                webSessions = now,
                pools = s.pools - (before - now),
                tabs = s.tabs - changed,
                tabFeeds = s.tabFeeds.filterKeys { k -> changed.none { k.startsWith(it.mono + "|") } },
            )
        }
        if (load) (now - before).forEach { n -> viewModelScope.launch { loadPool(n) } }
    }

    override fun consumeWebOpen() {
        _state.update { it.copy(webOpen = null) }
    }

    private fun openInWeb(n: Network, url: String?) {
        _state.update { it.copy(webOpen = n to (url ?: n.web)) }
    }

    override fun loadTabs(n: Network) {
        if (_state.value.tabs.containsKey(n)) return
        viewModelScope.launch {
            val t = runCatching { source(n).tabs() }.getOrNull()?.takeIf { it.isNotEmpty() } ?: listOf(FeedTab("", "Inicio"))
            _state.update { it.copy(tabs = it.tabs + (n to t)) }
        }
    }

    override fun loadTab(n: Network, tabId: String?, force: Boolean) {
        val key = tabKey(n, tabId)
        val s = _state.value
        if (key in s.tabLoading || (!force && s.tabFeeds.containsKey(key))) return
        viewModelScope.launch {
            _state.update { it.copy(tabLoading = it.tabLoading + key) }
            val r = runCatching { source(n).also { if (force) it.expire() }.feed(tabId).distinctBy { it.id } }
            _state.update { st ->
                st.copy(
                    tabLoading = st.tabLoading - key,
                    tabFeeds = r.getOrNull()?.let { st.tabFeeds + (key to it) } ?: st.tabFeeds,
                    errors = r.exceptionOrNull()?.let { e -> st.errors + (n to friendly(e)) } ?: (st.errors - n),
                )
            }
            checkSession()
        }
    }

    override fun loadMore(n: Network?, tabId: String?) {
        val key = if (n == null) HOME_MORE else tabKey(n, tabId)
        val s = _state.value
        if (key in s.moreLoading) return
        if (n == null) {
            val nets = s.visible().filter { it in s.settings.enabled && !s.pools[it].isNullOrEmpty() }
            if (nets.isEmpty()) return
            _state.update { it.copy(moreLoading = it.moreLoading + key) }
            viewModelScope.launch {
                nets.map { net ->
                    launch {
                        val got = runCatching { source(net).more(null) }.getOrNull().orEmpty()
                        if (got.isNotEmpty()) _state.update { st -> st.copy(pools = st.pools + (net to appendNew(st.pools[net].orEmpty(), got))) }
                    }
                }.joinAll()
                _state.update { it.copy(moreLoading = it.moreLoading - key) }
            }
            return
        }
        val current = s.tabFeeds[key] ?: s.pools[n].orEmpty()
        if (current.isEmpty()) return
        _state.update { it.copy(moreLoading = it.moreLoading + key) }
        viewModelScope.launch {
            val got = runCatching { source(n).more(tabId) }.getOrNull().orEmpty()
            _state.update { st ->
                val base = st.tabFeeds[key] ?: st.pools[n].orEmpty()
                st.copy(
                    moreLoading = st.moreLoading - key,
                    tabFeeds = if (got.isEmpty()) st.tabFeeds else st.tabFeeds + (key to appendNew(base, got)),
                )
            }
        }
    }

    private fun appendNew(have: List<Post>, got: List<Post>): List<Post> {
        val ids = have.mapTo(HashSet()) { it.id }
        return have + got.filter { ids.add(it.id) }
    }

    /** La fuente de una red conectada; si se desconectó a mitad de camino, falla con un mensaje claro. */
    private fun source(n: Network) = c.source(n) ?: throw IllegalStateException("${n.label} no está conectada.")

    override fun markSeen(n: Network) {
        markRead(_state.value.pools[n].orEmpty().map { it.id })
    }

    override fun markRead(ids: Collection<String>) {
        val s = _state.value
        val new = ids.filterTo(HashSet()) { it !in s.readIds }
        if (new.isEmpty()) return
        _state.update { it.copy(readIds = it.readIds + new) }
        readTwins(new, s.pools)
    }

    /** Inicio une las repetidas entre redes en una tarjeta: leer una es leerlas todas. */
    private fun readTwins(read: Set<String>, among: Map<Network, List<Post>>) {
        val s = _state.value
        if (!s.settings.dedupe || s.pools.size < 2) return
        viewModelScope.launch(Dispatchers.Default) {
            val twins = Mixer.twins(s.pools.values.flatten().filter { it.id in read }, among) - s.readIds
            if (twins.isNotEmpty()) _state.update { it.copy(readIds = it.readIds + twins) }
        }
    }

    /**
     * Al salir: la fecha avanza solo hasta donde no queda nada sin ver, y lo visto por encima se
     * guarda aparte. Así, lo que no pasó por la pantalla sigue sin leer la próxima vez.
     */
    override fun leaveApp() {
        c.harvester.leave()
        if (!started) return
        val s = _state.value
        val seen = s.pools.mapValues { (n, list) ->
            val since = s.settings.seenAt[n] ?: 0L
            val left = list.filter { it.createdAt > since && it.id !in s.readIds && Mixer.shows(it, s.settings) }
            if (left.isEmpty()) list.maxOfOrNull { it.createdAt }?.coerceAtLeast(since) ?: since else maxOf(since, left.minOf { it.createdAt } - 1)
        }
        val read = s.pools.flatMap { (n, list) -> list.filter { it.createdAt > (seen[n] ?: 0L) && it.id in s.readIds }.map { it.id } }.toSet()
        if (seen.any { (n, t) -> s.settings.seenAt[n] != t } || read != s.settings.readIds) {
            settings { it.copy(seenAt = it.seenAt + seen, readIds = read) }
        }
    }

    override fun enterApp() {
        c.harvester.enter()
    }

    // ---------- Publicaciones ----------

    private fun updatePost(id: String, f: (Post) -> Post) {
        _state.update { s ->
            fun List<Post>.upd(): List<Post> = map { if (it.id == id) f(it) else it }
            s.copy(
                pools = s.pools.mapValues { it.value.upd() },
                tabFeeds = s.tabFeeds.mapValues { it.value.upd() },
                search = s.search.copy(posts = s.search.posts.upd()),
                thread = s.thread.copy(nodes = s.thread.nodes.map { n -> n.copy(post = if (n.post.id == id) f(n.post) else n.post, children = n.children.upd()) }),
                profile = s.profile.copy(info = s.profile.info?.let { i -> i.copy(posts = i.posts.upd()) }),
                settings = s.settings.copy(savedItems = s.settings.savedItems.map { if (it.post.id == id) it.copy(post = f(it.post)) else it }),
            )
        }
    }

    /** Las reacciones van de una en una: si das y quitas rápido, el «quitar» espera a saber qué borrar. */
    private val reactions = Mutex()

    /** Como runCatching, pero si el trabajo se canceló no sigue como si nada. */
    private suspend fun <T> attempt(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    override fun toggleLike(p: Post) {
        if (p.id.startsWith("ytc:")) {
            toast("YouTube no deja dar me gusta a comentarios desde otras apps.")
            return
        }
        if (p.network.isWeb) {
            openInWeb(p.network, p.url)
            return
        }
        val target = !p.liked
        updatePost(p.id) { it.copy(liked = target, likes = (it.likes + if (target) 1 else -1).coerceAtLeast(0)) }
        viewModelScope.launch {
            attempt { reactions.withLock { source(p.network).setLike(findPost(p.id) ?: p, target) } }
                .onSuccess { np -> updatePost(p.id) { it.copy(likeUri = np.likeUri) } }
                .onFailure { e ->
                    updatePost(p.id) { it.copy(liked = p.liked, likes = p.likes) }
                    toast("No se pudo: ${friendly(e)}")
                }
        }
    }

    override fun toggleRepost(p: Post) {
        if (p.network.isWeb) {
            openInWeb(p.network, p.url)
            return
        }
        if (c.source(p.network)?.canRepost != true) {
            toast("${p.network.label} no tiene republicar.")
            return
        }
        val target = !p.reposted
        updatePost(p.id) { it.copy(reposted = target, reposts = (it.reposts + if (target) 1 else -1).coerceAtLeast(0)) }
        viewModelScope.launch {
            attempt { reactions.withLock { source(p.network).setRepost(findPost(p.id) ?: p, target) } }
                .onSuccess { np -> updatePost(p.id) { it.copy(repostUri = np.repostUri) } }
                .onFailure { e ->
                    updatePost(p.id) { it.copy(reposted = p.reposted, reposts = p.reposts) }
                    toast("No se pudo: ${friendly(e)}")
                }
        }
    }

    override fun toggleSave(p: Post) {
        val saved = p.id in _state.value.settings.saved
        settings {
            if (saved) it.copy(saved = it.saved - p.id, savedItems = it.savedItems.filterNot { i -> i.post.id == p.id })
            else it.copy(saved = it.saved + p.id, savedItems = listOf(SavedItem(p, null, System.currentTimeMillis())) + it.savedItems.filterNot { i -> i.post.id == p.id })
        }
        toast(if (saved) "Quitado de guardados" else "Guardado")
    }

    override fun saveTo(p: Post, collection: String?) {
        settings { s ->
            val rest = s.savedItems.filterNot { it.post.id == p.id }
            val old = s.savedItems.firstOrNull { it.post.id == p.id }
            s.copy(saved = s.saved + p.id, savedItems = listOf(SavedItem(p, collection, old?.savedAt ?: System.currentTimeMillis())) + rest)
        }
        toast(if (collection == null) "Guardado" else "Guardado en $collection")
    }

    override fun addCollection(name: String) {
        val n = name.trim()
        if (n.isEmpty()) return
        settings { if (n in it.collections) it else it.copy(collections = it.collections + n) }
    }

    override fun noteOpened(p: Post) {
        settings { s ->
            val aff = s.affinity.toMutableMap()
            aff["a:" + p.author.key] = (aff["a:" + p.author.key] ?: 0) + 1
            aff["n:" + p.network.mono] = (aff["n:" + p.network.mono] ?: 0) + 1
            s.copy(affinity = aff.entries.sortedByDescending { it.value }.take(300).associate { it.key to it.value })
        }
    }

    override fun loadThread(p: Post, force: Boolean) {
        val cur = _state.value.thread
        if (!force && cur.postId == p.id && (cur.loading || cur.nodes.isNotEmpty())) return
        _state.update { it.copy(thread = ThreadState(p.id, loading = true, nodes = if (cur.postId == p.id) cur.nodes else emptyList())) }
        if (c.source(p.network) == null || (p.network.isWeb && p.url == null)) {
            _state.update { it.copy(thread = ThreadState(p.id)) }
            return
        }
        viewModelScope.launch {
            runCatching { source(p.network).thread(p) }
                .onSuccess { nodes -> _state.update { s -> if (s.thread.postId == p.id) s.copy(thread = ThreadState(p.id, nodes = nodes)) else s } }
                .onFailure { e -> _state.update { s -> if (s.thread.postId == p.id) s.copy(thread = ThreadState(p.id, error = friendly(e))) else s } }
        }
    }

    override fun loadProfile(a: Author, n: Network) {
        val key = n.mono + ":" + a.key
        val mine = _state.value.pools[n].orEmpty().filter { it.author.key == a.key }
        _state.update { it.copy(profile = ProfileState(key, loading = true, info = ProfileInfo(a, posts = mine))) }
        val src = c.source(n) ?: run {
            _state.update { s -> s.copy(profile = s.profile.copy(loading = false)) }
            return
        }
        viewModelScope.launch {
            runCatching { src.profile(a) }
                .onSuccess { info ->
                    _state.update { s ->
                        if (s.profile.key != key) s
                        else s.copy(profile = ProfileState(key, info = info?.let { if (it.posts.isEmpty()) it.copy(posts = mine) else it.copy(posts = it.posts.distinctBy { q -> q.id }) } ?: ProfileInfo(a, posts = mine)))
                    }
                }
                .onFailure { e -> _state.update { s -> if (s.profile.key == key) s.copy(profile = s.profile.copy(loading = false, error = friendly(e))) else s } }
        }
    }

    override fun reply(to: Post, text: String, onDone: () -> Unit) {
        val t = text.trim()
        if (t.isEmpty()) return
        viewModelScope.launch {
            runCatching { source(to.network).publish(t, emptyList(), to.ref) }
                .onSuccess {
                    updatePost(to.id) { it.copy(replies = it.replies + 1) }
                    onDone()
                    toast("Respuesta publicada")
                    delay(1200)
                    refreshThreadFor(to)
                }
                .onFailure { e -> toast("No se pudo: ${friendly(e)}") }
        }
    }

    private fun refreshThreadFor(to: Post) {
        val root = _state.value.thread.postId ?: return
        val p = findPost(root) ?: to
        loadThread(p, force = true)
    }

    private fun findPost(id: String): Post? = _state.value.let { s ->
        (s.pools.values.flatten() + s.tabFeeds.values.flatten() + s.search.posts + s.settings.savedItems.map { it.post } + s.profile.info?.posts.orEmpty())
            .firstOrNull { it.id == id }
    }

    private fun startActivity(intent: Intent) {
        runCatching { getApplication<Application>().startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onFailure { toast("No hay una app para abrir esto.") }
    }

    override fun open(p: Post) {
        if (p.network.isWeb) openInWeb(p.network, p.url) else p.url?.let { openUrl(it) }
    }

    override fun share(p: Post) {
        val link = p.url
        val text = listOfNotNull(p.text.takeIf { it.isNotBlank() }, link).joinToString("\n\n")
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        startActivity(Intent.createChooser(send, "Compartir"))
    }

    override fun openUrl(url: String) {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }

    override fun openNetworkApp(n: Network) {
        val pm = getApplication<Application>().packageManager
        startActivity(pm.getLaunchIntentForPackage(n.appPackage) ?: Intent(Intent.ACTION_VIEW, Uri.parse(n.web)))
    }

    // ---------- Búsqueda ----------

    override fun search(q: String) {
        _state.update { it.copy(search = it.search.copy(query = q, loading = q.isNotBlank() && it.visible().isNotEmpty())) }
        searchJob?.cancel()
        if (q.isBlank()) {
            _state.update { it.copy(search = it.search.copy(loading = false, people = emptyList(), posts = emptyList())) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(350)
            val nets = _state.value.visible()
            if (nets.isEmpty()) return@launch
            _state.update { it.copy(search = it.search.copy(loading = true)) }
            // Bluesky responde al vuelo; YouTube gasta cuota, así que espera a que dejes de escribir.
            val cheap = nets.filter { c.source(it)?.expensiveSearch == false }
            val pricey = nets - cheap.toSet()
            val first = cheap.map { n -> async { attempt { source(n).search(q) }.getOrNull() } }.awaitAll().filterNotNull()
            publishSearch(first, done = pricey.isEmpty())
            if (pricey.isEmpty()) return@launch
            delay(850)
            // Las webs (Threads, Instagram, X, TikTok) tardan más: cada red se muestra en cuanto llega.
            val got = first.toMutableList()
            var left = pricey.size
            var firstError: Throwable? = null
            pricey.map { n ->
                launch {
                    val r = attempt { source(n).search(q) }
                    r.getOrNull()?.let { got += it }
                    if (n == Network.YOUTUBE) r.exceptionOrNull()?.let { if (firstError == null) firstError = it }
                    left--
                    publishSearch(got.toList(), done = left == 0)
                }
            }.joinAll()
            firstError?.let { toast(friendly(it)) }
        }
    }

    private fun publishSearch(res: List<com.saerling.omnibook.data.SearchResult>, done: Boolean) {
        val words = com.saerling.omnibook.data.Relevance.words(_state.value.search.query)
        val people = mergePeople(res.flatMap { it.people })
        // Primero lo que más coincide (autor o frase exacta), luego lo más nuevo.
        val posts = res.flatMap { it.posts }.distinctBy { it.id }
            .sortedWith(compareByDescending<Post> { com.saerling.omnibook.data.Relevance.score(it, words) }.thenByDescending { it.createdAt })
        _state.update { it.copy(search = it.search.copy(loading = !done, people = people, posts = posts)) }
    }

    private fun mergePeople(list: List<Person>): List<Person> {
        val out = ArrayList<Person>()
        for (p in list) {
            val i = out.indexOfFirst { it.id == p.id || Mixer.normalize(it.name) == Mixer.normalize(p.name) }
            if (i >= 0) out[i] = out[i].copy(networks = (out[i].networks + p.networks).distinct()) else out.add(p)
        }
        return out
    }

    override fun addRecent(q: String) {
        val t = q.trim()
        if (t.isEmpty()) return
        settings { s -> s.copy(recents = (listOf(t) + s.recents.filterNot { it.equals(t, ignoreCase = true) }).take(8)) }
    }

    // ---------- Actividad ----------

    private var activityJob: Job? = null

    override fun loadActivity() {
        // Pedirla otra vez (por ejemplo, al conectar una cuenta) reemplaza la que iba en camino.
        activityJob?.cancel()
        activityJob = viewModelScope.launch {
            _state.update { it.copy(activityLoading = true) }
            val nets = _state.value.visible()
            val all = nets.map { n -> async { attempt { source(n).activity() }.getOrNull().orEmpty() } }.awaitAll().flatten()
            val grouped = Mixer.groupActivity(all)
            _state.update { s ->
                // Si llegó algo que antes no estaba, vuelve a haber novedades aunque ya hubieras marcado todo como leído.
                val known = s.activity.mapTo(HashSet()) { it.id }
                val more = grouped.any { it.isNew && it.id !in known }
                s.copy(activity = grouped, activityLoading = false, activityRead = s.activityRead && !more)
            }
        }
        // Los mensajes van junto con la actividad (así se ve cuántos hay sin leer).
        if (c.bluesky.session != null) loadInbox()
    }

    // ---------- Mensajes directos (Bluesky) ----------

    override fun openWebAt(n: Network, url: String) = openInWeb(n, url)

    override fun loadInbox() {
        if (_state.value.inbox.loading) return
        viewModelScope.launch {
            _state.update { it.copy(inbox = it.inbox.copy(loading = true, error = null)) }
            val r = runCatching { c.blueskyChat.convos() }
            _state.update { s ->
                s.copy(inbox = s.inbox.copy(loading = false, convos = r.getOrNull() ?: s.inbox.convos, error = r.exceptionOrNull()?.let { chatError(it) }))
            }
        }
    }

    override fun openChat(with: Author, convoId: String?) {
        val cur = _state.value.chat
        if (cur.with?.did == with.did && cur.convoId != null && (cur.loading || cur.messages.isNotEmpty())) return
        _state.update { it.copy(chat = ChatState(with = with, convoId = convoId, loading = true)) }
        viewModelScope.launch {
            val r = runCatching {
                val id = convoId ?: c.blueskyChat.convoWith(with.did ?: error("Esta cuenta no acepta mensajes."))?.id
                    ?: error("No se pudo abrir la conversación.")
                id to c.blueskyChat.messages(id)
            }
            _state.update { s ->
                if (s.chat.with?.did != with.did) return@update s
                r.fold(
                    { (id, page) -> s.copy(chat = s.chat.copy(convoId = id, loading = false, messages = page.messages, cursor = page.cursor)) },
                    { e -> s.copy(chat = s.chat.copy(loading = false, error = chatError(e))) },
                )
            }
            r.getOrNull()?.first?.let { id ->
                c.blueskyChat.markRead(id)
                _state.update { s -> s.copy(inbox = s.inbox.copy(convos = s.inbox.convos.map { if (it.id == id) it.copy(unread = 0) else it })) }
            }
        }
    }

    /** Lo nuevo de la conversación abierta (se llama cada pocos segundos mientras está en pantalla). */
    override fun refreshChat() {
        val id = _state.value.chat.convoId ?: return
        viewModelScope.launch {
            val page = runCatching { c.blueskyChat.messages(id) }.getOrNull() ?: return@launch
            var fresh = false
            _state.update { s ->
                if (s.chat.convoId != id) return@update s
                val known = s.chat.messages.mapTo(HashSet()) { it.id }
                val add = page.messages.filter { it.id !in known }
                fresh = add.any { !it.mine }
                if (add.isEmpty()) s else s.copy(chat = s.chat.copy(messages = (add + s.chat.messages).sortedByDescending { it.at }))
            }
            if (fresh) c.blueskyChat.markRead(id)
        }
    }

    override fun loadOlderChat() {
        val ch = _state.value.chat
        val id = ch.convoId ?: return
        val cursor = ch.cursor ?: return
        if (ch.loadingOlder) return
        _state.update { it.copy(chat = it.chat.copy(loadingOlder = true)) }
        viewModelScope.launch {
            val page = runCatching { c.blueskyChat.messages(id, cursor) }.getOrNull()
            _state.update { s ->
                if (s.chat.convoId != id) return@update s
                val known = s.chat.messages.mapTo(HashSet()) { it.id }
                s.copy(
                    chat = s.chat.copy(
                        loadingOlder = false,
                        messages = s.chat.messages + page?.messages.orEmpty().filter { it.id !in known },
                        cursor = page?.cursor,
                    ),
                )
            }
        }
    }

    override fun sendChat(text: String) {
        val t = text.trim()
        val id = _state.value.chat.convoId ?: return
        if (t.isEmpty()) return
        _state.update { it.copy(chat = it.chat.copy(sending = true, error = null)) }
        viewModelScope.launch {
            val r = runCatching { c.blueskyChat.send(id, t) }
            _state.update { s ->
                if (s.chat.convoId != id) return@update s
                r.fold(
                    { m -> s.copy(chat = s.chat.copy(sending = false, messages = listOf(m) + s.chat.messages)) },
                    { e -> s.copy(chat = s.chat.copy(sending = false, error = chatError(e))) },
                )
            }
        }
    }

    private fun chatError(e: Throwable): String {
        val msg = e.message.orEmpty()
        return when {
            e is BlueskyException && (msg.contains("scope", true) || e.error == "InvalidToken") ->
                "Tu contraseña de app no tiene acceso a mensajes. Crea otra en Bluesky marcando «Permitir acceso a tus mensajes directos» y vuelve a conectar."
            else -> friendly(e)
        }
    }

    // ---------- Borrar y silenciar (Bluesky) ----------

    override fun deletePost(p: Post) {
        if (p.network != Network.BLUESKY || !p.mine) return
        viewModelScope.launch {
            runCatching { c.blueskySource.delete(p) }
                .onSuccess {
                    _state.update { s ->
                        fun List<Post>.sin() = filterNot { it.id == p.id }
                        s.copy(pools = s.pools.mapValues { it.value.sin() }, tabFeeds = s.tabFeeds.mapValues { it.value.sin() })
                    }
                    toast("Publicación borrada")
                }
                .onFailure { e -> toast(friendly(e)) }
        }
    }

    override fun mute(a: Author, n: Network) {
        val did = a.did
        if (n != Network.BLUESKY || did == null) return
        viewModelScope.launch {
            runCatching { c.blueskySource.mute(did) }
                .onSuccess {
                    _state.update { s ->
                        fun List<Post>.sin() = filterNot { it.network == Network.BLUESKY && it.author.did == did }
                        s.copy(pools = s.pools.mapValues { it.value.sin() }, tabFeeds = s.tabFeeds.mapValues { it.value.sin() })
                    }
                    toast("Silenciaste a ${a.name}")
                }
                .onFailure { e -> toast(friendly(e)) }
        }
    }

    override fun markActivityRead() {
        _state.update { it.copy(activityRead = true) }
        c.source(Network.BLUESKY)?.let { src -> viewModelScope.launch { runCatching { src.markSeen() } } }
    }

    override fun followBack(item: ActivityItem) {
        val n = item.network ?: return
        _state.update { it.copy(followed = it.followed + item.id) }
        val did = item.followDid
        val src = c.source(n)
        if (src != null && did != null) {
            viewModelScope.launch {
                runCatching { src.follow(did) }.onFailure { e ->
                    _state.update { it.copy(followed = it.followed - item.id) }
                    toast(friendly(e))
                }
            }
        }
    }

    override fun follow(author: Author, n: Network) {
        if (n.isWeb) {
            val h = author.handle.removePrefix("@")
            openInWeb(n, if (n == Network.THREADS) "https://www.threads.com/@$h" else n.web.substringBefore("/home").trimEnd('/') + "/" + (if (n == Network.TIKTOK) "@$h" else h))
            return
        }
        val key = author.key
        val already = key in _state.value.followed
        _state.update { it.copy(followed = if (already) it.followed - key else it.followed + key) }
        val did = author.did
        val src = c.source(n)
        if (!already && src != null && did != null) {
            viewModelScope.launch {
                runCatching { src.follow(did) }
                    .onSuccess { if (n == Network.YOUTUBE) toast("Suscrito a ${author.name}") }
                    .onFailure { e ->
                        _state.update { it.copy(followed = it.followed - key) }
                        toast(friendly(e))
                    }
            }
        }
    }

    // ---------- Publicar ----------

    override fun publish(req: PublishRequest, onDone: (String) -> Unit) {
        viewModelScope.launch {
            val images = withContext(Dispatchers.IO) { req.images.mapNotNull { loadImage(it) } }
            val n = req.targets.size
            if (n == 0) {
                onDone("")
                return@launch
            }
            val redes = if (n == 1) req.targets.first().label else "$n redes"
            val at = req.scheduleAt
            if (at != null) {
                val paths = withContext(Dispatchers.IO) {
                    val dir = File(getApplication<Application>().filesDir, "programadas").apply { mkdirs() }
                    images.mapIndexed { i, img ->
                        File(dir, "${System.currentTimeMillis()}_$i.jpg").apply { writeBytes(img.bytes) }.absolutePath
                    }
                }
                ScheduledPostWorker.schedule(getApplication(), req.text, req.targets, paths, at - System.currentTimeMillis())
                onDone("Programado en $redes")
                return@launch
            }
            val quote = req.reply?.takeIf { it.quote }?.ref
            val results = if (quote != null) {
                listOf(Network.BLUESKY to runCatching { c.blueskySource.publish(req.text, images, null, quote) })
            } else {
                c.publish(req.text, images, req.targets, req.reply?.ref)
            }
            val failed = results.filter { it.second.isFailure }
            refresh()
            onDone(
                if (failed.isEmpty()) {
                    "Publicado en $redes"
                } else {
                    val (net, r) = failed.first()
                    "Publicado en ${n - failed.size} de $n. ${net.label}: ${friendly(r.exceptionOrNull())}"
                },
            )
        }
    }

    /** Reduce la foto a 2000 px y menos de 1 MB (el límite de Bluesky). */
    private fun loadImage(uri: Uri): ImageData? = runCatching {
        val cr = getApplication<Application>().contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / sample > 2000) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return null
        var quality = 88
        var bytes: ByteArray
        do {
            val out = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.JPEG, quality, out)
            bytes = out.toByteArray()
            quality -= 10
        } while (bytes.size > 950_000 && quality > 30)
        ImageData(bytes, "image/jpeg", uri = uri.toString())
    }.getOrNull()

    // ---------- Ajustes ----------

    private fun settings(f: (MixSettings) -> MixSettings) {
        _state.update { it.copy(settings = f(it.settings)) }
        // Fuera del ViewModel: si la app se está cerrando, el guardado termina igual.
        c.scope.launch { c.settings.update(f) }
    }

    override fun setWeight(n: Network, w: Int) = settings { it.copy(weights = it.weights + (n to w.coerceIn(0, 100))) }

    override fun setEnabled(n: Network, on: Boolean) = settings { it.copy(enabled = if (on) it.enabled + n else it.enabled - n) }

    override fun setOrder(o: FeedOrder) = settings { it.copy(order = o) }

    override fun setTheme(t: com.saerling.omnibook.data.ThemeMode) = settings { it.copy(theme = t) }

    override fun setGlass(g: com.saerling.omnibook.data.GlassLevel) = settings { it.copy(glass = g) }

    override fun setPref(p: Pref, on: Boolean) {
        settings {
            when (p) {
                Pref.DEDUPE -> it.copy(dedupe = on)
                Pref.HIDE_REPOSTS -> it.copy(hideReposts = on)
                Pref.BLUR -> it.copy(blurSensitive = on)
            }
        }
    }

    override fun setDesktopWeb(n: Network, on: Boolean) =
        settings { it.copy(desktopWeb = if (on) it.desktopWeb + n else it.desktopWeb - n) }

    override fun addCustomFeed(name: String, keywords: List<String>) {
        if (name.isBlank() || keywords.isEmpty()) return
        settings { it.copy(customFeeds = it.customFeeds + CustomFeed("f${System.currentTimeMillis()}", name.trim(), keywords)) }
    }

    override fun removeCustomFeed(id: String) = settings { s -> s.copy(customFeeds = s.customFeeds.filterNot { it.id == id }) }

    override fun setColumnHidden(n: Network, hidden: Boolean) =
        settings { it.copy(hiddenColumns = if (hidden) it.hiddenColumns + n else it.hiddenColumns - n) }

    // ---------- Cuenta de Bluesky ----------

    override fun login(handle: String, password: String) {
        if (handle.isBlank() || password.isBlank()) {
            _state.update { it.copy(loginError = "Escribe tu usuario y la contraseña de app.") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(loginBusy = true, loginError = null) }
            val r = runCatching { c.bluesky.login(handle, password) }
            if (r.isSuccess) {
                loadAccount()
                c.blueskySource.clearCache()
                _state.update { s ->
                    s.copy(
                        loginBusy = false,
                        toast = "Bluesky conectada",
                        tabs = s.tabs - Network.BLUESKY,
                        tabFeeds = s.tabFeeds.filterKeys { !it.startsWith("bs|") },
                    )
                }
                refresh()
                loadActivity()
                search(_state.value.search.query)
            } else {
                val e = r.exceptionOrNull()
                _state.update { it.copy(loginBusy = false, loginError = friendly(e)) }
            }
        }
    }

    override fun logout() {
        viewModelScope.launch {
            c.bluesky.logout()
            c.blueskySource.clearCache()
            _state.update { s ->
                s.copy(
                    account = null,
                    pools = s.pools - Network.BLUESKY,
                    activity = emptyList(),
                    tabs = s.tabs - Network.BLUESKY,
                    tabFeeds = s.tabFeeds.filterKeys { !it.startsWith("bs|") },
                    toast = "Bluesky desconectada",
                )
            }
            saveFeedSoon()
            refresh()
            loadActivity()
        }
    }

    // ---------- Cuenta de YouTube ----------

    override fun connectYouTube() {
        if (_state.value.youtubeBusy) return
        viewModelScope.launch {
            _state.update { it.copy(youtubeBusy = true) }
            runCatching { c.youtubeAuth.authorize() }
                .onSuccess { g ->
                    when (g) {
                        is YouTubeGrant.Token -> finishYouTube()
                        is YouTubeGrant.NeedsConsent -> _state.update { it.copy(youtubeConsent = g.intent) }
                    }
                }
                .onFailure { e ->
                    _state.update { it.copy(youtubeBusy = false) }
                    toast(friendly(e))
                }
        }
    }

    override fun consumeYouTubeConsent() {
        _state.update { it.copy(youtubeConsent = null) }
    }

    override fun youTubeConsentResult(data: Intent?) {
        _state.update { it.copy(youtubeConsent = null) }
        viewModelScope.launch {
            if (data == null) {
                _state.update { it.copy(youtubeBusy = false) }
                toast("Se canceló la conexión con YouTube.")
                return@launch
            }
            runCatching { c.youtubeAuth.fromConsent(data) }
                .onSuccess { token ->
                    if (token != null) {
                        finishYouTube()
                    } else {
                        _state.update { it.copy(youtubeBusy = false) }
                        toast("YouTube no quedó conectado: Google no devolvió el permiso.")
                    }
                }
                .onFailure { e ->
                    // A veces Google ya dio el permiso aunque la pantalla falle: se pregunta una vez más, sin pantallas.
                    val again = runCatching { c.youtubeAuth.authorize() }.getOrNull()
                    if (again is YouTubeGrant.Token) {
                        finishYouTube()
                    } else {
                        _state.update { it.copy(youtubeBusy = false) }
                        toast(friendly(e))
                    }
                }
        }
    }

    private suspend fun finishYouTube() {
        c.youtube.apiKey = null
        c.youtubeStore.saveKey(null)
        c.youtubeConnected = true
        c.youtubeSource.clearCache()
        val me = runCatching { c.youtube.myChannel() }.getOrNull()
        val acc = YouTubeAccount(me?.id, me?.title?.takeIf { it.isNotBlank() } ?: "YouTube", me?.avatar)
        c.youtubeStore.save(acc)
        _state.update { s ->
            s.copy(
                youtube = acc,
                youtubeBusy = false,
                toast = "YouTube conectado",
                tabs = s.tabs - Network.YOUTUBE,
                tabFeeds = s.tabFeeds.filterKeys { !it.startsWith("yt|") },
                errors = s.errors - Network.YOUTUBE,
            )
        }
        refresh()
    }

    override fun useYouTubeKey(key: String) {
        val k = key.trim()
        if (k.length < 20) {
            toast("Esa clave no parece válida (empieza por «AIza…»).")
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(youtubeBusy = true) }
            c.youtube.apiKey = k
            runCatching { c.youtube.popular() }
                .onSuccess {
                    c.youtubeStore.saveKey(k)
                    c.youtubeConnected = true
                    c.youtubeSource.clearCache()
                    val acc = YouTubeAccount(null, "YouTube · solo ver", null)
                    c.youtubeStore.save(acc)
                    _state.update { s -> s.copy(youtube = acc, youtubeBusy = false) }
                    toast("YouTube conectado con tu clave de API")
                    refresh()
                }
                .onFailure { e ->
                    c.youtube.apiKey = null
                    _state.update { it.copy(youtubeBusy = false) }
                    toast("La clave no funcionó: ${friendly(e)}")
                }
        }
    }

    override fun disconnectYouTube() {
        viewModelScope.launch {
            c.youtube.apiKey = null
            c.youtubeStore.saveKey(null)
            runCatching { c.youtube.revoke() }
            c.youtubeConnected = false
            c.youtubeSource.clearCache()
            c.youtubeStore.save(null)
            _state.update { s ->
                s.copy(
                    youtube = null,
                    pools = s.pools - Network.YOUTUBE,
                    tabs = s.tabs - Network.YOUTUBE,
                    tabFeeds = s.tabFeeds.filterKeys { !it.startsWith("yt|") },
                    errors = s.errors - Network.YOUTUBE,
                    toast = "YouTube desconectado",
                )
            }
            saveFeedSoon()
        }
    }

    // ---------- Actualizaciones de Omnibook ----------

    private var updateJob: Job? = null

    /** Al abrir la app: si hay una versión nueva, aparece el aviso (y la hoja, si no la dejaste para después). */
    private fun startupUpdateCheck() {
        if (BuildConfig.DEBUG) return
        viewModelScope.launch {
            delay(2500)
            val r = runCatching { c.updater.latest() }.getOrNull() ?: return@launch
            if (r.code <= c.updater.currentCode) return@launch
            val ask = r.code != c.updater.dismissedCode
            _state.update { s -> s.copy(update = s.update.copy(available = r, sheet = ask, needsPermission = !c.updater.canInstall())) }
        }
    }

    /** Lo que responde Android al instalar. */
    private fun watchInstall() {
        viewModelScope.launch {
            c.updater.results.collect { e ->
                _state.update { s ->
                    val u = s.update
                    s.copy(
                        update = when (e) {
                            InstallEvent.WaitingUser -> u.copy(installing = true, waitingUser = true, error = null)
                            InstallEvent.Cancelled -> u.copy(installing = false, waitingUser = false, error = "Se canceló la instalación.")
                            InstallEvent.Done -> u.copy(installing = false, waitingUser = false, available = null, sheet = false)
                            is InstallEvent.Failed -> u.copy(installing = false, waitingUser = false, error = e.message)
                        },
                    )
                }
            }
        }
    }

    override fun checkUpdate() {
        if (_state.value.update.checking) return
        viewModelScope.launch {
            _state.update { s -> s.copy(update = s.update.copy(checking = true, upToDate = false, error = null)) }
            runCatching { c.updater.latest() }
                .onSuccess { r ->
                    val newer = r?.takeIf { it.code > c.updater.currentCode }
                    _state.update { s ->
                        s.copy(
                            update = s.update.copy(
                                checking = false,
                                available = newer,
                                upToDate = newer == null,
                                sheet = newer != null,
                                needsPermission = !c.updater.canInstall(),
                            ),
                        )
                    }
                }
                .onFailure { e -> _state.update { s -> s.copy(update = s.update.copy(checking = false, error = updateError(e))) } }
        }
    }

    override fun openUpdate() {
        _state.update { s -> s.copy(update = s.update.copy(sheet = true, needsPermission = !c.updater.canInstall())) }
    }

    /** Baja el APK y se lo pasa a Android. Con Android 12+ la app se cierra sola al quedar actualizada. */
    override fun installUpdate() {
        val r = _state.value.update.available ?: return
        if (_state.value.update.progress != null) return // ya está descargando
        updateJob?.cancel()
        updateJob = viewModelScope.launch {
            _state.update { s ->
                s.copy(update = s.update.copy(sheet = true, progress = 0f, installing = false, waitingUser = false, error = null))
            }
            try {
                val apk = c.updater.download(r) { p -> _state.update { s -> s.copy(update = s.update.copy(progress = p)) } }
                _state.update { s -> s.copy(update = s.update.copy(progress = null, installing = true)) }
                withContext(Dispatchers.IO) { c.updater.install(apk) }
                // Si Android no responde nada en un buen rato, se puede volver a intentar.
                delay(60_000)
                _state.update { s ->
                    val u = s.update
                    if (u.installing && !u.waitingUser) {
                        s.copy(update = u.copy(installing = false, error = "Android no terminó la instalación. Inténtalo otra vez."))
                    } else {
                        s
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { s -> s.copy(update = s.update.copy(progress = null, installing = false, error = updateError(e))) }
            }
        }
    }

    override fun dismissUpdate() {
        val u = _state.value.update
        // Cerrar mientras descarga la cancela; mientras Android instala, sigue sola.
        if (u.progress != null) updateJob?.cancel()
        u.available?.let { c.updater.dismissedCode = it.code }
        _state.update { s -> s.copy(update = s.update.copy(sheet = false, progress = null, error = null)) }
    }

    private fun updateError(e: Throwable): String = when (e) {
        is UpdateException -> e.message ?: "No se pudo actualizar."
        is IOException -> "Sin conexión a internet."
        else -> e.message ?: "No se pudo actualizar."
    }

    override fun toast(msg: String) {
        _state.update { it.copy(toast = msg) }
    }

    override fun consumeToast() {
        _state.update { it.copy(toast = null) }
    }

    private fun friendly(e: Throwable?): String = when (e) {
        null -> "Algo salió mal."
        is BlueskyException -> when {
            e.error == "AuthFactorTokenRequired" -> "Tu cuenta pide un código por correo. Usa una contraseña de app."
            e.error == "AuthenticationRequired" -> "Usuario o contraseña de app incorrectos."
            e.code == 401 && e.error != "ExpiredSession" && e.error != "NoSession" -> "Usuario o contraseña de app incorrectos."
            e.code == 429 -> "Bluesky pide esperar un momento antes de seguir."
            else -> e.message ?: "Error de Bluesky."
        }
        is YouTubeException -> when {
            e.reason == YouTubeAuth.NEEDS_CONSENT -> "Vuelve a conectar YouTube en Mezcla."
            e.reason == "quotaExceeded" -> "Se acabó la cuota diaria de YouTube; se renueva a medianoche (hora del Pacífico)."
            e.reason == "accessNotConfigured" || e.reason == "SERVICE_DISABLED" ->
                "Activa «YouTube Data API v3» en tu proyecto de Google Cloud."
            e.code == 401 || e.code == 403 -> "YouTube no dio permiso: ${e.message}"
            else -> e.message ?: "Error de YouTube."
        }
        is ApiException -> when (e.statusCode) {
            10 -> "Google no reconoce la app: revisa el cliente OAuth «Android» (paquete com.saerling.omnibook y la huella SHA-1)."
            7 -> "Sin conexión a internet."
            12501, 16 -> "Se canceló el permiso de Google."
            8 -> "Google falló al dar el permiso. Suele pasar si tu cuenta no está en «Usuarios de prueba» del proyecto de Google Cloud (o la app no está publicada). Revisa el paso 4 del README y vuelve a intentar."
            else -> "Google respondió con el código ${e.statusCode}."
        }
        is NeedsLogin -> e.message ?: "Inicia sesión desde Redes."
        is IOException -> "Sin conexión a internet."
        else -> e.message ?: "Algo salió mal."
    }

    private companion object {
        const val HOME_MORE = "todo|"
    }
}
