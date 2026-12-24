package com.evspeed.app.data

import java.util.Locale

data class RoutePoint(
    val lat: Double,
    val lng: Double,
    val speedKmh: Float,
    val timestampMillis: Long
)

object RoutePointCodec {

    fun encode(points: List<RoutePoint>): String {
        if (points.isEmpty()) return "[]"
        val sb = StringBuilder(points.size * 48)
        sb.append('[')
        points.forEachIndexed { index, p ->
            if (index > 0) sb.append(',')
            sb.append('[')
            sb.append(String.format(Locale.US, "%.6f", p.lat))
            sb.append(',')
            sb.append(String.format(Locale.US, "%.6f", p.lng))
            sb.append(',')
            sb.append(String.format(Locale.US, "%.2f", p.speedKmh))
            sb.append(',')
            sb.append(p.timestampMillis)
            sb.append(']')
        }
        sb.append(']')
        return sb.toString()
    }

    fun decode(raw: String): List<RoutePoint> {
        val trimmed = raw.trim()
        if (trimmed.length <= 2 || !trimmed.startsWith("[") || !trimmed.endsWith("]")) {
            return emptyList()
        }
        val inner = trimmed.substring(1, trimmed.length - 1).trim()
        if (inner.isEmpty()) return emptyList()

        val result = ArrayList<RoutePoint>()
        var cursor = 0
        while (cursor < inner.length) {
            val openIdx = inner.indexOf('[', cursor)
            if (openIdx == -1) break
            val closeIdx = inner.indexOf(']', openIdx + 1)
            if (closeIdx == -1) break

            val tuple = inner.substring(openIdx + 1, closeIdx)
            val parts = tuple.split(',')
            if (parts.size == 4) {
                val lat = parts[0].trim().toDoubleOrNull()
                val lng = parts[1].trim().toDoubleOrNull()
                val speed = parts[2].trim().toFloatOrNull()
                val ts = parts[3].trim().toLongOrNull()
                if (lat != null && lng != null && speed != null && ts != null &&
                    lat.isFinite() && lng.isFinite() && speed.isFinite()
                ) {
                    result.add(RoutePoint(lat = lat, lng = lng, speedKmh = speed, timestampMillis = ts))
                }
            }
            cursor = closeIdx + 1
        }
        return result
    }
}
