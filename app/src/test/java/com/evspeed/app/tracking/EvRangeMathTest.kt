package com.evspeed.app.tracking

import com.evspeed.app.data.ChargingLogEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EvRangeMathTest {

    @Test
    fun `calculates capacityWh and remaining SOC and range accurately`() {
        val wh = EvRangeMath.capacityWh(72.0, 48.0)
        assertEquals(3456.0, wh, 0.001)

        // 34.56 km at 24 Wh/km = 829.44 Wh = 24% of 3456 Wh -> 100 - 24 = 76%
        val soc = EvRangeMath.estimateRemainingSocPct(
            startSocPct = 100,
            distanceKm = 34.56,
            whPerKm = 24.0,
            capacityWh = wh
        )
        assertEquals(76, soc)

        // 50% of 3456 Wh = 1728 Wh / 24 Wh/km = 72 km
        val range = EvRangeMath.estimateRemainingRangeKm(50, 24.0, wh)
        assertEquals(72.0, range, 0.001)
    }

    @Test
    fun `calculates charging kWh cost and speedo deviation`() {
        val kwh = EvRangeMath.calculateChargeKwh(20, 100, 3456.0)
        assertEquals(2.7648, kwh, 0.0001)
        val cost = EvRangeMath.calculateChargeCostIdr(kwh, 1700)
        assertEquals(4700L, cost)

        val dev = EvRangeMath.calculateSpeedoDeviationPct(65f, 50f)
        assertEquals(30.0f, dev!!, 0.01f)
        assertNull(EvRangeMath.calculateSpeedoDeviationPct(65f, 0f))

        val estPanel = EvRangeMath.estimatePanelSpeedKmh(40f, 65f, 50f)
        assertEquals(52.0f, estPanel!!, 0.01f)
    }

    @Test
    fun `calculates actual Wh per km and EV vs petrol savings`() {
        // 30 km, 80% -> 60% of 3456 Wh = 691.2 Wh -> 23.04 Wh/km
        val actual = EvRangeMath.calculateActualWhPerKm(
            distanceKm = 30.0,
            startSocPct = 80,
            endSocPct = 60,
            capacityWh = 3456.0
        )!!
        assertEquals(23.04, actual, 0.01)

        // 1% drop over 1.5 km -> 34.56 / 1.5 = 23.04 Wh/km (now accepted)
        val onePct = EvRangeMath.calculateActualWhPerKm(1.5, 80, 79, 3456.0)!!
        assertEquals(23.04, onePct, 0.01)

        // Too short (<1 km), 0% drop, or outlier (<8 Wh/km) -> null
        assertNull(EvRangeMath.calculateActualWhPerKm(0.8, 80, 60, 3456.0))
        assertNull(EvRangeMath.calculateActualWhPerKm(2.0, 80, 80, 3456.0))
        assertNull(EvRangeMath.calculateActualWhPerKm(15.0, 80, 79, 3456.0))

        // 450 km on petrol @45 km/L & Rp10,000/L = Rp100,000 vs EV charging Rp22,500
        val savings = EvRangeMath.calculateEvVsPetrolSavings(
            totalDistanceKm = 450.0,
            totalChargingCostIdr = 22_500L
        )
        assertEquals(100_000L, savings.petrolEquivalentCostIdr)
        assertEquals(77_500L, savings.savingsIdr)
        assertEquals(50L, savings.evCostPerKmIdr)
        assertEquals(222L, savings.petrolCostPerKmIdr)
    }

    @Test
    fun `computes base odometer from entered total odometer and recorded GPS km`() {
        val synced = EvRangeMath.computeBaseOdometerFromTotal(
            enteredTotalKm = 1450.5,
            recordedGpsKm = 120.5
        )
        assertEquals(1330.0, synced, 0.001)
        assertEquals(1450.5, synced + 120.5, 0.001)

        // Clamped non-negative when entered total is less than GPS km
        assertEquals(0.0, EvRangeMath.computeBaseOdometerFromTotal(50.0, 80.0), 0.001)
        // Negative recorded GPS treated as 0
        assertEquals(100.0, EvRangeMath.computeBaseOdometerFromTotal(100.0, -5.0), 0.001)
    }

    @Test
    fun `resolves manual smart plug kWh override or falls back to SOC estimate`() {
        val manualKwh = EvRangeMath.resolveChargeKwh(
            manualKwhInput = 3.42,
            startSocPct = 20,
            endSocPct = 100,
            capacityWh = 3456.0
        )
        assertEquals(3.42, manualKwh, 0.0001)
        assertEquals(5814L, EvRangeMath.calculateChargeCostIdr(manualKwh, 1700))

        val autoKwh = EvRangeMath.resolveChargeKwh(
            manualKwhInput = null,
            startSocPct = 20,
            endSocPct = 100,
            capacityWh = 3456.0
        )
        assertEquals(2.7648, autoKwh, 0.0001)

        assertEquals(
            2.7648,
            EvRangeMath.resolveChargeKwh(0.0, 20, 100, 3456.0),
            0.0001
        )
        assertEquals(
            2.7648,
            EvRangeMath.resolveChargeKwh(-1.5, 20, 100, 3456.0),
            0.0001
        )
    }

    @Test
    fun `blends Wh per km baseline using distance-weighted EMA`() {
        // Short 2 km trip -> alpha = 0.10 -> 24*0.9 + 34*0.1 = 25.0
        assertEquals(25.0, EvRangeMath.blendWhPerKmBaseline(24.0, 34.0, 2.0), 0.001)
        // Medium 12 km trip -> alpha = 0.30 -> 24*0.7 + 34*0.3 = 27.0
        assertEquals(27.0, EvRangeMath.blendWhPerKmBaseline(24.0, 34.0, 12.0), 0.001)
        // Long 30 km trip -> capped alpha = 0.40 -> 24*0.6 + 34*0.4 = 28.0
        assertEquals(28.0, EvRangeMath.blendWhPerKmBaseline(24.0, 34.0, 30.0), 0.001)
        // Invalid baseline -> falls back to clamped trip Wh/km
        assertEquals(34.0, EvRangeMath.blendWhPerKmBaseline(0.0, 34.0, 10.0), 0.001)
    }

    @Test
    fun `estimates electric cost CO2 saved and distance-weighted actual Wh per km`() {
        // 100 km @ 25 Wh/km = 2.5 kWh * Rp 1700 = Rp 4250
        assertEquals(4250L, EvRangeMath.estimateElectricCostIdr(100.0, 25.0, 1700))
        assertEquals(0L, EvRangeMath.estimateElectricCostIdr(0.0, 25.0, 1700))

        // 45 km avoided 1L petrol = 2.31 kg CO2
        assertEquals(2.31, EvRangeMath.estimateCo2SavedKg(45.0), 0.001)

        // Weighted average: (10*20 + 30*28) / 40 = 26.0 Wh/km
        val weighted = EvRangeMath.computeWeightedActualWhPerKm(
            listOf(10.0 to 20.0, 30.0 to 28.0)
        )!!
        assertEquals(26.0, weighted, 0.001)
        assertNull(EvRangeMath.computeWeightedActualWhPerKm(emptyList()))
    }

    @Test
    fun `computes charging analytics smart plug efficiency and loss`() {
        val capWh = 3456.0
        val logs = listOf(
            // Auto-estimated session (20% -> 100% = 2.7648 kWh theoretical, logged 2.76) -> excluded from smart-plug eff
            ChargingLogEntity(
                id = 1L, chargedAtMillis = 1000L, startSocPct = 20, endSocPct = 100,
                energyKwh = 2.76, tariffIdrPerKwh = 1700, costIdr = 4692L, durationMinutes = 180, odometerKm = 100.0
            ),
            // Smart-plug session (20% -> 100% = 2.7648 kWh battery, wall meter 3.20 kWh)
            ChargingLogEntity(
                id = 2L, chargedAtMillis = 2000L, startSocPct = 20, endSocPct = 100,
                energyKwh = 3.20, tariffIdrPerKwh = 2000, costIdr = 6400L, durationMinutes = 200, odometerKm = 200.0
            )
        )
        val summary = EvRangeMath.computeChargingAnalytics(logs, capWh)
        assertEquals(2, summary.sessionCount)
        assertEquals(5.96, summary.totalEnergyKwh, 0.001)
        assertEquals(11_092L, summary.totalCostIdr)
        assertEquals(1861L, summary.avgTariffIdrPerKwh)
        assertEquals(1, summary.smartPlugSessionCount)
        assertEquals(86.4, summary.chargerEfficiencyPct!!, 0.1)
        assertEquals(0.4352, summary.totalLossKwh!!, 0.001)
    }

    @Test
    fun `computes equivalent full cycles and battery health estimate`() {
        val logs = listOf(
            ChargingLogEntity(
                id = 1L, chargedAtMillis = 1000L, startSocPct = 20, endSocPct = 100,
                energyKwh = 2.8, tariffIdrPerKwh = 1700, costIdr = 4760L, durationMinutes = 180, odometerKm = 100.0
            ),
            ChargingLogEntity(
                id = 2L, chargedAtMillis = 2000L, startSocPct = 50, endSocPct = 90,
                energyKwh = 1.4, tariffIdrPerKwh = 1700, costIdr = 2380L, durationMinutes = 90, odometerKm = 150.0
            )
        )
        val efc = EvRangeMath.computeEquivalentFullCycles(initialCycles = 10.0, logs = logs)
        assertEquals(11.2, efc, 0.001)

        // At 400 / 800 cycles -> 90% SOH (linear to 80% at ratedCycles)
        assertEquals(90.0, EvRangeMath.estimateBatteryHealthPct(400.0, 800), 0.001)
        assertEquals(80.0, EvRangeMath.estimateBatteryHealthPct(800.0, 800), 0.001)
    }

    @Test
    fun `estimates charge time wall kWh and cost accurately`() {
        // 50% -> 100% of 3456 Wh = 1728 Wh bat; / 0.85 = 2032.94 Wh wall; @ 840W -> ~145 min
        val est = EvRangeMath.estimateChargeTime(
            currentSocPct = 50,
            targetSocPct = 100,
            capacityWh = 3456.0,
            chargerWattage = 840,
            tariffIdrPerKwh = 1700,
            efficiencyFraction = 0.85
        )
        assertEquals(1.728, est.batteryKwhNeeded, 0.001)
        assertEquals(2.0329, est.estimatedWallKwh, 0.001)
        assertEquals(145, est.durationMinutes)
        assertEquals(3456L, est.estimatedCostIdr)

        // Already at/above target -> 0
        val noop = EvRangeMath.estimateChargeTime(90, 80, 3456.0, 840, 1700)
        assertEquals(0, noop.durationMinutes)
        assertEquals(0.0, noop.estimatedWallKwh, 0.001)
    }

    @Test
    fun `guards NaN and negative inputs safely`() {
        assertEquals(24.0, EvRangeMath.blendWhPerKmBaseline(24.0, Double.NaN, 10.0), 0.001)
        assertEquals(80, EvRangeMath.estimateRemainingSocPct(80, 10.0, 24.0, Double.NaN))
        assertEquals(0.0, EvRangeMath.estimateRemainingRangeKm(80, Double.NaN, 3456.0), 0.001)
        assertEquals(0.0, EvRangeMath.calculateChargeKwh(20, 80, Double.NaN), 0.001)
        assertNull(EvRangeMath.estimatePanelSpeedKmh(40f, Float.NaN, 50f))
        assertEquals(0.0, EvRangeMath.estimateCo2SavedKg(50.0, 45.0, -2.0), 0.001)
        val savings = EvRangeMath.calculateEvVsPetrolSavings(100.0, 5000L, 45.0, -10_000L)
        assertEquals(0L, savings.petrolEquivalentCostIdr)
    }
}
