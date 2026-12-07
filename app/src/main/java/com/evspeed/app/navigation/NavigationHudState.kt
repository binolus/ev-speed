package com.evspeed.app.navigation

import android.graphics.Bitmap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ManeuverDirection {
    STRAIGHT,
    LEFT,
    RIGHT,
    SLIGHT_LEFT,
    SLIGHT_RIGHT,
    SHARP_LEFT,
    SHARP_RIGHT,
    UTURN,
    ROUNDABOUT,
    ARRIVE,
    UNKNOWN
}

data class NavigationHudState(
    val isActive: Boolean = false,
    val direction: ManeuverDirection = ManeuverDirection.STRAIGHT,
    val distanceText: String = "",
    val instruction: String = "",
    val etaText: String = "",
    val remainingText: String = "",
    val progressFraction: Float = 0f,
    val iconBitmap: Bitmap? = null,
    val updatedAtMillis: Long = 0L
)

object NavigationHudRepository {

    private val _state = MutableStateFlow(NavigationHudState())
    val state: StateFlow<NavigationHudState> = _state.asStateFlow()

    fun update(next: NavigationHudState) {
        _state.value = next
    }

    fun clear() {
        _state.value = NavigationHudState()
    }
}
