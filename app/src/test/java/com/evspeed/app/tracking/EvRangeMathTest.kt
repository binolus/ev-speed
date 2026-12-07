package com.evspeed.app.tracking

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
}
