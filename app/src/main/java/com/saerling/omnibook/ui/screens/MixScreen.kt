package com.saerling.omnibook.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saerling.omnibook.BuildConfig
import com.saerling.omnibook.data.FeedOrder
import com.saerling.omnibook.data.MixSettings
import com.saerling.omnibook.data.Network
import com.saerling.omnibook.data.Updater
import com.saerling.omnibook.ui.Actions
import com.saerling.omnibook.ui.AppState
import com.saerling.omnibook.ui.Pref
import com.saerling.omnibook.ui.components.IconBtn
import com.saerling.omnibook.ui.components.InitialAvatar
import com.saerling.omnibook.ui.components.LinkText
import com.saerling.omnibook.ui.components.MixBar
import com.saerling.omnibook.ui.components.NetBadge
import com.saerling.omnibook.ui.components.NordSwitch
import com.saerling.omnibook.ui.components.PrimaryButton
import com.saerling.omnibook.ui.components.ScreenHeader
import com.saerling.omnibook.ui.components.SectionTitle
import com.saerling.omnibook.ui.components.TitleText
import com.saerling.omnibook.ui.components.dashedBorder
import com.saerling.omnibook.ui.components.tint
import com.saerling.omnibook.ui.web.LocalWebViews
import com.saerling.omnibook.ui.theme.Ic
import com.saerling.omnibook.ui.theme.Nord
import com.saerling.omnibook.ui.theme.Ty
import com.saerling.omnibook.ui.visible
import kotlin.math.roundToInt

private val Orders = listOf(
    Triple(FeedOrder.CHRONO, "Cronológico", "Lo más nuevo primero, sin algoritmo."),
    Triple(FeedOrder.BALANCED, "Equilibrado", "Intercala las redes respetando tus porcentajes."),
    Triple(FeedOrder.SMART, "Lo que más abres", "Se calcula en tu celular; nada sale del dispositivo."),
)

private fun prefValue(s: MixSettings, p: Pref): Boolean = when (p) {
    Pref.DEDUPE -> s.dedupe
    Pref.HIDE_REPOSTS -> s.hideReposts
    Pref.BLUR -> s.blurSensitive
}

private val Prefs = listOf(
    Triple(Pref.DEDUPE, "Unir publicaciones repetidas", "Si alguien publica lo mismo en varias redes, lo ves una vez."),
    Triple(Pref.HIDE_REPOSTS, "Ocultar republicaciones", "Solo publicaciones originales de quienes sigues."),
    Triple(Pref.BLUR, "Desenfocar contenido sensible", "Usa las etiquetas de Bluesky; tocas para ver."),
)

private val MoreNetworks = listOf("Mastodon", "Reddit", "Tumblr", "Pinterest", "LinkedIn")

private fun Modifier.card(): Modifier {
    val shape = RoundedCornerShape(18.dp)
    return this.fillMaxWidth().clip(shape).background(Nord.Surface).border(1.dp, Nord.Hairline, shape)
}

