package com.saerling.omnibook.ui.components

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
import com.saerling.omnibook.ui.theme.InterFamily
import com.saerling.omnibook.ui.theme.MonoFamily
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
            style = TextStyle(fontFamily = MonoFamily, fontWeight = FontWeight.Bold, fontSize = fontSize, lineHeight = fontSize, color = n.onTint),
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
            style = TextStyle(fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = (size.value * 0.39f).sp, color = Nord.Snow),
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
    Box(
        modifier.size(44.dp).clip(CircleShape).clickable(enabled = enabled, onClickLabel = description, role = Role.Button, onClick = onClick),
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

/** Pestaña en forma de píldora; el área táctil mide 44 dp aunque la píldora sea más baja. */
@Composable
fun PillButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: ImageVector? = null,
    dashed: Boolean = false,
) {
    val src = remember { MutableInteractionSource() }
    Box(
        modifier.height(44.dp).selectable(selected = selected, interactionSource = src, indication = null, role = Role.Tab, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        val shape = RoundedCornerShape(16.dp)
        val bg = when {
            selected -> Nord.Snow
            dashed -> Color.Transparent
            else -> Nord.Raised.copy(alpha = 0.7f)
        }
        Row(
            Modifier
                .clip(shape)
                .background(bg)
                .then(if (dashed) Modifier.dashedBorder(Nord.Dim, 16.dp) else Modifier)
                .padding(horizontal = if (dashed) 12.dp else 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (leading != null) Icon(leading, null, tint = if (selected) Nord.Bg else Nord.Muted, modifier = Modifier.size(14.dp))
            Text(
                label,
                style = Ty.label.copy(
                    color = when {
                        selected -> Nord.Bg
                        dashed -> Nord.Muted
                        else -> Nord.Snow3
                    },
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                ),
                maxLines = 1,
            )
        }
    }
}

/** Pestaña subrayada (los feeds de cada red, los tipos de resultado). */
@Composable
fun UnderlineTab(label: String, selected: Boolean, onClick: () -> Unit, count: String? = null) {
    Row(
        Modifier
            .height(44.dp)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .drawBehind {
                if (selected) {
                    drawRect(
                        Nord.Frost,
                        topLeft = androidx.compose.ui.geometry.Offset(0f, size.height - 2.dp.toPx()),
                        size = androidx.compose.ui.geometry.Size(size.width, 2.dp.toPx()),
                    )
                }
            }
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text(
            label,
            style = Ty.label.copy(
                fontSize = 13.5.sp,
                color = if (selected) Nord.Snow else Nord.Muted,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            maxLines = 1,
        )
        if (count != null) Text(count, style = Ty.meta.copy(fontWeight = FontWeight.Medium))
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = Ty.section, modifier = modifier)
}

/** Interruptor estilo Nord (riel de 44 × 26) con área táctil de 56 × 44. */
@Composable
fun NordSwitch(
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    description: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val x by animateDpAsState(if (checked) 21.dp else 3.dp, label = "pulgar")
    val track by animateColorAsState(if (checked) Nord.Frost else Nord.Slate, label = "riel")
    val src = remember { MutableInteractionSource() }
    Box(
        modifier
            .size(56.dp, 44.dp)
            .toggleable(value = checked, interactionSource = src, indication = null, enabled = enabled, role = Role.Switch, onValueChange = onChange)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(44.dp, 26.dp).clip(RoundedCornerShape(13.dp)).background(track)) {
            Box(Modifier.offset(x = x, y = 3.dp).size(20.dp).clip(CircleShape).background(Nord.Snow))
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

/** Dock flotante de cristal líquido: la pestaña activa queda en una burbuja más clara con un punto arcilla. */
@Composable
fun Dock(current: Tab?, onSelect: (Tab) -> Unit, activityDot: Boolean, modifier: Modifier = Modifier, onCompose: (() -> Unit)? = null) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.liquidGlass(32.dp).padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Tab.entries.forEach { t ->
                val sel = t == current
                val bubble by animateColorAsState(if (sel) Nord.GlassSelected else Color.Transparent, label = "burbuja")
                Box(
                    Modifier
                        .size(52.dp, 52.dp)
                        .clip(RoundedCornerShape(26.dp))
                        .background(bubble)
                        .selectable(selected = sel, role = Role.Tab, onClick = { onSelect(t) })
                        .semantics { contentDescription = t.label },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(tabIcon(t), null, tint = if (sel) Nord.Snow else Nord.Muted, modifier = Modifier.size(23.dp))
                    if (sel) {
                        Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 5.dp).size(4.dp).clip(CircleShape).background(Nord.Frost))
                    }
                    if (t == Tab.ACTIVITY && activityDot) {
                        Box(Modifier.align(Alignment.TopEnd).padding(top = 12.dp, end = 13.dp).size(7.dp).clip(CircleShape).background(Nord.Orange))
                    }
                }
            }
        }
        if (onCompose != null) {
            Box(
                Modifier
                    .size(64.dp)
                    .liquidGlass(32.dp)
                    .clip(CircleShape)
                    .clickable(onClickLabel = "Publicar", role = Role.Button, onClick = onCompose),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Ic.Plus, "Publicar", tint = Nord.Snow, modifier = Modifier.size(26.dp))
            }
        }
    }
}

@Composable
fun ToastPill(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier
            .liquidGlass(22.dp, strong = true)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(Ic.Check, null, tint = Nord.Frost, modifier = Modifier.size(16.dp))
        Text(text, style = Ty.bodySmall.copy(color = Nord.Snow))
    }
}

@Composable
fun PlayBadge(modifier: Modifier = Modifier, size: Dp = 38.dp) {
    Box(modifier.size(size).clip(CircleShape).background(Color(0xB82E3440)), contentAlignment = Alignment.Center) {
        Icon(Ic.Play, null, tint = Nord.OnMedia, modifier = Modifier.size(size * 0.42f))
    }
}

@Composable
fun DurationLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = Ty.metaSmall.copy(color = Nord.OnMedia, fontWeight = FontWeight.Medium),
        modifier = modifier.clip(RoundedCornerShape(6.dp)).background(Color(0xD92E3440)).padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

@Composable
fun LinkText(text: String, icon: ImageVector?, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier.heightIn(min = 44.dp).clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text(text, style = Ty.label.copy(color = Nord.Frost, fontSize = 12.5.sp))
        if (icon != null) Icon(icon, null, tint = Nord.Frost, modifier = Modifier.size(14.dp))
    }
}

@Composable
fun PrimaryButton(label: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (enabled) Nord.Frost else Nord.Raised)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = Ty.label.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (enabled) Nord.Ink else Nord.Muted))
    }
}

@Composable
fun FollowPill(following: Boolean, onClick: () -> Unit, label: String = if (following) "Siguiendo" else "Seguir") {
    val shape = RoundedCornerShape(14.dp)
    Box(Modifier.height(44.dp).clickable(role = Role.Button, onClickLabel = label, onClick = onClick), contentAlignment = Alignment.Center) {
        Text(
            label,
            style = Ty.label.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (following) Nord.Snow else Nord.Bg),
            maxLines = 1,
            modifier = Modifier
                .clip(shape)
                .background(if (following) Color.Transparent else Nord.Snow)
                .border(1.dp, if (following) Nord.Dim else Nord.Snow, shape)
                .padding(horizontal = 12.dp, vertical = 6.dp),
        )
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
