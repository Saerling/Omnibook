package com.saerling.omnibook.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.dp
import com.saerling.omnibook.ui.theme.Nord
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Deslizar una tarjeta: una acción a cada lado. La tarjeta frena al llegar al límite y vuelve sola. */
@Stable
class Swipe(internal val scope: CoroutineScope, internal val buzz: Buzz) {
    internal val x = Animatable(0f)
    internal var density = 3f
    internal var right: () -> Unit = {}
    internal var left: () -> Unit = {}
}

@Composable
fun rememberSwipe(onRight: () -> Unit, onLeft: () -> Unit): Swipe {
    val scope = rememberCoroutineScope()
    val buzz = rememberBuzz()
    val r by rememberUpdatedState(onRight)
    val l by rememberUpdatedState(onLeft)
    return remember(scope, buzz) {
        Swipe(scope, buzz).apply {
            right = { r() }
            left = { l() }
        }
    }
}

@Composable
fun Modifier.swipeActions(s: Swipe, rightIcon: ImageVector, leftIcon: ImageVector): Modifier {
    val rp = rememberVectorPainter(rightIcon)
    val lp = rememberVectorPainter(leftIcon)
    return this
        .draggable(
            rememberDraggableState { d ->
                val limit = LIMIT * s.density
                val before = abs(s.x.value) >= limit
                // Pasado el límite cuesta más: así se siente dónde está.
                val next = s.x.value + if (before) d * 0.25f else d
                if (!before && abs(next) >= limit) s.buzz.limit()
                s.scope.launch { s.x.snapTo(next) }
            },
            Orientation.Horizontal,
            onDragStopped = {
                val limit = LIMIT * s.density
                val v = s.x.value
                if (v >= limit) s.right() else if (v <= -limit) s.left()
                s.scope.launch { s.x.animateTo(0f, Springs.settle()) }
            },
        )
        .drawBehind {
            s.density = density
            val v = s.x.value
            if (abs(v) < 1f) return@drawBehind
            // El ícono crece en el hueco que deja la tarjeta y se rellena al llegar al límite.
            val limit = LIMIT * density
            val k = (abs(v) / limit).coerceAtMost(1f)
            val r = 22.dp.toPx()
            val cx = if (v > 0) v / 2f else size.width + v / 2f
            val c = Offset(cx, size.height / 2f)
            drawCircle(if (k >= 1f) Nord.Snow else Nord.Raised, r * k, c)
            val icon = 20.dp.toPx() * k
            translate(c.x - icon / 2f, c.y - icon / 2f) {
                with(if (v > 0) rp else lp) { draw(Size(icon, icon), colorFilter = ColorFilter.tint(if (k >= 1f) Nord.Bg else Nord.Snow3)) }
            }
        }
        .graphicsLayer { translationX = s.x.value }
}

/** Cuánto hay que deslizar para que cuente, en dp. */
private const val LIMIT = 72f
