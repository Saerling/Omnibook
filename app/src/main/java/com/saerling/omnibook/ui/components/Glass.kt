package com.saerling.omnibook.ui.components

import android.graphics.BlurMaskFilter
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import android.view.View
import android.view.ViewTreeObserver
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalView
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.saerling.omnibook.data.GlassLevel
import com.saerling.omnibook.ui.theme.Nord

/**
 * Lo que queda detrás del cristal: el contenido ya dibujado en una capa.
 * El cristal la vuelve a dibujar desenfocada y doblada por los bordes, como una lente.
 */
@Stable
class Backdrop {
    internal var layer by mutableStateOf<GraphicsLayer?>(null)
    internal var origin: Offset = Offset.Zero
    internal var clock: GlassClock? = null
}

/**
 * Le avisa a los cristales de una ventana que lo de atrás cambió. La ventana solo dibuja cuando algo
 * cambia; el cuadro que provoca el propio cristal no cuenta. Así, con la pantalla quieta no se dibuja
 * nada (antes cada cuadro pedía el siguiente y el celular dibujaba sin parar).
 */
internal class GlassClock(private val view: View) {
    var tick by mutableIntStateOf(0)
        private set
    private var users = 0
    private var own = false
    private var last = false

    private val settle = Runnable {
        last = true
        advance()
    }

    private val listener = ViewTreeObserver.OnPreDrawListener {
        when {
            !own -> {
                view.removeCallbacks(settle)
                last = false
                advance()
            }
            // Un repaso al terminar, por si lo último cambió justo en el cuadro que no se contó.
            !last -> {
                own = false
                view.postDelayed(settle, 120)
            }
            else -> own = false
        }
        true
    }

    private fun advance() {
        own = true
        tick++
    }

    /** Mientras algo se desplaza, el cristal lo sigue en todos los cuadros. */
    fun moved() {
        tick++
    }

    fun start() {
        if (users++ == 0) view.viewTreeObserver.addOnPreDrawListener(listener)
    }

    fun stop() {
        if (--users > 0) return
        users = 0
        own = false
        view.removeCallbacks(settle)
        view.viewTreeObserver.removeOnPreDrawListener(listener)
    }
}

/** Un solo reloj por ventana: todos los cristales se actualizan en el mismo cuadro. */
private val clocks = java.util.WeakHashMap<View, java.lang.ref.WeakReference<GlassClock>>()
private fun clockOf(view: View): GlassClock =
    clocks[view]?.get() ?: GlassClock(view).also { clocks[view] = java.lang.ref.WeakReference(it) }

/** El fondo que ven los cristales de esta parte de la pantalla. */
val LocalBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/** Cuánto se nota el cristal (Mezcla → Apariencia). */
val LocalGlass = compositionLocalOf { GlassLevel.NORMAL }

/** El desenfoque necesita Android 12 y la lente, Android 13. En las pruebas (Robolectric) queda el cristal plano. */
private val realGlass: Boolean = Build.VERSION.SDK_INT >= 31 && !Build.FINGERPRINT.contains("robolectric", ignoreCase = true)

private class GlassParams(val blur: Dp, val depth: Dp, val chroma: Float)

private fun paramsFor(level: GlassLevel): GlassParams? = when (level) {
    GlassLevel.OFF -> null
    GlassLevel.SUBTLE -> GlassParams(10.dp, 8.dp, 0f)
    GlassLevel.NORMAL -> GlassParams(14.dp, 16.dp, 0.12f)
    GlassLevel.STRONG -> GlassParams(20.dp, 26.dp, 0.24f)
}

/**
 * Marca el contenido que se ve a través de los cristales. Los cristales que lo usan
 * tienen que estar fuera de este contenido (encima, como hermanos), nunca dentro.
 */
@Composable
fun Modifier.backdropSource(backdrop: Backdrop, enabled: Boolean = true): Modifier {
    val layer = rememberGraphicsLayer()
    val on = enabled && realGlass && LocalGlass.current != GlassLevel.OFF
    backdrop.layer = if (on) layer else null
    val view = LocalView.current
    val clock = remember(view) { clockOf(view) }
    backdrop.clock = clock
    DisposableEffect(clock, on) {
        if (on) clock.start()
        onDispose { if (on) clock.stop() }
    }
    val scroll = remember(clock) {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (consumed != Offset.Zero) clock.moved()
                return Offset.Zero
            }
        }
    }
    return this
        .nestedScroll(scroll)
        .onGloballyPositioned { backdrop.origin = it.positionInRoot() }
        // En su propia capa: que el cristal se vuelva a dibujar no obliga a dibujar todo lo de atrás.
        .graphicsLayer()
        .drawWithContent {
            if (on) {
                layer.record { this@drawWithContent.drawContent() }
                drawLayer(layer)
            } else {
                drawContent()
            }
        }
}

/**
 * Cristal líquido: desenfoca lo que hay detrás, lo dobla en los bordes como una lente
 * (con un poco de separación de color), lo tiñe con la paleta y le pone un borde de luz
 * y un reflejo diagonal. Sin fondo disponible queda un cristal plano más opaco.
 */
