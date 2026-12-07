package com.evspeed.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "bikes")
data class BikeEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String = "Motor EV Utama",
    val plateNumber: String = "",
    val baseOdometerKm: Double = 0.0,
    val batteryVoltage: Double = 72.0,
    val batteryAh: Double = 48.0,
    val avgWhPerKm: Double = 24.0,
    val lastSocPct: Int = 100,
    val speedoRefPanelKmh: Float = 0f,
    val speedoRefGpsKmh: Float = 0f,
    val stnkExpiryMillis: Long? = null,
    val plateExpiryMillis: Long? = null,
    val simExpiryMillis: Long? = null,
    val photoPath: String? = null
) {
    val batteryCapacityWh: Double
        get() = (batteryVoltage * batteryAh).coerceAtLeast(0.0)
}
