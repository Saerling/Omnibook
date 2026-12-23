package com.saerling.omnibook.data

import android.content.Context
import android.net.Uri
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.saerling.omnibook.OmnibookApp
import java.io.File
import java.util.concurrent.TimeUnit

/** Publica a la hora programada, aunque la app esté cerrada. */
class ScheduledPostWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as OmnibookApp).container
        container.bluesky.restore()
        val text = inputData.getString(KEY_TEXT) ?: return Result.failure()
        val targets = inputData.getStringArray(KEY_TARGETS)?.mapNotNull { Network.fromMono(it) }.orEmpty()
        val paths = inputData.getStringArray(KEY_IMAGES)?.toList().orEmpty()
        val images = paths.mapNotNull { path ->
            runCatching {
                val f = File(path)
                ImageData(f.readBytes(), "image/jpeg", uri = Uri.fromFile(f).toString())
            }.getOrNull()
        }
        val results = container.publish(text, images, targets, null)
        val failed = results.filter { it.second.isFailure }.map { it.first }
        val tries = inputData.getInt(KEY_TRIES, 0)
        if (failed.isNotEmpty() && tries < 2) {
            // Solo se reintenta donde falló: volver a correr todo publicaba dos veces en las que ya habían salido.
            schedule(applicationContext, text, failed, paths, (tries + 1) * 60_000L, tries + 1)
            return Result.success()
        }
        paths.forEach { runCatching { File(it).delete() } }
        return if (failed.isEmpty()) Result.success() else Result.failure()
    }

    companion object {
        private const val KEY_TEXT = "texto"
        private const val KEY_TARGETS = "redes"
        private const val KEY_IMAGES = "imagenes"
        private const val KEY_TRIES = "intentos"

        fun schedule(context: Context, text: String, targets: List<Network>, imagePaths: List<String>, delayMs: Long, tries: Int = 0) {
            val data = workDataOf(
                KEY_TEXT to text,
                KEY_TARGETS to targets.map { it.mono }.toTypedArray(),
                KEY_IMAGES to imagePaths.toTypedArray(),
                KEY_TRIES to tries,
            )
            val request = OneTimeWorkRequestBuilder<ScheduledPostWorker>()
                .setInitialDelay(delayMs.coerceAtLeast(0L), TimeUnit.MILLISECONDS)
                .setInputData(data)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context).enqueue(request)
        }
    }
}
