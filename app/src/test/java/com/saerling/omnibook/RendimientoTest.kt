package com.saerling.omnibook

import com.saerling.omnibook.data.Author
import com.saerling.omnibook.data.FeedCache
import com.saerling.omnibook.data.FeedFilter
import com.saerling.omnibook.data.FeedOrder
import com.saerling.omnibook.data.Media
import com.saerling.omnibook.data.MixSettings
import com.saerling.omnibook.data.Mixer
import com.saerling.omnibook.data.Network
import com.saerling.omnibook.data.Picture
import com.saerling.omnibook.data.Post
import com.saerling.omnibook.data.PostRef
import com.saerling.omnibook.data.TextLink
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** El feed guardado en el teléfono y la velocidad de la mezcla con un feed grande. */
class RendimientoTest {
    private val now = 1_765_000_000_000L

    /** Las cifras quedan junto a las capturas (rama «capturas»), para compararlas entre versiones. */
    private fun anotar(linea: String) {
        println(linea)
        val f = java.io.File("build/capturas/rendimiento.txt")
        f.parentFile?.mkdirs()
        f.appendText(linea + "\n")
    }

    /** Un feed realista: 6 redes, ~600 publicaciones, autores que publican lo mismo en varias. */
    private fun feedGrande(): Map<Network, List<Post>> {
        val r = Random(7)
        val palabras = "hoy salió el nuevo video sobre navegadores linux diseño música cine fútbol bogotá clima tráfico ciencia química fluidos ecuaciones series café libros".split(' ')
        val autores = (0 until 120).map { Author("Persona $it", "@persona$it.bsky.social") }
        return Network.entries.associateWith { n ->
            (0 until 100).map { i ->
                val a = autores[r.nextInt(autores.size)]
                val texto = (0 until 14).joinToString(" ") { palabras[r.nextInt(palabras.size)] }
                Post("${n.mono}:$i", n, a, texto, now - r.nextLong(86_400_000L), likes = r.nextInt(500), reposts = r.nextInt(50))
            }
        }
    }

    /** La unión de repetidos como era antes (todas contra todas): sirve de referencia. */
    private fun dedupeAntes(posts: List<Post>): List<Post> {
        val out = ArrayList<Post>(posts.size)
        for (p in posts.sortedByDescending { it.likes + it.reposts * 2 }) {
            val i = out.indexOfFirst { q ->
                q.network != p.network && p.network !in q.alsoOn && Mixer.sameAuthor(q.author, p.author) && Mixer.similar(q.text, p.text)
            }
            if (i >= 0) out[i] = out[i].copy(alsoOn = out[i].alsoOn + p.network) else out.add(p)
        }
        return out
    }

    @Test
    fun laUnionRapidaDaLoMismoQueLaDeAntes() {
        val all = feedGrande().values.flatten()
        // Calentar la JVM para medir en serio.
        repeat(3) { dedupeAntes(all); Mixer.dedupe(all) }
        val t0 = System.nanoTime()
        val antes = dedupeAntes(all)
        val t1 = System.nanoTime()
        val ahora = Mixer.dedupe(all)
        val t2 = System.nanoTime()
        anotar("Unir repetidos (${all.size} publicaciones): antes ${(t1 - t0) / 1_000_000} ms, ahora ${(t2 - t1) / 1_000_000} ms")
        assertEquals(antes, ahora)
    }

    @Test
    fun mezclaInteligenteConFeedGrande() {
        val pools = feedGrande()
        val s = MixSettings(order = FeedOrder.SMART)
        repeat(3) { Mixer.mix(pools, s, Network.entries.toSet(), FeedFilter.All, now) }
        val t0 = System.nanoTime()
        val feed = Mixer.mix(pools, s, Network.entries.toSet(), FeedFilter.All, now)
        anotar("Mezcla completa (${pools.values.sumOf { it.size }} publicaciones): ${(System.nanoTime() - t0) / 1_000_000} ms")
        assertTrue(feed.isNotEmpty())
    }

    @Test
    fun elFeedGuardadoVuelveIgual() {
        val p = Post(
            id = "bs:at://x/1", network = Network.BLUESKY,
            author = Author("Ana", "@ana.bsky.social", 0xFF112233, "https://cdn.bsky.app/img/avatar/plain/did/cid@jpeg", "did:plc:ana"),
            text = "Hola #omnibook https://ejemplo.co", createdAt = now,
            media = Media.Images(listOf(Picture(url = "https://cdn.bsky.app/a.jpg", alt = "foto", aspect = 1.5f))),
            replies = 2, reposts = 3, likes = 4, views = 99, liked = true, repostedBy = "Beto", isReply = true,
            sensitive = true, following = false, url = "https://bsky.app/profile/ana/post/1", title = "t",
            ref = PostRef("at://x/1", "cid1", "at://x/0", "cid0"), likeUri = "at://like", mine = true,
            links = listOf(TextLink(5, 14, "#omnibook")),
        )
        val v = Post(
            "yt:abc", Network.YOUTUBE, Author("Canal", "@canal"), "Video", now - 1000,
            media = Media.Video(Picture(url = "https://i.ytimg.com/vi/abc/hq.jpg", aspect = 16f / 9f), duration = "4:05", vertical = false, youtubeId = "abc"),
        )
        val l = Post("th:1", Network.THREADS, Author("B", "@b"), "", now, media = Media.Link("https://a.co", "A", "a.co", null))
        val q = Post("x:1", Network.X, Author("C", "@c"), "cita", now, media = Media.Quote(Author("D", "@d"), "texto"))
        val pools = mapOf(Network.BLUESKY to listOf(p), Network.YOUTUBE to listOf(v), Network.THREADS to listOf(l), Network.X to listOf(q))
        assertEquals(pools, FeedCache.decode(FeedCache.encode(pools)))
    }

    @Test
    fun guardarYLeerElFeedEsRapido() {
        val pools = feedGrande()
        repeat(3) { FeedCache.decode(FeedCache.encode(pools)) }
        val t0 = System.nanoTime()
        val json = FeedCache.encode(pools)
        val t1 = System.nanoTime()
        val back = FeedCache.decode(json)
        val t2 = System.nanoTime()
        anotar("Feed guardado: ${back.values.sumOf { it.size }} publicaciones, ${json.length / 1024} KB, escribir ${(t1 - t0) / 1_000_000} ms, leer ${(t2 - t1) / 1_000_000} ms")
        assertEquals(Network.entries.size, back.size)
    }

    @Test
    fun unArchivoDanadoNoRompeNada() {
        assertTrue(runCatching { FeedCache.decode("{\"v\":2}") }.getOrNull().orEmpty().isEmpty())
    }
}
