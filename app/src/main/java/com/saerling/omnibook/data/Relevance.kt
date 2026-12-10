package com.saerling.omnibook.data

import java.text.Normalizer

/** Qué tanto coincide una publicación con lo que se buscó (sin tildes ni mayúsculas). */
object Relevance {
    fun fold(s: String): String =
        Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")

    fun words(q: String): List<String> = fold(q).split(Regex("[\\s,]+")).map { it.trim('#', '@', '"') }.filter { it.length >= 2 }

    fun matches(text: String, words: List<String>): Boolean {
        if (words.isEmpty()) return false
        val t = fold(text)
        val compact = t.replace(Regex("[^\\p{L}\\p{N}]"), "")
        return words.all { t.contains(it) || compact.contains(it) }
    }

    /** 0 = no coincide. Más alto = el autor o la frase entera coinciden. */
    fun score(p: Post, words: List<String>): Int {
        if (words.isEmpty()) return 1
        val who = p.author.name + " " + p.author.handle
        val all = p.text + " " + (p.title ?: "") + " " + who + " " + ((p.media as? Media.Link)?.title ?: "")
        if (!matches(all, words)) return 0
        var s = 1
        if (matches(who, words)) s += 3
        if (fold(p.text).contains(words.joinToString(" "))) s += 2
        return s
    }
}
