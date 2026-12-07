package com.saerling.omnibook.ui.theme

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.saerling.omnibook.R

/** Paleta Nord (Polar Night, Snow Storm, Frost y Aurora) con un gris secundario que pasa contraste 4,5:1. */
object Nord {
    val Bg = Color(0xFF2E3440)
    val Surface = Color(0xFF3B4252)
    val Raised = Color(0xFF434C5E)
    val Slate = Color(0xFF4C566A)
    val Dim = Color(0xFF616E88)
    val Snow = Color(0xFFECEFF4)
    val Snow2 = Color(0xFFE5E9F0)
    val Snow3 = Color(0xFFD8DEE9)
    val Muted = Color(0xFFA7B1C2)
    val Frost = Color(0xFF88C0D0)
    val Teal = Color(0xFF8FBCBB)
    val Blue = Color(0xFF5E81AC)
    val Blue2 = Color(0xFF81A1C1)
    val Ink = Color(0xFF242933)
    val Deep = Color(0xFF1F232B)
    val Yellow = Color(0xFFEBCB8B)
    val Orange = Color(0xFFD08770)
    val Red = Color(0xFFBF616A)
    val Rose = Color(0xFFD88A92)
    val Purple = Color(0xFFB48EAD)
    val Green = Color(0xFFA3BE8C)
    val Hairline = Color(0x0FECEFF4)
    val Line = Color(0x1AECEFF4)
    val Glass = Color(0xC72E3440)
    val DockGlass = Color(0xD63B4252)
}

val InterFamily = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
)

val MonoFamily = FontFamily(
    Font(R.font.jetbrainsmono_regular, FontWeight.Normal),
    Font(R.font.jetbrainsmono_medium, FontWeight.Medium),
    Font(R.font.jetbrainsmono_bold, FontWeight.Bold),
)

/** Estilos de texto: Inter para la interfaz y JetBrains Mono para handles, horas y contadores. */
object Ty {
    val wordmark = TextStyle(fontFamily = InterFamily, fontWeight = FontWeight.Bold, fontSize = 27.sp, lineHeight = 28.sp, letterSpacing = (-0.04).em, color = Nord.Snow)
    val meta = TextStyle(fontFamily = MonoFamily, fontSize = 11.sp, lineHeight = 14.sp, color = Nord.Muted)
    val metaSmall = TextStyle(fontFamily = MonoFamily, fontSize = 10.5.sp, lineHeight = 13.sp, color = Nord.Muted)
    val count = TextStyle(fontFamily = MonoFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 14.sp, color = Nord.Muted)
    val body = TextStyle(fontFamily = InterFamily, fontSize = 14.5.sp, lineHeight = 21.sp, color = Nord.Snow2)
    val bodySmall = TextStyle(fontFamily = InterFamily, fontSize = 13.5.sp, lineHeight = 19.sp, color = Nord.Snow2)
    val name = TextStyle(fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 18.sp, color = Nord.Snow)
    val label = TextStyle(fontFamily = InterFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 16.sp, color = Nord.Snow3)
    val section = TextStyle(fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.06.em, color = Nord.Muted)
    val title = TextStyle(fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp, color = Nord.Snow)
    val small = TextStyle(fontFamily = InterFamily, fontSize = 12.5.sp, lineHeight = 17.sp, color = Nord.Muted)
}

@Composable
fun OmnibookTheme(content: @Composable () -> Unit) {
    val scheme = darkColorScheme(
        primary = Nord.Frost,
        onPrimary = Nord.Ink,
        secondary = Nord.Blue2,
        onSecondary = Nord.Ink,
        background = Nord.Bg,
        onBackground = Nord.Snow,
        surface = Nord.Bg,
        onSurface = Nord.Snow,
        surfaceVariant = Nord.Surface,
        onSurfaceVariant = Nord.Muted,
        surfaceContainer = Nord.Raised,
        surfaceContainerHigh = Nord.Raised,
        surfaceContainerHighest = Nord.Slate,
        surfaceContainerLow = Nord.Surface,
        surfaceContainerLowest = Nord.Bg,
        outline = Nord.Dim,
        outlineVariant = Nord.Slate,
        error = Nord.Rose,
        onError = Nord.Ink,
    )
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
