package com.saerling.omnibook.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

private val Context.ajustes by preferencesDataStore(name = "ajustes")
private val Context.sesion by preferencesDataStore(name = "sesion")
private val Context.youtube by preferencesDataStore(name = "youtube")

/** Guarda la mezcla, los filtros y lo que el usuario abre (para el orden «lo que más abres»). */
class SettingsStore(private val context: Context) {
    // Leer los guardados (JSON) no pasa por el hilo de la pantalla, y si nada cambió no se avisa.
    val flow: Flow<MixSettings> = context.ajustes.data.map { decode(it) }.distinctUntilChanged().flowOn(Dispatchers.Default)

    suspend fun update(f: (MixSettings) -> MixSettings) {
        context.ajustes.edit { p ->
            val old = decode(p)
            encode(old, f(old), p)
        }
    }

    private fun decode(p: Preferences): MixSettings {
        val d = MixSettings()
        val off = p[OFF] ?: emptySet()
        return MixSettings(
            weights = Network.entries.associateWith { p[intPreferencesKey("w2_${it.mono}")] ?: it.defaultWeight },
            enabled = Network.entries.filter { it.mono !in off }.toSet(),
            order = p[ORDER]?.let { o -> FeedOrder.entries.firstOrNull { it.name == o } } ?: d.order,
            dedupe = p[DEDUPE] ?: d.dedupe,
            hideReposts = p[HIDE_REPOSTS] ?: d.hideReposts,
            blurSensitive = p[BLUR] ?: d.blurSensitive,
            customFeeds = p[FEEDS]?.let { readFeeds(it) } ?: d.customFeeds,
            recents = p[RECENTS]?.let { readList(it) } ?: d.recents,
            hiddenColumns = p[HIDDEN]?.mapNotNull { Network.fromMono(it) }?.toSet() ?: d.hiddenColumns,
            desktopWeb = p[DESKTOP]?.mapNotNull { Network.fromMono(it) }?.toSet() ?: d.desktopWeb,
            saved = p[SAVED] ?: emptySet(),
            savedItems = p[SAVED_ITEMS]?.let { readSaved(it) } ?: emptyList(),
            collections = p[COLLECTIONS]?.let { readList(it) } ?: d.collections,
            affinity = p[AFFINITY]?.let { readMap(it) } ?: emptyMap(),
            theme = p[THEME]?.let { t -> ThemeMode.entries.firstOrNull { it.name == t } } ?: d.theme,
            seenAt = p[SEEN]?.let { readTimes(it) } ?: emptyMap(),
            readIds = p[READ] ?: emptySet(),
            glass = p[GLASS]?.let { g -> GlassLevel.entries.firstOrNull { it.name == g } } ?: d.glass,
        )
    }

