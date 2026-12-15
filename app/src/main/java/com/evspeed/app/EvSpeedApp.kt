package com.evspeed.app

import android.app.Application
import com.evspeed.app.data.AppPreferences
import com.evspeed.app.backup.BackupReminderScheduler
import com.evspeed.app.data.BikeBootstrap
import com.evspeed.app.update.UpdateDownloadManager
import com.evspeed.app.update.UpdateScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.osmdroid.config.Configuration
import java.io.File

class EvSpeedApp : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        AppPreferences.init(this)
        UpdateScheduler.sync(this, AppPreferences.settings.value.autoUpdateNotifyEnabled)
        BackupReminderScheduler.sync(this, AppPreferences.settings.value.backupReminderEnabled)
        appScope.launch {
            BikeBootstrap.ensureDefaultBikeSynced(this@EvSpeedApp)
            UpdateDownloadManager.cleanupOldApks(this@EvSpeedApp)
            cleanupOldSharedCards()
        }

        val osmConfig = Configuration.getInstance()
        osmConfig.userAgentValue = packageName
        val cacheDir = File(cacheDir, "osmdroid").apply { mkdirs() }
        osmConfig.osmdroidBasePath = cacheDir
        osmConfig.osmdroidTileCache = File(cacheDir, "tiles").apply { mkdirs() }
    }

    private fun cleanupOldSharedCards() {
        runCatching {
            val cutoff = System.currentTimeMillis() - 24L * 60L * 60L * 1000L
            File(cacheDir, "shared_cards").listFiles()?.forEach { file ->
                if (file.isFile && file.lastModified() < cutoff) {
                    file.delete()
                }
            }
        }
    }
}
