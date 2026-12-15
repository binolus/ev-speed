package com.evspeed.app.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "charging_logs",
    indices = [Index(value = ["bikeId", "chargedAtMillis"])]
)
data class ChargingLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val chargedAtMillis: Long,
    val startSocPct: Int,
    val endSocPct: Int,
    val energyKwh: Double,
    val tariffIdrPerKwh: Int,
    val costIdr: Long,
    val durationMinutes: Int,
    val odometerKm: Double,
    val notes: String = "",
    val bikeId: Long = 1L,
    val locationLabel: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null
)
