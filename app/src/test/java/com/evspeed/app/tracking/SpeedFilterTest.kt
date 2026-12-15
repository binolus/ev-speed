package com.evspeed.app.tracking

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeedFilterTest {

    @Test
    fun `rejects low accuracy GPS samples`() {
        val filter = SpeedFilter()
        val result = filter.processSample(
            lat = -6.9175,
            lng = 107.6191,
            rawSpeedMps = 10f,
            accuracyMeters = 60f,
            timestampMillis = 1_000L,
            recordRoute = true
        )
        assertFalse(result.accepted)
        assertFalse(result.pointAdded)
        assertEquals(0, filter.getRecordedPoints().size)
    }

    @Test
    fun `applies deadband so stationary drift reads zero`() {
        val filter = SpeedFilter()
        val result = filter.processSample(
            lat = -6.9175,
            lng = 107.6191,
            rawSpeedMps = 0.3f, // 1.08 km/h < 1.8 km/h deadband
            accuracyMeters = 5f,
            timestampMillis = 1_000L,
            recordRoute = false
        )
        assertTrue(result.accepted)
        assertEquals(0f, result.speedKmh, 0.001f)
    }

    @Test
    fun `accumulates distance and top speed along valid movement`() {
        val filter = SpeedFilter()
        // Point A
        val p1 = filter.processSample(
            lat = -6.9000,
            lng = 107.6000,
            rawSpeedMps = 13.89f, // ~50 km/h
            accuracyMeters = 5f,
            timestampMillis = 0L,
            recordRoute = true
        )
        assertTrue(p1.accepted)
        assertTrue(p1.pointAdded)

        // Point B ~111m north after 8 seconds (~50 km/h)
        val p2 = filter.processSample(
            lat = -6.8990,
            lng = 107.6000,
            rawSpeedMps = 13.89f,
            accuracyMeters = 5f,
            timestampMillis = 8_000L,
            recordRoute = true
        )
        assertTrue(p2.accepted)
        assertTrue(p2.pointAdded)
        assertEquals(111.19, p2.distanceMeters, 2.0)
        assertTrue(p2.topSpeedKmh > 20f)
        assertEquals(2, filter.getRecordedPoints().size)
    }

    @Test
    fun `rejects GPS teleport spikes above plausible speed`() {
        val filter = SpeedFilter()
        filter.processSample(
            lat = -6.9000,
            lng = 107.6000,
            rawSpeedMps = 10f,
            accuracyMeters = 5f,
            timestampMillis = 1_000L,
            recordRoute = true
        )

        // Jump 10 km in 1 second -> > 220 km/h
        val spike = filter.processSample(
            lat = -6.8100,
            lng = 107.6000,
            rawSpeedMps = 10f,
            accuracyMeters = 5f,
            timestampMillis = 2_000L,
            recordRoute = true
        )
        assertFalse(spike.accepted)
        assertEquals(1, filter.getRecordedPoints().size)
        assertEquals(0.0, spike.distanceMeters, 0.001)
    }

    @Test
    fun `accumulates distance and route points during slow-speed crawling`() {
        val filter = SpeedFilter()
        var lat = -6.9000
        val lng = 107.6000
        // ~2.0 m/s -> ~2.0 meters per 1s tick (< 3.0m minStepMeters per tick, but 20m total over 10 ticks)
        val deltaLatPerTick = 2.0 / 111_195.0
        var lastDist = 0.0
        for (i in 0..10) {
            val res = filter.processSample(
                lat = lat,
                lng = lng,
                rawSpeedMps = 2.0f,
                accuracyMeters = 5f,
                timestampMillis = 1_000L + i * 1_000L,
                recordRoute = true
            )
            assertTrue(res.accepted)
            lastDist = res.distanceMeters
            lat += deltaLatPerTick
        }
        assertEquals(20.0, lastDist, 2.5)
        assertTrue(filter.getRecordedPoints().size >= 5)
    }

    @Test
    fun `reanchors after 3 consecutive coherent fixes following a teleport jump`() {
        val filter = SpeedFilter()
        assertTrue(
            filter.processSample(-6.9000, 107.6000, 10f, 5f, 1_000L, recordRoute = true).accepted
        )
        // Jump 10 km away (teleport spike)
        assertFalse(
            filter.processSample(-6.8100, 107.6000, 10f, 5f, 2_000L, recordRoute = true).accepted
        )
        // Second coherent fix at new location (~10m north after 1s -> 36 km/h)
        assertFalse(
            filter.processSample(-6.8099, 107.6000, 10f, 5f, 3_000L, recordRoute = true).accepted
        )
        // Third coherent fix at new location -> re-anchors without adding 10km teleport distance
        val reanchored = filter.processSample(-6.8098, 107.6000, 10f, 5f, 4_000L, recordRoute = true)
        assertTrue(reanchored.accepted)
        assertEquals(0.0, reanchored.distanceMeters, 0.001)

        // Subsequent normal step accumulates normally from the re-anchored point
        val next = filter.processSample(-6.8097, 107.6000, 10f, 5f, 5_000L, recordRoute = true)
        assertTrue(next.accepted)
        assertTrue(next.distanceMeters in 8.0..15.0)
    }

    @Test
    fun `does not accumulate route points or distance while auto-paused`() {
        val filter = SpeedFilter()
        assertTrue(
            filter.processSample(-6.9000, 107.6000, 5f, 5f, 1_000L, recordRoute = true, isAutoPaused = false).pointAdded
        )
        // Simulate 10m GPS drift while auto-paused at a red light
        val drifted = filter.processSample(
            lat = -6.8999,
            lng = 107.6000,
            rawSpeedMps = 0.2f,
            accuracyMeters = 5f,
            timestampMillis = 5_000L,
            recordRoute = true,
            isAutoPaused = true
        )
        assertTrue(drifted.accepted)
        assertFalse(drifted.pointAdded)
        assertEquals(0.0, drifted.distanceMeters, 0.001)
        assertEquals(1, filter.getRecordedPoints().size)
    }
}
