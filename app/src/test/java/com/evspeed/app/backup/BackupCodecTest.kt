package com.evspeed.app.backup

import com.evspeed.app.data.ServiceItemEntity
import com.evspeed.app.data.ServiceLogEntity
import com.evspeed.app.data.TripEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class BackupCodecTest {

    @Test
    fun `round trip preserves trips service items logs and settings`() {
        val original = BackupPayload(
            exportedAtMillis = 1_700_000_500_000L,
            appVersion = "0.2.0",
            baseOdometerKm = 1234.5,
            isDarkTheme = false,
            githubRepo = "binolus/ev-speed",
            trips = listOf(
                TripEntity(
                    id = 10L,
                    startedAtMillis = 1_700_000_000_000L,
                    endedAtMillis = 1_700_000_600_000L,
                    distanceMeters = 8420.5,
                    durationMillis = 600_000L,
                    avgSpeedKmh = 35.2f,
                    topSpeedKmh = 58.0f,
                    startLat = -6.91,
                    startLng = 107.61,
                    endLat = -6.82,
                    endLng = 107.62,
                    startAddress = "Cimahi",
                    endAddress = "Lembang",
                    routeJson = "[[-6.91,107.61,35.2,1700000000000]]"
                )
            ),
            serviceItems = listOf(
                ServiceItemEntity(
                    id = 3L,
                    name = "Kampas Rem Depan",
                    intervalKm = 6000,
                    intervalDays = 180,
                    lastServiceOdometerKm = 1000.0,
                    lastServiceDateMillis = 1_699_000_000_000L,
                    notes = "Cek rutin"
                )
            ),
            serviceLogs = listOf(
                ServiceLogEntity(
                    id = 5L,
                    serviceItemId = 3L,
                    itemName = "Kampas Rem Depan",
                    serviceDateMillis = 1_699_000_000_000L,
                    odometerKm = 1000.0,
                    costIdr = 95000L,
                    notes = "Ganti baru"
                )
            )
        )

        val encoded = BackupCodec.encode(original)
        val decoded = BackupCodec.decode(encoded)

        assertEquals(original.baseOdometerKm, decoded.baseOdometerKm, 0.001)
        assertFalse(decoded.isDarkTheme)
        assertEquals("binolus/ev-speed", decoded.githubRepo)
        assertEquals(1, decoded.trips.size)
        assertEquals("Cimahi", decoded.trips[0].startAddress)
        assertEquals(1, decoded.serviceItems.size)
        assertEquals(6000, decoded.serviceItems[0].intervalKm)
        assertEquals(1, decoded.serviceLogs.size)
        assertEquals(95000L, decoded.serviceLogs[0].costIdr)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects invalid json input`() {
        BackupCodec.decode("{not-valid")
    }
}
