package com.saerling.omnibook.ui.components

import android.os.Build
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle

/** Un resorte por intención: el de lo que se toca, el de lo que abre y el de lo que vuelve a su sitio. */
object Springs {
    fun <T> tap(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.62f, stiffness = 700f)
    fun <T> open(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.86f, stiffness = 420f)
    fun <T> settle(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.74f, stiffness = 380f)
}

/** «Quitar animaciones» en los ajustes de Android: aquí nada se mueve si está puesto. */
@Composable
fun rememberCalm(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

/** El último punto que tocó el dedo (de 0 a 1 en la pantalla): de ahí crece lo que se abre. */
object LastTouch {
    var origin: TransformOrigin = TransformOrigin.Center
        internal set
}

fun Modifier.trackTouch(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            val e = awaitPointerEvent(PointerEventPass.Initial)
            if (e.type == PointerEventType.Press && size.width > 0 && size.height > 0) {
                val p: Offset = e.changes.first().position
                LastTouch.origin = TransformOrigin((p.x / size.width).coerceIn(0f, 1f), (p.y / size.height).coerceIn(0f, 1f))
            }
        }
    }
}

/** Lo que se abre nace donde tocaste… */
fun growIn(from: TransformOrigin = LastTouch.origin): EnterTransition =
    scaleIn(Springs.open(), initialScale = 0.86f, transformOrigin = from) + fadeIn(tween(140))

/** …y al cerrar vuelve allá. */
fun shrinkOut(to: TransformOrigin = LastTouch.origin): ExitTransition =
    scaleOut(tween(180), targetScale = 0.9f, transformOrigin = to) + fadeOut(tween(150))

/** El botón se hunde un poco bajo el dedo y vuelve con rebote. */
@Composable
fun Modifier.pressBounce(source: InteractionSource, to: Float = 0.92f): Modifier {
    val pressed by source.collectIsPressedAsState()
    val spec: AnimationSpec<Float> = Springs.tap()
    val scale by animateFloatAsState(if (pressed) to else 1f, spec, label = "toque")
    return graphicsLayer { scaleX = scale; scaleY = scale }
}

/** Cada vibración significa algo: elegir, encender, guardar, llegar al límite y error. */
class Buzz(private val view: View) {
    fun choose() = play(HapticFeedbackConstants.CLOCK_TICK)
    fun on() = play(if (Build.VERSION.SDK_INT >= 34) HapticFeedbackConstants.TOGGLE_ON else HapticFeedbackConstants.VIRTUAL_KEY)
    fun save() = play(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY)
    fun limit() = play(if (Build.VERSION.SDK_INT >= 34) HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE else HapticFeedbackConstants.CLOCK_TICK)
    fun error() = play(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS)
    private fun play(kind: Int) {
        view.performHapticFeedback(kind)
    }
}

@Composable
fun rememberBuzz(): Buzz {
    val view = LocalView.current
    return remember(view) { Buzz(view) }
}

/**
 * Un número que rueda cuando cambia. Mientras no cambia es un texto normal,
 * así que en el feed no cuesta nada tener muchos.
 */
@Composable
fun RollingText(text: String, style: TextStyle, modifier: Modifier = Modifier) {
    var shown by remember { mutableStateOf(text) }
    var rolling by remember { mutableStateOf(false) }
    if (!rolling && text == shown) {
        Text(text, style = style, maxLines = 1, softWrap = false, modifier = modifier)
        return
    }
    // Primero se dibuja el número de antes y, enseguida, rueda al nuevo.
    val target = if (rolling) text else shown
    androidx.compose.runtime.SideEffect {
        rolling = true
        shown = text
    }
    AnimatedContent(
        targetState = target,
        transitionSpec = {
            val up = (targetState.filter { it.isDigit() }.toLongOrNull() ?: 0L) >= (initialState.filter { it.isDigit() }.toLongOrNull() ?: 0L)
            (slideInVertically(Springs.settle()) { if (up) it / 2 else -it / 2 } + fadeIn(tween(160))) togetherWith
                (slideOutVertically(tween(160)) { if (up) -it / 2 else it / 2 } + fadeOut(tween(120)))
        },
        label = "número",
        modifier = modifier,
    ) { t -> Text(t, style = style, maxLines = 1, softWrap = false) }
}
