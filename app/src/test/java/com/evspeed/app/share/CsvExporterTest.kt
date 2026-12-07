package com.evspeed.app.share

import com.evspeed.app.data.BikeEntity
import com.evspeed.app.data.ChargingLogEntity
import com.evspeed.app.data.TripEntity
import org.junit.Assert.assertTrue
import org.junit.Test

class CsvExporterTest {

    @Test
    fun buildTripsCsv_formatsHeaderAndEscapesCommas() {
        val bikes = mapOf(1L to BikeEntity(id = 1L, name = "Alva Cervo"))
        val trips = listOf(
            TripEntity(
                id = 7L,
                startedAtMillis = 1_700_000_000_000L,
                endedAtMillis = 1_700_000_900_000L,
                distanceMeters = 6400.0,
                durationMillis = 900_000L,
                avgSpeedKmh = 25.6f,
                topSpeedKmh = 62.0f,
                startLat = -6.91,
                startLng = 107.61,
                endLat = -6.90,
                endLng = 107.62,
                startAddress = "Dago, Bandung",
                endAddress = "Braga",
                routeJson = "[]",
                startSocPct = 90,
                endSocPct = 82,
                bikeId = 1L
            )
        )

        val csv = CsvExporter.buildTripsCsv(trips, bikes)
        assertTrue(csv.startsWith("id,bike,started_at,ended_at,distance_km"))
        assertTrue(csv.contains(",Alva Cervo,"))
        assertTrue(csv.contains(",6.40,15.0,25.6,62.0,90,82,\"Dago, Bandung\",Braga"))
    }

    @Test
    fun buildChargingLogsCsv_includesPinnedLocationAndCoordinates() {
        val bikes = mapOf(1L to BikeEntity(id = 1L, name = "Polytron Fox-R"))
        val charges = listOf(
            ChargingLogEntity(
                id = 3L,
                chargedAtMillis = 1_700_000_000_000L,
                startSocPct = 20,
                endSocPct = 95,
                energyKwh = 2.59,
                tariffIdrPerKwh = 1699,
                costIdr = 4400L,
                durationMinutes = 110,
                odometerKm = 1234.5,
                notes = "Normal",
                bikeId = 1L,
                locationLabel = "Rumah",
                latitude = -6.8915,
                longitude = 107.6107
            )
        )

        val csv = CsvExporter.buildChargingLogsCsv(charges, bikes)
        assertTrue(csv.contains("location_label,latitude,longitude"))
        assertTrue(csv.contains(",Polytron Fox-R,"))
        assertTrue(csv.contains(",Rumah,-6.8915,107.6107,Normal"))
    }
}
