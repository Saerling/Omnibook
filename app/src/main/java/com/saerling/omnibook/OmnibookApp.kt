package com.saerling.omnibook

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.saerling.omnibook.data.AppContainer
import com.saerling.omnibook.data.Http

class OmnibookApp : Application(), ImageLoaderFactory {
    val container: AppContainer by lazy { AppContainer(this) }

    /**
     * Imágenes: usan las mismas conexiones que el resto de la app, guardan en el teléfono lo ya
     * visto (aunque la red diga que no se guarde: las fotos de una publicación no cambian) y
     * en memoria se quedan como mucho con un 20 % de lo que Android le da a la app.
     */
    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .okHttpClient { Http.client }
        .memoryCache { MemoryCache.Builder(this).maxSizePercent(0.20).build() }
        .diskCache { DiskCache.Builder().directory(cacheDir.resolve("imagenes")).maxSizeBytes(200L * 1024 * 1024).build() }
        .respectCacheHeaders(false)
        .build()
}
