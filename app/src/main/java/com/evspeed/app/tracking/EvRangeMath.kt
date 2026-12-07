package com.evspeed.app.tracking

import kotlin.math.roundToInt
import kotlin.math.roundToLong

object EvRangeMath {

    fun capacityWh(voltage: Double, ah: Double): Double {
        if (!voltage.isFinite() || !ah.isFinite() || voltage <= 0.0 || ah <= 0.0) return 0.0
        return voltage * ah
    }

    fun estimateEnergyUsedWh(distanceKm: Double, whPerKm: Double): Double {
        if (!distanceKm.isFinite() || !whPerKm.isFinite() || distanceKm <= 0.0 || whPerKm <= 0.0) return 0.0
        return distanceKm * whPerKm
    }

    fun estimateRemainingSocPct(
        startSocPct: Int,
        distanceKm: Double,
        whPerKm: Double,
        capacityWh: Double
    ): Int {
        val clampedStart = startSocPct.coerceIn(0, 100)
        if (capacityWh <= 0.0 || distanceKm <= 0.0 || whPerKm <= 0.0) return clampedStart
        val usedPct = (estimateEnergyUsedWh(distanceKm, whPerKm) / capacityWh) * 100.0
        return (clampedStart - usedPct).roundToInt().coerceIn(0, 100)
    }

    fun estimateRemainingRangeKm(
        currentSocPct: Int,
        whPerKm: Double,
        capacityWh: Double
    ): Double {
        if (whPerKm <= 0.0 || capacityWh <= 0.0) return 0.0
        val usableWh = capacityWh * (currentSocPct.coerceIn(0, 100) / 100.0)
        return usableWh / whPerKm
    }

    fun calculateChargeKwh(
        startSocPct: Int,
        endSocPct: Int,
        capacityWh: Double
    ): Double {
        if (capacityWh <= 0.0) return 0.0
        val start = startSocPct.coerceIn(0, 100)
        val end = endSocPct.coerceIn(0, 100)
        if (end <= start) return 0.0
        return (capacityWh * ((end - start) / 100.0)) / 1000.0
    }

    fun calculateChargeCostIdr(kwh: Double, tariffIdrPerKwh: Int): Long {
        if (!kwh.isFinite() || kwh <= 0.0 || tariffIdrPerKwh <= 0) return 0L
        return (kwh * tariffIdrPerKwh).roundToLong()
    }

    /** Positive means dashboard reads higher than GPS (e.g., panel 65 vs GPS 50 = +30.0%). */
    fun calculateSpeedoDeviationPct(panelKmh: Float, gpsKmh: Float): Float? {
        if (!panelKmh.isFinite() || !gpsKmh.isFinite() || panelKmh <= 0f || gpsKmh <= 0f) return null
        return ((panelKmh - gpsKmh) / gpsKmh) * 100f
    }

    fun estimatePanelSpeedKmh(gpsKmh: Float, panelRefKmh: Float, gpsRefKmh: Float): Float? {
        if (!gpsKmh.isFinite() || gpsKmh < 0f || panelRefKmh <= 0f || gpsRefKmh <= 0f) return null
        return gpsKmh * (panelRefKmh / gpsRefKmh)
    }
}
