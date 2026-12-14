package com.saerling.omnibook.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.saerling.omnibook.data.Picture
import com.saerling.omnibook.ui.theme.Ic
import com.saerling.omnibook.ui.theme.Nord
import com.saerling.omnibook.ui.theme.Ty

/** Fotos a pantalla completa: deslizar entre ellas, pellizcar o doble toque para acercar, tocar para ocultar los controles. */
@Composable
fun ImageViewer(items: List<Picture>, start: Int, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    val pager = rememberPagerState(initialPage = start.coerceIn(0, (items.size - 1).coerceAtLeast(0))) { items.size }
    var chrome by remember { mutableStateOf(true) }
    var zoomed by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        HorizontalPager(pager, Modifier.fillMaxSize(), userScrollEnabled = !zoomed) { page ->
            ZoomablePic(items[page], onTap = { chrome = !chrome }, onZoom = { zoomed = it })
        }
        if (chrome) {
            Box(Modifier.align(Alignment.TopStart).statusBarsPadding().padding(8.dp).clip(CircleShape).background(Color(0x99000000))) {
                IconBtn(Ic.Close, "Cerrar", onClose, tint = Nord.OnMedia, iconSize = 20.dp)
            }
            if (items.size > 1) {
                Text(
                    "${pager.currentPage + 1} / ${items.size}",
                    style = Ty.meta.copy(color = Nord.OnMedia),
                    modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(16.dp)
                        .clip(RoundedCornerShape(10.dp)).background(Color(0x99000000)).padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
            val alt = items.getOrNull(pager.currentPage)?.alt.orEmpty()
            if (alt.isNotBlank() && alt != "Publicación") {
                Text(
                    alt,
                    style = Ty.bodySmall.copy(color = Nord.OnMedia),
                    maxLines = 3,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(20.dp).padding(bottom = 24.dp)
                        .clip(RoundedCornerShape(12.dp)).background(Color(0x99000000)).padding(12.dp),
                )
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun ZoomablePic(p: Picture, onTap: () -> Unit, onZoom: (Boolean) -> Unit) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val state = rememberTransformableState { zoom, pan, _ ->
        scale = (scale * zoom).coerceIn(1f, 5f)
        offset = if (scale > 1f) offset + pan * scale else Offset.Zero
        onZoom(scale > 1.01f)
    }
    Box(
        Modifier.fillMaxSize()
            .pointerInput(p) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = { at ->
                        if (scale > 1f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.5f
                            offset = (Offset(size.width / 2f, size.height / 2f) - at) * 1.5f
                        }
                        onZoom(scale > 1f)
                    },
                )
            }
            .transformable(state, canPan = { scale > 1f }),
        contentAlignment = Alignment.Center,
    ) {
        val mod = Modifier.fillMaxSize().graphicsLayer {
            scaleX = scale
            scaleY = scale
            translationX = offset.x
            translationY = offset.y
        }
        if (p.url != null) AsyncImage(p.url, p.alt.ifBlank { null }, contentScale = ContentScale.Fit, modifier = mod)
        else Pic(p, mod)
    }
}
