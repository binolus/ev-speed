package com.evspeed.app

import android.app.Application
import com.evspeed.app.data.AppPreferences
import org.osmdroid.config.Configuration
import java.io.File

class EvSpeedApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppPreferences.init(this)

        val osmConfig = Configuration.getInstance()
        osmConfig.userAgentValue = packageName
        val cacheDir = File(cacheDir, "osmdroid").apply { mkdirs() }
        osmConfig.osmdroidBasePath = cacheDir
        osmConfig.osmdroidTileCache = File(cacheDir, "tiles").apply { mkdirs() }
    }
}
