package com.saerling.omnibook.data

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import androidx.core.content.IntentCompat
import com.saerling.omnibook.BuildConfig
import com.saerling.omnibook.OmnibookApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

/** Una versión publicada en GitHub Releases (la etiqueta v0.1.N lleva N = número de compilación). */
data class AppRelease(
    val version: String,
    val code: Int,
    val notes: String,
    val apkUrl: String,
    val apiUrl: String,
    val size: Long,
    val page: String,
)

/** Lo que responde Android al instalar. */
sealed interface InstallEvent {
    /** Android mostró su ventana para confirmar (la primera vez, o antes de Android 12). */
    data object WaitingUser : InstallEvent
    data object Cancelled : InstallEvent
    data object Done : InstallEvent
    data class Failed(val message: String) : InstallEvent
}

class UpdateException(message: String) : Exception(message)

/**
 * Actualizaciones desde la propia app. Cada compilación de main se publica en GitHub Releases
 * con su APK (ver .github/workflows/build.yml); si su número es mayor que el de la app instalada,
 * se descarga y se instala encima: va firmada con la misma llave, así que no se borra nada.
 * En Android 12 o más nuevo la app se actualiza sin preguntar (después de permitirle instalar apps).
 */
class Updater(private val context: Context) {
    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()
    private val prefs = context.getSharedPreferences("actualizaciones", Context.MODE_PRIVATE)
    private val events = MutableSharedFlow<InstallEvent>(extraBufferCapacity = 8)

    val results: SharedFlow<InstallEvent> = events.asSharedFlow()
    val currentCode: Int = BuildConfig.VERSION_CODE
    val currentName: String = BuildConfig.VERSION_NAME

    /** La versión que se dejó para después: su aviso no vuelve a abrirse solo. */
    var dismissedCode: Int
        get() = prefs.getInt(DISMISSED, 0)
        set(v) = prefs.edit().putInt(DISMISSED, v).apply()

    /** Android deja que Omnibook instale apps (si no, lo pregunta la primera vez). */
    fun canInstall(): Boolean = runCatching { context.packageManager.canRequestPackageInstalls() }.getOrDefault(false)

    /** Si la app acaba de actualizarse, su versión (una sola vez); además borra el APK descargado. */
    fun justUpdated(): String? {
        val last = prefs.getInt(LAST_RUN, 0)
        if (last == currentCode) return null
        prefs.edit().putInt(LAST_RUN, currentCode).apply()
        File(context.cacheDir, DIR).deleteRecursively()
        return if (last in 1 until currentCode) currentName else null
    }

