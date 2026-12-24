package com.evspeed.app.tracking

import com.evspeed.app.data.ChargingLogEntity
import kotlin.math.abs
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
        if (!capacityWh.isFinite() || !distanceKm.isFinite() || !whPerKm.isFinite()) return clampedStart
        if (capacityWh <= 0.0 || distanceKm <= 0.0 || whPerKm <= 0.0) return clampedStart
        val usedPct = (estimateEnergyUsedWh(distanceKm, whPerKm) / capacityWh) * 100.0
        if (!usedPct.isFinite()) return clampedStart
        return (clampedStart - usedPct).roundToInt().coerceIn(0, 100)
    }

    fun estimateRemainingRangeKm(
        currentSocPct: Int,
        whPerKm: Double,
        capacityWh: Double
    ): Double {
        if (!whPerKm.isFinite() || !capacityWh.isFinite() || whPerKm <= 0.0 || capacityWh <= 0.0) return 0.0
        val usableWh = capacityWh * (currentSocPct.coerceIn(0, 100) / 100.0)
        return (usableWh / whPerKm).takeIf { it.isFinite() } ?: 0.0
    }

    fun calculateChargeKwh(
        startSocPct: Int,
        endSocPct: Int,
        capacityWh: Double
    ): Double {
        if (!capacityWh.isFinite() || capacityWh <= 0.0) return 0.0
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
        if (!gpsKmh.isFinite() || !panelRefKmh.isFinite() || !gpsRefKmh.isFinite()) return null
        if (gpsKmh < 0f || panelRefKmh <= 0f || gpsRefKmh <= 0f) return null
        return (gpsKmh * (panelRefKmh / gpsRefKmh)).takeIf { it.isFinite() }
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
        val safePrice = petrolPriceIdrPerLiter.coerceAtLeast(0L)
        val petrolPerKm = if (petrolKmPerLiter.isFinite() && petrolKmPerLiter > 0.0) (safePrice / petrolKmPerLiter) else 0.0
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
        if (!tripActualWhKm.isFinite()) {
            return if (currentBaselineWhKm.isFinite() && currentBaselineWhKm in 8.0..80.0) {
                currentBaselineWhKm
            } else {
                24.0
            }
        }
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
        if (!distanceKm.isFinite() || !petrolKmPerLiter.isFinite() || !kgCo2PerLiterPetrol.isFinite()) return 0.0
        if (distanceKm <= 0.0 || petrolKmPerLiter <= 0.0 || kgCo2PerLiterPetrol <= 0.0) return 0.0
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

    data class ChargingAnalyticsSummary(
        val sessionCount: Int,
        val totalEnergyKwh: Double,
        val totalCostIdr: Long,
        val avgTariffIdrPerKwh: Long,
        val smartPlugSessionCount: Int,
        val chargerEfficiencyPct: Double?,
        val totalLossKwh: Double?
    )

    /**
     * Summarizes charging logs and calculates charger wall-to-battery efficiency
     * strictly from sessions whose logged energy differs from the theoretical SOC-delta estimate
     * (i.e. manual smart-plug / wall-meter readings).
     */
    fun computeChargingAnalytics(
        logs: List<ChargingLogEntity>,
        capacityWh: Double
    ): ChargingAnalyticsSummary {
        var totalKwh = 0.0
        var totalCost = 0L
        var measuredCount = 0
        var measuredBatteryWh = 0.0
        var measuredWallWh = 0.0

        val safeCap = if (capacityWh.isFinite() && capacityWh > 0.0) capacityWh else 0.0

        for (log in logs) {
            val kwh = if (log.energyKwh.isFinite() && log.energyKwh > 0.0) log.energyKwh else 0.0
            totalKwh += kwh
            totalCost += log.costIdr.coerceAtLeast(0L)

            val deltaSoc = (log.endSocPct.coerceIn(0, 100) - log.startSocPct.coerceIn(0, 100)).coerceAtLeast(0)
            if (safeCap > 0.0 && deltaSoc > 0 && kwh > 0.0) {
                val theoKwh = (safeCap * (deltaSoc / 100.0)) / 1000.0
                if (theoKwh > 0.0 && abs(kwh - theoKwh) > 0.05) {
                    measuredCount++
                    measuredBatteryWh += theoKwh * 1000.0
                    measuredWallWh += kwh * 1000.0
                }
            }
        }

        val avgTariff = if (totalKwh > 0.0) (totalCost / totalKwh).roundToLong().coerceAtLeast(0L) else 0L
        val effPct = if (measuredCount > 0 && measuredWallWh > 0.0) {
            ((measuredBatteryWh / measuredWallWh) * 100.0).takeIf { it.isFinite() }?.coerceIn(1.0, 150.0)
        } else null
        val lossKwh = if (measuredCount > 0 && measuredWallWh > 0.0) {
            ((measuredWallWh - measuredBatteryWh) / 1000.0).takeIf { it.isFinite() }
        } else null

        return ChargingAnalyticsSummary(
            sessionCount = logs.size,
            totalEnergyKwh = totalKwh,
            totalCostIdr = totalCost,
            avgTariffIdrPerKwh = avgTariff,
            smartPlugSessionCount = measuredCount,
            chargerEfficiencyPct = effPct,
            totalLossKwh = lossKwh
        )
    }

    /**
     * Computes Equivalent Full Cycles (EFC) = initialCycles + cumulative positive SOC deltas / 100.
     */
    fun computeEquivalentFullCycles(
        initialCycles: Double,
        logs: List<ChargingLogEntity>
    ): Double {
        val base = if (initialCycles.isFinite() && initialCycles > 0.0) initialCycles else 0.0
        var addedSocPct = 0
        for (log in logs) {
            addedSocPct += (log.endSocPct.coerceIn(0, 100) - log.startSocPct.coerceIn(0, 100)).coerceAtLeast(0)
        }
        return base + (addedSocPct / 100.0)
    }

    /**
     * Transparent linear SOH estimate based on rated cycle life to 80% remaining capacity.
     */
    fun estimateBatteryHealthPct(
        equivalentFullCycles: Double,
        ratedCycles: Int
    ): Double {
        if (!equivalentFullCycles.isFinite() || equivalentFullCycles <= 0.0) return 100.0
        val safeRated = ratedCycles.coerceIn(100, 10_000)
        val degradationPct = (equivalentFullCycles / safeRated.toDouble()) * 20.0
        return (100.0 - degradationPct).coerceIn(0.0, 100.0)
    }

    data class ChargeTimeEstimate(
        val currentSocPct: Int,
        val targetSocPct: Int,
        val batteryKwhNeeded: Double,
        val estimatedWallKwh: Double,
        val durationMinutes: Int,
        val estimatedCostIdr: Long
    )

    /**
     * Estimates charge duration, wall kWh, and IDR cost from [currentSocPct] to [targetSocPct].
     */
    fun estimateChargeTime(
        currentSocPct: Int,
        targetSocPct: Int,
        capacityWh: Double,
        chargerWattage: Int,
        tariffIdrPerKwh: Int,
        efficiencyFraction: Double = DEFAULT_CHARGER_EFFICIENCY
    ): ChargeTimeEstimate {
        val cur = currentSocPct.coerceIn(0, 100)
        val target = targetSocPct.coerceIn(0, 100)
        if (target <= cur || !capacityWh.isFinite() || capacityWh <= 0.0 || chargerWattage <= 0) {
            return ChargeTimeEstimate(
                currentSocPct = cur,
                targetSocPct = target,
                batteryKwhNeeded = 0.0,
                estimatedWallKwh = 0.0,
                durationMinutes = 0,
                estimatedCostIdr = 0L
            )
        }
        val eff = if (efficiencyFraction.isFinite()) efficiencyFraction.coerceIn(0.60, 0.98) else DEFAULT_CHARGER_EFFICIENCY
        val batWh = capacityWh * ((target - cur) / 100.0)
        val wallWh = batWh / eff
        val wallKwh = wallWh / 1000.0
        val durationMin = ((wallWh / chargerWattage.toDouble()) * 60.0).roundToInt().coerceAtLeast(1)
        val cost = calculateChargeCostIdr(wallKwh, tariffIdrPerKwh)
        return ChargeTimeEstimate(
            currentSocPct = cur,
            targetSocPct = target,
            batteryKwhNeeded = batWh / 1000.0,
            estimatedWallKwh = wallKwh,
            durationMinutes = durationMin,
            estimatedCostIdr = cost
        )
    }

    const val DEFAULT_CHARGER_EFFICIENCY = 0.85
}
