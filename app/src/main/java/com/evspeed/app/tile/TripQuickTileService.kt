package com.evspeed.app.tile

import android.Manifest
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.core.content.ContextCompat
import com.evspeed.app.MainActivity
import com.evspeed.app.data.AppDatabase
import com.evspeed.app.data.AppLanguage
import com.evspeed.app.data.AppPreferences
import com.evspeed.app.tracking.LocationTrackingService
import com.evspeed.app.tracking.TrackingRepository
import com.evspeed.app.ui.Formatters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class TripQuickTileService : TileService() {

    private val tileScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var tileObserverJob: Job? = null

    override fun onStartListening() {
        super.onStartListening()
        AppPreferences.init(applicationContext)
        syncTileState()
        tileObserverJob?.cancel()
        tileObserverJob = tileScope.launch {
            TrackingRepository.uiState.collect {
                syncTileState()
            }
        }
    }

    override fun onStopListening() {
        tileObserverJob?.cancel()
        tileObserverJob = null
        super.onStopListening()
    }

    override fun onDestroy() {
        tileScope.cancel()
        super.onDestroy()
    }

    override fun onClick() {
        super.onClick()
        AppPreferences.init(applicationContext)
        val state = TrackingRepository.uiState.value
        val settings = AppPreferences.settings.value

        if (state.isRecording) {
            runCatching {
                LocationTrackingService.sendAction(
                    context = this,
                    action = LocationTrackingService.ACTION_STOP_RECORDING,
                    foreground = false
                )
            }.onFailure {
                updateTile(isRecording = false)
            }
            return
        }

        val hasFine = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasFine) {
            launchMainApp()
            updateTile(isRecording = false)
            return
        }

        tileScope.launch {
            val db = AppDatabase.getInstance(applicationContext)
            val activeBike = db.bikeDao().getBikeByIdOnce(settings.activeBikeId)
                ?: db.bikeDao().getAllBikesOnce().firstOrNull()
            val targetBikeId = activeBike?.id ?: settings.activeBikeId
            val targetSoc = activeBike?.lastSocPct ?: settings.lastSocPct

            withContext(Dispatchers.Main.immediate) {
                runCatching {
                    LocationTrackingService.sendAction(
                        context = this@TripQuickTileService,
                        action = LocationTrackingService.ACTION_START_RECORDING,
                        foreground = true,
                        startSocPct = targetSoc,
                        bikeId = targetBikeId
                    )
                }.onFailure {
                    updateTile(isRecording = false)
                    launchMainApp()
                }
            }
        }
    }

    private fun launchMainApp() {
        val launch = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pendingIntent = PendingIntent.getActivity(
                this,
                0,
                launch,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            startActivityAndCollapse(pendingIntent)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(launch)
        }
    }

    private fun syncTileState() {
        val state = TrackingRepository.uiState.value
        val settings = AppPreferences.settings.value
        tileScope.launch {
            val activeBikeSoc = runCatching {
                val bikeDao = AppDatabase.getInstance(applicationContext).bikeDao()
                (bikeDao.getBikeByIdOnce(settings.activeBikeId) ?: bikeDao.getAllBikesOnce().firstOrNull())?.lastSocPct
            }.getOrNull() ?: settings.lastSocPct
            withContext(Dispatchers.Main.immediate) {
                updateTile(isRecording = state.isRecording, displaySocPct = activeBikeSoc)
            }
        }
    }

    private fun updateTile(
        isRecording: Boolean,
        displaySocPct: Int = AppPreferences.settings.value.lastSocPct
    ) {
        val tile = qsTile ?: return
        val settings = AppPreferences.settings.value
        val isEnglish = settings.language == AppLanguage.EN
        val state = TrackingRepository.uiState.value

        tile.state = if (isRecording) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = if (isRecording) {
            if (isEnglish) "Recording EV" else "Merekam EV"
        } else {
            "EV Speed"
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (isRecording) {
                "${Formatters.formatDistanceKm(state.distanceMeters, settings.language)} km"
            } else {
                "$displaySocPct%"
            }
        }
        tile.updateTile()
    }

    companion object {
        fun requestSync(context: Context) {
            runCatching {
                requestListeningState(
                    context.applicationContext,
                    ComponentName(context.applicationContext, TripQuickTileService::class.java)
                )
            }
        }
    }
}
