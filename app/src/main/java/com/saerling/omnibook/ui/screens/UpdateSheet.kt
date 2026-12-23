package com.saerling.omnibook.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saerling.omnibook.BuildConfig
import com.saerling.omnibook.data.AppRelease
import com.saerling.omnibook.ui.Actions
import com.saerling.omnibook.ui.AppState
import com.saerling.omnibook.ui.components.LinkText
import com.saerling.omnibook.ui.components.PrimaryButton
import com.saerling.omnibook.ui.theme.Ic
import com.saerling.omnibook.ui.theme.Nord
import com.saerling.omnibook.ui.theme.Ty
import java.util.Locale
import kotlin.math.roundToInt

/** Panel de versión nueva: qué cambió, la descarga con su avance y la instalación encima. */
@Composable
fun UpdateSheet(state: AppState, actions: Actions) {
    val u = state.update
    val r = u.available ?: return
    val busy = u.progress != null || u.installing
    BackHandler { actions.dismissUpdate() }

    GrowPanel({ if (!busy) actions.dismissUpdate() }) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AppMark()
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Omnibook ${r.version}", style = Ty.title.copy(fontSize = 17.sp))
                    Text("versión nueva · tienes la ${BuildConfig.VERSION_NAME}${sizeText(r)}", style = Ty.meta)
                }
            }

            if (r.notes.isNotBlank()) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 240.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Nord.Bg.copy(alpha = 0.55f))
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    val lines = r.notes.lines()
                    Text(lines.first(), style = Ty.name)
                    val rest = lines.drop(1).joinToString("\n").trim().replace(Regex("(?m)^- "), "• ")
                    if (rest.isNotEmpty()) {
                        Text(rest, style = Ty.small.copy(color = Nord.Snow3, fontSize = 13.sp, lineHeight = 19.sp), modifier = Modifier.padding(top = 6.dp))
                    }
                }
            }

            val p = u.progress
            when {
                p != null -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(Nord.Dim)) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth(p.coerceIn(0f, 1f)).background(Nord.Frost))
                    }
                    Text("Descargando… ${(p * 100).roundToInt()} %", style = Ty.meta)
                }
                u.waitingUser -> Note("Confirma la instalación en la ventana de Android.")
                u.installing -> Note("Instalando… Omnibook se cerrará y quedará en la versión nueva: ábrela otra vez.")
                u.needsPermission -> Note("La primera vez, Android te pedirá permitir que Omnibook instale apps: actívalo y vuelve. Después se actualiza sin preguntar.")
                else -> Note("Se instala encima de la que tienes: no se borra nada (cuentas, sesiones ni ajustes).")
            }
            val err = u.error
            if (err != null) Text(err, style = Ty.small.copy(color = Nord.Rose, fontSize = 13.sp, lineHeight = 18.sp))

            PrimaryButton(
                when {
                    p != null -> "Descargando…"
                    u.installing -> "Instalando…"
                    err != null -> "Reintentar"
                    else -> "Actualizar ahora"
                },
                Modifier.fillMaxWidth(),
                enabled = !busy,
            ) { actions.installUpdate() }
            Row(verticalAlignment = Alignment.CenterVertically) {
                LinkText(if (p != null) "Cancelar" else "Más tarde", null) { actions.dismissUpdate() }
                Spacer(Modifier.weight(1f))
                LinkText("Ver en GitHub", Ic.External) { actions.openUrl(r.page) }
            }
        }
}

@Composable
private fun Note(text: String) {
    Text(text, style = Ty.small.copy(color = Nord.Snow3, fontSize = 13.sp, lineHeight = 18.sp))
}

/** El ícono de Omnibook en pequeño: el signo cortado sobre su luz. */
@Composable
private fun AppMark() {
    Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
        androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(com.saerling.omnibook.R.drawable.icono_luz), null, Modifier.fillMaxSize())
        com.saerling.omnibook.ui.components.Signo(false, Modifier.size(26.dp))
    }
}

private fun sizeText(r: AppRelease): String =
    if (r.size > 0) " · " + String.format(Locale.forLanguageTag("es"), "%.1f MB", r.size / 1_048_576f) else ""

/** Pista de texto para Mezcla. */
internal fun updateStatus(state: AppState): String {
    val u = state.update
    val r = u.available
    val err = u.error
    return when {
        u.checking -> "buscando versiones nuevas…"
        r != null -> "hay una versión nueva: ${r.version}"
        err != null -> err
        u.upToDate -> "tienes la última versión"
        else -> "busca versiones nuevas cada vez que abres la app"
    }
}
