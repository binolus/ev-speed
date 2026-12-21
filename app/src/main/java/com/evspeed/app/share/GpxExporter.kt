package com.evspeed.app.share

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.evspeed.app.data.RoutePoint
import com.evspeed.app.data.RoutePointCodec
import com.evspeed.app.data.TripEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

object GpxExporter {

    private val isoUtcFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'").withZone(ZoneOffset.UTC)

    suspend fun exportAndShare(
        context: Context,
        trip: TripEntity,
        bikeName: String,
        chooserTitle: String = "Export GPX"
    ) {
        val uri = withContext(Dispatchers.IO) {
            val points = RoutePointCodec.decode(trip.routeJson)
            val xml = buildGpxXml(trip, points, bikeName)
            saveGpxToCache(context, trip.id, xml)
        }
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/gpx+xml"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "EV Speed GPX: ${trip.startAddress} → ${trip.endAddress}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, chooserTitle)
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }

    internal fun buildGpxXml(
        trip: TripEntity,
        points: List<RoutePoint>,
        bikeName: String
    ): String {
        val effectivePoints = if (points.isNotEmpty()) {
            points
        } else {
            listOf(
                RoutePoint(
                    lat = trip.startLat,
                    lng = trip.startLng,
                    speedKmh = 0f,
                    timestampMillis = trip.startedAtMillis
                )
            )
        }

        val trackName = escapeXml("${trip.startAddress} → ${trip.endAddress} ($bikeName)")
        val createdIso = isoUtcFormatter.format(Instant.ofEpochMilli(trip.startedAtMillis))

        val sb = StringBuilder(effectivePoints.size * 96 + 256)
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        sb.append("<gpx version=\"1.1\" creator=\"EV Speed\" xmlns=\"http://www.topografix.com/GPX/1/1\">\n")
        sb.append("  <metadata>\n")
        sb.append("    <name>").append(trackName).append("</name>\n")
        sb.append("    <time>").append(createdIso).append("</time>\n")
        sb.append("  </metadata>\n")
        sb.append("  <trk>\n")
        sb.append("    <name>").append(trackName).append("</name>\n")
        sb.append("    <trkseg>\n")

        effectivePoints.forEach { pt ->
            val ts = isoUtcFormatter.format(Instant.ofEpochMilli(pt.timestampMillis))
            sb.append(
                String.format(
                    Locale.US,
                    "      <trkpt lat=\"%.6f\" lon=\"%.6f\"><time>%s</time></trkpt>\n",
                    pt.lat,
                    pt.lng,
                    ts
                )
            )
        }

        sb.append("    </trkseg>\n")
        sb.append("  </trk>\n")
        sb.append("</gpx>\n")
        return sb.toString()
    }

    private fun escapeXml(raw: String): String {
        return raw
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
    }

    private fun saveGpxToCache(context: Context, tripId: Long, gpxXml: String): Uri {
        val dir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
        val file = File(dir, "evspeed_trip_${tripId}.gpx")
        file.writeText(gpxXml, Charsets.UTF_8)
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }
}
