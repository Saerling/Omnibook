package com.saerling.omnibook.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import coil.compose.AsyncImage
import com.saerling.omnibook.data.Art
import com.saerling.omnibook.data.Palette
import com.saerling.omnibook.data.Picture
import com.saerling.omnibook.ui.theme.InterFamily
import com.saerling.omnibook.ui.theme.MonoFamily
import com.saerling.omnibook.ui.theme.Nord
import kotlin.math.max

private fun svg(d: String): Path = PathParser().parsePathString(d).toPath()

private val DAY = Palette(0xFF434C5E, 0xFFEBCB8B, 0xFF5E81AC, 0xFF3B4252)
private val NIGHT = Palette(0xFF2E3440, 0xFFEBCB8B, 0xFF434C5E, 0xFF4C566A)

/** Muestra una imagen real (url) o la ilustración dibujada en código. */
@Composable
fun Pic(p: Picture, modifier: Modifier = Modifier) {
    val described = if (p.alt.isNotBlank()) modifier.semantics { contentDescription = p.alt } else modifier
    if (p.url != null) {
        AsyncImage(model = p.url, contentDescription = p.alt.ifBlank { null }, contentScale = ContentScale.Crop, modifier = modifier.background(Nord.Raised))
    } else {
        ArtCanvas(p.art ?: Art.LANDSCAPE, p.palette, described)
    }
}

@Composable
fun ArtCanvas(art: Art, palette: Palette?, modifier: Modifier = Modifier) {
    val tm = rememberTextMeasurer()
    Canvas(modifier) {
        when (art) {
            Art.LANDSCAPE -> landscape(palette ?: DAY)
            Art.MOON -> landscape(palette ?: NIGHT)
            Art.MAP -> map(tm)
            Art.CALENDAR -> calendar(tm)
            Art.SCHEDULE -> schedule(tm)
            Art.WAVEFORM -> waveform()
            Art.PEN -> pen()
            Art.PHONE -> phone(tm)
        }
    }
}

/** Dibuja en coordenadas de un «viewBox» y lo escala para cubrir el área (como object-fit: cover). */
private fun DrawScope.viewBox(vw: Float, vh: Float, block: DrawScope.() -> Unit) {
    val s = max(size.width / vw, size.height / vh)
    translate((size.width - vw * s) / 2f, (size.height - vh * s) / 2f) {
        scale(s, s, pivot = Offset.Zero) { block() }
    }
}

private fun DrawScope.label(
    tm: TextMeasurer,
    text: String,
    x: Float,
    baseline: Float,
    sizeUnits: Float,
    color: Color,
    family: FontFamily,
    weight: FontWeight = FontWeight.Normal,
    spacing: Float = 0f,
) {
    val style = TextStyle(fontFamily = family, fontWeight = weight, fontSize = sizeUnits.toSp(), letterSpacing = spacing.toSp(), color = color)
    val r = tm.measure(AnnotatedString(text), style)
    drawText(r, topLeft = Offset(x, baseline - r.firstBaseline))
}

private val HILL1 by lazy { svg("M0 150L70 92l54 40 62-58 72 66 78-48v108H0z") }
private val HILL2 by lazy { svg("M0 176l84-38 70 30 80-34 102 42v24H0z") }
private val TALL1 by lazy { svg("M0 520L92 404l78 66 92-108 128 118v364H0z") }
private val TALL2 by lazy { svg("M0 604l120-96 92 58 90-72 88 66v284H0z") }
private val REFLECT by lazy { svg("M232 688h100M252 712h60M222 736h120M262 760h40") }

private fun DrawScope.landscape(p: Palette) {
    if (size.height > size.width * 1.05f) {
        viewBox(390f, 844f) {
            drawRect(Color(p.sky), size = Size(390f, 844f))
            drawCircle(Color(p.sun), radius = 56f, center = Offset(282f, 258f))
            drawPath(TALL1, Color(p.hill1))
            drawPath(TALL2, Color(p.hill2))
            drawRect(Color(p.ground), topLeft = Offset(0f, 650f), size = Size(390f, 194f))
            drawPath(REFLECT, Color(p.sun).copy(alpha = 0.45f), style = Stroke(width = 3f, cap = StrokeCap.Round))
        }
    } else {
        viewBox(336f, 200f) {
            drawRect(Color(p.sky), size = Size(336f, 200f))
            drawCircle(Color(p.sun), radius = 24f, center = Offset(246f, 64f))
            drawPath(HILL1, Color(p.hill1))
            drawPath(HILL2, Color(p.hill2))
        }
    }
}

private val COAST by lazy { svg("M58 70C110 28 214 34 276 58S346 140 318 186 230 258 158 246 40 214 44 150 30 92 58 70Z") }
private val RIVER by lazy { svg("M232 52C214 98 244 128 214 170S170 214 182 248") }
private val PEAKS by lazy { svg("M96 128l12-20 12 20M114 118l10-16 10 16M132 130l11-18 11 18") }
private val COMPASS by lazy { svg("M330 30v26M317 43h26") }

