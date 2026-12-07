package com.saerling.omnibook.data.bluesky

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.text.BreakIterator

/** Enlaces, menciones y etiquetas clicables (facets de Bluesky) y división en hilos. */
object RichText {
    private val URL = Regex("https?://[^\\s<>\"]+")
    private val MENTION = Regex("(?<=^|\\s)@([a-zA-Z0-9][a-zA-Z0-9.-]*\\.[a-zA-Z]{2,})")
    private val TAG = Regex("(?<=^|\\s)#([\\p{L}\\p{N}_]*[\\p{L}_][\\p{L}\\p{N}_]*)")
    private val TOKEN = Regex("\\S+\\s*")

    /** Bluesky cuenta «grafemas» (un emoji con tono de piel cuenta como uno). */
    fun graphemes(s: String): Int {
        if (s.isEmpty()) return 0
        val it = BreakIterator.getCharacterInstance()
        it.setText(s)
        var n = 0
        while (it.next() != BreakIterator.DONE) n++
        return n
    }

    /** Si el texto no cabe, lo parte por palabras y numera cada parte: (1/3), (2/3)… */
    fun split(text: String, limit: Int): List<String> {
        val t = text.trim()
        if (graphemes(t) <= limit) return listOf(t)
        val parts = ArrayList<String>()
        val cur = StringBuilder()
        for (m in TOKEN.findAll(t)) {
            val tok = m.value
            if (cur.isNotEmpty() && graphemes(cur.toString() + tok) > limit - 8) {
                parts.add(cur.toString().trim())
                cur.setLength(0)
            }
            cur.append(tok)
        }
        if (cur.isNotBlank()) parts.add(cur.toString().trim())
        return parts.mapIndexed { i, p -> "$p (${i + 1}/${parts.size})" }
    }

    fun threadSize(text: String, limit: Int): Int = if (graphemes(text.trim()) <= limit) 1 else split(text, limit).size

    suspend fun facets(text: String, resolve: suspend (String) -> String?): List<JsonObject> {
        val out = ArrayList<JsonObject>()
        fun bytes(i: Int): Int = text.substring(0, i).toByteArray(Charsets.UTF_8).size
        fun facet(start: Int, end: Int, feature: JsonObject): JsonObject = buildJsonObject {
            putJsonObject("index") {
                put("byteStart", bytes(start))
                put("byteEnd", bytes(end))
            }
            putJsonArray("features") { add(feature) }
        }
        for (m in URL.findAll(text)) {
            val url = m.value.trimEnd('.', ',', ';', ':', '!', '?', ')', '"', '\'')
            out.add(facet(m.range.first, m.range.first + url.length, buildJsonObject {
                put("\$type", "app.bsky.richtext.facet#link")
                put("uri", url)
            }))
        }
        for (m in TAG.findAll(text)) {
            out.add(facet(m.range.first, m.range.last + 1, buildJsonObject {
                put("\$type", "app.bsky.richtext.facet#tag")
                put("tag", m.groupValues[1])
            }))
        }
        for (m in MENTION.findAll(text)) {
            val did = resolve(m.groupValues[1]) ?: continue
            out.add(facet(m.range.first, m.range.last + 1, buildJsonObject {
                put("\$type", "app.bsky.richtext.facet#mention")
                put("did", did)
            }))
        }
        return out
    }
}
