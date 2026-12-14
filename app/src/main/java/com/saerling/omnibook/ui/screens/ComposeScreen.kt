package com.saerling.omnibook.ui.screens

import kotlinx.coroutines.launch
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.saerling.omnibook.data.Network
import com.saerling.omnibook.data.bluesky.RichText
import com.saerling.omnibook.ui.Actions
import com.saerling.omnibook.ui.AppState
import com.saerling.omnibook.ui.PublishRequest
import com.saerling.omnibook.ui.ReplyTarget
import com.saerling.omnibook.ui.components.IconBtn
import com.saerling.omnibook.ui.components.InitialAvatar
import com.saerling.omnibook.ui.components.NetBadge
import com.saerling.omnibook.ui.components.NordSwitch
import com.saerling.omnibook.ui.components.SectionTitle
import com.saerling.omnibook.ui.components.Spanish
import com.saerling.omnibook.ui.isConnected
import com.saerling.omnibook.ui.components.LinkText
import com.saerling.omnibook.ui.web.LocalWebViews
import com.saerling.omnibook.ui.web.WebPane
import com.saerling.omnibook.ui.theme.Ic
import com.saerling.omnibook.ui.theme.Nord
import com.saerling.omnibook.ui.theme.Ty
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/** La próxima vez que el reloj marque hh:mm (hoy si todavía no pasa; si no, mañana). */
fun nextTime(hour: Int, minute: Int, now: Long = System.currentTimeMillis()): Long {
    val zone = ZoneId.systemDefault()
    val n = Instant.ofEpochMilli(now).atZone(zone)
    var t: ZonedDateTime = n.withHour(hour).withMinute(minute).withSecond(0).withNano(0)
    if (!t.isAfter(n.plusMinutes(1))) t = t.plusDays(1)
    return t.toInstant().toEpochMilli()
}

/** «hoy · 8:00 p. m.», «mañana · 8:00 a. m.» o «vie 12 · 9:30 a. m.». */
fun formatWhen(t: Long, now: Long = System.currentTimeMillis(), short: Boolean = false): String {
    val zone = ZoneId.systemDefault()
    val d = Instant.ofEpochMilli(t).atZone(zone)
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    val day = when (d.toLocalDate()) {
        today -> "hoy"
        today.plusDays(1) -> "mañana"
        else -> DateTimeFormatter.ofPattern("EEE d", Spanish).format(d)
    }
    return if (short) "$day ${DateTimeFormatter.ofPattern("H:mm").format(d)}" else "$day · ${DateTimeFormatter.ofPattern("h:mm a", Spanish).format(d)}"
}

private data class Limit(val n: Network, val pct: Float, val color: Color, val textColor: Color, val label: String)