/** Mezcla: tus cuentas, cuánto pesa cada red en «Todo», el orden, los filtros y las sesiones web. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MixScreen(
    state: AppState,
    actions: Actions,
    onBack: () -> Unit,
    onConnect: () -> Unit,
    onOpenWeb: (Network) -> Unit = {},
) {
    val web = LocalWebViews.current
    var sessionsTick by remember { mutableStateOf(0) }
    val s = state.settings
    val visible = state.visible()
    var creating by remember { mutableStateOf(false) }
    var unavailable by remember { mutableStateOf<String?>(null) }
    // Mientras arrastras un deslizador, los porcentajes se recalculan en vivo; se guarda al soltar.
    var live by remember { mutableStateOf(mapOf<Network, Int>()) }
    val weights = s.weights + live
    val active = visible.filter { it in s.enabled }
    val sum = active.sumOf { weights[it] ?: 0 }
    fun pct(n: Network): Int = if (n in s.enabled && sum > 0) ((weights[n] ?: 0) * 100f / sum).roundToInt() else 0
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(Modifier.fillMaxSize().background(Nord.Bg)) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(subtitle = "cómo se arma tu feed «Todo»", title = { TitleText("Mezcla") }, onBack = onBack)
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 128.dp + navBottom),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Resumen: de cada 100 publicaciones, cuántas son de cada red.
                Column(Modifier.card().padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("De cada 100 publicaciones", style = Ty.name, modifier = Modifier.weight(1f))
                        Text("${active.size}/${visible.size} redes", style = Ty.meta)
                    }
                    MixBar(
                        active.map { it.tint to (weights[it] ?: 0) },
                        Modifier.padding(top = 12.dp),
                        height = 12.dp,
                        gap = 3.dp,
                        radius = 4.dp,
                    )
                    Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        visible.chunked(3).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                row.forEach { n ->
                                    val on = n in s.enabled
                                    Row(
                                        Modifier.weight(1f).alpha(if (on) 1f else 0.5f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        NetBadge(n, size = 16.dp, corner = 4.dp, fontSize = 8.sp)
                                        Text(
                                            n.label,
                                            style = Ty.small.copy(fontSize = 11.5.sp, lineHeight = 15.sp, color = Nord.Snow3),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Text(if (on) "${pct(n)}%" else "—", style = Ty.meta.copy(color = Nord.Snow, fontWeight = FontWeight.Medium))
                                    }
                                }
                                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }

                SectionTitle("Cuentas", Modifier.padding(start = 2.dp, top = 8.dp))
                AccountCard(state, onConnect = onConnect, onLogout = { actions.logout() })
                YouTubeCard(state, onConnect = { actions.connectYouTube() }, onDisconnect = { actions.disconnectYouTube() }, onKey = { actions.useYouTubeKey(it) })

                SectionTitle("Redes en la mezcla", Modifier.padding(start = 2.dp, top = 8.dp))
                if (visible.isEmpty()) {
                    Text("Conecta Bluesky o YouTube para armar tu mezcla.", style = Ty.small)
                }
                visible.forEach { n ->
                    NetworkRow(
                        n,
                        on = n in s.enabled,
                        weight = weights[n] ?: 0,
                        pct = pct(n),
                        status = when (n) {
                            Network.BLUESKY -> "conectada · @${state.account?.handle ?: ""}"
                            Network.YOUTUBE -> "conectado · ${state.youtube?.title ?: ""}"
                            Network.TIKTOK -> if (web?.hasSession(n) == true) "con tu sesión" else "sin sesión · Para ti público"
                            else -> "con tu sesión web"
                        },
                        onToggle = { actions.setEnabled(n, it) },
                        onDrag = { live = live + (n to it) },
                        onDrop = {
                            val v = live[n]
                            if (v != null) actions.setWeight(n, v)
                            live = live - n
                        },
                    )
                }

                SectionTitle("Apariencia", Modifier.padding(start = 2.dp, top = 8.dp))
                Column(Modifier.card().padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Tema", style = Ty.name)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        com.saerling.omnibook.data.ThemeMode.entries.forEach { m ->
                            com.saerling.omnibook.ui.components.PillButton(m.label, s.theme == m, { actions.setTheme(m) })
                        }
                    }
                    Text("Cristal líquido", style = Ty.name, modifier = Modifier.padding(top = 8.dp))
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        com.saerling.omnibook.data.GlassLevel.entries.forEach { g ->
                            com.saerling.omnibook.ui.components.PillButton(g.label, s.glass == g, { actions.setGlass(g) })
                        }
                    }
                    Text("Las barras flotantes desenfocan y doblan lo que hay detrás. El desenfoque necesita Android 12 y la lente, Android 13.", style = Ty.small)
                }

                SectionTitle("Orden", Modifier.padding(start = 2.dp, top = 8.dp))
                Column(Modifier.card()) {
                    Orders.forEach { (o, title, desc) ->
                        val sel = s.order == o
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 60.dp)
                                .selectable(selected = sel, role = Role.RadioButton, onClick = { actions.setOrder(o) })
                                .bottomLine()
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(Modifier.size(20.dp).border(2.dp, if (sel) Nord.Frost else Nord.Dim, CircleShape), contentAlignment = Alignment.Center) {
                                if (sel) Box(Modifier.size(10.dp).clip(CircleShape).background(Nord.Frost))
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(title, style = Ty.name)
                                Text(desc, style = Ty.small)
                            }
                        }
                    }
                }

                SectionTitle("Filtros", Modifier.padding(start = 2.dp, top = 8.dp))
                Column(Modifier.card()) {
                    Prefs.forEach { (p, title, desc) ->
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 60.dp).bottomLine().padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(title, style = Ty.name)
                                Text(desc, style = Ty.small)
                            }
                            NordSwitch(prefValue(s, p), { actions.setPref(p, it) }, title)
                        }
                    }
                }

                SectionTitle("Feeds mezclados", Modifier.padding(start = 2.dp, top = 8.dp))
                Column(Modifier.card()) {
                    s.customFeeds.forEach { f ->
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 56.dp).bottomLine().padding(start = 14.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f).padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(f.name, style = Ty.name)
                                Text(f.keywords.joinToString(" · "), style = Ty.meta, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            IconBtn(Ic.Trash, "Borrar el feed ${f.name}", { actions.removeCustomFeed(f.id) }, tint = Nord.Muted, iconSize = 18.dp)
                        }
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clickable(role = Role.Button) { creating = true }
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Ic.Plus, null, tint = Nord.Frost, modifier = Modifier.size(16.dp))
                        Text("Nuevo feed con palabras clave", style = Ty.label.copy(color = Nord.Frost, fontWeight = FontWeight.SemiBold))
                    }
                }

                SectionTitle("En su web, con tu sesión", Modifier.padding(start = 2.dp, top = 8.dp))
                Column(Modifier.card()) {
                    Network.webs.forEach { n ->
                        val session = remember(sessionsTick, web) { web?.hasSession(n) == true }
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 60.dp).bottomLine().padding(start = 14.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            NetBadge(n, size = 26.dp, corner = 8.dp, fontSize = 10.sp)
                            Column(Modifier.weight(1f).padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(n.label, style = Ty.name)
                                Text(
                                    n.domain + (if (session) " · sesión iniciada" else "") + (if (n in s.desktopWeb) " · escritorio" else ""),
                                    style = Ty.meta,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (session) {
                                SmallTextButton("Salir") {
                                    web?.clearSession(n)
                                    sessionsTick++
                                    actions.toast("Sesión de ${n.label} cerrada en Omnibook")
                                }
                            }
                            SmallTextButton("Abrir") { onOpenWeb(n) }
                        }
                    }
                    Text(
                        "Google no permite iniciar sesión dentro de otras apps: entra con tu usuario y contraseña de cada red. " +
                            "Las sesiones se guardan solo en este teléfono.",
                        style = Ty.small.copy(fontSize = 12.5.sp, lineHeight = 17.sp),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }

                SectionTitle("Actualizaciones", Modifier.padding(start = 2.dp, top = 8.dp))
                UpdateCard(state, actions)

                SectionTitle("Añadir otra red", Modifier.padding(start = 2.dp, top = 8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MoreNetworks.forEach { name ->
                        Box(
                            Modifier.height(44.dp).clickable(role = Role.Button, onClickLabel = "Añadir $name") { unavailable = name },
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(
                                Modifier.dashedBorder(Nord.Dim, 14.dp).padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Ic.Plus, null, tint = Nord.Muted, modifier = Modifier.size(14.dp))
                                Text(name, style = Ty.label)
                            }
                        }
                    }
                }

                Text(
                    "Omnibook ${BuildConfig.VERSION_NAME}\nBluesky y YouTube entran por su API oficial. Threads, Instagram, X y TikTok no le dan tu feed a otras apps, así que se abren con su web.",
                    style = Ty.meta.copy(lineHeight = 16.sp),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp, start = 8.dp, end = 8.dp),
                )
            }
        }
    }

    if (creating) {
        NewFeedDialog(
            onDismiss = { creating = false },
            onCreate = { name, keywords ->
                actions.addCustomFeed(name, keywords)
                creating = false
            },
        )
    }
    val name = unavailable
    if (name != null) {
        AlertDialog(
            onDismissRequest = { unavailable = null },
            containerColor = Nord.Surface,
            title = { Text("$name todavía no está disponible", style = Ty.title) },
            text = {
                Text(
                    "Omnibook está hecho para sumar redes nuevas: cada una es una fuente aparte. Mastodon y Reddit tienen APIs abiertas y son las siguientes candidatas.",
                    style = Ty.small.copy(color = Nord.Snow3, fontSize = 13.5.sp, lineHeight = 19.sp),
                )
            },
            confirmButton = { TextButton(onClick = { unavailable = null }) { Text("Entendido", color = Nord.Frost) } },
        )
    }
}

/** Tu versión de Omnibook y el botón para buscar (o instalar) la nueva. */
@Composable
private fun UpdateCard(state: AppState, actions: Actions) {
    val u = state.update
    val r = u.available
    Column(Modifier.card().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Omnibook ${BuildConfig.VERSION_NAME}", style = Ty.name)
            Text(
                updateStatus(state),
                style = Ty.meta.copy(color = if (r != null) Nord.Frost else if (u.error != null) Nord.Rose else Nord.Muted),
            )
        }
        if (r != null) {
            PrimaryButton("Actualizar a la ${r.version}", Modifier.fillMaxWidth()) { actions.openUpdate() }
        } else {
            PrimaryButton(if (u.checking) "Buscando…" else "Buscar actualizaciones", Modifier.fillMaxWidth(), enabled = !u.checking) {
                actions.checkUpdate()
            }
        }
        LinkText("Todas las versiones en GitHub", Ic.External) { actions.openUrl(Updater.RELEASES_PAGE) }
    }
}

