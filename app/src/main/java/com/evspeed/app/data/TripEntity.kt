package com.evspeed.app.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "trips",
    indices = [Index(value = ["bikeId", "startedAtMillis"])]
)
data class TripEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val startedAtMillis: Long,
    val endedAtMillis: Long,
    val distanceMeters: Double,
    val durationMillis: Long,
    val avgSpeedKmh: Float,
    val topSpeedKmh: Float,
    val startLat: Double,
    val startLng: Double,
    val endLat: Double,
    val endLng: Double,
    val startAddress: String,
    val endAddress: String,
    val routeJson: String,
    val startSocPct: Int? = null,
    val endSocPct: Int? = null,
    val bikeId: Long = 1L,
    val whKmCalibrated: Boolean = false
)