/** Publicar: un texto para varias redes a la vez, con el límite de cada una a la vista. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComposeScreen(
    state: AppState,
    actions: Actions,
    initialText: String,
    reply: ReplyTarget?,
    onClose: () -> Unit,
    onSeeFeed: () -> Unit,
) {
    // Bluesky publica directo (si está conectada); Threads y X abren su editor con el texto puesto.
    val choices: List<Network> = if (reply != null) {
        listOf(reply.network)
    } else {
        buildList {
            if (state.isConnected(Network.BLUESKY)) add(Network.BLUESKY)
            add(Network.THREADS)
            add(Network.X)
        }
    }
    // El cursor arranca al final (importa cuando el texto llega desde «Compartir»).
    var draft by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(initialText, TextRange(initialText.length)))
    }
    val text = draft.text
    var images by rememberSaveable { mutableStateOf(listOf<String>()) }
    // Por defecto, lo que se publica directo; Threads y X se suman tocándolas.
    var targets by rememberSaveable { mutableStateOf(choices.filter { it.isApi }.ifEmpty { choices.take(1) }.map { it.mono }) }
    var webStep by remember { mutableStateOf<Network?>(null) }
    var webDone by remember { mutableStateOf(setOf<Network>()) }
    var scheduleAt by rememberSaveable { mutableStateOf<Long?>(null) }
    var picking by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    val focus = remember { FocusRequester() }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(4)) { uris ->
        if (uris.isNotEmpty()) {
            images = (images + uris.map { it.toString() }).distinct().take(4)
            result = null
        }
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    val on = choices.filter { it.mono in targets }
    val apiTargets = on.filter { it.isApi }
    val webTargets = on.filter { it.isWeb }
    val len = remember(text) { RichText.graphemes(text.trim()) }
    val limits = remember(text, on) {
        on.map { n ->
            val over = len > n.charLimit
            val warn = !over && len >= n.charLimit * 0.9f
            val color = when {
                over -> Nord.Rose
                warn -> Nord.Yellow
                else -> Nord.Frost
            }
            Limit(
                n,
                (len.toFloat() / n.charLimit).coerceIn(0f, 1f),
                color,
                if (over || warn) color else Nord.Muted,
                when {
                    !over -> "$len/${n.charLimit}"
                    n.isApi -> "hilo de ${RichText.threadSize(text, n.charLimit)}"
                    else -> "pasa el límite"
                },
            )
        }
    }
    val cannot = on.isEmpty() || text.isBlank() && (images.isEmpty() || webTargets.isNotEmpty()) || busy || result != null
    val pubLabel = when {
        busy -> "Enviando…"
        scheduleAt != null -> "Programar"
        else -> "Publicar"
    }
    val acc = state.account
    val meName = acc?.displayName ?: "Tú"
    val meInitial = (acc?.displayName ?: acc?.handle ?: "Tú").take(1).uppercase()
    val bottomInsets = WindowInsets.ime.union(WindowInsets.navigationBars).only(WindowInsetsSides.Bottom)

    fun publish() {
        if (cannot) return
        webDone = emptySet()
        if (apiTargets.isEmpty()) {
            // Solo Threads o X: se abre de una su editor con el texto.
            result = "Termina en el editor de " + webTargets.joinToString(" y ") { it.label }
            webStep = webTargets.firstOrNull()
            return
        }
        busy = true
        actions.publish(PublishRequest(text.trim(), images.map { Uri.parse(it) }, apiTargets, scheduleAt, reply)) { msg ->
            busy = false
            result = msg
        }
    }

    Box(Modifier.fillMaxSize().background(Nord.Bg)) {
        val sheet = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(top = 14.dp)
                .clip(sheet)
                .background(Nord.Bg)
                .border(1.dp, Nord.Hairline, sheet)
                .windowInsetsPadding(bottomInsets),
        ) {
            Box(
                Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp).size(36.dp, 4.dp).clip(RoundedCornerShape(2.dp)).background(Nord.Slate),
            )
            Row(
                Modifier.fillMaxWidth().padding(start = 6.dp, end = 8.dp, top = 2.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.height(44.dp).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = onClose).padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Cancelar", style = Ty.label.copy(fontSize = 14.sp, color = Nord.Snow3))
                }
                Text(
                    if (reply?.quote == true) "Citar" else if (reply != null) "Responder" else "Nueva publicación",
                    style = Ty.title.copy(fontSize = 16.sp),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    Modifier.height(44.dp).clickable(enabled = !cannot, role = Role.Button, onClick = { publish() }),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        pubLabel,
                        style = Ty.label.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (cannot) Nord.Muted else Nord.Ink),
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (cannot) Nord.Raised else Nord.Frost)
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }

            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 110.dp),
            ) {
                if (reply != null) {
                    Column(
                        Modifier.padding(top = 6.dp, bottom = 4.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Nord.Surface).padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Ic.Reply, null, tint = Nord.Frost, modifier = Modifier.size(14.dp))
                            Text(if (reply.quote) "Citando a ${reply.who}" else "Respondiendo a ${reply.who}", style = Ty.label.copy(fontSize = 12.5.sp), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                            NetBadge(reply.network)
                        }
                        if (reply.text.isNotBlank()) {
                            Text(reply.text, style = Ty.bodySmall.copy(color = Nord.Muted), maxLines = 3, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    InitialAvatar(meInitial, 0xFF4C566A, acc?.avatar, 40.dp)
                    Column(Modifier.weight(1f)) {
                        Text(
                            "$meName · ${on.size} ${if (on.size == 1) "red" else "redes"}",
                            style = Ty.name.copy(fontSize = 13.5.sp),
                            maxLines = 1,
                        )
                        BasicTextField(
                            value = draft,
                            onValueChange = {
                                if (it.text != draft.text) result = null
                                draft = it
                            },
                            textStyle = Ty.body.copy(color = Nord.Snow, fontSize = 16.sp, lineHeight = 24.sp),
                            cursorBrush = SolidColor(Nord.Frost),
                            modifier = Modifier
                                .padding(top = 4.dp)
                                .fillMaxWidth()
                                .heightIn(min = 104.dp)
                                .focusRequester(focus)
                                .semantics { contentDescription = "Texto de la publicación" },
                            decorationBox = { inner ->
                                Box {
                                    if (text.isEmpty()) {
                                        Text(
                                            if (reply?.quote == true) "Añade tu comentario…" else if (reply != null) "Escribe tu respuesta…" else "¿Qué quieres compartir?",
                                            style = Ty.body.copy(color = Nord.Muted, fontSize = 16.sp, lineHeight = 24.sp),
                                        )
                                    }
                                    inner()
                                }
                            },
                        )
                    }
                }

                if (images.isNotEmpty()) {
                    Row(
                        Modifier.padding(start = 52.dp, top = 4.dp).horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        images.forEach { u ->
                            Box(Modifier.size(if (images.size == 1) 150.dp else 110.dp, 110.dp).clip(RoundedCornerShape(14.dp)).background(Nord.Surface)) {
                                AsyncImage(model = Uri.parse(u), contentDescription = "Imagen adjunta", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                Box(
                                    Modifier
                                        .align(Alignment.TopEnd)
                                        .size(44.dp)
                                        .clickable(role = Role.Button, onClickLabel = "Quitar imagen") {
                                            images = images - u
                                            result = null
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Box(Modifier.size(24.dp).clip(CircleShape).background(Color(0xD92E3440)), contentAlignment = Alignment.Center) {
                                        Icon(Ic.Close, null, tint = Nord.OnMedia, modifier = Modifier.size(12.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    Modifier.padding(start = 42.dp, top = 4.dp).fillMaxWidth().bottomLine(Nord.Line).padding(bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val canAdd = images.size < 4
                    IconBtn(
                        Ic.Image,
                        "Agregar imágenes",
                        { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        tint = if (canAdd) Nord.Frost else Nord.Dim,
                        enabled = canAdd,
                    )
                    Text(
                        if (images.isEmpty()) "hasta 4 imágenes" else "${images.size}/4 imágenes",
                        style = Ty.meta,
                        modifier = Modifier.padding(start = 2.dp),
                    )
                    Spacer(Modifier.weight(1f))
                    // Traduce lo escrito: al inglés si está en español, al español si está en otro idioma.
                    val tscope = androidx.compose.runtime.rememberCoroutineScope()
                    var translating by remember { mutableStateOf(false) }
                    Box(
                        Modifier.height(44.dp).clip(RoundedCornerShape(12.dp)).clickable(enabled = draft.text.isNotBlank() && !translating, role = androidx.compose.ui.semantics.Role.Button) {
                            translating = true
                            tscope.launch {
                                val src = com.saerling.omnibook.data.Translate.detect(draft.text) ?: "es"
                                runCatching {
                                    if (src == "es") com.saerling.omnibook.data.Translate.translateTo(draft.text, "es", "en")
                                    else com.saerling.omnibook.data.Translate.translate(draft.text, src)
                                }.onSuccess { draft = TextFieldValue(it, TextRange(it.length)) }
                                    .onFailure { actions.toast("No se pudo traducir.") }
                                translating = false
                            }
                        }.padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text(if (translating) "Traduciendo…" else "Traducir", style = Ty.label.copy(color = Nord.Frost)) }
                    Text("$len car.", style = Ty.meta.copy(fontWeight = FontWeight.Medium))
                }

                SectionTitle(if (reply?.quote == true) "Citar en" else if (reply != null) "Responder en" else "Publicar en", Modifier.padding(start = 2.dp, top = 16.dp, bottom = 8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    choices.chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { n ->
                                val enabled = reply == null
                                val hint = when {
                                    n == Network.YOUTUBE -> "comentario"
                                    n.isApi -> "${n.charLimit} · directo"
                                    else -> "${n.charLimit} · su editor"
                                }
                                TargetTile(n, n in on, enabled || n in on, hint, Modifier.weight(1f)) {
                                    if (enabled) {
                                        targets = if (n.mono in targets) targets - n.mono else targets + n.mono
                                        result = null
                                    }
                                }
                            }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }

                if (limits.isNotEmpty()) {
                    SectionTitle("Límite por red", Modifier.padding(start = 2.dp, top = 18.dp, bottom = 4.dp))
                    limits.forEach { l -> LimitRow(l) }
                }

                if (webTargets.isNotEmpty()) {
                    Row(
                        Modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Nord.Frost.copy(alpha = 0.08f)).padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Ic.Info, null, tint = Nord.Frost, modifier = Modifier.padding(top = 1.dp).size(15.dp))
                        Text(
                            webTargets.joinToString(" y ") { it.label } +
                                " no dejan publicar desde otras apps: al tocar Publicar se abre su editor con tu texto y ahí confirmas." +
                                (if (images.isNotEmpty()) " Las fotos se agregan allá." else "") +
                                (if (scheduleAt != null) " Programar solo aplica a Bluesky." else ""),
                            style = Ty.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp, color = Nord.Snow3),
                        )
                    }
                }

                val at = scheduleAt
                if (apiTargets.any { it == Network.BLUESKY }) Row(
                    Modifier
                        .padding(top = 16.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Nord.Surface)
                        .clickable(enabled = at != null, onClickLabel = "Cambiar la hora") { picking = true }
                        .padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Programar", style = Ty.name)
                        Text(if (at != null) formatWhen(at) else "se publica ahora", style = Ty.meta)
                    }
                    NordSwitch(
                        at != null,
                        { v ->
                            if (v) {
                                picking = true
                            } else {
                                scheduleAt = null
                            }
                        },
                        "Programar publicación",
                    )
                }

                SectionTitle("Así se verá en tu feed", Modifier.padding(start = 2.dp, top = 18.dp, bottom = 8.dp))
                Preview(meName, meInitial, acc?.avatar, text, images.firstOrNull(), on, if (at != null) formatWhen(at, short = true) else "ahora")
            }
        }

        val msg = result
        if (msg != null) {
            Row(
                Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(bottomInsets)
                    .padding(start = 16.dp, end = 16.dp, bottom = 28.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Nord.Surface)
                    .border(1.dp, Nord.Frost.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                    .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Ic.Check, null, tint = Nord.Frost, modifier = Modifier.size(16.dp))
                Column(Modifier.weight(1f).padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(msg, style = Ty.bodySmall.copy(color = Nord.Snow))
                    val pending = webTargets.filter { it !in webDone }
                    if (pending.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            pending.forEach { n -> LinkText("Seguir en ${n.label}", Ic.ArrowRight) { webStep = n } }
                        }
                    }
                }
                if (apiTargets.isNotEmpty()) {
                    Box(
                        Modifier.height(44.dp).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = onSeeFeed).padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Ver feed", style = Ty.label.copy(color = Nord.Frost, fontWeight = FontWeight.SemiBold))
                    }
                }
            }
        }

        // El editor oficial de Threads o X, con tu texto, encima de la hoja.
        val step = webStep
        if (step != null) {
            val web = LocalWebViews.current
            LaunchedEffect(step) { step.composeUrl(text.trim())?.let { web?.load(step, it) } }
            BackHandler { webStep = null }
            Column(Modifier.fillMaxSize().background(Nord.Bg).statusBarsPadding().windowInsetsPadding(bottomInsets)) {
                Row(
                    Modifier.fillMaxWidth().height(52.dp).padding(start = 14.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    NetBadge(step, size = 22.dp, corner = 6.dp)
                    Text("Publicar en ${step.label}", style = Ty.title.copy(fontSize = 16.sp), modifier = Modifier.weight(1f))
                    Box(
                        Modifier.height(44.dp).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button) {
                            val done = webDone + step
                            webDone = done
                            // Si también elegiste la otra red, sigue su editor.
                            webStep = webTargets.firstOrNull { it !in done }
                        }.padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Listo", style = Ty.label.copy(color = Nord.Frost, fontWeight = FontWeight.SemiBold))
                    }
                }
                WebPane(step, Modifier.weight(1f).fillMaxWidth())
            }
        }
    }

    if (picking) {
        val start = scheduleAt ?: nextTime(8, 0)
        val z = Instant.ofEpochMilli(start).atZone(ZoneId.systemDefault())
        val tp = rememberTimePickerState(initialHour = z.hour, initialMinute = z.minute, is24Hour = false)
        AlertDialog(
            onDismissRequest = { picking = false },
            containerColor = Nord.Surface,
            title = { Text("¿A qué hora se publica?", style = Ty.title) },
            text = { TimePicker(state = tp) },
            confirmButton = {
                TextButton(onClick = {
                    scheduleAt = nextTime(tp.hour, tp.minute)
                    result = null
                    picking = false
                }) { Text("Programar", color = Nord.Frost) }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text("Cancelar", color = Nord.Snow3) } },
        )
    }
}

@Composable
private fun TargetTile(n: Network, on: Boolean, enabled: Boolean, hint: String, modifier: Modifier, onToggle: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier
            .alpha(if (enabled) 1f else 0.45f)
            .clip(shape)
            .background(if (on) Nord.Frost.copy(alpha = 0.12f) else Nord.Surface)
            .border(1.5.dp, if (on) Nord.Frost else Nord.Hairline, shape)
            .toggleable(value = on, enabled = enabled, role = Role.Checkbox, onValueChange = { onToggle() })
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(Modifier.fillMaxWidth().height(20.dp), verticalAlignment = Alignment.CenterVertically) {
            NetBadge(n, size = 20.dp, corner = 6.dp)
            Spacer(Modifier.weight(1f))
            if (on) Icon(Ic.Check, null, tint = Nord.Frost, modifier = Modifier.size(16.dp))
        }
        Text(n.label, style = Ty.name.copy(fontSize = 12.5.sp, lineHeight = 15.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(hint, style = Ty.metaSmall.copy(fontSize = 10.sp, lineHeight = 12.sp), maxLines = 1)
    }
}

@Composable
private fun LimitRow(l: Limit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 34.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        NetBadge(l.n)
        Text(l.n.label, style = Ty.label, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(70.dp))
        Box(Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Nord.Raised)) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(l.pct).clip(RoundedCornerShape(2.dp)).background(l.color))
        }
        Text(
            l.label,
            style = Ty.meta.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium, color = l.textColor),
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier = Modifier.width(72.dp),
        )
    }
}

@Composable
private fun Preview(name: String, initial: String, avatar: String?, text: String, image: String?, nets: List<Network>, whenLabel: String) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(Nord.Surface).border(1.dp, Nord.Hairline, shape).padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            InitialAvatar(initial, 0xFF4C566A, avatar, 32.dp)
            Column {
                Text(name, style = Ty.name.copy(fontSize = 13.5.sp, lineHeight = 17.sp))
                Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("$whenLabel · unido", style = Ty.meta)
                    nets.forEach { NetBadge(it, size = 16.dp, corner = 4.dp, fontSize = 8.sp) }
                }
            }
        }
        Text(
            text.ifBlank { "Tu publicación aparecerá aquí." },
            style = Ty.body.copy(fontSize = 14.sp, lineHeight = 20.sp, color = if (text.isBlank()) Nord.Muted else Nord.Snow2),
            modifier = Modifier.padding(top = 8.dp),
        )
        if (image != null) {
            AsyncImage(
                model = Uri.parse(image),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.padding(top = 10.dp).fillMaxWidth().height(170.dp).clip(RoundedCornerShape(12.dp)),
            )
        }
    }
}
