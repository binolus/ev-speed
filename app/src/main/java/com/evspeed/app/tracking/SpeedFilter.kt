package com.evspeed.app.tracking

import com.evspeed.app.data.RoutePoint
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class FilteredTelemetry(
    val accepted: Boolean,
    val speedKmh: Float,
    val distanceMeters: Double,
    val topSpeedKmh: Float,
    val avgSpeedKmh: Float,
    val pointAdded: Boolean
)

class SpeedFilter(
    private val maxAccuracyMeters: Float = 35f,
    private val deadbandKmh: Float = 1.8f,
    private val emaAlpha: Float = 0.45f,
    private val minStepMeters: Double = 3.0,
    private val maxPlausibleKmh: Float = 220f
) {
    private var smoothedSpeedKmh: Float = 0f
    private var totalDistanceMeters: Double = 0.0
    private var topSpeedKmh: Float = 0f
    private var lastAcceptedLat: Double? = null
    private var lastAcceptedLng: Double? = null
    private var lastRecordedLat: Double? = null
    private var lastRecordedLng: Double? = null
    private var lastAcceptedTimeMillis: Long? = null
    private var recordingStartTimeMillis: Long? = null
    private var consecutiveTeleportRejects: Int = 0
    private var pendingAnchorLat: Double? = null
    private var pendingAnchorLng: Double? = null
    private var pendingAnchorTimeMillis: Long? = null
    private val recordedPoints = ArrayList<RoutePoint>()

    fun reset(startTimeMillis: Long? = null) {
        smoothedSpeedKmh = 0f
        totalDistanceMeters = 0.0
        topSpeedKmh = 0f
        lastAcceptedLat = null
        lastAcceptedLng = null
        lastRecordedLat = null
        lastRecordedLng = null
        lastAcceptedTimeMillis = null
        recordingStartTimeMillis = startTimeMillis
        consecutiveTeleportRejects = 0
        pendingAnchorLat = null
        pendingAnchorLng = null
        pendingAnchorTimeMillis = null
        recordedPoints.clear()
    }

    fun processSample(
        lat: Double,
        lng: Double,
        rawSpeedMps: Float?,
        accuracyMeters: Float?,
        timestampMillis: Long,
        recordRoute: Boolean,
        isAutoPaused: Boolean = false
    ): FilteredTelemetry {
        if (!lat.isFinite() || !lng.isFinite() || (accuracyMeters != null && (!accuracyMeters.isFinite() || accuracyMeters > maxAccuracyMeters))) {
            return FilteredTelemetry(
                accepted = false,
                speedKmh = smoothedSpeedKmh,
                distanceMeters = totalDistanceMeters,
                topSpeedKmh = topSpeedKmh,
                avgSpeedKmh = computeAvgSpeed(timestampMillis),
                pointAdded = false
            )
        }

        val prevLat = lastAcceptedLat
        val prevLng = lastAcceptedLng
        val prevTime = lastAcceptedTimeMillis

        val deltaMeters = if (prevLat != null && prevLng != null) {
            haversineMeters(prevLat, prevLng, lat, lng)
        } else {
            0.0
        }

        val deltaSeconds = if (prevTime != null && timestampMillis > prevTime) {
            (timestampMillis - prevTime) / 1000.0
        } else {
            0.0
        }

        val impliedKmh = if (deltaSeconds > 0.0) {
            ((deltaMeters / deltaSeconds) * 3.6).toFloat()
        } else {
            0f
        }

        // Reject unrealistic GPS teleport spikes when moving from a previous accepted fix.
        // If 3 consecutive coherent fixes arrive at a new location (e.g., tunnel exit or cold lock jump),
        // re-anchor instead of permanently locking out GPS updates.
        var reanchored = false
        if (prevTime != null && deltaSeconds > 0.0 && impliedKmh > maxPlausibleKmh) {
            val pLat = pendingAnchorLat
            val pLng = pendingAnchorLng
            val pTime = pendingAnchorTimeMillis
            val coherentWithPending = if (pLat != null && pLng != null && pTime != null) {
                val pSec = ((timestampMillis - pTime) / 1000.0).coerceAtLeast(0.0)
                val pDist = haversineMeters(pLat, pLng, lat, lng)
                pSec > 0.0 && ((pDist / pSec) * 3.6) <= maxPlausibleKmh
            } else {
                false
            }
            if (coherentWithPending) {
                consecutiveTeleportRejects++
            } else {
                consecutiveTeleportRejects = 1
            }
            pendingAnchorLat = lat
            pendingAnchorLng = lng
            pendingAnchorTimeMillis = timestampMillis

            if (consecutiveTeleportRejects < REANCHOR_CONSECUTIVE_FIXES) {
                return FilteredTelemetry(
                    accepted = false,
                    speedKmh = smoothedSpeedKmh,
                    distanceMeters = totalDistanceMeters,
                    topSpeedKmh = topSpeedKmh,
                    avgSpeedKmh = computeAvgSpeed(timestampMillis),
                    pointAdded = false
                )
            }
            reanchored = true
        }
        consecutiveTeleportRejects = 0
        pendingAnchorLat = null
        pendingAnchorLng = null
        pendingAnchorTimeMillis = null

        val sensorKmh = when {
            rawSpeedMps != null && rawSpeedMps >= 0f -> rawSpeedMps * 3.6f
            !reanchored && deltaSeconds > 0.0 -> impliedKmh
            else -> 0f
        }

        val clampedKmh = sensorKmh.coerceIn(0f, maxPlausibleKmh)
        val deadbandedKmh = if (clampedKmh < deadbandKmh) 0f else clampedKmh

        smoothedSpeedKmh = if (deadbandedKmh == 0f && smoothedSpeedKmh < deadbandKmh * 1.5f) {
            0f
        } else {
            emaAlpha * deadbandedKmh + (1f - emaAlpha) * smoothedSpeedKmh
        }

        if (smoothedSpeedKmh < 0.5f) {
            smoothedSpeedKmh = 0f
        }

        var pointAdded = false
        if (recordRoute && !isAutoPaused) {
            if (recordingStartTimeMillis == null) {
                recordingStartTimeMillis = timestampMillis
            }
            if (smoothedSpeedKmh > topSpeedKmh) {
                topSpeedKmh = smoothedSpeedKmh
            }
            if (lastRecordedLat == null || lastRecordedLng == null || reanchored) {
                recordedPoints.add(RoutePoint(lat, lng, smoothedSpeedKmh, timestampMillis))
                lastRecordedLat = lat
                lastRecordedLng = lng
                pointAdded = true
            } else {
                val routeStepMeters = haversineMeters(lastRecordedLat!!, lastRecordedLng!!, lat, lng)
                if (routeStepMeters >= minStepMeters) {
                    totalDistanceMeters += routeStepMeters
                    recordedPoints.add(RoutePoint(lat, lng, smoothedSpeedKmh, timestampMillis))
                    lastRecordedLat = lat
                    lastRecordedLng = lng
                    pointAdded = true
                }
            }
        }

        lastAcceptedLat = lat
        lastAcceptedLng = lng
        lastAcceptedTimeMillis = timestampMillis

        return FilteredTelemetry(
            accepted = true,
            speedKmh = smoothedSpeedKmh,
            distanceMeters = totalDistanceMeters,
            topSpeedKmh = topSpeedKmh,
            avgSpeedKmh = computeAvgSpeed(timestampMillis),
            pointAdded = pointAdded
        )
    }

    fun getRecordedPoints(): List<RoutePoint> = recordedPoints.toList()

    fun getDistanceMeters(): Double = totalDistanceMeters

    fun getTopSpeedKmh(): Float = topSpeedKmh

    fun computeAvgSpeed(nowMillis: Long): Float {
        val start = recordingStartTimeMillis ?: return 0f
        val elapsedMillis = (nowMillis - start).coerceAtLeast(0L)
        if (elapsedMillis < 1000L || totalDistanceMeters <= 0.0) return 0f
        val hours = elapsedMillis / 3_600_000.0
        return (totalDistanceMeters / 1000.0 / hours).toFloat()
    }

    companion object {
        private const val EARTH_RADIUS_METERS = 6_371_000.0
        private const val REANCHOR_CONSECUTIVE_FIXES = 3

        fun haversineMeters(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
            val dLat = Math.toRadians(lat2 - lat1)
            val dLng = Math.toRadians(lng2 - lng1)
            val radLat1 = Math.toRadians(lat1)
            val radLat2 = Math.toRadians(lat2)

            val a = sin(dLat / 2).pow(2) +
                cos(radLat1) * cos(radLat2) * sin(dLng / 2).pow(2)
            val c = 2 * asin(sqrt(a.coerceIn(0.0, 1.0)))
            return EARTH_RADIUS_METERS * c
        }
    }
}
