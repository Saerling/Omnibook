package com.saerling.omnibook.ui.theme

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.saerling.omnibook.R

/** Una paleta completa: blanco y negro, y un solo acento, el azul de la luz del ícono. */
private class Palette(
    val bg: Color, val surface: Color, val raised: Color, val slate: Color, val dim: Color,
    val snow: Color, val snow2: Color, val snow3: Color, val muted: Color,
    val frost: Color, val teal: Color, val blue: Color, val blue2: Color, val ink: Color,
    val yellow: Color, val orange: Color, val red: Color, val purple: Color, val green: Color,
    val hairline: Color, val line: Color, val glassFlat: Color, val dockGlass: Color,
    val glassTint: Color, val glassStrong: Color, val glassRimTop: Color, val glassRimBottom: Color,
    val glassShine: Color, val glassShadow: Color, val glassSelected: Color,
)

private val Day = Palette(
    bg = Color(0xFFEEF1F5), surface = Color(0xFFFFFFFF), raised = Color(0xFFE2E7EE), slate = Color(0xFFD3D9E2), dim = Color(0xFFB4BBC6),
    snow = Color(0xFF0B0B0C), snow2 = Color(0xFF1B1C1F), snow3 = Color(0xFF3C4048), muted = Color(0xFF5B6069),
    frost = Color(0xFF1F66A6), teal = Color(0xFF1F7A70), blue = Color(0xFF1B588F), blue2 = Color(0xFF6FA9DA), ink = Color(0xFFFFFFFF),
    yellow = Color(0xFF8A5F0C), orange = Color(0xFF2F7FC4), red = Color(0xFFC0272D), purple = Color(0xFF7A4A8A), green = Color(0xFF2F7A52),
    hairline = Color(0x120B0B0C), line = Color(0x1F0B0B0C), glassFlat = Color(0xEBF4F6F9), dockGlass = Color(0xEBF4F6F9),
    glassTint = Color(0x73F7F9FC), glassStrong = Color(0xD9F7F9FC), glassRimTop = Color(0xE6FFFFFF), glassRimBottom = Color(0x59FFFFFF),
    glassShine = Color(0x73FFFFFF), glassShadow = Color(0x260B1B33), glassSelected = Color(0xA8FFFFFF),
)

private val Night = Palette(
    bg = Color(0xFF000000), surface = Color(0xFF131316), raised = Color(0xFF1E1E22), slate = Color(0xFF34343A), dim = Color(0xFF4C4C54),
    snow = Color(0xFFF5F5F7), snow2 = Color(0xFFE6E6EA), snow3 = Color(0xFFC6C6CC), muted = Color(0xFF9A9AA2),
    frost = Color(0xFF9FD2F5), teal = Color(0xFF7FD6C8), blue = Color(0xFF6FB4E6), blue2 = Color(0xFFC4E3F9), ink = Color(0xFF0B1B33),
    yellow = Color(0xFFE8B86D), orange = Color(0xFF9FD2F5), red = Color(0xFFF2867A), purple = Color(0xFFCFA3DC), green = Color(0xFF7FD6A4),
    hairline = Color(0x12F5F5F7), line = Color(0x21F5F5F7), glassFlat = Color(0xE6131316), dockGlass = Color(0xEB1B1B1F),
    glassTint = Color(0x731B1B1F), glassStrong = Color(0xD917171A), glassRimTop = Color(0x40FFFFFF), glassRimBottom = Color(0x12FFFFFF),
    glassShine = Color(0x24FFFFFF), glassShadow = Color(0x73000000), glassSelected = Color(0x26FFFFFF),
)

/** Nord, el tema opcional. */
private val NordNight = Palette(
    bg = Color(0xFF2E3440), surface = Color(0xFF3B4252), raised = Color(0xFF434C5E), slate = Color(0xFF4C566A), dim = Color(0xFF616E88),
    snow = Color(0xFFECEFF4), snow2 = Color(0xFFE5E9F0), snow3 = Color(0xFFD8DEE9), muted = Color(0xFFB3BCCC),
    frost = Color(0xFF88C0D0), teal = Color(0xFF8FBCBB), blue = Color(0xFF81A1C1), blue2 = Color(0xFFB6D9E3), ink = Color(0xFF2E3440),
    yellow = Color(0xFFEBCB8B), orange = Color(0xFF88C0D0), red = Color(0xFFE59AA1), purple = Color(0xFFCBA6C5), green = Color(0xFFA3BE8C),
    hairline = Color(0x14ECEFF4), line = Color(0x24ECEFF4), glassFlat = Color(0xD9101012), dockGlass = Color(0xEB3B4252),
    glassTint = Color(0x733B4252), glassStrong = Color(0xD9343B49), glassRimTop = Color(0x40FFFFFF), glassRimBottom = Color(0x12FFFFFF),
    glassShine = Color(0x24FFFFFF), glassShadow = Color(0x59000000), glassSelected = Color(0x26FFFFFF),
)

