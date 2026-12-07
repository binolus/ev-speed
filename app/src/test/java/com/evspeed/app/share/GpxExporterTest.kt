package com.evspeed.app.share

import com.evspeed.app.data.RoutePoint
import com.evspeed.app.data.TripEntity
import org.junit.Assert.assertTrue
import org.junit.Test

class GpxExporterTest {

    @Test
    fun buildGpxXml_formatsValidGpx11WithEscapedNamesAndTrackpoints() {
        val trip = TripEntity(
            id = 42L,
            startedAtMillis = 1_700_000_000_000L, // 2023-11-14T22:13:20Z
            endedAtMillis = 1_700_000_600_000L,
            distanceMeters = 5200.0,
            durationMillis = 600_000L,
            avgSpeedKmh = 31.2f,
            topSpeedKmh = 58.0f,
            startLat = -6.917500,
            startLng = 107.619100,
            endLat = -6.900000,
            endLng = 107.630000,
            startAddress = "Dago & Tea",
            endAddress = "Buahbatu <North>",
            routeJson = "[]",
            bikeId = 1L
        )
        val points = listOf(
            RoutePoint(lat = -6.917500, lng = 107.619100, speedKmh = 20f, timestampMillis = 1_700_000_000_000L),
            RoutePoint(lat = -6.900000, lng = 107.630000, speedKmh = 45f, timestampMillis = 1_700_000_600_000L)
        )

        val xml = GpxExporter.buildGpxXml(trip, points, "Alva & Cervo")

        assertTrue(xml.contains("<gpx version=\"1.1\" creator=\"EV Speed\" xmlns=\"http://www.topografix.com/GPX/1/1\">"))
        assertTrue(xml.contains("Dago &amp; Tea -&gt; Buahbatu &lt;North&gt; (Alva &amp; Cervo)"))
        assertTrue(xml.contains("<time>2023-11-14T22:13:20Z</time>"))
        assertTrue(xml.contains("<trkpt lat=\"-6.917500\" lon=\"107.619100\"><time>2023-11-14T22:13:20Z</time></trkpt>"))
        assertTrue(xml.contains("<trkpt lat=\"-6.900000\" lon=\"107.630000\"><time>2023-11-14T22:23:20Z</time></trkpt>"))
        assertTrue(xml.endsWith("</gpx>\n"))
    }
}
