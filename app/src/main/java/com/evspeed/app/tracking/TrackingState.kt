package com.evspeed.app.tracking

import com.evspeed.app.data.RoutePoint

enum class GpsSignalState {
    PERMISSION_REQUIRED,
    SEARCHING,
    WEAK,
    READY
}

data class TrackingUiState(
    val isRecording: Boolean = false,
    val isSaving: Boolean = false,
    val isAutoPaused: Boolean = false,
    val currentSpeedKmh: Float = 0f,
    val distanceMeters: Double = 0.0,
    val elapsedMillis: Long = 0L,
    val topSpeedKmh: Float = 0f,
    val avgSpeedKmh: Float = 0f,
    val accuracyMeters: Float? = null,
    val altitudeMeters: Double? = null,
    val lastLat: Double? = null,
    val lastLng: Double? = null,
    val activeStartSocPct: Int? = null,
    val activeBikeId: Long = 1L,
    val gpsSignal: GpsSignalState = GpsSignalState.SEARCHING,
    val activePoints: List<RoutePoint> = emptyList(),
    val errorMessage: String? = null
)