    /** La última versión publicada (sea o no más nueva); null si todavía no hay ninguna con APK. */
    suspend fun latest(): AppRelease? = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url(API)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "Omnibook/$currentName")
            .build()
        http.newCall(req).execute().use { r ->
            when {
                r.code == 404 -> return@withContext null
                r.code == 403 || r.code == 429 -> throw UpdateException("GitHub limita las consultas por ahora; prueba en un rato.")
                !r.isSuccessful -> throw UpdateException("GitHub respondió ${r.code}.")
            }
            parse(r.body?.string().orEmpty())
        }
    }

    /** Baja el APK (o reutiliza el que ya estaba completo). [onProgress] va de 0 a 1. */
    suspend fun download(r: AppRelease, onProgress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, DIR).apply { mkdirs() }
        val file = File(dir, "Omnibook-${r.version}.apk")
        dir.listFiles()?.filter { it.name != file.name }?.forEach { it.delete() }
        if (r.size > 0 && file.length() == r.size) {
            onProgress(1f)
            return@withContext file
        }
        // Si el enlace normal falla (a veces el CDN de GitHub responde 5xx), se baja por la API.
        runCatching { fetch(r.apkUrl, null, file, r.size, onProgress) }
            .recoverCatching { e ->
                if (e is kotlinx.coroutines.CancellationException || r.apiUrl.isBlank()) throw e
                fetch(r.apiUrl, "application/octet-stream", file, r.size, onProgress)
            }
            .getOrThrow()
        if (r.size > 0 && file.length() != r.size) {
            file.delete()
            throw UpdateException("La descarga quedó incompleta; inténtalo otra vez.")
        }
        file
    }

    private suspend fun fetch(url: String, accept: String?, file: File, expected: Long, onProgress: (Float) -> Unit) {
        val rb = Request.Builder().url(url).header("User-Agent", "Omnibook/$currentName")
        if (accept != null) rb.header("Accept", accept)
        http.newCall(rb.build()).execute().use { r ->
            if (!r.isSuccessful) throw UpdateException("No se pudo descargar la versión nueva (${r.code}).")
            val body = r.body ?: throw UpdateException("La descarga llegó vacía.")
            val total = body.contentLength().takeIf { it > 0 } ?: expected
            val part = File(file.path + ".parte")
            body.byteStream().use { input ->
                part.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    var done = 0L
                    var shown = 0L
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        done += n
                        if (total > 0 && done - shown >= 96 * 1024) {
                            shown = done
                            onProgress((done.toFloat() / total).coerceIn(0f, 1f))
                        }
                    }
                }
            }
            file.delete()
            if (!part.renameTo(file)) {
                part.copyTo(file, overwrite = true)
                part.delete()
            }
            onProgress(1f)
        }
    }

    /** Entrega el APK a Android. El resultado llega a [UpdateReceiver] y sale por [results]. */
    fun install(apk: File) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            // La app se actualiza a sí misma: Android 12+ no pide confirmar (como en Shiori).
            if (Build.VERSION.SDK_INT >= 31) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = installer.createSession(params)
        try {
            installer.openSession(id).use { s ->
                apk.inputStream().use { input ->
                    s.openWrite("omnibook.apk", 0, apk.length()).use { out ->
                        input.copyTo(out)
                        s.fsync(out)
                    }
                }
                val intent = Intent(context, UpdateReceiver::class.java).setAction(ACTION_RESULT)
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
                s.commit(PendingIntent.getBroadcast(context, id, intent, flags).intentSender)
            }
        } catch (e: Exception) {
            runCatching { installer.abandonSession(id) }
            throw UpdateException("Android no aceptó el archivo: ${e.message ?: "error desconocido"}")
        }
    }

    internal fun emit(e: InstallEvent) {
        events.tryEmit(e)
    }

    companion object {
        private const val REPO = "Saerling/Omnibook"
        private const val API = "https://api.github.com/repos/$REPO/releases/latest"
        const val RELEASES_PAGE = "https://github.com/$REPO/releases"
        private const val DIR = "actualizacion"
        private const val DISMISSED = "aplazada"
        private const val LAST_RUN = "ultima_version"
        const val ACTION_RESULT = "com.saerling.omnibook.RESULTADO_ACTUALIZACION"
        private val json = Json { ignoreUnknownKeys = true }

        /** Lee la respuesta de releases/latest. */
        fun parse(text: String): AppRelease? {
            val o = runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull() ?: return null
            return releaseOf(o)
        }

        private fun releaseOf(o: JsonObject): AppRelease? {
            val tag = o.str("tag_name") ?: return null
            val code = tag.substringAfterLast('.').toIntOrNull() ?: return null
            val apk = o.arr("assets")?.objs()?.firstOrNull { it.str("name")?.endsWith(".apk") == true } ?: return null
            return AppRelease(
                version = tag.removePrefix("v"),
                code = code,
                notes = cleanNotes(o.str("body").orEmpty()),
                apkUrl = apk.str("browser_download_url") ?: return null,
                apiUrl = apk.str("url").orEmpty(),
                size = apk.num("size") ?: 0L,
                page = o.str("html_url") ?: RELEASES_PAGE,
            )
        }

        /** El mensaje del commit sin las líneas de autoría del final. */
        fun cleanNotes(body: String): String = body.lines()
            .filterNot { l -> TRAILERS.any { l.trim().startsWith(it, ignoreCase = true) } }
            .joinToString("\n")
            .trim()

        private val TRAILERS = listOf("Co-Authored-By:", "Claude-Session:", "Signed-off-by:")

        /** El motivo de Android, en palabras. */
        fun explain(message: String?): String {
            val m = message.orEmpty()
            return when {
                m.contains("INCOMPATIBLE", true) || m.contains("signature", true) || m.contains("conflict", true) ->
                    "La versión instalada está firmada con otra llave. Desinstálala una vez e instala la nueva desde Releases; desde ahí se actualiza sola."
                m.contains("DOWNGRADE", true) -> "La versión instalada es más nueva que esta."
                m.contains("storage", true) || m.contains("space", true) -> "No hay espacio suficiente para instalarla."
                else -> m.ifBlank { "Android no pudo instalar la actualización." }
            }
        }
    }
}

/** Recibe la respuesta de Android a la instalación (ver [Updater.install]). */
class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val updater = (context.applicationContext as OmnibookApp).container.updater
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
                if (confirm == null) {
                    updater.emit(InstallEvent.Failed("Android no mostró la confirmación."))
                } else {
                    runCatching { context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                        .onSuccess { updater.emit(InstallEvent.WaitingUser) }
                        .onFailure { updater.emit(InstallEvent.Failed("Android no mostró la confirmación.")) }
                }
            }
            PackageInstaller.STATUS_SUCCESS -> updater.emit(InstallEvent.Done)
            PackageInstaller.STATUS_FAILURE_ABORTED -> updater.emit(InstallEvent.Cancelled)
            else -> updater.emit(InstallEvent.Failed(Updater.explain(intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE))))
        }
    }
}
