package com.evspeed.app.backup

import com.evspeed.app.data.BikeEntity
import com.evspeed.app.data.ChargingPresetEntity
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

    @Test
    fun `round trip preserves cockpit display toggles and clamps out-of-range soc`() {
        val original = BackupPayload(
            exportedAtMillis = 1_700_000_500_000L,
            appVersion = "1.4.1",
            baseOdometerKm = 500.0,
            isDarkTheme = true,
            githubRepo = "binolus/ev-speed",
            inclinometerZeroDeg = 1.5f,
            autoUpdateNotifyEnabled = false,
            showPanelSpeedoEstimate = false,
            showCockpitTrip = false,
            showCockpitDuration = true,
            showCockpitBattery = false,
            showCockpitRange = true,
            showCockpitAvgEfficiency = false,
            trips = listOf(
                TripEntity(
                    id = 1L,
                    startedAtMillis = 1000L,
                    endedAtMillis = 2000L,
                    distanceMeters = 1000.0,
                    durationMillis = 1000L,
                    avgSpeedKmh = 30f,
                    topSpeedKmh = 40f,
                    startLat = -6.9,
                    startLng = 107.6,
                    endLat = -6.91,
                    endLng = 107.61,
                    startAddress = "A",
                    endAddress = "B",
                    routeJson = "[]",
                    startSocPct = 150,
                    endSocPct = -10
                )
            ),
            serviceItems = emptyList(),
            serviceLogs = emptyList()
        )
        val decoded = BackupCodec.decode(BackupCodec.encode(original))
        assertEquals(1.5f, decoded.inclinometerZeroDeg, 0.001f)
        assertFalse(decoded.autoUpdateNotifyEnabled)
        assertFalse(decoded.showPanelSpeedoEstimate)
        assertFalse(decoded.showCockpitTrip)
        assertFalse(decoded.showCockpitBattery)
        assertFalse(decoded.showCockpitAvgEfficiency)
        assertEquals(100, decoded.trips[0].startSocPct)
        assertEquals(0, decoded.trips[0].endSocPct)
    }

    @Test
    fun `round trip preserves riderSimExpiryMillis and trip whKmCalibrated`() {
        val original = BackupPayload(
            exportedAtMillis = 1_700_000_500_000L,
            appVersion = "1.4.4",
            baseOdometerKm = 500.0,
            isDarkTheme = true,
            githubRepo = "binolus/ev-speed",
            riderSimExpiryMillis = 1_800_000_000_000L,
            trips = listOf(
                TripEntity(
                    id = 2L,
                    startedAtMillis = 1000L,
                    endedAtMillis = 2000L,
                    distanceMeters = 5000.0,
                    durationMillis = 1000L,
                    avgSpeedKmh = 30f,
                    topSpeedKmh = 40f,
                    startLat = -6.9,
                    startLng = 107.6,
                    endLat = -6.91,
                    endLng = 107.61,
                    startAddress = "A",
                    endAddress = "B",
                    routeJson = "[]",
                    startSocPct = 90,
                    endSocPct = 80,
                    whKmCalibrated = true
                )
            ),
            serviceItems = emptyList(),
            serviceLogs = emptyList()
        )
        val decoded = BackupCodec.decode(BackupCodec.encode(original))
        assertEquals(1_800_000_000_000L, decoded.riderSimExpiryMillis)
        assertEquals(true, decoded.trips[0].whKmCalibrated)
    }

    @Test
    fun `round trip preserves v145 petrol baseline bike battery fields and charging presets`() {
        val original = BackupPayload(
            exportedAtMillis = 1_700_000_500_000L,
            appVersion = "1.4.5",
            baseOdometerKm = 100.0,
            isDarkTheme = true,
            githubRepo = "binolus/ev-speed",
            petrolKmPerLiter = 38.5,
            petrolPriceIdrPerLiter = 13_500L,
            bikes = listOf(
                BikeEntity(
                    id = 1L,
                    name = "EV Test",
                    batteryChemistry = BikeEntity.BATTERY_CHEM_LFP,
                    ratedCycles = 2500,
                    initialBatteryCycles = 42.5,
                    chargerWattage = 840
                )
            ),
            chargingPresets = listOf(
                ChargingPresetEntity(
                    id = 1L,
                    label = "Home PLN",
                    tariffIdrPerKwh = 1699,
                    usesDefaultTariff = true,
                    locationLabel = "Home",
                    sortOrder = 0
                ),
                ChargingPresetEntity(
                    id = 2L,
                    label = "Office Free",
                    tariffIdrPerKwh = 0,
                    usesDefaultTariff = false,
                    locationLabel = "Office",
                    sortOrder = 1
                )
            ),
            trips = emptyList(),
            serviceItems = emptyList(),
            serviceLogs = emptyList()
        )
        val decoded = BackupCodec.decode(BackupCodec.encode(original))
        assertEquals(38.5, decoded.petrolKmPerLiter, 0.001)
        assertEquals(13_500L, decoded.petrolPriceIdrPerLiter)
        assertEquals(BikeEntity.BATTERY_CHEM_LFP, decoded.bikes[0].batteryChemistry)
        assertEquals(2500, decoded.bikes[0].ratedCycles)
        assertEquals(42.5, decoded.bikes[0].initialBatteryCycles, 0.001)
        assertEquals(840, decoded.bikes[0].chargerWattage)
        assertEquals(2, decoded.chargingPresets.size)
        assertEquals(true, decoded.chargingPresets[0].usesDefaultTariff)
        assertEquals(0, decoded.chargingPresets[1].tariffIdrPerKwh)
        assertEquals(true, decoded.hasChargingPresets)
    }
}
