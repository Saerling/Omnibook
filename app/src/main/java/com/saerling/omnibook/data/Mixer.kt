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

    /** Si alguien publicó lo mismo en varias redes, queda una sola tarjeta con «también en». */
    fun dedupe(posts: List<Post>): List<Post> {
        val out = ArrayList<Post>(posts.size)
        for (p in posts.sortedByDescending { it.likes + it.reposts * 2 }) {
            val i = out.indexOfFirst { q ->
                q.network != p.network && p.network !in q.alsoOn && sameAuthor(q.author, p.author) && similar(q.text, p.text)
            }
            if (i >= 0) out[i] = out[i].copy(alsoOn = out[i].alsoOn + p.network) else out.add(p)
        }
        return out
    }

    fun matchesKeywords(p: Post, keywords: List<String>): Boolean {
        val t = normalize(p.text + " " + (p.title ?: "") + " " + p.author.name)
        return keywords.any { k -> val nk = normalize(k); nk.isNotEmpty() && t.contains(nk) }
    }

    fun mix(
        pools: Map<Network, List<Post>>,
        s: MixSettings,
        sources: Set<Network>,
        filter: FeedFilter,
        now: Long,
    ): List<Post> {
        var all = pools.filterKeys { it in sources && it in s.enabled && (s.weights[it] ?: 0) > 0 }.values.flatten()
        all = all.filter { p -> (!s.hideReposts || p.repostedBy == null) && !p.sponsored }
        all = when (filter) {
            FeedFilter.All -> all
            FeedFilter.Following -> all.filter { it.following }
            is FeedFilter.Custom -> all.filter { matchesKeywords(it, filter.feed.keywords) }
        }
        if (s.dedupe) all = dedupe(all)
        return order(all, s, now)
    }

    fun order(posts: List<Post>, s: MixSettings, now: Long): List<Post> = when (s.order) {
        FeedOrder.CHRONO -> posts.sortedByDescending { it.createdAt }
        FeedOrder.BALANCED -> balanced(posts, s.weights)
        FeedOrder.SMART -> posts.sortedByDescending { score(it, s, now) }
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
