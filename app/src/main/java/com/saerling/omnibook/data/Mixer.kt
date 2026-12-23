package com.saerling.omnibook.data

import java.text.Normalizer
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max

sealed interface FeedFilter {
    data object All : FeedFilter
    data object Following : FeedFilter
    data class Custom(val feed: CustomFeed) : FeedFilter
}

/**
 * Arma el feed «Todo»: filtra, une las publicaciones repetidas entre redes y ordena
 * (cronológico, equilibrado según los pesos o «lo que más abres», calculado en el celular).
 */
object Mixer {
    private val MARKS = Regex("\\p{Mn}+")
    private val NON_WORD = Regex("[^a-z0-9#@ ]")
    private val SPACES = Regex("\\s+")

    fun normalize(s: String): String =
        Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
            .replace(MARKS, "")
            .replace(NON_WORD, " ")
            .replace(SPACES, " ")
            .trim()

    private fun words(s: String): Set<String> = normalize(s).split(' ').filter { it.length > 2 }.toSet()

    /** Mismo texto (o casi): más del 80 % de palabras en común. */
    fun similar(a: String, b: String): Boolean {
        val na = normalize(a)
        val nb = normalize(b)
        if (na.isEmpty() || nb.isEmpty()) return false
        if (na == nb) return true
        val wa = words(a)
        val wb = words(b)
        if (wa.size < 5 || wb.size < 5) return false
        val common = wa.intersect(wb).size.toDouble()
        return common / (wa.size + wb.size - common) >= 0.8
    }

    private fun baseHandle(h: String): String =
        h.lowercase().removePrefix("@").substringBefore('.').replace("_", "").replace("-", "")

    fun sameAuthor(a: Author, b: Author): Boolean =
        baseHandle(a.handle) == baseHandle(b.handle) || normalize(a.name) == normalize(b.name)

    /** Lo que se compara de cada publicación, normalizado una sola vez (normalizar es lo caro). */
    private class Keys(val handle: String, val name: String, val text: String, val words: Set<String>)

    private fun keysOf(p: Post): Keys {
        val text = normalize(p.text)
        return Keys(baseHandle(p.author.handle), normalize(p.author.name), text, text.split(' ').filter { it.length > 2 }.toSet())
    }

    /** Igual que [similar], pero con los textos ya normalizados. */
    private fun similarKeys(a: Keys, b: Keys): Boolean {
        if (a.text.isEmpty() || b.text.isEmpty()) return false
        if (a.text == b.text) return true
        if (a.words.size < 5 || b.words.size < 5) return false
        val (small, big) = if (a.words.size <= b.words.size) a.words to b.words else b.words to a.words
        val common = small.count { it in big }.toDouble()
        return common / (a.words.size + b.words.size - common) >= 0.8
    }

    /**
     * Si alguien publicó lo mismo en varias redes, queda una sola tarjeta con «también en».
     * Solo se comparan publicaciones del mismo autor (por usuario o por nombre): casi lineal
     * en vez de comparar todas contra todas.
     */
    fun dedupe(posts: List<Post>): List<Post> {
        val out = ArrayList<Post>(posts.size)
        val outKeys = ArrayList<Keys>(posts.size)
        val byHandle = HashMap<String, MutableList<Int>>()
        val byName = HashMap<String, MutableList<Int>>()
        for (p in posts.sortedByDescending { it.likes + it.reposts * 2 }) {
            val k = keysOf(p)
            val a = byHandle[k.handle].orEmpty()
            val b = byName[k.name].orEmpty()
            var i = -1
            var x = 0
            var y = 0
            // Recorre las dos listas (ya ordenadas) en orden, para quedarse con la primera que coincide.
            while (x < a.size || y < b.size) {
                val j = when {
                    y >= b.size -> a[x++]
                    x >= a.size -> b[y++]
                    a[x] < b[y] -> a[x++]
                    a[x] > b[y] -> b[y++]
                    else -> { y++; a[x++] }
                }
                val q = out[j]
                if (q.network != p.network && p.network !in q.alsoOn && similarKeys(outKeys[j], k)) {
                    i = j
                    break
                }
            }
            if (i >= 0) {
                out[i] = out[i].copy(alsoOn = out[i].alsoOn + p.network)
            } else {
                val idx = out.size
                out.add(p)
                outKeys.add(k)
                byHandle.getOrPut(k.handle) { ArrayList() }.add(idx)
                byName.getOrPut(k.name) { ArrayList() }.add(idx)
            }
        }
        return out
    }

    fun matchesKeywords(p: Post, keywords: List<String>): Boolean =
        matchesNormalized(p, keywords.map { normalize(it) }.filter { it.isNotEmpty() })

    private fun matchesNormalized(p: Post, keys: List<String>): Boolean {
        if (keys.isEmpty()) return false
        val t = normalize(p.text + " " + (p.title ?: "") + " " + p.author.name)
        return keys.any { t.contains(it) }
    }

    /** Lo que Inicio muestra: sin anuncios, y sin republicaciones si las ocultaste. */
    fun shows(p: Post, s: MixSettings): Boolean = (!s.hideReposts || p.repostedBy == null) && !p.sponsored

