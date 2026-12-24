package com.evspeed.app.backup

import com.evspeed.app.data.BikeEntity
import com.evspeed.app.data.ChargingLogEntity
import com.evspeed.app.data.ChargingPresetEntity
import com.evspeed.app.data.ServiceItemEntity
import com.evspeed.app.data.ServiceLogEntity
import com.evspeed.app.data.TripEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class BackupMergerTest {

    private fun sampleBike(id: Long, name: String, plate: String) = BikeEntity(
        id = id,
        name = name,
        plateNumber = plate,
        baseOdometerKm = 100.0
    )

    private fun sampleTrip(id: Long, bikeId: Long, start: Long, end: Long) = TripEntity(
        id = id,
        startedAtMillis = start,
        endedAtMillis = end,
        distanceMeters = 2500.0,
        durationMillis = 300_000L,
        avgSpeedKmh = 30f,
        topSpeedKmh = 45f,
        startLat = -6.9,
        startLng = 107.6,
        endLat = -6.91,
        endLng = 107.61,
        startAddress = "A",
        endAddress = "B",
        routeJson = "[]",
        startSocPct = 90,
        endSocPct = 85,
        bikeId = bikeId
    )

    @Test
    fun `merging identical backup skips all duplicates`() {
        val bike = sampleBike(1L, "Motor EV Utama", "D 1234 EV")
        val trip = sampleTrip(10L, 1L, 1000L, 2000L)
        val item = ServiceItemEntity(1L, "Kampas Rem", 5000, 180, 100.0, 1000L, "", 1L)
        val log = ServiceLogEntity(1L, 1L, "Kampas Rem", 2000L, 150.0, 50_000L, "", 1L)
        val charge = ChargingLogEntity(1L, 3000L, 20, 90, 2.4, 1699, 4078L, 120, 150.0, "", 1L)

        val plan = BackupMerger.computeMergePlan(
            existingBikes = listOf(bike),
            existingTrips = listOf(trip),
            existingServiceItems = listOf(item),
            existingServiceLogs = listOf(log),
            existingChargingLogs = listOf(charge),
            incomingBikes = listOf(bike),
            incomingTrips = listOf(trip),
            incomingServiceItems = listOf(item),
            incomingServiceLogs = listOf(log),
            incomingChargingLogs = listOf(charge)
        )

        assertEquals(0, plan.bikesToInsert.size)
        assertEquals(0, plan.tripsToInsert.size)
        assertEquals(0, plan.serviceItemsToInsert.size)
        assertEquals(0, plan.serviceLogsToInsert.size)
        assertEquals(0, plan.chargingLogsToInsert.size)
        assertEquals(5, plan.skippedDuplicates)
    }

    @Test
    fun `merging new bike and mixed trips remaps IDs without duplicating existing records`() {
        val existingBike = sampleBike(1L, "Motor A", "D 1111 AA")
        val existingTrip = sampleTrip(1L, 1L, 1000L, 2000L)

        val incomingSameBike = sampleBike(5L, "Motor A", "D 1111 AA")
        val incomingNewBike = sampleBike(6L, "Motor B", "B 2222 BB")
        val dupTrip = sampleTrip(50L, 5L, 1000L, 2000L)
        val newTripForA = sampleTrip(51L, 5L, 5000L, 6000L)
        val newTripForB = sampleTrip(52L, 6L, 7000L, 8000L)

        val plan = BackupMerger.computeMergePlan(
            existingBikes = listOf(existingBike),
            existingTrips = listOf(existingTrip),
            existingServiceItems = emptyList(),
            existingServiceLogs = emptyList(),
            existingChargingLogs = emptyList(),
            incomingBikes = listOf(incomingSameBike, incomingNewBike),
            incomingTrips = listOf(dupTrip, newTripForA, newTripForB),
            incomingServiceItems = emptyList(),
            incomingServiceLogs = emptyList(),
            incomingChargingLogs = emptyList()
        )

        assertEquals(1, plan.bikesToInsert.size)
        assertEquals(2L, plan.bikesToInsert[0].id)
        assertEquals("Motor B", plan.bikesToInsert[0].name)

        assertEquals(2, plan.tripsToInsert.size)
        assertEquals(1L, plan.tripsToInsert[0].bikeId)
        assertEquals(2L, plan.tripsToInsert[1].bikeId)
        assertEquals(2, plan.skippedDuplicates)
    }

    @Test
    fun `merging charging presets skips duplicate labels case-insensitively`() {
        val existing = listOf(ChargingPresetEntity(1L, "Home PLN", 1699, true, "Home", 0))
        val incoming = listOf(
            ChargingPresetEntity(10L, "home pln", 1699, true, "Home", 0),
            ChargingPresetEntity(11L, "SPKLU Fast", 2466, false, "SPKLU", 1)
        )
        val plan = BackupMerger.computeMergePlan(
            existingBikes = emptyList(),
            existingTrips = emptyList(),
            existingServiceItems = emptyList(),
            existingServiceLogs = emptyList(),
            existingChargingLogs = emptyList(),
            incomingBikes = emptyList(),
            incomingTrips = emptyList(),
            incomingServiceItems = emptyList(),
            incomingServiceLogs = emptyList(),
            incomingChargingLogs = emptyList(),
            existingChargingPresets = existing,
            incomingChargingPresets = incoming
        )
        assertEquals(1, plan.chargingPresetsToInsert.size)
        assertEquals("SPKLU Fast", plan.chargingPresetsToInsert[0].label)
        assertEquals(1, plan.skippedDuplicates)
    }

    @Test
    fun `merging two distinct plateless bikes with same name does not collapse them`() {
        val incoming1 = sampleBike(1L, "Motor EV", "")
        val incoming2 = sampleBike(2L, "Motor EV", "")
        val trip1 = sampleTrip(10L, 1L, 1000L, 2000L)
        val trip2 = sampleTrip(11L, 2L, 3000L, 4000L)

        val plan = BackupMerger.computeMergePlan(
            existingBikes = emptyList(),
            existingTrips = emptyList(),
            existingServiceItems = emptyList(),
            existingServiceLogs = emptyList(),
            existingChargingLogs = emptyList(),
            incomingBikes = listOf(incoming1, incoming2),
            incomingTrips = listOf(trip1, trip2),
            incomingServiceItems = emptyList(),
            incomingServiceLogs = emptyList(),
            incomingChargingLogs = emptyList()
        )
        assertEquals(2, plan.bikesToInsert.size)
        assertEquals(1L, plan.tripsToInsert[0].bikeId)
        assertEquals(2L, plan.tripsToInsert[1].bikeId)
        assertEquals(0, plan.skippedDuplicates)
    }
}
