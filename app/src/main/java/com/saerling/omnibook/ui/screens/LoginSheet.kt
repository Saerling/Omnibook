package com.saerling.omnibook.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saerling.omnibook.data.Network
import com.saerling.omnibook.ui.Actions
import com.saerling.omnibook.ui.AppState
import com.saerling.omnibook.ui.components.LinkText
import com.saerling.omnibook.ui.components.NetBadge
import com.saerling.omnibook.ui.components.PrimaryButton
import com.saerling.omnibook.ui.theme.Ic
import com.saerling.omnibook.ui.theme.Nord
import com.saerling.omnibook.ui.theme.Ty

/** «usuario», «@usuario» o «usuario.bsky.social» → el handle completo. */
fun normalizeHandle(raw: String): String {
    val h = raw.trim().removePrefix("@")
    return if ('.' !in h && '@' !in h && h.isNotEmpty()) "$h.bsky.social" else h
}

/** Hoja para conectar Bluesky con una contraseña de app. */
@Composable
fun LoginSheet(state: AppState, actions: Actions, onDismiss: () -> Unit) {
    var handle by rememberSaveable { mutableStateOf("") }
    // La contraseña no va al estado guardado de la actividad: si se rota la pantalla, se vuelve a escribir.
    var password by remember { mutableStateOf("") }
    val busy = state.loginBusy
    fun submit() {
        if (!busy) actions.login(normalizeHandle(handle), password.trim())
    }
    BackHandler(onBack = onDismiss)

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color(0x99101218))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClickLabel = "Cerrar", onClick = onDismiss),
        )
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .background(Nord.Surface)
                .pointerInput(Unit) {}
                .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars).only(WindowInsetsSides.Bottom))
                .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(Modifier.align(Alignment.CenterHorizontally).size(36.dp, 4.dp).clip(RoundedCornerShape(2.dp)).background(Nord.Dim))
            Row(verticalAlignment = Alignment.CenterVertically) {
                NetBadge(Network.BLUESKY, size = 28.dp, corner = 8.dp, fontSize = 11.sp)
                Text("Conectar Bluesky", style = Ty.title.copy(fontSize = 17.sp), modifier = Modifier.padding(start = 10.dp))
            }
            Text(
                "Usa una contraseña de app, no la de tu cuenta. Se crea en Bluesky → Ajustes → Privacidad y seguridad → Contraseñas de app, y la puedes revocar cuando quieras.",
                style = Ty.small.copy(color = Nord.Snow3, fontSize = 13.sp, lineHeight = 18.sp),
            )
            LinkText("Crear una contraseña de app", Ic.External) { actions.openUrl("https://bsky.app/settings/app-passwords") }
            NordField(
                handle,
                { handle = it },
                "usuario.bsky.social",
                keyboard = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
            )
            NordField(
                password,
                { password = it },
                "Contraseña de app (xxxx-xxxx-xxxx-xxxx)",
                password = true,
                keyboard = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Go),
                onDone = { submit() },
            )
            val err = state.loginError
            if (err != null) Text(err, style = Ty.small.copy(color = Nord.Rose, fontSize = 13.sp))
            PrimaryButton(if (busy) "Conectando…" else "Conectar", Modifier.fillMaxWidth(), enabled = !busy && handle.isNotBlank() && password.isNotBlank()) { submit() }
            Text("La sesión se guarda solo en este teléfono.", style = Ty.meta)
        }
    }
}
