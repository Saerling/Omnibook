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

/** Hoja de versión nueva: qué cambió, la descarga con su avance y la instalación encima. */
@Composable
fun UpdateSheet(state: AppState, actions: Actions) {
    val u = state.update
    val r = u.available ?: return
    val busy = u.progress != null || u.installing
    BackHandler { actions.dismissUpdate() }

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color(0x99101218))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClickLabel = "Cerrar") {
                    if (!busy) actions.dismissUpdate()
                },
        )
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .background(Nord.Surface)
                .pointerInput(Unit) {}
                .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(Modifier.align(Alignment.CenterHorizontally).size(36.dp, 4.dp).clip(RoundedCornerShape(2.dp)).background(Nord.Dim))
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
}

@Composable
private fun Note(text: String) {
    Text(text, style = Ty.small.copy(color = Nord.Snow3, fontSize = 13.sp, lineHeight = 18.sp))
}

/** La marca de Omnibook en pequeño: la «o» con el punto de su logotipo. */
@Composable
private fun AppMark() {
    Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Nord.Bg), contentAlignment = Alignment.Center) {
        Text("o", style = Ty.wordmark.copy(fontSize = 22.sp, lineHeight = 24.sp))
        Box(
            Modifier
                .align(Alignment.Center)
                .padding(start = 22.dp, top = 12.dp)
                .size(5.dp)
                .clip(RoundedCornerShape(50))
                .background(Nord.Frost),
        )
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
