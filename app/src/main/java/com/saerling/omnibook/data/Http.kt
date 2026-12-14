package com.saerling.omnibook.data

import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * Un solo cliente HTTP para toda la app (Bluesky, YouTube, actualizaciones e imágenes).
 * Cada red pide sus propios tiempos con newBuilder(), pero todas comparten las conexiones
 * abiertas y los hilos: menos memoria y menos apretones de mano TLS (más rápido y menos batería).
 */
object Http {
    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(40, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }
}