private fun DrawScope.map(tm: TextMeasurer) = viewBox(364f, 280f) {
    val ink = Color(0xFF2E3440)
    val slate = Color(0xFF4C566A)
    drawRect(Color(0xFFE5E9F0), size = Size(364f, 280f))
    drawPath(COAST, Color(0xFFD8DEE9))
    drawPath(COAST, slate, style = Stroke(width = 2f))
    drawPath(RIVER, Color(0xFF5E81AC), style = Stroke(width = 3f, cap = StrokeCap.Round))
    drawPath(PEAKS, slate, style = Stroke(width = 2f, join = StrokeJoin.Round))
    listOf(Offset(186f, 104f), Offset(264f, 176f), Offset(140f, 198f)).forEach { drawCircle(Color(0xFFBF616A), 5f, it) }
    label(tm, "ALDRA", 150f, 92f, 10f, ink, MonoFamily, spacing = 3f)
    label(tm, "MIRE", 240f, 200f, 10f, ink, MonoFamily, spacing = 3f)
    label(tm, "SOLEN", 104f, 224f, 10f, ink, MonoFamily, spacing = 3f)
    label(tm, "VELMOR", 24f, 262f, 20f, ink, InterFamily, FontWeight.Bold, 6f)
    drawPath(COMPASS, slate, style = Stroke(width = 1.5f))
}

private fun DrawScope.calendar(tm: TextMeasurer) = viewBox(150f, 188f) {
    drawRoundRect(Color(0xFFECEFF4), size = Size(150f, 188f), cornerRadius = CornerRadius(14f))
    label(tm, "dic.", 17f, 38f, 22f, Color(0xFF2E3440), InterFamily, FontWeight.Bold)
    label(tm, "2026 · 4 eventos", 17f, 55f, 9f, Color(0xFF4C566A), MonoFamily)
    for (r in 0 until 6) {
        for (c in 0 until 7) {
            val color = when {
                r == 2 && c == 2 -> Color(0xFF5E81AC)
                r == 3 && c == 4 -> Color(0xFFD08770)
                else -> Color(0xFFD8DEE9)
            }
            drawRoundRect(color, topLeft = Offset(17f + c * 17f, 68f + r * 17f), size = Size(11f, 11f), cornerRadius = CornerRadius(3f))
        }
    }
}

private fun DrawScope.schedule(tm: TextMeasurer) = viewBox(150f, 188f) {
    drawRoundRect(Color(0xFF2E3440), size = Size(150f, 188f), cornerRadius = CornerRadius(14f))
    val rows = listOf(
        Triple("10:30", 70f, 0xFF88C0D0),
        Triple("13:00", 48f, 0xFFA3BE8C),
        Triple("17:00", 60f, 0xFFB48EAD),
        Triple("19:30", 38f, 0xFFEBCB8B),
    )
    rows.forEachIndexed { i, (time, width, color) ->
        val y = 25f + i * 40f
        label(tm, time, 14f, y + 10f, 9f, Color(0xFFA7B1C2), MonoFamily)
        drawRoundRect(Color(color), topLeft = Offset(52f, y), size = Size(width, 14f), cornerRadius = CornerRadius(5f))
        drawCircle(Color(0xFF616E88), 2.5f, Offset(138f, y + 7f))
    }
}

private val BARS = intArrayOf(6, 10, 16, 22, 14, 8, 18, 26, 20, 12, 6, 14, 24, 30, 22, 12, 8, 16, 24, 18, 10, 6, 12, 20, 28, 22, 14, 8, 12, 18, 10, 6)

private fun DrawScope.waveform() = viewBox(336f, 72f) {
    drawRect(Color(0xFF2E3440), size = Size(336f, 72f))
    BARS.forEachIndexed { i, h ->
        val x = 14f + i * 10f
        drawLine(
            if (i < 12) Color(0xFF88C0D0) else Color(0xFF4C566A),
            Offset(x, 36f - h),
            Offset(x, 36f + h),
            strokeWidth = 3f,
            cap = StrokeCap.Round,
        )
    }
}

private val INK by lazy { svg("M14 140c12-10 20 6 32-4s18 8 30-2 16 4 26-2") }
private val NIB by lazy { svg("M52 104h12l-6 18z") }

private fun DrawScope.pen() = viewBox(116f, 172f) {
    drawRect(Color(0xFF4C566A), size = Size(116f, 172f))
    drawRect(Color(0xFF434C5E), topLeft = Offset(0f, 112f), size = Size(116f, 60f))
    drawPath(INK, Color(0xFF88C0D0), style = Stroke(width = 2f, cap = StrokeCap.Round))
    rotate(-38f, pivot = Offset(58f, 80f)) {
        drawRoundRect(Color(0xFF2E3440), topLeft = Offset(50f, 26f), size = Size(16f, 78f), cornerRadius = CornerRadius(6f))
        drawRect(Color(0xFFEBCB8B), topLeft = Offset(50f, 76f), size = Size(16f, 6f))
        drawPath(NIB, Color(0xFFD8DEE9))
    }
}

private fun DrawScope.phone(tm: TextMeasurer) = viewBox(336f, 189f) {
    val green = Color(0xFFA3BE8C)
    drawRect(Color(0xFF434C5E), size = Size(336f, 189f))
    drawRoundRect(Color(0xFF2E3440), topLeft = Offset(44f, 26f), size = Size(78f, 140f), cornerRadius = CornerRadius(14f))
    drawRoundRect(Color(0xFFD8DEE9), topLeft = Offset(44f, 26f), size = Size(78f, 140f), cornerRadius = CornerRadius(14f), style = Stroke(width = 2f))
    drawRoundRect(green, topLeft = Offset(66f, 76f), size = Size(34f, 56f), cornerRadius = CornerRadius(5f), style = Stroke(width = 2f))
    drawRoundRect(green, topLeft = Offset(77f, 70f), size = Size(12f, 6f), cornerRadius = CornerRadius(2f))
    drawRoundRect(green, topLeft = Offset(70f, 110f), size = Size(26f, 18f), cornerRadius = CornerRadius(2f))
    label(tm, "30 días", 148f, 94f, 34f, Color(0xFFECEFF4), InterFamily, FontWeight.Bold)
    label(tm, "batería real", 150f, 122f, 13f, Color(0xFFEBCB8B), MonoFamily)
}