    /** Solo escribe lo que cambió: abrir una publicación ya no vuelve a armar el JSON de todos tus guardados. */
    private fun encode(old: MixSettings, s: MixSettings, p: MutablePreferences) {
        Network.entries.forEach { p[intPreferencesKey("w2_${it.mono}")] = s.weights[it] ?: it.defaultWeight }
        p[OFF] = Network.entries.filter { it !in s.enabled }.map { it.mono }.toSet()
        p[ORDER] = s.order.name
        p[THEME] = s.theme.name
        p[GLASS] = s.glass.name
        p[DEDUPE] = s.dedupe
        p[HIDE_REPOSTS] = s.hideReposts
        p[BLUR] = s.blurSensitive
        if (s.seenAt != old.seenAt) p[SEEN] = buildJsonObject { s.seenAt.forEach { (n, t) -> put(n.mono, t) } }.toString()
        if (s.readIds != old.readIds) p[READ] = s.readIds
        if (s.customFeeds != old.customFeeds) p[FEEDS] = buildJsonArray {
            s.customFeeds.forEach { f ->
                addJsonObject {
                    put("id", f.id)
                    put("name", f.name)
                    putJsonArray("k") { f.keywords.forEach { add(it) } }
                }
            }
        }.toString()
        if (s.recents != old.recents) p[RECENTS] = buildJsonArray { s.recents.forEach { add(it) } }.toString()
        p[HIDDEN] = s.hiddenColumns.map { it.mono }.toSet()
        p[DESKTOP] = s.desktopWeb.map { it.mono }.toSet()
        if (s.saved != old.saved) p[SAVED] = s.saved
        if (s.savedItems != old.savedItems) p[SAVED_ITEMS] = buildJsonArray {
            s.savedItems.forEach { i ->
                val q = i.post
                addJsonObject {
                    put("id", q.id); put("n", q.network.mono); put("t", q.text); put("at", q.createdAt)
                    put("an", q.author.name); put("ah", q.author.handle); put("ac", q.author.avatarColor)
                    q.author.avatarUrl?.let { put("aa", it) }; q.author.did?.let { put("ad", it) }
                    q.url?.let { put("u", it) }; q.title?.let { put("ti", it) }; coverOf(q)?.let { put("c", it) }
                    q.video?.youtubeId?.let { put("yt", it) }
                    q.ref?.let { put("ru", it.uri); put("rc", it.cid); put("rru", it.rootUri); put("rrc", it.rootCid) }
                    put("l", q.likes); put("r", q.replies); put("rp", q.reposts)
                    i.collection?.let { put("col", it) }; put("sa", i.savedAt)
                }
            }
        }.toString()
        if (s.collections != old.collections) p[COLLECTIONS] = buildJsonArray { s.collections.forEach { add(it) } }.toString()
        if (s.affinity != old.affinity) p[AFFINITY] = buildJsonObject { s.affinity.forEach { (k, v) -> put(k, v) } }.toString()
    }

    private fun coverOf(q: Post): String? = when (val m = q.media) {
        is Media.Images -> m.items.firstOrNull()?.url
        is Media.Video -> m.cover.url
        is Media.Link -> m.cover?.url
        else -> null
    }

    private fun readSaved(s: String): List<SavedItem>? = runCatching {
        Json.parseToJsonElement(s).jsonArray.objs().mapNotNull { o ->
            val n = Network.fromMono(o.str("n") ?: "") ?: return@mapNotNull null
            val cover = o.str("c")?.let { Picture(url = it, aspect = 1.3f) }
            val yt = o.str("yt")
            val ru = o.str("ru")
            SavedItem(
                post = Post(
                    id = o.str("id") ?: return@mapNotNull null,
                    network = n,
                    author = Author(o.str("an") ?: "", o.str("ah") ?: "", o.num("ac") ?: 0xFF4A463F, o.str("aa"), o.str("ad")),
                    text = o.str("t") ?: "",
                    createdAt = o.num("at") ?: 0L,
                    media = when {
                        yt != null -> Media.Video(cover ?: Picture(), youtubeId = yt, vertical = false)
                        cover != null -> Media.Images(listOf(cover))
                        else -> null
                    },
                    likes = o.int("l") ?: 0, replies = o.int("r") ?: 0, reposts = o.int("rp") ?: 0,
                    url = o.str("u"), title = o.str("ti"),
                    ref = ru?.let { PostRef(it, o.str("rc") ?: "", o.str("rru") ?: it, o.str("rrc") ?: "") },
                ),
                collection = o.str("col"),
                savedAt = o.num("sa") ?: 0L,
            )
        }
    }.getOrNull()

    private fun readFeeds(s: String): List<CustomFeed>? = runCatching {
        Json.parseToJsonElement(s).jsonArray.objs().map { o ->
            CustomFeed(
                id = o.str("id") ?: "",
                name = o.str("name") ?: "",
                keywords = o.arr("k")?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.orEmpty(),
            )
        }
    }.getOrNull()

    private fun readList(s: String): List<String>? = runCatching {
        Json.parseToJsonElement(s).jsonArray.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
    }.getOrNull()

    private fun readMap(s: String): Map<String, Int>? = runCatching {
        Json.parseToJsonElement(s).jsonObject.mapValues { (it.value as? JsonPrimitive)?.intOrNull ?: 0 }
    }.getOrNull()

