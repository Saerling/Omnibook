package com.saerling.omnibook.ui.screens

import kotlinx.coroutines.flow.collectLatest
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.input.pointer.pointerInput
import com.saerling.omnibook.ui.components.OrbitDots
import com.saerling.omnibook.ui.components.RollingText
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saerling.omnibook.data.FeedOrder
import com.saerling.omnibook.data.Network
import com.saerling.omnibook.data.Post
import com.saerling.omnibook.ui.ReplyTarget
import com.saerling.omnibook.ui.components.LinkText
import com.saerling.omnibook.ui.components.NetBadge
import com.saerling.omnibook.ui.components.PrimaryButton
import com.saerling.omnibook.ui.theme.Ic
import com.saerling.omnibook.ui.theme.Nord
import com.saerling.omnibook.ui.theme.Ty

fun orderLabel(o: FeedOrder): String = when (o) {
    FeedOrder.CHRONO -> "cronológico"
    FeedOrder.BALANCED -> "equilibrado"
    FeedOrder.SMART -> "lo que más abres"
}

fun replyTarget(p: Post): ReplyTarget = ReplyTarget(p.ref, p.network, p.author.name, p.text, p.url)

/** Chip de fuente: activa o apaga una red en el feed mezclado (se ve de 32 y responde en 48). */
@Composable
fun SourceChip(n: Network, count: Int, on: Boolean, onToggle: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(16.dp)
    Box(
        Modifier
            .height(48.dp)
            .alpha(if (on) 1f else 0.4f)
            .toggleable(value = on, interactionSource = src, indication = null, role = Role.Checkbox, onValueChange = { onToggle() })
            .semantics { contentDescription = "${n.label}, $count sin leer" },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier
                .height(32.dp)
                .clip(shape)
                .background(Nord.Raised.copy(alpha = 0.7f))
                .padding(start = 6.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            NetBadge(n, size = 20.dp, corner = 6.dp)
            RollingText("$count", Ty.meta.copy(color = Nord.Snow3, fontWeight = FontWeight.Medium))
        }
    }
}

/** Chip de filtro de red con nombre (Buscar). */
@Composable
fun NetFilterChip(label: String, net: Network?, selected: Boolean, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(16.dp)
    Box(
        Modifier.height(48.dp).selectable(selected = selected, interactionSource = src, indication = null, role = Role.Tab, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier
                .height(32.dp)
                .clip(shape)
                .background(if (selected) Nord.Snow else Nord.Surface)
                .padding(start = if (net != null) 7.dp else 14.dp, end = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (net != null) NetBadge(net)
            Text(label, style = Ty.label.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (selected) Nord.Bg else Nord.Snow3), maxLines = 1)
        }
    }
}

@Composable
fun InfoBanner(text: String, action: String?, tint: Color = Nord.Frost, onAction: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(tint.copy(alpha = 0.10f))
            .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Ic.Info, null, tint = tint, modifier = Modifier.size(16.dp))
        Text(text, style = Ty.small.copy(color = Nord.Snow3), modifier = Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 8.dp))
        if (action != null) LinkText(action, null, Modifier.padding(end = 10.dp), onAction)
    }
}

@Composable
fun ErrorBanner(n: Network, msg: String, onRetry: () -> Unit) {
    InfoBanner("${n.label}: $msg", "Reintentar", Nord.Yellow, onRetry)
}

@Composable
fun EmptyState(text: String, action: String?, loading: Boolean = false, onAction: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (loading) OrbitDots()
        Text(text, style = Ty.body.copy(color = Nord.Muted, fontSize = 14.sp), textAlign = TextAlign.Center)
        if (action != null) PrimaryButton(action, onClick = onAction)
    }
}

@Composable
fun NordField(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    password: Boolean = false,
    keyboard: KeyboardOptions = KeyboardOptions.Default,
    onDone: (() -> Unit)? = null,
) {
    val shape = RoundedCornerShape(24.dp)
    BasicTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        textStyle = Ty.body.copy(color = Nord.Snow, fontSize = 15.sp),
        cursorBrush = SolidColor(Nord.Frost),
        visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = keyboard,
        keyboardActions = KeyboardActions(onDone = { onDone?.invoke() }, onGo = { onDone?.invoke() }),
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(shape)
            .background(Nord.Bg)
            .border(1.dp, Nord.Line, shape)
            .padding(horizontal = 18.dp)
            .semantics { contentDescription = placeholder },
        decorationBox = { inner ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) Text(placeholder, style = Ty.body.copy(color = Nord.Muted, fontSize = 15.sp), maxLines = 1)
                inner()
            }
        },
    )
}

/**
 * Un panel corto que crece al centro, encima de lo que ya se ve (en vez de otra hoja que sube).
 * Se cierra tocando fuera o con atrás.
 */
@Composable
fun GrowPanel(onDismiss: () -> Unit, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Box(
            Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0x8C000000))
                .clickable(remember { MutableInteractionSource() }, indication = null, onClickLabel = "Cerrar", onClick = onDismiss),
        )
        Column(
            Modifier
                .safeDrawingPadding()
                .padding(16.dp)
                .widthIn(max = 440.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(Nord.Surface)
                .pointerInput(Unit) {}
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

/** Crear un feed mezclado propio a partir de palabras clave. */
@Composable
fun NewFeedDialog(onDismiss: () -> Unit, onCreate: (String, List<String>) -> Unit) {
    var name by remember { mutableStateOf("") }
    var words by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Nord.Surface,
        shape = RoundedCornerShape(28.dp),
        title = { Text("Nuevo feed mezclado", style = Ty.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Junta lo que coincida con tus palabras clave en todas tus redes.", style = Ty.small)
                NordField(name, { name = it }, "Nombre (p. ej. Fotografía)")
                NordField(words, { words = it }, "Palabras clave, separadas por comas")
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onCreate(name, words.split(',').map { it.trim() }.filter { it.isNotEmpty() }) },
                enabled = name.isNotBlank() && words.isNotBlank(),
            ) { Text("Crear", color = Nord.Frost) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar", color = Nord.Snow3) } },
    )
}

/**
 * Avisa cuando la lista se acerca a su final (quedan unas 6 tarjetas): ahí se piden las
 * publicaciones anteriores, como el scroll infinito de cada red.
 */
@androidx.compose.runtime.Composable
fun EndReached(list: androidx.compose.foundation.lazy.LazyListState, key: Any?, onEnd: () -> Unit) {
    val latest = androidx.compose.runtime.rememberUpdatedState(onEnd)
    androidx.compose.runtime.LaunchedEffect(list, key) {
        androidx.compose.runtime.snapshotFlow {
            val info = list.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            info.totalItemsCount > 8 && last >= info.totalItemsCount - 6
        }.collect { near -> if (near) latest.value() }
    }
}

/** Cuando la lista se queda quieta, lo que se ve cuenta como leído (así el número de arriba va bajando). */
@Composable
fun ReadOnScreen(list: androidx.compose.foundation.lazy.LazyListState, enabled: Boolean = true, onRead: (List<String>) -> Unit) {
    val latest = androidx.compose.runtime.rememberUpdatedState(onRead)
    androidx.compose.runtime.LaunchedEffect(list, enabled) {
        if (enabled) androidx.compose.runtime.snapshotFlow {
            if (list.isScrollInProgress) null else list.layoutInfo.visibleItemsInfo.mapNotNull { it.key as? String }.filter { ':' in it }
        }.collectLatest { ids ->
            if (ids.isNullOrEmpty()) return@collectLatest
            kotlinx.coroutines.delay(700)
            latest.value(ids)
        }
    }
}
