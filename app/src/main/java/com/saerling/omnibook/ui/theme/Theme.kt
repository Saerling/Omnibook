package com.saerling.omnibook.ui.theme

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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

/** Una paleta completa: papel y tinta de día, noche cálida de noche, y un solo acento arcilla. */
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
    bg = Color(0xFFF6F3EE), surface = Color(0xFFFFFFFF), raised = Color(0xFFEFEAE2), slate = Color(0xFFE4DED4), dim = Color(0xFFC9C1B4),
    snow = Color(0xFF1C1A17), snow2 = Color(0xFF2A2723), snow3 = Color(0xFF4A4640), muted = Color(0xFF6F6A62),
    frost = Color(0xFFB4532E), teal = Color(0xFF2F7F74), blue = Color(0xFF9C4A28), blue2 = Color(0xFFC98A66), ink = Color(0xFFFFFFFF),
    yellow = Color(0xFF9A6A12), orange = Color(0xFFC2643B), red = Color(0xFFB3261E), purple = Color(0xFF8A4A7A), green = Color(0xFF3E7D5A),
    hairline = Color(0x141C1A17), line = Color(0x241C1A17), glassFlat = Color(0xEBF6F3EE), dockGlass = Color(0xEBF6F3EE),
    glassTint = Color(0x66FAF7F2), glassStrong = Color(0xC4FAF7F2), glassRimTop = Color(0xE6FFFFFF), glassRimBottom = Color(0x59FFFFFF),
    glassShine = Color(0x99FFFFFF), glassShadow = Color(0x2E3A2A1C), glassSelected = Color(0xA8FFFFFF),
)

private val Night = Palette(
    bg = Color(0xFF141311), surface = Color(0xFF1D1B18), raised = Color(0xFF26231F), slate = Color(0xFF3A3631), dim = Color(0xFF4F4A43),
    snow = Color(0xFFEDE8E0), snow2 = Color(0xFFE2DCD2), snow3 = Color(0xFFC9C3B8), muted = Color(0xFFA39D93),
    frost = Color(0xFFE07A50), teal = Color(0xFF7FD6C8), blue = Color(0xFFC9774F), blue2 = Color(0xFFE8B79A), ink = Color(0xFF141311),
    yellow = Color(0xFFE8B86D), orange = Color(0xFFF07A6A), red = Color(0xFFF2867A), purple = Color(0xFFD79BC4), green = Color(0xFF7FD6B4),
    hairline = Color(0x0FEDE8E0), line = Color(0x1AEDE8E0), glassFlat = Color(0xE6141311), dockGlass = Color(0xEB1D1B18),
    glassTint = Color(0x7324211D), glassStrong = Color(0xC71E1C19), glassRimTop = Color(0x47FFFFFF), glassRimBottom = Color(0x12FFFFFF),
    glassShine = Color(0x33FFFFFF), glassShadow = Color(0x73000000), glassSelected = Color(0x26FFFFFF),
)

/**
 * Colores de Omnibook. El nombre Nord se queda por historia: cada color es un estado,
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
    val Deep = Color(0xFF0B0B0A)
    /** Texto e íconos encima de fotos, videos o velos oscuros: igual en los dos modos. */
    val OnMedia = Color(0xFFF3EFE7)

    /** Cambia toda la paleta de una vez. */
    fun apply(dark: Boolean) {
        if (dark == isDark) return
        val p = if (dark) Night else Day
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

val InterFamily = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
)

/** Instrument Serif: solo para los títulos de pantalla. */
val SerifFamily = FontFamily(Font(R.font.instrumentserif_regular, FontWeight.Normal))

val MonoFamily = FontFamily(
    Font(R.font.jetbrainsmono_regular, FontWeight.Normal),
    Font(R.font.jetbrainsmono_medium, FontWeight.Medium),
    Font(R.font.jetbrainsmono_bold, FontWeight.Bold),
)

/** Estilos de texto: Instrument Serif en los títulos e Inter para todo lo demás. */
object Ty {
    val wordmark: TextStyle get() = TextStyle(fontFamily = SerifFamily, fontWeight = FontWeight.Normal, fontSize = 38.sp, lineHeight = 40.sp, letterSpacing = (-0.01).em, color = Nord.Snow)
    val meta: TextStyle get() = TextStyle(fontFamily = InterFamily, fontSize = 12.5.sp, lineHeight = 16.sp, color = Nord.Muted)
    val metaSmall: TextStyle get() = TextStyle(fontFamily = InterFamily, fontSize = 11.5.sp, lineHeight = 14.sp, color = Nord.Muted)
    val count: TextStyle get() = TextStyle(fontFamily = InterFamily, fontWeight = FontWeight.Medium, fontSize = 12.5.sp, lineHeight = 15.sp, color = Nord.Muted)
    val body: TextStyle get() = TextStyle(fontFamily = InterFamily, fontSize = 15.5.sp, lineHeight = 22.5.sp, color = Nord.Snow2)
    val bodySmall: TextStyle get() = TextStyle(fontFamily = InterFamily, fontSize = 13.5.sp, lineHeight = 19.sp, color = Nord.Snow2)
    val name: TextStyle get() = TextStyle(fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 19.sp, color = Nord.Snow)
    val label: TextStyle get() = TextStyle(fontFamily = InterFamily, fontWeight = FontWeight.Medium, fontSize = 13.5.sp, lineHeight = 17.sp, color = Nord.Snow3)
    val section: TextStyle get() = TextStyle(fontFamily = InterFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 17.sp, color = Nord.Muted)
    val title: TextStyle get() = TextStyle(fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 21.sp, color = Nord.Snow)
    val small: TextStyle get() = TextStyle(fontFamily = InterFamily, fontSize = 13.sp, lineHeight = 18.sp, color = Nord.Muted)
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
        bodyMedium = Ty.body.copy(fontSize = 14.sp),
        labelLarge = Ty.label,
        titleMedium = Ty.title,
    )
    MaterialTheme(colorScheme = scheme, typography = typography) {
        CompositionLocalProvider(LocalTextStyle provides Ty.body, content = content)
    }
}