    private fun readTimes(s: String): Map<Network, Long>? = runCatching {
        Json.parseToJsonElement(s).jsonObject.mapNotNull { (k, v) ->
            val n = Network.fromMono(k) ?: return@mapNotNull null
            n to ((v as? JsonPrimitive)?.contentOrNull?.toLongOrNull() ?: return@mapNotNull null)
        }.toMap()
    }.getOrNull()

    private companion object {
        val READ = stringSetPreferencesKey("vistos")
        val SEEN = stringPreferencesKey("vistos_hasta")
        val OFF = stringSetPreferencesKey("off")
        val ORDER = stringPreferencesKey("orden")
        val THEME = stringPreferencesKey("tema")
        val GLASS = stringPreferencesKey("cristal")
        val DEDUPE = booleanPreferencesKey("unir")
        val HIDE_REPOSTS = booleanPreferencesKey("sin_republicaciones")
        val BLUR = booleanPreferencesKey("desenfocar")
        val FEEDS = stringPreferencesKey("feeds")
        val RECENTS = stringPreferencesKey("recientes")
        val HIDDEN = stringSetPreferencesKey("columnas_ocultas_v2")
        val DESKTOP = stringSetPreferencesKey("web_escritorio_v2")
        val SAVED = stringSetPreferencesKey("guardados")
        val SAVED_ITEMS = stringPreferencesKey("guardados_items")
        val COLLECTIONS = stringPreferencesKey("colecciones")
        val AFFINITY = stringPreferencesKey("afinidad")
    }
}

data class BskySession(val did: String, val handle: String, val accessJwt: String, val refreshJwt: String, val pds: String)

/** La sesión de Bluesky (tokens de la contraseña de app). Nunca se guarda la contraseña. */
class SessionStore(private val context: Context) {
    suspend fun load(): BskySession? {
        val p = context.sesion.data.first()
        val did = p[DID] ?: return null
        val access = p[ACCESS] ?: return null
        val refresh = p[REFRESH] ?: return null
        return BskySession(did, p[HANDLE] ?: "", access, refresh, p[PDS] ?: "https://bsky.social")
    }

    suspend fun save(s: BskySession?) {
        context.sesion.edit { p ->
            if (s == null) {
                p.clear()
            } else {
                p[DID] = s.did
                p[HANDLE] = s.handle
                p[ACCESS] = s.accessJwt
                p[REFRESH] = s.refreshJwt
                p[PDS] = s.pds
            }
        }
    }

    private companion object {
        val DID = stringPreferencesKey("did")
        val HANDLE = stringPreferencesKey("handle")
        val ACCESS = stringPreferencesKey("access")
        val REFRESH = stringPreferencesKey("refresh")
        val PDS = stringPreferencesKey("pds")
    }
}

/** Lo que se recuerda de la cuenta de YouTube (los tokens los guarda Google Play services, no la app). */
data class YouTubeAccount(val channelId: String?, val title: String, val avatar: String?)

class YouTubeStore(private val context: Context) {
    suspend fun load(): YouTubeAccount? {
        val p = context.youtube.data.first()
        if (p[CONNECTED] != true) return null
        return YouTubeAccount(p[CHANNEL], p[TITLE] ?: "YouTube", p[AVATAR])
    }

    /** Clave de API de YouTube (modo «solo ver», sin iniciar sesión con Google). */
    suspend fun key(): String? = context.youtube.data.first()[KEY]

    suspend fun saveKey(k: String?) {
        context.youtube.edit { p -> if (k == null) p.remove(KEY) else p[KEY] = k }
    }

    suspend fun save(a: YouTubeAccount?) {
        context.youtube.edit { p ->
            if (a == null) {
                val k = p[KEY]
                p.clear()
                if (k != null) p[KEY] = k
            } else {
                p[CONNECTED] = true
                a.channelId?.let { p[CHANNEL] = it }
                p[TITLE] = a.title
                a.avatar?.let { p[AVATAR] = it }
            }
        }
    }

    private companion object {
        val CONNECTED = booleanPreferencesKey("conectado")
        val CHANNEL = stringPreferencesKey("canal")
        val TITLE = stringPreferencesKey("titulo")
        val AVATAR = stringPreferencesKey("avatar")
        val KEY = stringPreferencesKey("clave_api")
    }
}
