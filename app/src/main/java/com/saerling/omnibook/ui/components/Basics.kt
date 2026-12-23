package com.saerling.omnibook.ui.components

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.saerling.omnibook.data.Author
import com.saerling.omnibook.data.Network
import com.saerling.omnibook.ui.Tab
import com.saerling.omnibook.ui.theme.Ic
import com.saerling.omnibook.ui.theme.GeistFamily
import com.saerling.omnibook.ui.theme.Nord
import com.saerling.omnibook.ui.theme.Ty
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

val Network.tint: Color get() = Color(color)
val Network.onTint: Color get() = Color(onColor)

val Spanish: Locale = Locale.forLanguageTag("es")

/** Insignia de red: un monograma (th, ig, x…) sobre el color de la red. */
@Composable
fun NetBadge(
    n: Network,
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
    corner: Dp = 5.dp,
    fontSize: TextUnit = 9.sp,
) {
    Box(modifier.size(size).clip(RoundedCornerShape(corner)).background(n.tint), contentAlignment = Alignment.Center) {
        Text(
            n.mono,
            style = TextStyle(fontFamily = GeistFamily, fontWeight = FontWeight.Bold, fontSize = fontSize, lineHeight = fontSize, color = n.onTint),
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
fun InitialAvatar(initial: String, color: Long, url: String?, size: Dp, modifier: Modifier = Modifier) {
    Box(modifier.size(size).clip(CircleShape).background(Color(color)), contentAlignment = Alignment.Center) {
        Text(
            initial,
            style = TextStyle(fontFamily = GeistFamily, fontWeight = FontWeight.SemiBold, fontSize = (size.value * 0.39f).sp, color = Nord.OnMedia),
        )
        if (url != null) {
            val src = if (size <= 64.dp) smallAvatar(url) else url
            AsyncImage(model = src, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
        }
    }
}

/**
 * Bluesky manda la foto de perfil grande (1000 px) aunque se vea de 40: para las chicas se pide
 * la miniatura de su CDN. Menos datos, menos memoria y el feed carga antes.
 */
fun smallAvatar(url: String): String = url.replace("/img/avatar/plain/", "/img/avatar_thumbnail/plain/")

@Composable
fun Avatar(a: Author, size: Dp, modifier: Modifier = Modifier) {
    InitialAvatar(a.initial, a.avatarColor, a.avatarUrl, size, modifier)
}

@Composable
fun Wordmark(text: String = "omnibook") {
    Text(buildAnnotatedString {
        append(text)
        withStyle(SpanStyle(color = Nord.Frost)) { append(".") }
    }, style = Ty.wordmark)
}

@Composable
fun TitleText(text: String) {
    Text(text, style = Ty.wordmark)
}

@Composable
fun ScreenHeader(
    subtitle: String,
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    insets: Boolean = true,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier
            .fillMaxWidth()
            .then(if (insets) Modifier.statusBarsPadding() else Modifier)
            .padding(start = if (onBack != null) 6.dp else 18.dp, end = 8.dp, top = if (insets) 22.dp else 12.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) IconBtn(Ic.ChevronLeft, "Volver", onBack, iconSize = 22.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            title()
            Text(subtitle, style = Ty.meta, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Row(verticalAlignment = Alignment.CenterVertically, content = actions)
    }
}

@Composable
fun IconBtn(
    icon: ImageVector,
    description: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Nord.Snow3,
    iconSize: Dp = 20.dp,
    enabled: Boolean = true,
) {
    val src = remember { MutableInteractionSource() }
    Box(
        modifier.size(48.dp).pressBounce(src, 0.86f).clip(CircleShape).clickable(src, LocalIndication.current, enabled = enabled, onClickLabel = description, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, description, tint = tint, modifier = Modifier.size(iconSize))
    }
}

fun Modifier.dashedBorder(color: Color, radius: Dp): Modifier = drawBehind {
    drawRoundRect(
        color = color,
        style = Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))),
        cornerRadius = CornerRadius(radius.toPx()),
    )
}

/** Fondo de vidrio oscuro: legible encima de cualquier imagen. */
fun Modifier.glass(radius: Dp): Modifier {
    val shape = RoundedCornerShape(radius)
    return this.clip(shape).background(Nord.Glass).border(1.dp, Nord.Line, shape)
}

/** Deja que un hijo ocupe también el relleno horizontal de su contenedor (imágenes de borde a borde). */
fun Modifier.bleed(horizontal: Dp): Modifier = layout { measurable, constraints ->
    val px = horizontal.roundToPx()
    val wide = if (constraints.hasBoundedWidth) {
        constraints.copy(minWidth = constraints.maxWidth + 2 * px, maxWidth = constraints.maxWidth + 2 * px)
    } else {
        constraints
    }
    val placeable = measurable.measure(wide)
    val width = if (constraints.hasBoundedWidth) constraints.maxWidth else placeable.width
    layout(width, placeable.height) { placeable.place(-px, 0) }
}

/** Etiqueta o filtro: se ve de 32 y responde al toque en 48. Lo elegido va relleno y en color invertido. */
@Composable
fun PillButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: ImageVector? = null,
    dashed: Boolean = false,
    count: String? = null,
) {
    val src = remember { MutableInteractionSource() }
    val buzz = rememberBuzz()
    val bg by animateColorAsState(
        when {
            selected -> Nord.Snow
            dashed -> Nord.Snow.copy(alpha = 0f)
            else -> Nord.Raised.copy(alpha = 0.7f)
        },
        label = "etiqueta",
    )
    val ink = when {
        selected -> Nord.Bg
        dashed -> Nord.Muted
        else -> Nord.Snow3
    }
    Box(
        modifier.height(48.dp).selectable(selected = selected, interactionSource = src, indication = null, role = Role.Tab) {
            if (!selected) buzz.choose()
            onClick()
        },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier
                .pressBounce(src)
                .height(32.dp)
                .drawBehind { drawRoundRect(bg, cornerRadius = CornerRadius(size.height / 2)) }
                .then(if (dashed) Modifier.dashedBorder(Nord.Dim, 16.dp) else Modifier)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (leading != null) Icon(leading, null, tint = ink, modifier = Modifier.size(14.dp))
            Text(label, style = Ty.label.copy(color = ink, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium), maxLines = 1)
            if (count != null) Text(count, style = Ty.meta.copy(color = ink.copy(alpha = 0.7f)))
        }
    }
}

