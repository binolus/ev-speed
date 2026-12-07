package com.evspeed.app.tracking

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoPauseTrackerTest {

    @Test
    fun update_disabled_neverPauses() {
        val tracker = AutoPauseTracker()
        assertFalse(tracker.update(enabled = false, pauseDelaySec = 5, speedKmh = 0f, nowMillis = 0L))
        assertFalse(tracker.update(enabled = false, pauseDelaySec = 5, speedKmh = 0f, nowMillis = 60_000L))
        assertFalse(tracker.isPaused())
    }

    @Test
    fun update_pausesAfterThresholdAndResumesOnMovement() {
        val tracker = AutoPauseTracker(movingThresholdKmh = 1.8f)

        // Initially moving
        assertFalse(tracker.update(enabled = true, pauseDelaySec = 10, speedKmh = 25f, nowMillis = 1_000L))
        assertFalse(tracker.isPaused())

        // Stopped at t=2000ms: not yet paused
        assertFalse(tracker.update(enabled = true, pauseDelaySec = 10, speedKmh = 0.5f, nowMillis = 2_000L))
        assertFalse(tracker.isPaused())

        // Still stopped at t=11000ms (9s elapsed < 10s)
        assertFalse(tracker.update(enabled = true, pauseDelaySec = 10, speedKmh = 0.0f, nowMillis = 11_000L))
        assertFalse(tracker.isPaused())

        // Stopped at t=12000ms (10s elapsed -> paused)
        assertTrue(tracker.update(enabled = true, pauseDelaySec = 10, speedKmh = 0.0f, nowMillis = 12_000L))
        assertTrue(tracker.isPaused())

        // Speed >= movingThresholdKmh -> resumes immediately
        assertFalse(tracker.update(enabled = true, pauseDelaySec = 10, speedKmh = 1.8f, nowMillis = 15_000L))
        assertFalse(tracker.isPaused())
    }

    @Test
    fun reset_clearsPausedState() {
        val tracker = AutoPauseTracker()
        tracker.update(enabled = true, pauseDelaySec = 5, speedKmh = 0f, nowMillis = 1_000L)
        assertTrue(tracker.update(enabled = true, pauseDelaySec = 5, speedKmh = 0f, nowMillis = 6_000L))
        assertTrue(tracker.isPaused())

        tracker.reset()
        assertFalse(tracker.isPaused())
    }
}