@Composable
private fun SmallTextButton(label: String, onClick: () -> Unit) {
    Box(
        Modifier.height(44.dp).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = Ty.label.copy(color = Nord.Frost, fontWeight = FontWeight.SemiBold))
    }
}

@Composable
private fun YouTubeCard(state: AppState, onConnect: () -> Unit, onDisconnect: () -> Unit, onKey: (String) -> Unit) {
    val yt = state.youtube
    if (yt != null) {
        Row(
            Modifier.card().padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            InitialAvatar(yt.title.take(1).uppercase(), Network.YOUTUBE.color, yt.avatar, 40.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(yt.title, style = Ty.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("YouTube · conectado", style = Ty.meta, maxLines = 1)
            }
            Row(
                Modifier.height(44.dp).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = onDisconnect).padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Ic.Logout, null, tint = Nord.Snow3, modifier = Modifier.size(16.dp))
                Text("Salir", style = Ty.label)
            }
        }
    } else {
        Column(Modifier.card().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NetBadge(Network.YOUTUBE, size = 28.dp, corner = 8.dp, fontSize = 11.sp)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("YouTube", style = Ty.name)
                    Text("sin conectar", style = Ty.meta)
                }
            }
            Text(
                "Tus suscripciones como feed, los Shorts en Videos, búsqueda, me gusta y comentarios. " +
                    "Antes hay que crear el proyecto de Google Cloud (pasos en el README).",
                style = Ty.small.copy(color = Nord.Snow3, fontSize = 13.sp, lineHeight = 18.sp),
            )
            PrimaryButton(if (state.youtubeBusy) "Conectando…" else "Conectar YouTube", Modifier.fillMaxWidth(), enabled = !state.youtubeBusy, onClick = onConnect)
            var key by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf("") }
            Text(
                "¿Google falla al conectar? Pega una clave de API de tu proyecto (Credenciales → Crear credenciales → Clave de API). " +
                    "Así ves videos populares, Shorts, búsqueda y comentarios, sin dar me gusta ni comentar.",
                style = Ty.small.copy(fontSize = 12.5.sp, lineHeight = 17.sp),
            )
            NordField(key, { key = it }, "AIza…", Modifier.fillMaxWidth())
            PrimaryButton("Usar clave de API", Modifier.fillMaxWidth(), enabled = key.trim().length > 20 && !state.youtubeBusy) { onKey(key) }
        }
    }
}

