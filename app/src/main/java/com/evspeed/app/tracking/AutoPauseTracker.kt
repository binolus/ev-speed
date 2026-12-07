package com.evspeed.app.tracking

class AutoPauseTracker(
    private val movingThresholdKmh: Float = 1.8f
) {
    private var stationarySinceMillis: Long? = null
    private var paused: Boolean = false

    fun reset() {
        stationarySinceMillis = null
        paused = false
    }

    fun update(
        enabled: Boolean,
        pauseDelaySec: Int,
        speedKmh: Float,
        nowMillis: Long
    ): Boolean {
        if (!enabled) {
            reset()
            return false
        }

        if (speedKmh >= movingThresholdKmh) {
            stationarySinceMillis = null
            paused = false
            return false
        }

        val start = stationarySinceMillis
        if (start == null) {
            stationarySinceMillis = nowMillis
            paused = false
            return false
        }

        val thresholdMillis = pauseDelaySec.coerceAtLeast(1) * 1000L
        if (nowMillis - start >= thresholdMillis) {
            paused = true
        }
        return paused
    }

    fun isPaused(): Boolean = paused
}
