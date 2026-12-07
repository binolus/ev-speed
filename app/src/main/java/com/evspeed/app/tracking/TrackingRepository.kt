package com.evspeed.app.tracking

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

object TrackingRepository {

    private val _uiState = MutableStateFlow(TrackingUiState())
    val uiState: StateFlow<TrackingUiState> = _uiState.asStateFlow()

    private val _savedTripEvents = MutableSharedFlow<Long>(extraBufferCapacity = 4)
    val savedTripEvents: SharedFlow<Long> = _savedTripEvents.asSharedFlow()

    fun updateState(transform: (TrackingUiState) -> TrackingUiState) {
        _uiState.update(transform)
    }

    fun emitSavedTrip(tripId: Long) {
        _savedTripEvents.tryEmit(tripId)
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }
}