@Composable
private fun AccountCard(state: AppState, onConnect: () -> Unit, onLogout: () -> Unit) {
    val acc = state.account
    if (acc != null) {
        Row(
            Modifier.card().padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            InitialAvatar((acc.displayName ?: acc.handle).take(1).uppercase(), 0xFF4C566A, acc.avatar, 40.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(acc.displayName ?: acc.handle, style = Ty.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("@${acc.handle} · conectada", style = Ty.meta, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(
                Modifier.height(44.dp).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = onLogout).padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Ic.Logout, null, tint = Nord.Snow3, modifier = Modifier.size(16.dp))
                Text("Salir", style = Ty.label)
            }
        }
    } else {
        Column(Modifier.card().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NetBadge(Network.BLUESKY, size = 28.dp, corner = 8.dp, fontSize = 11.sp)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Bluesky", style = Ty.name)
                    Text("sin conectar", style = Ty.meta)
                }
            }
            Text(
                "Conéctala con una contraseña de app para sumar tu timeline, tus feeds fijados, la búsqueda, tus notificaciones y publicar.",
                style = Ty.small.copy(color = Nord.Snow3, fontSize = 13.sp, lineHeight = 18.sp),
            )
            PrimaryButton("Conectar Bluesky", Modifier.fillMaxWidth(), onClick = onConnect)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NetworkRow(
    n: Network,
    on: Boolean,
    weight: Int,
    pct: Int,
    status: String,
    onToggle: (Boolean) -> Unit,
    onDrag: (Int) -> Unit,
    onDrop: () -> Unit,
) {
    Column(Modifier.card().padding(start = 14.dp, end = 8.dp, top = 10.dp, bottom = 2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            NetBadge(n, Modifier.alpha(if (on) 1f else 0.5f), size = 28.dp, corner = 8.dp, fontSize = 11.sp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(n.label, style = Ty.name)
                Text(status, style = Ty.meta, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(
                if (on) "$pct%" else "fuera",
                style = Ty.meta.copy(fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold, color = if (on) Nord.Snow else Nord.Muted),
            )
            NordSwitch(on, onToggle, "Incluir ${n.label} en la mezcla")
        }
        Slider(
            value = weight.toFloat(),
            onValueChange = { onDrag(it.roundToInt()) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 6.dp)
                .semantics { contentDescription = "Peso de ${n.label} en la mezcla" },
            enabled = on,
            onValueChangeFinished = onDrop,
            steps = 49,
            thumb = {
                Box(Modifier.size(22.dp).shadow(3.dp, CircleShape).clip(CircleShape).background(if (on) Nord.Snow else Nord.Dim))
            },
            track = { st ->
                val span = st.valueRange.endInclusive - st.valueRange.start
                val frac = if (span > 0f) ((st.value - st.valueRange.start) / span).coerceIn(0f, 1f) else 0f
                Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(Nord.Raised)) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(frac).background(if (on) Nord.Frost else Nord.Slate))
                }
            },
            valueRange = 0f..100f,
        )
    }
}
