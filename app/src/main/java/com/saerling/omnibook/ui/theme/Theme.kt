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

/** Paleta de Omnibook: grafito tibio, texto crema y un solo acento arena (el nombre Nord se queda por historia). */
object Nord {
    val Bg = Color(0xFF111110)
    val Surface = Color(0xFF1A1917)
    val Raised = Color(0xFF23221F)
    val Slate = Color(0xFF2E2C28)
    val Dim = Color(0xFF4A463F)
    val Snow = Color(0xFFF3EFE7)
    val Snow2 = Color(0xFFECE7DE)
    val Snow3 = Color(0xFFC9C3B8)
    val Muted = Color(0xFFA8A296)
    val Frost = Color(0xFFE8B86D)
    val Teal = Color(0xFF7FD6C8)
    val Blue = Color(0xFFC99A52)
    val Blue2 = Color(0xFFE3C9A0)
    val Ink = Color(0xFF141310)
    val Deep = Color(0xFF0B0B0A)
    val Yellow = Color(0xFFE8B86D)
    val Orange = Color(0xFFF07A6A)
    val Red = Color(0xFFF08A6C)
    val Rose = Color(0xFFF08A6C)
    val Purple = Color(0xFFD79BC4)
    val Green = Color(0xFF7FD6B4)
    val Hairline = Color(0x0FF3EFE7)
    val Line = Color(0x1AF3EFE7)
    val Glass = Color(0xE6111110)
    val DockGlass = Color(0xE81E1C19)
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
    val wordmark = TextStyle(fontFamily = InterFamily, fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 34.sp, letterSpacing = (-0.035).em, color = Nord.Snow)
    val meta = TextStyle(fontFamily = MonoFamily, fontSize = 11.sp, lineHeight = 14.sp, color = Nord.Muted)
    val metaSmall = TextStyle(fontFamily = MonoFamily, fontSize = 10.5.sp, lineHeight = 13.sp, color = Nord.Muted)
    val count = TextStyle(fontFamily = MonoFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 14.sp, color = Nord.Muted)
    val body = TextStyle(fontFamily = InterFamily, fontSize = 15.sp, lineHeight = 22.sp, color = Nord.Snow2)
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
