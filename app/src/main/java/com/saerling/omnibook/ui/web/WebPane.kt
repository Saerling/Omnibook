package com.saerling.omnibook.ui.web

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.saerling.omnibook.data.Network
import com.saerling.omnibook.ui.Actions
import com.saerling.omnibook.ui.AppState
import com.saerling.omnibook.ui.components.IconBtn
import com.saerling.omnibook.ui.components.NetBadge
import com.saerling.omnibook.ui.theme.Ic
import com.saerling.omnibook.ui.theme.Nord
import com.saerling.omnibook.ui.theme.Ty

/** La web oficial de una red, con tu sesión. Detrás queda un aviso que se ve mientras carga. */
@Composable
fun WebPane(n: Network, modifier: Modifier = Modifier) {
    val web = LocalWebViews.current
    Box(modifier.background(Nord.Bg)) {
        Column(
            Modifier.align(Alignment.Center).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            NetBadge(n, size = 40.dp, corner = 12.dp, fontSize = 15.sp)
            Text("Abriendo ${n.domain}…", style = Ty.meta, textAlign = TextAlign.Center)
        }
        if (web != null) {
            val generation = web.generation[n] ?: 0
            key(n, generation) {
                val owner = remember { Any() }
                AndroidView(
                    factory = { web.attach(n, owner) },
                    modifier = Modifier.fillMaxSize(),
                    onRelease = { web.release(n, owner) },
                )
            }
            val p = web.progress[n] ?: 100
            if (p in 1..99) {
                Box(Modifier.align(Alignment.TopStart).fillMaxWidth(p / 100f).height(2.dp).background(Nord.Frost))
            }
        }
    }
}

/** Barra fina sobre la web: atrás, inicio, recargar y opciones. */
@Composable
fun WebBar(n: Network, state: AppState, actions: Actions, modifier: Modifier = Modifier) {
    val web = LocalWebViews.current
    var menu by remember { mutableStateOf(false) }
    val desktop = n in state.settings.desktopWeb
    Row(modifier.fillMaxWidth().height(44.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconBtn(Ic.ChevronLeft, "Atrás en ${n.label}", { web?.back(n) }, enabled = web?.canGoBack?.get(n) == true, iconSize = 20.dp)
        IconBtn(Ic.Home, "Inicio de ${n.label}", { web?.home(n) }, iconSize = 19.dp)
        Text(
            n.domain + if (desktop) " · escritorio" else "",
            style = Ty.meta,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(start = 4.dp),
        )
        IconBtn(Ic.Refresh, "Recargar ${n.label}", { web?.reload(n) }, iconSize = 19.dp)
        Box {
            IconBtn(Ic.Dots, "Más opciones de ${n.label}", { menu = true }, iconSize = 19.dp)
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = { Text(if (desktop) "Usar la versión móvil" else "Usar la versión de escritorio") },
                    onClick = {
                        menu = false
                        actions.setDesktopWeb(n, !desktop)
                    },
                )
                DropdownMenuItem(
                    text = { Text("Abrir la app de ${n.label}") },
                    onClick = {
                        menu = false
                        actions.openNetworkApp(n)
                    },
                )
                DropdownMenuItem(
                    text = { Text("Cerrar sesión en ${n.label}") },
                    onClick = {
                        menu = false
                        web?.clearSession(n)
                        actions.toast("Sesión de ${n.label} cerrada en Omnibook")
                    },
                )
            }
        }
    }
}
