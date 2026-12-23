package com.saerling.omnibook

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.captureRoboImage
import com.saerling.omnibook.data.AppRelease
import com.saerling.omnibook.data.Network
import com.saerling.omnibook.ui.AppContent
import com.saerling.omnibook.ui.components.CoverText
import com.saerling.omnibook.ui.components.Portada
import com.saerling.omnibook.ui.AppState
import com.saerling.omnibook.ui.NoActions
import com.saerling.omnibook.ui.Overlay
import com.saerling.omnibook.ui.Tab
import com.saerling.omnibook.ui.UpdateState
import com.saerling.omnibook.ui.theme.Nord
import com.saerling.omnibook.ui.theme.OmnibookTheme
import com.saerling.omnibook.ui.ThreadState
import com.saerling.omnibook.ui.ProfileState
import com.saerling.omnibook.ui.Page
import com.saerling.omnibook.data.ThreadNode
import com.saerling.omnibook.data.SavedItem
import com.saerling.omnibook.data.ProfileInfo
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Una captura de cada pantalla con los datos de [Muestra] (sin red ni cuentas reales).
 * GitHub Actions las publica en la rama «capturas». Las webs de Threads, Instagram, X y
 * TikTok salen vacías aquí: en las pruebas no hay navegador de verdad.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class CapturasTest {
    @get:Rule val rule = createComposeRule()

    private val state = Muestra.estado()

    /** Con ventanas encima (menús), la foto es de toda la pantalla. */
    @OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)
    @Test fun menu() {
        rule.mainClock.autoAdvance = false
        rule.setContent { OmnibookTheme { Box(Modifier.fillMaxSize().background(Nord.Bg)) { AppContent(state, NoActions) } } }
        repeat(8) { rule.mainClock.advanceTimeBy(250) }
        rule.onAllNodesWithContentDescription("Más opciones")[0].performClick()
        repeat(8) {
            rule.mainClock.advanceTimeBy(250)
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }
        // El menú vive en su propia ventana: se captura aparte.
        rule.onNode(androidx.compose.ui.test.isPopup()).captureRoboImage("build/capturas/01d-menu-publicacion.png")
    }

    private fun capturar(nombre: String, accion: (() -> Unit)? = null, contenido: @Composable () -> Unit) {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            OmnibookTheme {
                Box(Modifier.fillMaxSize().background(Nord.Bg)) { contenido() }
            }
        }
        // Se dejan correr las animaciones de entrada antes de tomar la foto.
        repeat(12) { rule.mainClock.advanceTimeBy(250) }
        if (accion != null) {
            accion()
            repeat(8) { rule.mainClock.advanceTimeBy(250) }
        }
        rule.onRoot().captureRoboImage("build/capturas/$nombre.png")
    }

    @Test fun inicio() = capturar("01-inicio") { AppContent(state, NoActions) }

    @Test fun inicioOscuro() = capturar("01b-inicio-oscuro") {
        AppContent(state.copy(settings = state.settings.copy(theme = com.saerling.omnibook.data.ThemeMode.DARK)), NoActions)
    }

    @Test fun portada() = capturar("00-portada") { Portada(CoverText("13", "sin leer, en 2 redes", false), auto = false) {} }

    /** Ya leíste todo: el signo se junta y abre los ojos. */
    @Test fun portadaAlDia() = capturar("00b-portada-al-dia") { Portada(CoverText("Al día", "leíste todo", true), auto = false) {} }

    @Test fun inicioNord() = capturar("01c-inicio-nord") {
        AppContent(state.copy(settings = state.settings.copy(theme = com.saerling.omnibook.data.ThemeMode.NORD)), NoActions)
    }

    /** La primera vez, sin ninguna cuenta conectada. */
    private fun conHilo(): AppState {
        val p = state.pools.getValue(Network.BLUESKY).first { it.media != null }
        val r = state.pools.getValue(Network.BLUESKY).filter { it.id != p.id }.take(3)
        return state.copy(
            thread = ThreadState(p.id, nodes = listOf(ThreadNode(r[0].copy(likes = 42), listOf(r[1], r[2])), ThreadNode(r[1]), ThreadNode(r[2].copy(replies = 4)))),
            settings = state.settings.copy(saved = state.settings.saved + p.id, savedItems = (r + p).map { SavedItem(it, if (it == p) "Leer luego" else null, it.createdAt) }),
        )
    }

    @Test fun publicacion() = conHilo().let { s -> capturar("11-publicacion") { AppContent(s, NoActions, startPage = Page.Detail(s.pools.getValue(Network.BLUESKY).first { it.media != null })) } }

    @Test fun guardarEn() = conHilo().let { s -> capturar("11b-guardar-en", { rule.onNodeWithText("Guardado").performClick() }) { AppContent(s, NoActions, startPage = Page.Detail(s.pools.getValue(Network.BLUESKY).first { it.media != null })) } }

    @Test fun perfil() = conHilo().let { s ->
        val a = s.pools.getValue(Network.BLUESKY).first().author
        capturar("12-perfil") { AppContent(s.copy(profile = ProfileState(Network.BLUESKY.mono + ":" + a.key, info = ProfileInfo(a, bio = "Diseño de interfaces y temas para Android.", followers = 18400, following = 312, postsCount = 940, posts = s.pools.getValue(Network.BLUESKY).filter { it.author.key == a.key }))), NoActions, startPage = Page.Profile(a, Network.BLUESKY)) }
    }

    @Test fun guardados() = conHilo().let { s -> capturar("13-guardados") { AppContent(s, NoActions, startPage = Page.Saved) } }

    @Test fun bienvenida() = capturar("01b-bienvenida") { AppContent(AppState(ready = true), NoActions) }

    @Test fun redes() = capturar("02-redes") { AppContent(state, NoActions, startTab = Tab.NETWORKS) }

    @Test fun redesYouTube() = capturar("02b-redes-youtube") {
        AppContent(state, NoActions, startTab = Tab.NETWORKS, startNetwork = Network.YOUTUBE)
    }

    @Test fun redesThreads() = capturar("02c-redes-threads") {
        AppContent(state, NoActions, startTab = Tab.NETWORKS, startNetwork = Network.THREADS)
    }

    @Test fun videos() = capturar("03-videos") { AppContent(state, NoActions, startTab = Tab.VIDEOS) }

    @Test fun buscar() = capturar("04-buscar") { AppContent(state, NoActions, startTab = Tab.SEARCH) }

    @Test fun actividad() = capturar("05-actividad") { AppContent(state, NoActions, startTab = Tab.ACTIVITY) }

    @Test fun publicar() = capturar("06-publicar") {
        AppContent(
            state,
            NoActions,
            startOverlay = Overlay.Publish("Probando omnibook: todas mis redes en un solo lugar, con un dock como el de macOS y colores Nord."),
        )
    }

    @Test fun mezcla() = capturar("07-mezcla") { AppContent(state, NoActions, startOverlay = Overlay.Mix) }

    /** Pantalla muy alta para ver Mezcla completa de una vez. */
    @Test
    @Config(qualifiers = "w411dp-h2300dp-xxhdpi")
    fun mezclaCompleta() = capturar("07b-mezcla-completa") { AppContent(state, NoActions, startOverlay = Overlay.Mix) }

    @Test fun conectarBluesky() = capturar("09-conectar-bluesky", { rule.onNodeWithText("Conectar Bluesky").performClick() }) {
        AppContent(state.copy(account = null), NoActions, startOverlay = Overlay.Mix)
    }

    /** Hay una versión nueva: la hoja con lo que cambió y el botón para instalarla. */
    @Test fun actualizacion() = capturar("10-actualizacion") {
        val nueva = AppRelease(
            version = "0.1.9",
            code = 9,
            notes = "Actualizar desde la propia app\n\n- Busca versiones nuevas al abrir y desde Mezcla\n- Descarga el APK e instala encima, sin borrar nada",
            apkUrl = "https://github.com/Saerling/Omnibook/releases/download/v0.1.9/Omnibook-0.1.9.apk",
            apiUrl = "",
            size = 4_328_698,
            page = "https://github.com/Saerling/Omnibook/releases/tag/v0.1.9",
        )
        AppContent(state.copy(update = UpdateState(available = nueva, sheet = true, needsPermission = true)), NoActions)
    }

    @Test
    @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun tablet() = capturar("08-tablet") { AppContent(state, NoActions, forceWide = true) }
}
