package com.saerling.omnibook

import android.app.Application
import com.saerling.omnibook.data.AppContainer

class OmnibookApp : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
}
