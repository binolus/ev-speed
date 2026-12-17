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

    /**
     * Computes actual Wh/km from trip distance and battery SOC delta.
     * Requires distance >= 1.0 km and SOC drop >= 1%, and clamps outliers outside 8..80 Wh/km.
     */
    fun calculateActualWhPerKm(
        distanceKm: Double,
        startSocPct: Int?,
        endSocPct: Int?,
        capacityWh: Double
    ): Double? {
        if (startSocPct == null || endSocPct == null) return null
        if (!distanceKm.isFinite() || distanceKm < 1.0) return null
        if (!capacityWh.isFinite() || capacityWh <= 0.0) return null
        val socUsed = startSocPct.coerceIn(0, 100) - endSocPct.coerceIn(0, 100)
        if (socUsed < 1) return null
        val whUsed = capacityWh * (socUsed / 100.0)
        val actual = whUsed / distanceKm
        return if (actual in 8.0..80.0) actual else null
    }

    data class EvSavingsSummary(
        val totalDistanceKm: Double,
        val evCostIdr: Long,
        val petrolEquivalentCostIdr: Long,
        val savingsIdr: Long,
        val evCostPerKmIdr: Long,
        val petrolCostPerKmIdr: Long
    )

    fun calculateEvVsPetrolSavings(
        totalDistanceKm: Double,
        totalChargingCostIdr: Long,
        petrolKmPerLiter: Double = 45.0,
        petrolPriceIdrPerLiter: Long = 10_000L
    ): EvSavingsSummary {
        val safeDist = if (totalDistanceKm.isFinite() && totalDistanceKm > 0.0) totalDistanceKm else 0.0
        val safeEvCost = totalChargingCostIdr.coerceAtLeast(0L)
        val petrolPerKm = if (petrolKmPerLiter > 0.0) (petrolPriceIdrPerLiter / petrolKmPerLiter) else 0.0
        val petrolTotal = (safeDist * petrolPerKm).roundToLong()
        val evPerKm = if (safeDist > 0.0) (safeEvCost / safeDist).roundToLong() else 0L
        return EvSavingsSummary(
            totalDistanceKm = safeDist,
            evCostIdr = safeEvCost,
            petrolEquivalentCostIdr = petrolTotal,
            savingsIdr = petrolTotal - safeEvCost,
            evCostPerKmIdr = evPerKm,
            petrolCostPerKmIdr = petrolPerKm.roundToLong()
        )
    }

    /**
     * Computes stored base odometer from the user's directly entered total panel odometer
     * and the bike's recorded GPS trip distance (`base = total - gps`, clamped >= 0).
     */
    fun computeBaseOdometerFromTotal(enteredTotalKm: Double, recordedGpsKm: Double): Double {
        if (!enteredTotalKm.isFinite()) return 0.0
        val safeGps = if (recordedGpsKm.isFinite() && recordedGpsKm > 0.0) recordedGpsKm else 0.0
        return (enteredTotalKm - safeGps).coerceAtLeast(0.0)
    }

    /**
     * Resolves actual charged energy (kWh), preferring user-entered smart plug / meter readings
     * when positive and finite, otherwise falling back to SOC-delta battery estimate.
     */
    fun resolveChargeKwh(
        manualKwhInput: Double?,
        startSocPct: Int,
        endSocPct: Int,
        capacityWh: Double
    ): Double {
        if (manualKwhInput != null && manualKwhInput.isFinite() && manualKwhInput > 0.0) {
            return manualKwhInput
        }
        return calculateChargeKwh(startSocPct, endSocPct, capacityWh)
    }

    /**
     * Blends the motorcycle's existing Wh/km baseline with a newly measured trip's Wh/km
     * using a distance-weighted moving average (alpha scaled 10%..40% across 0..40 km).
     */
    fun blendWhPerKmBaseline(
        currentBaselineWhKm: Double,
        tripActualWhKm: Double,
        tripDistanceKm: Double
    ): Double {
        val safeTrip = tripActualWhKm.coerceIn(8.0, 80.0)
        if (!currentBaselineWhKm.isFinite() || currentBaselineWhKm !in 8.0..80.0) {
            return safeTrip
        }
        val safeDist = if (tripDistanceKm.isFinite() && tripDistanceKm > 0.0) tripDistanceKm else 1.0
        val alpha = (safeDist / 40.0).coerceIn(0.10, 0.40)
        return ((1.0 - alpha) * currentBaselineWhKm + alpha * safeTrip).coerceIn(8.0, 80.0)
    }

    /**
     * Estimates electricity cost (IDR) consumed over [distanceKm] at [whPerKm] and [tariffIdrPerKwh].
     */
    fun estimateElectricCostIdr(
        distanceKm: Double,
        whPerKm: Double,
        tariffIdrPerKwh: Int
    ): Long {
        if (!distanceKm.isFinite() || !whPerKm.isFinite() || distanceKm <= 0.0 || whPerKm <= 0.0 || tariffIdrPerKwh <= 0) {
            return 0L
        }
        val kwh = (distanceKm * whPerKm) / 1000.0
        return (kwh * tariffIdrPerKwh).roundToLong().coerceAtLeast(0L)
    }

    /**
     * Estimates tailpipe petrol CO2 avoided (kg) compared to a 45 km/L ICE scooter (~2.31 kg CO2/L).
     */
    fun estimateCo2SavedKg(
        distanceKm: Double,
        petrolKmPerLiter: Double = 45.0,
        kgCo2PerLiterPetrol: Double = 2.31
    ): Double {
        if (!distanceKm.isFinite() || distanceKm <= 0.0 || petrolKmPerLiter <= 0.0) return 0.0
        return (distanceKm / petrolKmPerLiter) * kgCo2PerLiterPetrol
    }

    /**
     * Computes distance-weighted average actual Wh/km across trips that have valid SOC deltas.
     */
    fun computeWeightedActualWhPerKm(tripDistanceAndWhKm: List<Pair<Double, Double>>): Double? {
        var totalDist = 0.0
        var weightedSum = 0.0
        for ((distKm, whKm) in tripDistanceAndWhKm) {
            if (distKm.isFinite() && distKm > 0.0 && whKm.isFinite() && whKm in 8.0..80.0) {
                totalDist += distKm
                weightedSum += distKm * whKm
            }
        }
        return if (totalDist > 0.0) weightedSum / totalDist else null
    }
}
