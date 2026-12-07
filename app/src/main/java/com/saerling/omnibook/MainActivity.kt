package com.saerling.omnibook

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.saerling.omnibook.ui.OmnibookRoot
import com.saerling.omnibook.ui.OmnibookViewModel
import com.saerling.omnibook.ui.theme.OmnibookTheme

class MainActivity : ComponentActivity() {
    private val vm: OmnibookViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        // «Compartir» desde otra app: el texto llega aquí y se abre Publicar con él.
        val shared = if (savedInstanceState == null && intent?.action == Intent.ACTION_SEND) {
            intent.getStringExtra(Intent.EXTRA_TEXT)
        } else {
            null
        }
        setContent {
            OmnibookTheme {
                OmnibookRoot(vm, shared)
            }
        }
    }
}
