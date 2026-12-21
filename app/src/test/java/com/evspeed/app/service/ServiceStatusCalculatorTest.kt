package com.evspeed.app.service

import com.evspeed.app.data.ServiceItemEntity
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.concurrent.TimeUnit

class ServiceStatusCalculatorTest {

    @Test
    fun `marks item OK when plenty of km and days remain`() {
        val now = 1_700_000_000_000L
        val item = ServiceItemEntity(
            id = 1L,
            name = "Kampas Rem Depan",
            intervalKm = 6000,
            intervalDays = 180,
            lastServiceOdometerKm = 1000.0,
            lastServiceDateMillis = now - TimeUnit.DAYS.toMillis(10)
        )
        val status = ServiceStatusCalculator.evaluate(item, currentOdometerKm = 2000.0, nowMillis = now)
        assertEquals(ServiceUrgency.OK, status.urgency)
        assertEquals(5000.0, status.remainingKm!!, 0.001)
        assertEquals(170L, status.remainingDays)
    }

    @Test
    fun `marks item DUE_SOON when remaining km is within threshold`() {
        val now = 1_700_000_000_000L
        val item = ServiceItemEntity(
            id = 2L,
            name = "Kampas Rem Belakang",
            intervalKm = 2000,
            intervalDays = 180,
            lastServiceOdometerKm = 1000.0,
            lastServiceDateMillis = now
        )
        // Used 1750 km -> 250 km remaining <= 15% of 2000 (300 km)
        val status = ServiceStatusCalculator.evaluate(item, currentOdometerKm = 2750.0, nowMillis = now)
        assertEquals(ServiceUrgency.DUE_SOON, status.urgency)
    }

    @Test
    fun `marks item OVERDUE when km or days exceeded`() {
        val now = 1_700_000_000_000L
        val item = ServiceItemEntity(
            id = 3L,
            name = "Ban & Tekanan Angin",
            intervalKm = 1000,
            intervalDays = 30,
            lastServiceOdometerKm = 500.0,
            lastServiceDateMillis = now - TimeUnit.DAYS.toMillis(35)
        )
        val status = ServiceStatusCalculator.evaluate(item, currentOdometerKm = 800.0, nowMillis = now)
        assertEquals(ServiceUrgency.OVERDUE, status.urgency)
        assertEquals(-5L, status.remainingDays)
    }

    @Test
    fun `marks item NONE when no intervals are configured`() {
        val now = 1_700_000_000_000L
        val item = ServiceItemEntity(
            id = 4L,
            name = "Custom Note",
            intervalKm = null,
            intervalDays = null,
            lastServiceOdometerKm = 500.0,
            lastServiceDateMillis = now
        )
        val status = ServiceStatusCalculator.evaluate(item, currentOdometerKm = 800.0, nowMillis = now)
        assertEquals(ServiceUrgency.NONE, status.urgency)
    }

    @Test
    fun `short interval is not DUE_SOON immediately on day 0`() {
        val now = 1_700_000_000_000L
        val item = ServiceItemEntity(
            id = 5L,
            name = "Air Filter",
            intervalKm = 200,
            intervalDays = 10,
            lastServiceOdometerKm = 100.0,
            lastServiceDateMillis = now
        )
        val status = ServiceStatusCalculator.evaluate(item, currentOdometerKm = 100.0, nowMillis = now)
        assertEquals(ServiceUrgency.OK, status.urgency)
    }
}
