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
    val photoPath: String? = null,
    val batteryChemistry: String = BATTERY_CHEM_NMC,
    val ratedCycles: Int = DEFAULT_NMC_RATED_CYCLES,
    val initialBatteryCycles: Double = 0.0,
    val chargerWattage: Int = 0
) {
    val batteryCapacityWh: Double
        get() = (batteryVoltage * batteryAh).coerceAtLeast(0.0)

    companion object {
        const val BATTERY_CHEM_NMC = "NMC"
        const val BATTERY_CHEM_LFP = "LFP"
        const val BATTERY_CHEM_CUSTOM = "CUSTOM"
        const val DEFAULT_NMC_RATED_CYCLES = 800
        const val DEFAULT_LFP_RATED_CYCLES = 2500

        fun defaultRatedCyclesFor(chemistry: String): Int = when (chemistry.uppercase()) {
            BATTERY_CHEM_LFP -> DEFAULT_LFP_RATED_CYCLES
            else -> DEFAULT_NMC_RATED_CYCLES
        }
    }
}