@Composable
fun Modifier.liquidGlass(
    radius: Dp,
    strong: Boolean = false,
    tint: Color? = null,
    shadow: Boolean = true,
): Modifier {
    val backdrop = LocalBackdrop.current
    val params = paramsFor(LocalGlass.current)
    val layer = rememberGraphicsLayer()
    var pos by remember { mutableStateOf(Offset.Zero) }
    return this
        .onGloballyPositioned { pos = it.positionInRoot() }
        .graphicsLayer()
        .drawWithCache {
            val r = minOf(radius.toPx(), size.minDimension / 2f)
            val path = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(r))) }
            val effect = if (backdrop != null && params != null && realGlass) {
                glassEffect(size, r, params.blur.toPx(), params.depth.toPx(), params.chroma)
            } else {
                null
            }
            val shineColor = Nord.GlassShine
            val shine = Brush.linearGradient(
                0f to shineColor,
                0.36f to Color.Transparent,
                0.7f to Color.Transparent,
                1f to shineColor.copy(alpha = shineColor.alpha * 0.45f),
                start = Offset.Zero,
                end = Offset(size.width, size.height),
            )
            val rim = Brush.verticalGradient(listOf(Nord.GlassRimTop, Nord.GlassRimBottom))
            val stroke = Stroke(width = 1.dp.toPx())
            val flat = tint ?: Nord.GlassStrong
            val clear = tint ?: if (strong) Nord.GlassStrong else Nord.GlassTint
            val shadowPaint = Paint().asFrameworkPaint().apply {
                isAntiAlias = true
                color = Nord.GlassShadow.toArgb()
                maskFilter = BlurMaskFilter(16.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
            }
            val dy = 6.dp.toPx()
            onDrawBehind {
                // Sombra suave solo por fuera, para que no oscurezca el cristal.
                if (shadow && Build.VERSION.SDK_INT >= 28) {
                    clipPath(path, ClipOp.Difference) {
                        drawIntoCanvas { it.nativeCanvas.drawRoundRect(0f, dy, size.width, size.height + dy, r, r, shadowPaint) }
                    }
                }
                val src = backdrop?.layer
                if (effect != null && src != null && backdrop != null) {
                    backdrop.clock?.tick
                    val o = backdrop.origin - pos
                    layer.renderEffect = effect
                    layer.record { translate(o.x, o.y) { drawLayer(src) } }
                    clipPath(path) { drawLayer(layer) }
                    drawPath(path, clear)
                } else {
                    drawPath(path, flat)
                }
                drawPath(path, shine)
                drawPath(path, rim, style = stroke)
            }
        }
}

private fun glassEffect(size: Size, radius: Float, blur: Float, depth: Float, chroma: Float): RenderEffect? {
    if (Build.VERSION.SDK_INT < 31) return null
    val soft = BlurEffect(blur, blur, TileMode.Clamp)
    if (Build.VERSION.SDK_INT < 33) return soft
    return runCatching { lensEffect(soft, size, radius, depth, chroma) }.getOrNull() ?: soft
}

@RequiresApi(33)
private fun lensEffect(soft: RenderEffect, size: Size, radius: Float, depth: Float, chroma: Float): RenderEffect {
    val shader = RuntimeShader(LENS)
    shader.setFloatUniform("size", size.width, size.height)
    shader.setFloatUniform("radius", radius)
    shader.setFloatUniform("depth", depth)
    shader.setFloatUniform("chroma", chroma)
    val lens = android.graphics.RenderEffect.createRuntimeShaderEffect(shader, "content")
    return android.graphics.RenderEffect.createChainEffect(lens, soft.asAndroidRenderEffect()).asComposeRenderEffect()
}

/** Lente en AGSL: cerca del borde toma la imagen un poco más adentro, como el canto de un vidrio grueso. */
private const val LENS = """
uniform shader content;
uniform float2 size;
uniform float radius;
uniform float depth;
uniform float chroma;

float box(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + r;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

half4 main(float2 coord) {
    float2 c = size * 0.5;
    float2 p = coord - c;
    float d = box(p, c, radius);
    float band = min(min(c.x, c.y), radius * 1.4 + 6.0);
    float t = clamp(1.0 + d / band, 0.0, 1.0);
    float k = t * t * t;
    float2 n = float2(box(p + float2(1.0, 0.0), c, radius) - box(p - float2(1.0, 0.0), c, radius),
                      box(p + float2(0.0, 1.0), c, radius) - box(p - float2(0.0, 1.0), c, radius));
    n = n / max(length(n), 0.0001);
    float2 off = -n * k * depth;
    half4 base = content.eval(coord + off);
    if (chroma > 0.0) {
        half rr = content.eval(coord + off * (1.0 + chroma)).r;
        half bb = content.eval(coord + off * (1.0 - chroma)).b;
        base = half4(rr, base.g, bb, base.a);
    }
    return base;
}
"""