/**
 * Colores de Omnibook. El nombre Nord se queda por historia (hoy Nord es solo el tema opcional): cada color es un estado,
 * así que al cambiar de claro a oscuro toda la app se vuelve a pintar sola.
 */
object Nord {
    var isDark by mutableStateOf(true)
        private set
    var Bg by mutableStateOf(Night.bg)
        private set
    var Surface by mutableStateOf(Night.surface)
        private set
    var Raised by mutableStateOf(Night.raised)
        private set
    var Slate by mutableStateOf(Night.slate)
        private set
    var Dim by mutableStateOf(Night.dim)
        private set
    var Snow by mutableStateOf(Night.snow)
        private set
    var Snow2 by mutableStateOf(Night.snow2)
        private set
    var Snow3 by mutableStateOf(Night.snow3)
        private set
    var Muted by mutableStateOf(Night.muted)
        private set
    var Frost by mutableStateOf(Night.frost)
        private set
    var Teal by mutableStateOf(Night.teal)
        private set
    var Blue by mutableStateOf(Night.blue)
        private set
    var Blue2 by mutableStateOf(Night.blue2)
        private set
    var Ink by mutableStateOf(Night.ink)
        private set
    var Yellow by mutableStateOf(Night.yellow)
        private set
    var Orange by mutableStateOf(Night.orange)
        private set
    var Red by mutableStateOf(Night.red)
        private set
    var Rose by mutableStateOf(Night.red)
        private set
    var Purple by mutableStateOf(Night.purple)
        private set
    var Green by mutableStateOf(Night.green)
        private set
    var Hairline by mutableStateOf(Night.hairline)
        private set
    var Line by mutableStateOf(Night.line)
        private set
    var Glass by mutableStateOf(Night.glassFlat)
        private set
    var DockGlass by mutableStateOf(Night.dockGlass)
        private set
    var GlassTint by mutableStateOf(Night.glassTint)
        private set
    var GlassStrong by mutableStateOf(Night.glassStrong)
        private set
    var GlassRimTop by mutableStateOf(Night.glassRimTop)
        private set
    var GlassRimBottom by mutableStateOf(Night.glassRimBottom)
        private set
    var GlassShine by mutableStateOf(Night.glassShine)
        private set
    var GlassShadow by mutableStateOf(Night.glassShadow)
        private set
    var GlassSelected by mutableStateOf(Night.glassSelected)
        private set

    /** Negro de fotos y videos: igual en los dos modos. */
    val Deep = Color(0xFF000000)
    /** La tinta sobre la luz de la portada y del ícono: igual en todos los temas. */
    val CoverInk = Color(0xFF0B1B33)
    /** Texto e íconos encima de fotos, videos o velos oscuros: igual en los dos modos. */
    val OnMedia = Color(0xFFF5F5F7)

    private var current: Palette = Night

    /** Cambia toda la paleta de una vez. [nord]: la noche se pinta con Nord en vez de negro. */
    fun apply(dark: Boolean, nord: Boolean = false) {
        val p = if (!dark) Day else if (nord) NordNight else Night
        if (p === current) return
        current = p
        isDark = dark
        Bg = p.bg; Surface = p.surface; Raised = p.raised; Slate = p.slate; Dim = p.dim
        Snow = p.snow; Snow2 = p.snow2; Snow3 = p.snow3; Muted = p.muted
        Frost = p.frost; Teal = p.teal; Blue = p.blue; Blue2 = p.blue2; Ink = p.ink
        Yellow = p.yellow; Orange = p.orange; Red = p.red; Rose = p.red; Purple = p.purple; Green = p.green
        Hairline = p.hairline; Line = p.line; Glass = p.glassFlat; DockGlass = p.dockGlass
        GlassTint = p.glassTint; GlassStrong = p.glassStrong; GlassRimTop = p.glassRimTop; GlassRimBottom = p.glassRimBottom
        GlassShine = p.glassShine; GlassShadow = p.glassShadow; GlassSelected = p.glassSelected
    }
}

val GeistFamily = FontFamily(
    Font(R.font.geist_regular, FontWeight.Normal),
    Font(R.font.geist_medium, FontWeight.Medium),
    Font(R.font.geist_semibold, FontWeight.SemiBold),
    Font(R.font.geist_bold, FontWeight.Bold),
)

/** Instrument Serif, la letra de libro: portada, títulos y frases. */
val SerifFamily = FontFamily(Font(R.font.instrumentserif_regular, FontWeight.Normal))

/** Cifras del mismo ancho: los números no bailan cuando cambian. */
private const val TNUM = "tnum"

