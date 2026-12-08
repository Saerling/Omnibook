package com.saerling.omnibook.data.youtube

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.tasks.await

/** Resultado de pedir permiso: o ya hay token, o hace falta mostrar la pantalla de Google. */
sealed interface YouTubeGrant {
    data class Token(val token: String) : YouTubeGrant
    data class NeedsConsent(val intent: PendingIntent) : YouTubeGrant
}

/**
 * Permiso para usar tu cuenta de YouTube, a través de Google Play services (AuthorizationClient).
 * La app no guarda contraseñas ni tokens de larga duración: Google los maneja y los renueva.
 * Funciona porque el proyecto de Google Cloud tiene un cliente OAuth «Android» con el paquete
 * com.saerling.omnibook y la huella SHA-1 de la llave con que se firma el APK.
 */
class YouTubeAuth(private val context: Context) {
    private val request = AuthorizationRequest.builder()
        .setRequestedScopes(SCOPES.map { Scope(it) })
        .build()

    @Volatile
    private var token: String? = null

    @Volatile
    private var tokenAt: Long = 0

    suspend fun authorize(): YouTubeGrant {
        val r = Identity.getAuthorizationClient(context).authorize(request).await()
        return grantOf(r)
    }

    /** Lo que devuelve la pantalla de permiso de Google (falla con ApiException si se canceló). */
    fun fromConsent(data: Intent): String? {
        val r = Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(data)
        return r.accessToken?.also { remember(it) }
    }

    /** Un token vigente sin mostrar pantallas; si Google pide confirmar otra vez, falla con [NEEDS_CONSENT]. */
    suspend fun token(): String {
        val t = token
        if (t != null && System.currentTimeMillis() - tokenAt < TOKEN_TTL) return t
        return when (val g = authorize()) {
            is YouTubeGrant.Token -> g.token
            is YouTubeGrant.NeedsConsent -> throw YouTubeException("Vuelve a conectar YouTube en Mezcla.", 401, NEEDS_CONSENT)
        }
    }

    /** El token dejó de servir (YouTube respondió 401): se olvida aquí y en la caché de Google. */
    suspend fun invalidate() {
        val t = token
        token = null
        if (t != null) {
            runCatching {
                Identity.getAuthorizationClient(context).clearToken(ClearTokenRequest.builder().setToken(t).build()).await()
            }
        }
    }

    private fun grantOf(r: AuthorizationResult): YouTubeGrant {
        val pending = r.pendingIntent
        if (r.hasResolution() && pending != null) return YouTubeGrant.NeedsConsent(pending)
        val t = r.accessToken ?: throw YouTubeException("Google no devolvió el permiso para YouTube.")
        remember(t)
        return YouTubeGrant.Token(t)
    }

    private fun remember(t: String) {
        token = t
        tokenAt = System.currentTimeMillis()
    }

    companion object {
        const val NEEDS_CONSENT = "needsConsent"
        private const val TOKEN_TTL = 40 * 60_000L
        val SCOPES = listOf(
            "https://www.googleapis.com/auth/youtube.readonly",
            "https://www.googleapis.com/auth/youtube.force-ssl",
        )
    }
}
