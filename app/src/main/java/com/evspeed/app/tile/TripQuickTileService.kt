package com.evspeed.app.tile

import android.content.Intent
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.evspeed.app.MainActivity
import com.evspeed.app.data.AppPreferences
import com.evspeed.app.tracking.LocationTrackingService
import com.evspeed.app.tracking.TrackingRepository

class TripQuickTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        syncTileState()
    }

    override fun onClick() {
        super.onClick()
        AppPreferences.init(this)
        val state = TrackingRepository.uiState.value
        val settings = AppPreferences.settings.value

        if (state.isRecording) {
            LocationTrackingService.sendAction(
                context = this,
                action = LocationTrackingService.ACTION_STOP_RECORDING,
                foreground = false
            )
            updateTile(isRecording = false)
        } else {
            runCatching {
                LocationTrackingService.sendAction(
                    context = this,
                    action = LocationTrackingService.ACTION_START_RECORDING,
                    foreground = true,
                    startSocPct = settings.lastSocPct,
                    bikeId = settings.activeBikeId
                )
                updateTile(isRecording = true)
            }.onFailure {
                val launch = Intent(this, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                @Suppress("DEPRECATION")
                startActivityAndCollapse(launch)
            }
        }
    }

    private fun syncTileState() {
        updateTile(TrackingRepository.uiState.value.isRecording)
    }

    private fun updateTile(isRecording: Boolean) {
        val tile = qsTile ?: return
        tile.state = if (isRecording) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = if (isRecording) "Recording EV" else "EV Speed"
        tile.updateTile()
    }
}