private fun geist(size: Float, line: Float, color: Color, weight: FontWeight = FontWeight.Normal, tnum: Boolean = false) =
    TextStyle(fontFamily = GeistFamily, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, color = color, fontFeatureSettings = if (tnum) TNUM else null)

private fun serif(size: Float, line: Float, color: Color) =
    TextStyle(fontFamily = SerifFamily, fontWeight = FontWeight.Normal, fontSize = size.sp, lineHeight = line.sp, letterSpacing = (-0.01).em, color = color)

/** Todos los estilos de una paleta: se arman una sola vez por tema, no en cada texto que se dibuja. */
private class Styles {
    val cover = serif(96f, 96f, Nord.CoverInk).copy(letterSpacing = (-0.03).em, fontFeatureSettings = "lnum")
    val coverText = serif(19f, 24f, Nord.CoverInk).copy(letterSpacing = 0.em)
    val wordmark = serif(36f, 40f, Nord.Snow)
    val heading = serif(24f, 28f, Nord.Snow)
    val meta = geist(12.5f, 16f, Nord.Muted, tnum = true)
    val metaSmall = geist(12f, 15f, Nord.Muted, tnum = true)
    val count = geist(12.5f, 15f, Nord.Muted, FontWeight.Medium, tnum = true)
    val body = geist(16f, 23f, Nord.Snow2)
    val bodySmall = geist(14f, 20f, Nord.Snow2)
    val name = geist(15f, 19f, Nord.Snow, FontWeight.SemiBold)
    val label = geist(14f, 18f, Nord.Snow3, FontWeight.Medium)
    val section = serif(20f, 24f, Nord.Snow)
    val title = geist(16f, 21f, Nord.Snow, FontWeight.SemiBold)
    val small = geist(13.5f, 18.5f, Nord.Muted)
}

/** Estilos de texto: Instrument Serif en portada, títulos y secciones; Geist en filas, botones y datos. */
object Ty {
    // Depende de los colores del tema: al cambiar de tema se vuelve a armar una vez.
    private val styles by derivedStateOf { Styles() }
    val cover: TextStyle get() = styles.cover
    val coverText: TextStyle get() = styles.coverText
    val wordmark: TextStyle get() = styles.wordmark
    val heading: TextStyle get() = styles.heading
    val meta: TextStyle get() = styles.meta
    val metaSmall: TextStyle get() = styles.metaSmall
    val count: TextStyle get() = styles.count
    val body: TextStyle get() = styles.body
    val bodySmall: TextStyle get() = styles.bodySmall
    val name: TextStyle get() = styles.name
    val label: TextStyle get() = styles.label
    val section: TextStyle get() = styles.section
    val title: TextStyle get() = styles.title
    val small: TextStyle get() = styles.small
}

@Composable
fun OmnibookTheme(content: @Composable () -> Unit) {
    val scheme = if (Nord.isDark) {
        darkColorScheme(
            primary = Nord.Frost, onPrimary = Nord.Ink, secondary = Nord.Blue2, onSecondary = Nord.Ink,
            background = Nord.Bg, onBackground = Nord.Snow, surface = Nord.Bg, onSurface = Nord.Snow,
            surfaceVariant = Nord.Surface, onSurfaceVariant = Nord.Muted, surfaceContainer = Nord.Raised,
            surfaceContainerHigh = Nord.Raised, surfaceContainerHighest = Nord.Slate, surfaceContainerLow = Nord.Surface,
            surfaceContainerLowest = Nord.Bg, outline = Nord.Dim, outlineVariant = Nord.Slate, error = Nord.Rose, onError = Nord.Ink,
        )
    } else {
        lightColorScheme(
            primary = Nord.Frost, onPrimary = Nord.Ink, secondary = Nord.Blue, onSecondary = Nord.Ink,
            background = Nord.Bg, onBackground = Nord.Snow, surface = Nord.Bg, onSurface = Nord.Snow,
            surfaceVariant = Nord.Raised, onSurfaceVariant = Nord.Muted, surfaceContainer = Nord.Surface,
            surfaceContainerHigh = Nord.Surface, surfaceContainerHighest = Nord.Raised, surfaceContainerLow = Nord.Bg,
            surfaceContainerLowest = Nord.Surface, outline = Nord.Dim, outlineVariant = Nord.Slate, error = Nord.Rose, onError = Nord.Ink,
        )
    }
    val typography = Typography(
        bodyLarge = Ty.body,
        bodyMedium = Ty.bodySmall,
        labelLarge = Ty.label,
        titleMedium = Ty.title,
    )
    MaterialTheme(colorScheme = scheme, typography = typography) {
        CompositionLocalProvider(LocalTextStyle provides Ty.body, content = content)
    }
}