/**
 * Selector: una píldora partida para elegir una sola cosa entre 2 y 5. La marca resbala con resorte.
 * 40 por fuera y 32 por dentro; responde al toque en 48.
 */
@Composable
fun Selector(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier, container: Color = Nord.Raised) {
    val buzz = rememberBuzz()
    val at by animateFloatAsState(selected.coerceAtLeast(0).toFloat(), Springs.settle(), label = "marca")
    val thumb = Nord.Snow
    Row(
        modifier
            .fillMaxWidth()
            .height(48.dp)
            .drawBehind {
                val pad = 4.dp.toPx()
                val h = 40.dp.toPx()
                val top = (size.height - h) / 2
                drawRoundRect(container, Offset(0f, top), Size(size.width, h), CornerRadius(h / 2))
                val w = (size.width - 2 * pad) / options.size
                drawRoundRect(thumb, Offset(pad + w * at, top + pad), Size(w, h - 2 * pad), CornerRadius((h - 2 * pad) / 2))
            }
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEachIndexed { i, label ->
            val sel = i == selected
            val src = remember { MutableInteractionSource() }
            Box(
                Modifier.weight(1f).fillMaxHeight().selectable(selected = sel, interactionSource = src, indication = null, role = Role.Tab) {
                    if (!sel) buzz.choose()
                    onSelect(i)
                },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = Ty.label.copy(fontSize = if (options.size > 3) 12.5.sp else 14.sp, color = if (sel) Nord.Bg else Nord.Snow3),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 2.dp),
                )
            }
        }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = Ty.section, modifier = modifier)
}

/** Interruptor estilo Nord (riel de 44 × 26) con área táctil de 56 × 48. */
@Composable
fun NordSwitch(
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    description: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val buzz = rememberBuzz()
    val x by animateDpAsState(if (checked) 21.dp else 3.dp, Springs.tap(), label = "pulgar")
    val track by animateColorAsState(if (checked) Nord.Frost else if (Nord.isDark) Nord.Slate else Color(0xFF878E9A), label = "riel")
    val src = remember { MutableInteractionSource() }
    Box(
        modifier
            .size(56.dp, 48.dp)
            .toggleable(value = checked, interactionSource = src, indication = null, enabled = enabled, role = Role.Switch) {
                if (it) buzz.on() else buzz.choose()
                onChange(it)
            }
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(44.dp, 26.dp).clip(RoundedCornerShape(13.dp)).background(track)) {
            Box(Modifier.offset(x = x, y = 3.dp).size(20.dp).clip(CircleShape).background(if (checked) Nord.Ink else Color.White))
        }
    }
}

