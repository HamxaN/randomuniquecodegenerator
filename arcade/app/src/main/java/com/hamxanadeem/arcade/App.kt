package com.hamxanadeem.arcade

import android.app.Application
import com.hamxanadeem.arcade.audio.Sfx
import com.hamxanadeem.arcade.data.Store

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Sfx.enabled = Store.sound(this)
        Sfx.init(this)
    }
}
