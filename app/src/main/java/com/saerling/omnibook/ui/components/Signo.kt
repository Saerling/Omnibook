package com.saerling.omnibook.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Shader
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saerling.omnibook.R
import com.saerling.omnibook.ui.theme.Nord
import com.saerling.omnibook.ui.theme.Ty
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * El signo de Omnibook: una burbuja que apunta al centro, cuatro veces.
 * En reposo va cortado y una burbuja se aparta (la que acaba de sonar). Cuando pasa algo
 * ([awake]) las cuatro se juntan y abre los ojos.
 */
@Composable
fun Signo(awake: Boolean, modifier: Modifier = Modifier, color: Color = Nord.CoverInk) {
    val whole by animateFloatAsState(if (awake) 1f else 0f, spring(dampingRatio = 0.6f, stiffness = 190f), label = "signo")
    val eyes by animateFloatAsState(if (awake && whole > 0.72f) 1f else 0f, spring(dampingRatio = 0.55f, stiffness = 260f), label = "ojos")
    Canvas(modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) { signo(whole, eyes, color) }
}

private fun DrawScope.signo(whole: Float, eyes: Float, color: Color) {
    // La burbuja apartada se sale un poco del círculo: se deja ese margen para no cortarla.
    val r = size.minDimension / 2f / 1.12f
    val z = 0.47f * r
    val cut = (1f - whole).coerceIn(0f, 1f)
    for (i in 0..3) {
        val far = i == 1
        val o = (0.07f * cut + (if (far) 0.1f * cut else 0f) - 0.01f * (1f - cut)) * r
        rotate(90f * i) {
            translate(o, -o) {
                val round = CornerRadius(z)
                val path = Path().apply {
                    addRoundRect(
                        RoundRect(
                            left = center.x, top = center.y - 2 * z, right = center.x + 2 * z, bottom = center.y,
                            topLeftCornerRadius = round, topRightCornerRadius = round, bottomRightCornerRadius = round,
                            bottomLeftCornerRadius = if (far) CornerRadius(z * cut) else CornerRadius.Zero,
                        ),
                    )
                }
                drawPath(path, color)
            }
        }
    }
    if (eyes > 0.03f) {
        val w = 0.15f * r
        val h = 0.4f * r * eyes
        for (s in intArrayOf(-1, 1)) {
            drawRoundRect(
                Color.Black,
                topLeft = Offset(center.x + s * 0.29f * r - w / 2, center.y - 0.02f * r - h / 2),
                size = Size(w, h),
                cornerRadius = CornerRadius(w / 2),
                blendMode = BlendMode.Clear,
            )
        }
    }
}

/** El grano de la luz: un azulejo de ruido que se dibuja punto por punto encima. Se hace una vez. */
private val grain: ShaderBrush by lazy {
    val n = 128
    val r = Random(7)
    val px = IntArray(n * n) {
        val v = r.nextFloat() - 0.5f
        val a = (kotlin.math.abs(v) * 46f).toInt()
        if (v > 0) (a shl 24) or 0xFFFFFF else (a shl 24) or 0x0B1B33
    }
    val bmp = Bitmap.createBitmap(px, n, n, Bitmap.Config.ARGB_8888)
    ShaderBrush(BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT))
}

fun Modifier.grain(): Modifier = drawWithCache {
    onDrawWithContent {
        drawContent()
        drawRect(grain)
    }
}

/** Lo que dice la portada: un dato (o una frase corta) y su línea de abajo. */
data class CoverText(val big: String, val line: String, val awake: Boolean)

/**
 * La portada: al abrir la app, luz con grano, el signo al centro y un dato con su frase.
 * Se levanta sola ([auto]), al tocarla o al arrastrarla, y debajo ya está la pantalla de siempre.
 */