/** La barra de proporciones de la mezcla: un tramo por red, del ancho de su peso. */
@Composable
fun MixBar(parts: List<Pair<Color, Int>>, modifier: Modifier = Modifier, height: Dp = 4.dp, gap: Dp = 2.dp, radius: Dp = 2.dp) {
    Row(modifier.fillMaxWidth().height(height), horizontalArrangement = Arrangement.spacedBy(gap)) {
        parts.filter { it.second > 0 }.forEach { (color, weight) ->
            Box(Modifier.weight(weight.toFloat()).fillMaxHeight().clip(RoundedCornerShape(radius)).background(color))
        }
    }
}

fun tabIcon(t: Tab): ImageVector = when (t) {
    Tab.HOME -> Ic.Home
    Tab.NETWORKS -> Ic.Layers
    Tab.VIDEOS -> Ic.Video
    Tab.SEARCH -> Ic.Search
    Tab.ACTIVITY -> Ic.Bell
}

/**
 * Barra flotante de cristal líquido: 52 de alto con botones de 40 y a 12 del borde.
 * La pestaña elegida muestra su palabra; las demás, su ícono. Publicar va aparte, en su esfera.
 */
@Composable
fun Dock(current: Tab?, onSelect: (Tab) -> Unit, activityDot: Boolean, modifier: Modifier = Modifier, onCompose: (() -> Unit)? = null) {
    val buzz = rememberBuzz()
    BoxWithConstraints(modifier) {
        // En celulares angostos los botones se juntan un poco para que quepa todo.
        val side = if (maxWidth < 372.dp) 35.dp else 40.dp
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f, fill = false).height(52.dp).liquidGlass(26.dp).padding(horizontal = 6.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Tab.entries.forEach { t ->
                    DockButton(t, t == current, side, t == Tab.ACTIVITY && activityDot) {
                        if (t != current) buzz.choose()
                        onSelect(t)
                    }
                }
            }
            if (onCompose != null) {
                val src = remember { MutableInteractionSource() }
                Box(
                    Modifier
                        .size(52.dp)
                        .pressBounce(src)
                        .liquidGlass(26.dp)
                        .clip(CircleShape)
                        .clickable(src, LocalIndication.current, onClickLabel = "Publicar", role = Role.Button, onClick = onCompose),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Ic.Plus, "Publicar", tint = Nord.Snow, modifier = Modifier.size(24.dp))
                }
            }
        }
    }
}

@Composable
private fun DockButton(t: Tab, sel: Boolean, side: Dp, dot: Boolean, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val fill by animateColorAsState(if (sel) Nord.Snow else Nord.Snow.copy(alpha = 0f), label = "elegida")
    Box(
        Modifier
            .fillMaxHeight()
            .selectable(selected = sel, interactionSource = src, indication = null, role = Role.Tab, onClick = onClick)
            .semantics { contentDescription = if (dot) "${t.label}, hay cosas nuevas" else t.label },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier
                .pressBounce(src)
                .height(40.dp)
                .widthIn(min = side)
                .clip(RoundedCornerShape(20.dp))
                .drawBehind { drawRect(fill) }
                .animateContentSize(Springs.settle())
                .padding(horizontal = if (sel) 12.dp else 0.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Box {
                Icon(tabIcon(t), null, tint = if (sel) Nord.Bg else Nord.Snow3, modifier = Modifier.size(21.dp))
                if (dot && !sel) Box(Modifier.align(Alignment.TopEnd).size(7.dp).clip(CircleShape).background(Nord.Frost))
            }
            if (sel) {
                // Tamaño fijo: con letra grande la barra no crece más que la pantalla (TalkBack la lee completa).
                val fixed = with(LocalDensity.current) { 13.5.dp.toSp() }
                Text(
                    t.label,
                    style = Ty.label.copy(color = Nord.Bg, fontWeight = FontWeight.SemiBold, fontSize = fixed),
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(start = 6.dp),
                )
            }
        }
    }
}

