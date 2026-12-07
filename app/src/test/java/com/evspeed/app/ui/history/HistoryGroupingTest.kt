package com.evspeed.app.ui.history

import com.evspeed.app.data.AppLanguage
import com.evspeed.app.data.TripEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class HistoryGroupingTest {

    private val jakartaZone = ZoneId.of("Asia/Jakarta")

    @Test
    fun `empty trips returns empty groups`() {
        val result = groupTripsByDate(emptyList(), nowMillis = 1_700_000_000_000L, zoneId = jakartaZone)
        assertTrue(result.isEmpty())
    }

    @Test
    fun `groups trips into today yesterday and formatted date descending`() {
        val now = ZonedDateTime.of(2026, 12, 7, 18, 0, 0, 0, jakartaZone)
        val nowMillis = now.toInstant().toEpochMilli()

        val todayMorning = ZonedDateTime.of(2026, 12, 7, 7, 15, 0, 0, jakartaZone).toInstant().toEpochMilli()
        val todayNoon = ZonedDateTime.of(2026, 12, 7, 12, 30, 0, 0, jakartaZone).toInstant().toEpochMilli()
        val yesterdayTrip = ZonedDateTime.of(2026, 12, 6, 16, 0, 0, 0, jakartaZone).toInstant().toEpochMilli()
        val olderTrip = ZonedDateTime.of(2026, 12, 4, 9, 0, 0, 0, jakartaZone).toInstant().toEpochMilli()

        val trips = listOf(
            fakeTrip(id = 1L, startedAt = olderTrip, distanceMeters = 3200.0),
            fakeTrip(id = 2L, startedAt = todayMorning, distanceMeters = 1500.0),
            fakeTrip(id = 3L, startedAt = yesterdayTrip, distanceMeters = 4800.0),
            fakeTrip(id = 4L, startedAt = todayNoon, distanceMeters = 2500.0)
        )

        val groups = groupTripsByDate(trips, nowMillis = nowMillis, zoneId = jakartaZone)

        assertEquals(3, groups.size)

        assertEquals("Hari Ini", groups[0].headerLabel)
        assertEquals("2026-12-07", groups[0].dateKey)
        assertEquals(4000.0, groups[0].totalDistanceMeters, 0.001)
        assertEquals(listOf(4L, 2L), groups[0].trips.map { it.id })

        assertEquals("Kemarin", groups[1].headerLabel)
        assertEquals("2026-12-06", groups[1].dateKey)
        assertEquals(4800.0, groups[1].totalDistanceMeters, 0.001)
        assertEquals(listOf(3L), groups[1].trips.map { it.id })

        assertEquals("2026-12-04", groups[2].dateKey)
        assertTrue(groups[2].headerLabel.contains("2026"))
        assertEquals(3200.0, groups[2].totalDistanceMeters, 0.001)
    }

    @Test
    fun `uses English labels when AppLanguage EN selected`() {
        val now = ZonedDateTime.of(2026, 12, 7, 18, 0, 0, 0, jakartaZone)
        val nowMillis = now.toInstant().toEpochMilli()
        val todayTrip = ZonedDateTime.of(2026, 12, 7, 8, 0, 0, 0, jakartaZone).toInstant().toEpochMilli()
        val yesterdayTrip = ZonedDateTime.of(2026, 12, 6, 8, 0, 0, 0, jakartaZone).toInstant().toEpochMilli()

        val groups = groupTripsByDate(
            trips = listOf(
                fakeTrip(1L, todayTrip, 1000.0),
                fakeTrip(2L, yesterdayTrip, 2000.0)
            ),
            nowMillis = nowMillis,
            zoneId = jakartaZone,
            language = AppLanguage.EN
        )
        assertEquals("Today", groups[0].headerLabel)
        assertEquals("Yesterday", groups[1].headerLabel)
    }

    private fun fakeTrip(id: Long, startedAt: Long, distanceMeters: Double): TripEntity {
        return TripEntity(
            id = id,
            startedAtMillis = startedAt,
            endedAtMillis = startedAt + 600_000L,
            distanceMeters = distanceMeters,
            durationMillis = 600_000L,
            avgSpeedKmh = 25f,
            topSpeedKmh = 45f,
            startLat = -6.9,
            startLng = 107.6,
            endLat = -6.88,
            endLng = 107.61,
            startAddress = "Asal",
            endAddress = "Tujuan",
            routeJson = "[]"
        )
    }
}