@Composable
fun Portada(text: CoverText, auto: Boolean, onDone: () -> Unit) {
    val calm = rememberCalm()
    val scope = rememberCoroutineScope()
    val done by rememberUpdatedState(onDone)
    var height by remember { mutableIntStateOf(0) }
    val lift = remember { Animatable(0f) }
    var held by remember { mutableStateOf(false) }
    var leaving by remember { mutableStateOf(false) }
    val leave: () -> Unit = {
        if (!leaving) {
            leaving = true
            scope.launch {
                try {
                    if (!calm) lift.animateTo(-height * 1.02f, spring(dampingRatio = 0.92f, stiffness = 210f))
                } finally {
                    done()
                }
            }
        }
    }
    val latestLeave by rememberUpdatedState(leave)
    LaunchedEffect(auto) {
        if (auto) {
            delay(1500)
            while (held) delay(120)
            latestLeave()
        }
    }
    BackHandler { leave() }
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .onSizeChanged { height = it.height }
            .graphicsLayer {
                translationY = lift.value
                // Al levantarse se le redondean las esquinas, como una tarjeta.
                val k = (-lift.value / size.height.coerceAtLeast(1f) * 8f).coerceIn(0f, 1f)
                shape = RoundedCornerShape(bottomStart = 28.dp * k, bottomEnd = 28.dp * k)
                clip = k > 0f
            }
            .draggable(
                rememberDraggableState { d -> scope.launch { lift.snapTo((lift.value + d).coerceAtMost(0f)) } },
                Orientation.Vertical,
                enabled = !leaving,
                onDragStarted = { held = true },
                onDragStopped = { v ->
                    held = false
                    if (v < -600f || lift.value < -height * 0.18f) leave() else scope.launch { lift.animateTo(0f, Springs.settle()) }
                },
            )
            .clickable(remember { MutableInteractionSource() }, indication = null, onClickLabel = "Entrar", onClick = leave)
            .semantics { contentDescription = "${text.big} ${text.line}" },
    ) {
        Image(painterResource(R.drawable.portada_luz), null, Modifier.fillMaxSize().grain(), contentScale = ContentScale.FillBounds)
        val w = maxWidth
        val h = maxHeight
        val side = minOf(w * 0.48f, h * 0.30f) * 1.12f
        Signo(text.awake, Modifier.align(Alignment.TopCenter).offset(y = h * 0.32f - side / 2).size(side))
        val long = text.big.length > 6
        val big = if (long) Ty.cover.copy(fontSize = 52.sp, lineHeight = 56.sp) else Ty.cover
        val bigH: Dp = if (long) 56.dp else 96.dp
        RollingText(text.big, big, Modifier.align(Alignment.TopCenter).offset(y = h * 0.57f - bigH / 2))
        Text(
            text.line,
            style = Ty.coverText,
            textAlign = TextAlign.Center,
            modifier = Modifier.align(Alignment.TopCenter).offset(y = h * 0.65f).fillMaxWidth().padding(horizontal = 32.dp),
        )
    }
}

/** Puntos en órbita: lo que se ve mientras algo carga, igual en todas las apps. */
@Composable
fun OrbitDots(modifier: Modifier = Modifier, size: Dp = 22.dp, color: Color = Nord.Snow, still: Float? = null) {
    // El giro se lee al dibujar: cada cuadro repinta los puntos y no vuelve a armar nada más.
    val spin = if (still == null) {
        rememberInfiniteTransition(label = "órbita").animateFloat(0f, 1f, infiniteRepeatable(tween(1100, easing = LinearEasing)), label = "vuelta")
    } else {
        null
    }
    Canvas(modifier.size(size).semantics { contentDescription = "Cargando" }) {
        val turn = spin?.value ?: still ?: 0f
        val r = this.size.minDimension / 2f
        for (i in 0..2) {
            val a = 2 * PI.toFloat() * (turn + i / 3f)
            drawCircle(color.copy(alpha = 1f - 0.28f * i), radius = r * (0.26f - 0.04f * i), center = center + Offset(cos(a), sin(a)) * (r * 0.7f))
        }
    }
}