/** Refrescar halando: en vez de la rueda de Android, los puntos en órbita dentro de una esfera. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Refreshable(
    refreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    top: Dp = 0.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val state = rememberPullToRefreshState()
    val buzz = rememberBuzz()
    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = {
            buzz.limit()
            onRefresh()
        },
        modifier = modifier,
        state = state,
        indicator = {
            val shown by remember { derivedStateOf { state.distanceFraction > 0.01f } }
            if (shown || refreshing) {
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = top + 8.dp)
                        .graphicsLayer {
                            val f = state.distanceFraction.coerceIn(0f, 1.3f)
                            alpha = f.coerceAtMost(1f)
                            translationY = (f - 1f) * 40.dp.toPx()
                            val k = 0.7f + 0.3f * f.coerceAtMost(1f)
                            scaleX = k
                            scaleY = k
                        }
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Nord.Snow),
                    contentAlignment = Alignment.Center,
                ) { OrbitDots(size = 20.dp, color = Nord.Bg, still = if (refreshing) null else state.distanceFraction * 0.6f) }
            }
        },
        content = content,
    )
}

@Composable
fun ToastPill(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier
            .liquidGlass(22.dp, strong = true)
            .heightIn(min = 44.dp)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(Ic.Check, null, tint = Nord.Frost, modifier = Modifier.size(16.dp))
        Text(text, style = Ty.bodySmall.copy(color = Nord.Snow))
    }
}

@Composable
fun PlayBadge(modifier: Modifier = Modifier, size: Dp = 38.dp) {
    Box(modifier.size(size).clip(CircleShape).background(Color(0x99000000)), contentAlignment = Alignment.Center) {
        Icon(Ic.Play, null, tint = Nord.OnMedia, modifier = Modifier.size(size * 0.42f))
    }
}

@Composable
fun DurationLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = Ty.metaSmall.copy(color = Nord.OnMedia, fontWeight = FontWeight.Medium),
        modifier = modifier.clip(RoundedCornerShape(6.dp)).background(Color(0xB3000000)).padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

@Composable
fun LinkText(text: String, icon: ImageVector?, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text(text, style = Ty.label.copy(color = Nord.Frost, fontSize = 13.5.sp))
        if (icon != null) Icon(icon, null, tint = Nord.Frost, modifier = Modifier.size(14.dp))
    }
}

/** Botón principal: 48 de alto, relleno. Uno por pantalla. */
@Composable
fun PrimaryButton(label: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    Box(
        modifier
            .pressBounce(src, 0.96f)
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(if (enabled) Nord.Snow else Nord.Raised)
            .clickable(src, LocalIndication.current, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = Ty.label.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = if (enabled) Nord.Bg else Nord.Muted))
    }
}

@Composable
fun FollowPill(following: Boolean, onClick: () -> Unit, label: String = if (following) "Siguiendo" else "Seguir") {
    val src = remember { MutableInteractionSource() }
    val buzz = rememberBuzz()
    val fill by animateColorAsState(if (following) Nord.Raised else Nord.Snow, label = "seguir")
    Box(
        Modifier.height(48.dp).clickable(src, null, role = Role.Button, onClickLabel = label) {
            buzz.on()
            onClick()
        },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.pressBounce(src).height(32.dp).clip(RoundedCornerShape(16.dp)).drawBehind { drawRect(fill) }.padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(label, style = Ty.label.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (following) Nord.Snow else Nord.Bg), maxLines = 1)
        }
    }
}

fun fmt(n: Int): String = when {
    n >= 1_000_000 -> String.format(Locale.US, "%.1f", n / 1_000_000.0).replace('.', ',').removeSuffix(",0") + " M"
    n >= 100_000 -> "${n / 1000} mil"
    n >= 1_000 -> String.format(Locale.US, "%.1f", n / 1000.0).replace('.', ',').removeSuffix(",0") + " mil"
    else -> n.toString()
}

/** Tiempo relativo corto: «12 min», «3 h», «2 d» o la fecha. */
fun ago(t: Long, now: Long = System.currentTimeMillis()): String {
    val m = ((now - t) / 60_000L).coerceAtLeast(0L)
    return when {
        m < 1 -> "ahora"
        m < 60 -> "$m min"
        m < 60 * 24 -> "${m / 60} h"
        m < 60 * 24 * 7 -> "${m / (60 * 24)} d"
        else -> DateTimeFormatter.ofPattern("d MMM", Spanish).format(Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()))
    }
}