    /** Las mismas publicaciones en otras redes: Inicio las une en una tarjeta, así que se leen juntas. */
    fun twins(posts: List<Post>, pools: Map<Network, List<Post>>): Set<String> = buildSet {
        if (posts.isEmpty()) return@buildSet
        val read = posts.map { it to keysOf(it) }
        for (q in pools.values.flatten()) {
            // Primero el autor (barato); el texto solo se compara si es la misma persona.
            val handle = baseHandle(q.author.handle)
            val name = normalize(q.author.name)
            val same = read.filter { (p, k) -> p.network != q.network && (k.handle == handle || k.name == name) }
            if (same.isEmpty()) continue
            val key = keysOf(q)
            if (same.any { (_, k) -> similarKeys(k, key) }) add(q.id)
        }
    }

    fun mix(
        pools: Map<Network, List<Post>>,
        s: MixSettings,
        sources: Set<Network>,
        filter: FeedFilter,
        now: Long,
    ): List<Post> {
        var all = pools.filterKeys { it in sources && it in s.enabled && (s.weights[it] ?: 0) > 0 }.values.flatten()
        all = all.filter { shows(it, s) }
        all = when (filter) {
            FeedFilter.All -> all
            FeedFilter.Following -> all.filter { it.following }
            is FeedFilter.Custom -> {
                val keys = filter.feed.keywords.map { normalize(it) }.filter { it.isNotEmpty() }
                all.filter { matchesNormalized(it, keys) }
            }
        }
        if (s.dedupe) all = dedupe(all)
        return order(all, s, now)
    }

    fun order(posts: List<Post>, s: MixSettings, now: Long): List<Post> = when (s.order) {
        FeedOrder.CHRONO -> posts.sortedByDescending { it.createdAt }
        FeedOrder.BALANCED -> balanced(posts, s.weights)
        // Cada puntaje se calcula una vez (no en cada comparación del ordenamiento).
        FeedOrder.SMART -> posts.map { it to score(it, s, now) }.sortedByDescending { it.second }.map { it.first }
    }

    /** Reparto ponderado suave: cada red aparece en proporción a su peso, sin rachas largas de una sola. */
    private fun balanced(posts: List<Post>, weights: Map<Network, Int>): List<Post> {
        val queues = HashMap<Network, ArrayDeque<Post>>()
        posts.groupBy { it.network }.forEach { (n, list) -> queues[n] = ArrayDeque(list.sortedByDescending { it.createdAt }) }
        val current = HashMap<Network, Int>()
        val out = ArrayList<Post>(posts.size)
        while (true) {
            val active = queues.filterValues { it.isNotEmpty() }.keys.sortedBy { it.ordinal }
            if (active.isEmpty()) break
            val total = active.sumOf { max(1, weights[it] ?: 1) }
            var best: Network? = null
            for (n in active) {
                current[n] = (current[n] ?: 0) + max(1, weights[n] ?: 1)
                if (best == null || (current[n] ?: 0) > (current[best] ?: 0)) best = n
            }
            val b = best ?: break
            current[b] = (current[b] ?: 0) - total
            queues[b]?.removeFirst()?.let { out.add(it) }
        }
        return out
    }

    private fun score(p: Post, s: MixSettings, now: Long): Double {
        val ageHours = (now - p.createdAt).coerceAtLeast(0L) / 3_600_000.0
        val byAuthor = s.affinity["a:" + p.author.key] ?: 0
        val byNetwork = s.affinity["n:" + p.network.mono] ?: 0
        val weight = (s.weights[p.network] ?: 10) / 20.0
        return (1.0 + ln(1.0 + byAuthor) * 0.9 + ln(1.0 + byNetwork) * 0.3) * (0.5 + weight) * exp(-ageHours / 18.0)
    }

    fun whoText(actors: List<Author>, count: Int): String = when {
        count <= 1 || actors.size <= 1 -> actors.firstOrNull()?.name ?: "Alguien"
        count == 2 -> "${actors[0].name} y ${actors[1].name}"
        else -> "${actors[0].name}, ${actors[1].name} y ${count - 2} más"
    }

    /** Junta los «me gusta» y republicaciones de una misma publicación aunque vengan de redes distintas. */
    fun groupActivity(items: List<ActivityItem>): List<ActivityItem> {
        val reactions = items.filter { it.kind == ActivityKind.LIKE || it.kind == ActivityKind.REPOST }
        val rest = items.filter { it.kind != ActivityKind.LIKE && it.kind != ActivityKind.REPOST }
        val grouped = reactions
            .groupBy { r -> r.subjectText?.let { normalize(it) }?.takeIf { it.isNotEmpty() } ?: r.id }
            .values
            .map { g ->
                if (g.size == 1) {
                    g.first()
                } else {
                    val nets = g.mapNotNull { it.network }.distinct()
                    val actors = g.flatMap { it.actors }.distinctBy { it.key }
                    val count = g.sumOf { it.actorCount }
                    val latest = g.maxBy { it.createdAt }
                    val allLikes = g.all { it.kind == ActivityKind.LIKE }
                    latest.copy(
                        id = "grupo:" + latest.id,
                        network = nets.singleOrNull(),
                        networks = if (nets.size > 1) nets else emptyList(),
                        actors = actors,
                        actorCount = count,
                        who = whoText(actors, count),
                        action = "reaccionaron a «${(latest.subjectText ?: "tu publicación").take(48)}»",
                        meta = "$count ${if (allLikes) "me gusta" else "reacciones"} en",
                        isNew = g.any { it.isNew },
                    )
                }
            }
        return (grouped + rest).sortedByDescending { it.createdAt }
    }
}
