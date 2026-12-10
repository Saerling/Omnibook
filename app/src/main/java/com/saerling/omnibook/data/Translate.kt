package com.saerling.omnibook.data

import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.tasks.await
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/** Traducción en el celular (ML Kit): la primera vez de cada idioma baja un modelo pequeño; después funciona sin internet. */
object Translate {
    private val langs = ConcurrentHashMap<String, String>()
    private val done = ConcurrentHashMap<String, String>()
    private val identifier by lazy { LanguageIdentification.getClient() }

    /** Código del idioma del texto («en», «pt»…) o null si no se sabe. */
    suspend fun detect(text: String): String? {
        val t = text.trim()
        if (t.length < 12) return null
        langs[t]?.let { return it.takeIf { l -> l != "und" } }
        val l = runCatching { identifier.identifyLanguage(t.take(400)).await() }.getOrNull() ?: return null
        langs[t] = l
        return l.takeIf { it != "und" }
    }

    fun target(): String = Locale.getDefault().language.ifBlank { "es" }

    fun name(code: String): String = Locale(code).getDisplayLanguage(Locale(target())).lowercase()

    /** Traduce al idioma del teléfono. */
    suspend fun translate(text: String, from: String): String = translateTo(text, from, target())

    suspend fun translateTo(text: String, from: String, to: String): String {
        val key = from + ">" + to + "|" + text
        done[key]?.let { return it }
        val src = TranslateLanguage.fromLanguageTag(from) ?: throw IllegalStateException("No se puede traducir del ${name(from)}.")
        val dst = TranslateLanguage.fromLanguageTag(to) ?: TranslateLanguage.SPANISH
        val client = Translation.getClient(TranslatorOptions.Builder().setSourceLanguage(src).setTargetLanguage(dst).build())
        try {
            client.downloadModelIfNeeded(DownloadConditions.Builder().build()).await()
            val out = client.translate(text).await()
            done[key] = out
            return out
        } finally {
            client.close()
        }
    }
}
