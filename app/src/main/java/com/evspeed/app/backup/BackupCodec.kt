package com.evspeed.app.backup

import com.evspeed.app.data.AppSettings
import com.evspeed.app.data.BikeEntity
import com.evspeed.app.data.ChargingLogEntity
import com.evspeed.app.data.ChargingPresetEntity
import com.evspeed.app.data.ServiceItemEntity
import com.evspeed.app.data.ServiceLogEntity
import com.evspeed.app.data.TripEntity
import org.json.JSONArray
import org.json.JSONObject

data class BackupPayload(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val exportedAtMillis: Long,
    val appVersion: String,
    val baseOdometerKm: Double,
    val isDarkTheme: Boolean,
    val githubRepo: String,
    val languageCode: String = "id",
    val batteryVoltage: Double = 72.0,
    val batteryAh: Double = 48.0,
    val avgWhPerKm: Double = 24.0,
    val lastSocPct: Int = 100,
    val electricityTariffIdr: Int = 1699,
    val speedoRefPanelKmh: Float = 0f,
    val speedoRefGpsKmh: Float = 0f,
    val activeBikeId: Long = 1L,
    val autoPauseEnabled: Boolean = true,
    val autoPauseThresholdSec: Int = 10,
    val riderName: String = "Rider EV",
    val gmapsHudEnabled: Boolean = true,
    val autoCalibrateWhKm: Boolean = true,
    val speedLimitKmh: Int = 0,
    val lowBatteryAlertPct: Int = 20,
    val smartKeepScreenOn: Boolean = true,
    val backupReminderEnabled: Boolean = true,
    val inclinometerZeroDeg: Float = 0f,
    val autoUpdateNotifyEnabled: Boolean = true,
    val showPanelSpeedoEstimate: Boolean = true,
    val showCockpitTrip: Boolean = true,
    val showCockpitDuration: Boolean = true,
    val showCockpitBattery: Boolean = true,
    val showCockpitRange: Boolean = true,
    val showCockpitAvgEfficiency: Boolean = true,
    val riderSimExpiryMillis: Long? = null,
    val petrolKmPerLiter: Double = AppSettings.DEFAULT_PETROL_KM_PER_LITER,
    val petrolPriceIdrPerLiter: Long = AppSettings.DEFAULT_PETROL_PRICE_IDR_PER_LITER,
    val bikes: List<BikeEntity> = emptyList(),
    val trips: List<TripEntity>,
    val serviceItems: List<ServiceItemEntity>,
    val serviceLogs: List<ServiceLogEntity>,
    val chargingLogs: List<ChargingLogEntity> = emptyList(),
    val chargingPresets: List<ChargingPresetEntity> = emptyList(),
    val hasChargingPresets: Boolean = false
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 4
    }
}

object BackupCodec {

    private fun JSONObject.putFinite(key: String, value: Double, fallback: Double = 0.0) {
        put(key, if (value.isFinite()) value else fallback)
    }

    private fun JSONObject.putFinite(key: String, value: Float, fallback: Double = 0.0) {
        val d = value.toDouble()
        put(key, if (d.isFinite()) d else fallback)
    }

    private fun JSONObject.optNonNullString(key: String, fallback: String): String {
        return if (has(key) && !isNull(key)) optString(key, fallback) else fallback
    }

    fun encode(payload: BackupPayload): String {
        val root = JSONObject().apply {
            put("schemaVersion", payload.schemaVersion)
            put("exportedAtMillis", payload.exportedAtMillis)
            put("appVersion", payload.appVersion)
            put("settings", JSONObject().apply {
                putFinite("baseOdometerKm", payload.baseOdometerKm)
                put("isDarkTheme", payload.isDarkTheme)
                put("githubRepo", payload.githubRepo)
                put("language", payload.languageCode)
                putFinite("batteryVoltage", payload.batteryVoltage, 72.0)
                putFinite("batteryAh", payload.batteryAh, 48.0)
                putFinite("avgWhPerKm", payload.avgWhPerKm, 24.0)
                put("lastSocPct", payload.lastSocPct)
                put("electricityTariffIdr", payload.electricityTariffIdr)
                putFinite("speedoRefPanelKmh", payload.speedoRefPanelKmh)
                putFinite("speedoRefGpsKmh", payload.speedoRefGpsKmh)
                put("activeBikeId", payload.activeBikeId)
                put("autoPauseEnabled", payload.autoPauseEnabled)
                put("autoPauseThresholdSec", payload.autoPauseThresholdSec)
                put("riderName", payload.riderName)
                put("gmapsHudEnabled", payload.gmapsHudEnabled)
                put("autoCalibrateWhKm", payload.autoCalibrateWhKm)
                put("speedLimitKmh", payload.speedLimitKmh)
                put("lowBatteryAlertPct", payload.lowBatteryAlertPct)
                put("smartKeepScreenOn", payload.smartKeepScreenOn)
                put("backupReminderEnabled", payload.backupReminderEnabled)
                putFinite("inclinometerZeroDeg", payload.inclinometerZeroDeg)
                put("autoUpdateNotifyEnabled", payload.autoUpdateNotifyEnabled)
                put("showPanelSpeedoEstimate", payload.showPanelSpeedoEstimate)
                put("showCockpitTrip", payload.showCockpitTrip)
                put("showCockpitDuration", payload.showCockpitDuration)
                put("showCockpitBattery", payload.showCockpitBattery)
                put("showCockpitRange", payload.showCockpitRange)
                put("showCockpitAvgEfficiency", payload.showCockpitAvgEfficiency)
                if (payload.riderSimExpiryMillis != null) put("riderSimExpiryMillis", payload.riderSimExpiryMillis) else put("riderSimExpiryMillis", JSONObject.NULL)
                putFinite("petrolKmPerLiter", payload.petrolKmPerLiter, AppSettings.DEFAULT_PETROL_KM_PER_LITER)
                put("petrolPriceIdrPerLiter", payload.petrolPriceIdrPerLiter)
            })
            put("bikes", JSONArray().apply {
                payload.bikes.forEach { b ->
                    put(JSONObject().apply {
                        put("id", b.id)
                        put("name", b.name)
                        put("plateNumber", b.plateNumber)
                        putFinite("baseOdometerKm", b.baseOdometerKm)
                        putFinite("batteryVoltage", b.batteryVoltage, 72.0)
                        putFinite("batteryAh", b.batteryAh, 48.0)
                        putFinite("avgWhPerKm", b.avgWhPerKm, 24.0)
                        put("lastSocPct", b.lastSocPct)
                        putFinite("speedoRefPanelKmh", b.speedoRefPanelKmh)
                        putFinite("speedoRefGpsKmh", b.speedoRefGpsKmh)
                        if (b.stnkExpiryMillis != null) put("stnkExpiryMillis", b.stnkExpiryMillis) else put("stnkExpiryMillis", JSONObject.NULL)
                        if (b.plateExpiryMillis != null) put("plateExpiryMillis", b.plateExpiryMillis) else put("plateExpiryMillis", JSONObject.NULL)
                        if (b.simExpiryMillis != null) put("simExpiryMillis", b.simExpiryMillis) else put("simExpiryMillis", JSONObject.NULL)
                        put("batteryChemistry", b.batteryChemistry)
                        put("ratedCycles", b.ratedCycles)
                        putFinite("initialBatteryCycles", b.initialBatteryCycles)
                        put("chargerWattage", b.chargerWattage)
                    })
                }
            })
            put("trips", JSONArray().apply {
                payload.trips.forEach { t ->
                    put(JSONObject().apply {
                        put("id", t.id)
                        put("bikeId", t.bikeId)
                        put("startedAtMillis", t.startedAtMillis)
                        put("endedAtMillis", t.endedAtMillis)
                        putFinite("distanceMeters", t.distanceMeters)
                        put("durationMillis", t.durationMillis)
                        putFinite("avgSpeedKmh", t.avgSpeedKmh)
                        putFinite("topSpeedKmh", t.topSpeedKmh)
                        putFinite("startLat", t.startLat)
                        putFinite("startLng", t.startLng)
                        putFinite("endLat", t.endLat)
                        putFinite("endLng", t.endLng)
                        put("startAddress", t.startAddress)
                        put("endAddress", t.endAddress)
                        put("routeJson", t.routeJson)
                        if (t.startSocPct != null) put("startSocPct", t.startSocPct) else put("startSocPct", JSONObject.NULL)
                        if (t.endSocPct != null) put("endSocPct", t.endSocPct) else put("endSocPct", JSONObject.NULL)
                        put("whKmCalibrated", t.whKmCalibrated)
                    })
                }
            })
            put("serviceItems", JSONArray().apply {
                payload.serviceItems.forEach { item ->
                    put(JSONObject().apply {
                        put("id", item.id)
                        put("bikeId", item.bikeId)
                        put("name", item.name)
                        if (item.intervalKm != null) put("intervalKm", item.intervalKm) else put("intervalKm", JSONObject.NULL)
                        if (item.intervalDays != null) put("intervalDays", item.intervalDays) else put("intervalDays", JSONObject.NULL)
                        put("lastServiceOdometerKm", item.lastServiceOdometerKm.takeIf { it.isFinite() } ?: 0.0)
                        put("lastServiceDateMillis", item.lastServiceDateMillis)
                        put("notes", item.notes)
                    })
                }
            })
            put("serviceLogs", JSONArray().apply {
                payload.serviceLogs.forEach { log ->
                    put(JSONObject().apply {
                        put("id", log.id)
                        put("bikeId", log.bikeId)
                        put("serviceItemId", log.serviceItemId)
                        put("itemName", log.itemName)
                        put("serviceDateMillis", log.serviceDateMillis)
                        putFinite("odometerKm", log.odometerKm)
                        put("costIdr", log.costIdr)
                        put("notes", log.notes)
                    })
                }
            })
            put("chargingLogs", JSONArray().apply {
                payload.chargingLogs.forEach { c ->
                    put(JSONObject().apply {
                        put("id", c.id)
                        put("bikeId", c.bikeId)
                        put("chargedAtMillis", c.chargedAtMillis)
                        put("startSocPct", c.startSocPct)
                        put("endSocPct", c.endSocPct)
                        putFinite("energyKwh", c.energyKwh)
                        put("tariffIdrPerKwh", c.tariffIdrPerKwh)
                        put("costIdr", c.costIdr)
                        put("durationMinutes", c.durationMinutes)
                        putFinite("odometerKm", c.odometerKm)
                        put("notes", c.notes)
                        put("locationLabel", c.locationLabel)
                        if (c.latitude != null && c.latitude.isFinite()) put("latitude", c.latitude) else put("latitude", JSONObject.NULL)
                        if (c.longitude != null && c.longitude.isFinite()) put("longitude", c.longitude) else put("longitude", JSONObject.NULL)
                    })
                }
            })
            put("chargingPresets", JSONArray().apply {
                payload.chargingPresets.forEach { p ->
                    put(JSONObject().apply {
                        put("id", p.id)
                        put("label", p.label)
                        put("tariffIdrPerKwh", p.tariffIdrPerKwh)
                        put("usesDefaultTariff", p.usesDefaultTariff)
                        put("locationLabel", p.locationLabel)
                        put("sortOrder", p.sortOrder)
                    })
                }
            })
        }
        return root.toString(2)
    }

    fun decode(rawJson: String): BackupPayload {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) {
            throw IllegalArgumentException("Backup file is empty.")
        }
        val root = try {
            JSONObject(trimmed)
        } catch (e: Exception) {
            throw IllegalArgumentException("Invalid EV Speed backup JSON file.")
        }

        val schemaVersion = root.optInt("schemaVersion", -1)
        if (schemaVersion <= 0 || schemaVersion > BackupPayload.CURRENT_SCHEMA_VERSION) {
            throw IllegalArgumentException("Unsupported backup version ($schemaVersion).")
        }

        val exportedAtMillis = root.optLong("exportedAtMillis", System.currentTimeMillis())
        val appVersion = root.optString("appVersion", "0.4.0")

        val settingsObj = root.optJSONObject("settings") ?: JSONObject()
        val baseOdometerKm = settingsObj.optDouble("baseOdometerKm", 0.0).let {
            if (it.isFinite() && it >= 0.0) it else 0.0
        }
        val isDarkTheme = settingsObj.optBoolean("isDarkTheme", true)
        val githubRepo = settingsObj.optNonNullString("githubRepo", "binolus/ev-speed")
            .ifBlank { "binolus/ev-speed" }
        val languageCode = settingsObj.optNonNullString("language", "id").ifBlank { "id" }
        val batteryVoltage = settingsObj.optDouble("batteryVoltage", 72.0).let {
            if (it.isFinite() && it > 0.0) it else 72.0
        }
        val batteryAh = settingsObj.optDouble("batteryAh", 48.0).let {
            if (it.isFinite() && it > 0.0) it else 48.0
        }
        val avgWhPerKm = settingsObj.optDouble("avgWhPerKm", 24.0).let {
            if (it.isFinite() && it > 0.0) it else 24.0
        }
        val lastSocPct = settingsObj.optInt("lastSocPct", 100).coerceIn(0, 100)
        val electricityTariffIdr = settingsObj.optInt("electricityTariffIdr", 1699).coerceAtLeast(0)
        val speedoRefPanelKmh = settingsObj.optDouble("speedoRefPanelKmh", 0.0).toFloat()
            .let { if (it.isFinite() && it >= 0f) it else 0f }
        val speedoRefGpsKmh = settingsObj.optDouble("speedoRefGpsKmh", 0.0).toFloat()
            .let { if (it.isFinite() && it >= 0f) it else 0f }
        val activeBikeId = settingsObj.optLong("activeBikeId", 1L).coerceAtLeast(1L)
        val autoPauseEnabled = settingsObj.optBoolean("autoPauseEnabled", true)
        val autoPauseThresholdSec = settingsObj.optInt("autoPauseThresholdSec", 10).coerceIn(3, 120)
        val riderName = settingsObj.optNonNullString("riderName", "Rider EV").ifBlank { "Rider EV" }
        val gmapsHudEnabled = settingsObj.optBoolean("gmapsHudEnabled", true)
        val autoCalibrateWhKm = settingsObj.optBoolean("autoCalibrateWhKm", true)
        val speedLimitKmh = settingsObj.optInt("speedLimitKmh", 0).coerceIn(0, 150)
        val lowBatteryAlertPct = settingsObj.optInt("lowBatteryAlertPct", 20).coerceIn(0, 50)
        val smartKeepScreenOn = settingsObj.optBoolean("smartKeepScreenOn", true)
        val backupReminderEnabled = settingsObj.optBoolean("backupReminderEnabled", true)
        val inclinometerZeroDeg = settingsObj.optDouble("inclinometerZeroDeg", 0.0).toFloat()
            .let { if (it.isFinite()) it else 0f }
        val autoUpdateNotifyEnabled = settingsObj.optBoolean("autoUpdateNotifyEnabled", true)
        val showPanelSpeedoEstimate = settingsObj.optBoolean("showPanelSpeedoEstimate", true)
        val showCockpitTrip = settingsObj.optBoolean("showCockpitTrip", true)
        val showCockpitDuration = settingsObj.optBoolean("showCockpitDuration", true)
        val showCockpitBattery = settingsObj.optBoolean("showCockpitBattery", true)
        val showCockpitRange = settingsObj.optBoolean("showCockpitRange", true)
        val showCockpitAvgEfficiency = settingsObj.optBoolean("showCockpitAvgEfficiency", true)
        val riderSimExpiryMillis = if (settingsObj.has("riderSimExpiryMillis") && !settingsObj.isNull("riderSimExpiryMillis")) {
            settingsObj.optLong("riderSimExpiryMillis", 0L).takeIf { it > 0L }
        } else null
        val petrolKmPerLiter = settingsObj.optDouble("petrolKmPerLiter", AppSettings.DEFAULT_PETROL_KM_PER_LITER).let {
            if (it.isFinite() && it in 5.0..200.0) it else AppSettings.DEFAULT_PETROL_KM_PER_LITER
        }
        val petrolPriceIdrPerLiter = settingsObj.optLong("petrolPriceIdrPerLiter", AppSettings.DEFAULT_PETROL_PRICE_IDR_PER_LITER).let {
            if (it in 1_000L..100_000L) it else AppSettings.DEFAULT_PETROL_PRICE_IDR_PER_LITER
        }

        try {
            val bikesArr = root.optJSONArray("bikes") ?: JSONArray()
            val bikes = ArrayList<BikeEntity>(bikesArr.length())
            for (i in 0 until bikesArr.length()) {
                val o = bikesArr.getJSONObject(i)
                bikes.add(
                    BikeEntity(
                        id = o.optLong("id", 0L).coerceAtLeast(0L),
                        name = o.optString("name", "Motor EV Utama").ifBlank { "Motor EV Utama" },
                        plateNumber = o.optString("plateNumber", ""),
                        baseOdometerKm = o.optDouble("baseOdometerKm", 0.0)
                            .let { if (it.isFinite() && it >= 0.0) it else 0.0 },
                        batteryVoltage = o.optDouble("batteryVoltage", 72.0)
                            .let { if (it.isFinite() && it > 0.0) it.coerceIn(12.0, 200.0) else 72.0 },
                        batteryAh = o.optDouble("batteryAh", 48.0)
                            .let { if (it.isFinite() && it > 0.0) it.coerceIn(1.0, 500.0) else 48.0 },
                        avgWhPerKm = o.optDouble("avgWhPerKm", 24.0)
                            .let { if (it.isFinite() && it > 0.0) it.coerceIn(5.0, 120.0) else 24.0 },
                        lastSocPct = o.optInt("lastSocPct", 100).coerceIn(0, 100),
                        speedoRefPanelKmh = o.optDouble("speedoRefPanelKmh", 0.0).toFloat()
                            .let { if (it.isFinite() && it >= 0f) it else 0f },
                        speedoRefGpsKmh = o.optDouble("speedoRefGpsKmh", 0.0).toFloat()
                            .let { if (it.isFinite() && it >= 0f) it else 0f },
                        stnkExpiryMillis = if (o.has("stnkExpiryMillis") && !o.isNull("stnkExpiryMillis")) o.optLong("stnkExpiryMillis", 0L).takeIf { it > 0L } else null,
                        plateExpiryMillis = if (o.has("plateExpiryMillis") && !o.isNull("plateExpiryMillis")) o.optLong("plateExpiryMillis", 0L).takeIf { it > 0L } else null,
                        simExpiryMillis = if (o.has("simExpiryMillis") && !o.isNull("simExpiryMillis")) o.optLong("simExpiryMillis", 0L).takeIf { it > 0L } else null,
                        batteryChemistry = o.optString("batteryChemistry", BikeEntity.BATTERY_CHEM_NMC)
                            .uppercase()
                            .takeIf { it == BikeEntity.BATTERY_CHEM_NMC || it == BikeEntity.BATTERY_CHEM_LFP || it == BikeEntity.BATTERY_CHEM_CUSTOM }
                            ?: BikeEntity.BATTERY_CHEM_NMC,
                        ratedCycles = o.optInt("ratedCycles", BikeEntity.DEFAULT_NMC_RATED_CYCLES).coerceIn(100, 10_000),
                        initialBatteryCycles = o.optDouble("initialBatteryCycles", 0.0)
                            .let { if (it.isFinite() && it >= 0.0) it.coerceAtMost(20_000.0) else 0.0 },
                        chargerWattage = o.optInt("chargerWattage", 0).coerceIn(0, 22_000)
                    )
                )
            }

            val tripsArr = root.optJSONArray("trips") ?: JSONArray()
            val trips = ArrayList<TripEntity>(tripsArr.length())
            for (i in 0 until tripsArr.length()) {
                val o = tripsArr.getJSONObject(i)
                val startSoc = if (o.has("startSocPct") && !o.isNull("startSocPct")) o.optInt("startSocPct").coerceIn(0, 100) else null
                val endSoc = if (o.has("endSocPct") && !o.isNull("endSocPct")) o.optInt("endSocPct").coerceIn(0, 100) else null
                trips.add(
                    TripEntity(
                        id = o.optLong("id", 0L).coerceAtLeast(0L),
                        startedAtMillis = o.getLong("startedAtMillis"),
                        endedAtMillis = o.getLong("endedAtMillis"),
                        distanceMeters = o.getDouble("distanceMeters")
                            .let { if (it.isFinite() && it >= 0.0) it else 0.0 },
                        durationMillis = o.getLong("durationMillis").coerceAtLeast(0L),
                        avgSpeedKmh = o.optDouble("avgSpeedKmh", 0.0).toFloat()
                            .let { if (it.isFinite() && it >= 0f) it else 0f },
                        topSpeedKmh = o.optDouble("topSpeedKmh", 0.0).toFloat()
                            .let { if (it.isFinite() && it >= 0f) it else 0f },
                        startLat = o.getDouble("startLat").let { if (it.isFinite()) it else 0.0 },
                        startLng = o.getDouble("startLng").let { if (it.isFinite()) it else 0.0 },
                        endLat = o.getDouble("endLat").let { if (it.isFinite()) it else 0.0 },
                        endLng = o.getDouble("endLng").let { if (it.isFinite()) it else 0.0 },
                        startAddress = o.optString("startAddress", ""),
                        endAddress = o.optString("endAddress", ""),
                        routeJson = o.optString("routeJson", "[]"),
                        startSocPct = startSoc,
                        endSocPct = endSoc,
                        bikeId = o.optLong("bikeId", 1L).coerceAtLeast(1L),
                        whKmCalibrated = o.optBoolean("whKmCalibrated", false)
                    )
                )
            }

            val itemsArr = root.optJSONArray("serviceItems") ?: JSONArray()
            val serviceItems = ArrayList<ServiceItemEntity>(itemsArr.length())
            for (i in 0 until itemsArr.length()) {
                val o = itemsArr.getJSONObject(i)
                val intervalKm = if (o.isNull("intervalKm")) null else o.optInt("intervalKm")
                val intervalDays = if (o.isNull("intervalDays")) null else o.optInt("intervalDays")
                serviceItems.add(
                    ServiceItemEntity(
                        id = o.optLong("id", 0L).coerceAtLeast(0L),
                        name = o.getString("name"),
                        intervalKm = intervalKm,
                        intervalDays = intervalDays,
                        lastServiceOdometerKm = o.optDouble("lastServiceOdometerKm", 0.0)
                            .let { if (it.isFinite() && it >= 0.0) it else 0.0 },
                        lastServiceDateMillis = o.optLong("lastServiceDateMillis", 0L).coerceAtLeast(0L),
                        notes = o.optString("notes", ""),
                        bikeId = o.optLong("bikeId", 1L).coerceAtLeast(1L)
                    )
                )
            }

            val logsArr = root.optJSONArray("serviceLogs") ?: JSONArray()
            val serviceLogs = ArrayList<ServiceLogEntity>(logsArr.length())
            for (i in 0 until logsArr.length()) {
                val o = logsArr.getJSONObject(i)
                serviceLogs.add(
                    ServiceLogEntity(
                        id = o.optLong("id", 0L).coerceAtLeast(0L),
                        serviceItemId = o.optLong("serviceItemId", 0L).coerceAtLeast(0L),
                        itemName = o.getString("itemName"),
                        serviceDateMillis = o.optLong("serviceDateMillis", 0L).coerceAtLeast(0L),
                        odometerKm = o.optDouble("odometerKm", 0.0)
                            .let { if (it.isFinite() && it >= 0.0) it else 0.0 },
                        costIdr = o.optLong("costIdr", 0L).coerceAtLeast(0L),
                        notes = o.optString("notes", ""),
                        bikeId = o.optLong("bikeId", 1L).coerceAtLeast(1L)
                    )
                )
            }

            val chargingArr = root.optJSONArray("chargingLogs") ?: JSONArray()
            val chargingLogs = ArrayList<ChargingLogEntity>(chargingArr.length())
            for (i in 0 until chargingArr.length()) {
                val o = chargingArr.getJSONObject(i)
                chargingLogs.add(
                    ChargingLogEntity(
                        id = o.optLong("id", 0L).coerceAtLeast(0L),
                        chargedAtMillis = o.optLong("chargedAtMillis", 0L).coerceAtLeast(0L),
                        startSocPct = o.optInt("startSocPct", 0).coerceIn(0, 100),
                        endSocPct = o.optInt("endSocPct", 100).coerceIn(0, 100),
                        energyKwh = o.optDouble("energyKwh", 0.0)
                            .let { if (it.isFinite() && it >= 0.0) it else 0.0 },
                        tariffIdrPerKwh = o.optInt("tariffIdrPerKwh", 1699).coerceAtLeast(0),
                        costIdr = o.optLong("costIdr", 0L).coerceAtLeast(0L),
                        durationMinutes = o.optInt("durationMinutes", 0).coerceAtLeast(0),
                        odometerKm = o.optDouble("odometerKm", 0.0)
                            .let { if (it.isFinite() && it >= 0.0) it else 0.0 },
                        notes = o.optString("notes", ""),
                        bikeId = o.optLong("bikeId", 1L).coerceAtLeast(1L),
                        locationLabel = o.optString("locationLabel", ""),
                        latitude = if (o.has("latitude") && !o.isNull("latitude")) o.optDouble("latitude").takeIf { it.isFinite() } else null,
                        longitude = if (o.has("longitude") && !o.isNull("longitude")) o.optDouble("longitude").takeIf { it.isFinite() } else null
                    )
                )
            }

            val hasChargingPresets = root.has("chargingPresets") && !root.isNull("chargingPresets")
            val presetsArr = root.optJSONArray("chargingPresets") ?: JSONArray()
            val chargingPresets = ArrayList<ChargingPresetEntity>(presetsArr.length())
            for (i in 0 until presetsArr.length()) {
                val o = presetsArr.getJSONObject(i)
                val label = o.optNonNullString("label", "").trim()
                if (label.isNotEmpty()) {
                    chargingPresets.add(
                        ChargingPresetEntity(
                            id = o.optLong("id", 0L).coerceAtLeast(0L),
                            label = label,
                            tariffIdrPerKwh = o.optInt("tariffIdrPerKwh", 0).coerceAtLeast(0),
                            usesDefaultTariff = o.optBoolean("usesDefaultTariff", false),
                            locationLabel = o.optNonNullString("locationLabel", ""),
                            sortOrder = o.optInt("sortOrder", i).coerceAtLeast(0)
                        )
                    )
                }
            }

            return BackupPayload(
                schemaVersion = schemaVersion,
                exportedAtMillis = exportedAtMillis,
                appVersion = appVersion,
                baseOdometerKm = baseOdometerKm,
                isDarkTheme = isDarkTheme,
                githubRepo = githubRepo,
                languageCode = languageCode,
                batteryVoltage = batteryVoltage,
                batteryAh = batteryAh,
                avgWhPerKm = avgWhPerKm,
                lastSocPct = lastSocPct,
                electricityTariffIdr = electricityTariffIdr,
                speedoRefPanelKmh = speedoRefPanelKmh,
                speedoRefGpsKmh = speedoRefGpsKmh,
                activeBikeId = activeBikeId,
                autoPauseEnabled = autoPauseEnabled,
                autoPauseThresholdSec = autoPauseThresholdSec,
                riderName = riderName,
                gmapsHudEnabled = gmapsHudEnabled,
                autoCalibrateWhKm = autoCalibrateWhKm,
                speedLimitKmh = speedLimitKmh,
                lowBatteryAlertPct = lowBatteryAlertPct,
                smartKeepScreenOn = smartKeepScreenOn,
                backupReminderEnabled = backupReminderEnabled,
                inclinometerZeroDeg = inclinometerZeroDeg,
                autoUpdateNotifyEnabled = autoUpdateNotifyEnabled,
                showPanelSpeedoEstimate = showPanelSpeedoEstimate,
                showCockpitTrip = showCockpitTrip,
                showCockpitDuration = showCockpitDuration,
                showCockpitBattery = showCockpitBattery,
                showCockpitRange = showCockpitRange,
                showCockpitAvgEfficiency = showCockpitAvgEfficiency,
                riderSimExpiryMillis = riderSimExpiryMillis,
                petrolKmPerLiter = petrolKmPerLiter,
                petrolPriceIdrPerLiter = petrolPriceIdrPerLiter,
                bikes = bikes,
                trips = trips,
                serviceItems = serviceItems,
                serviceLogs = serviceLogs,
                chargingLogs = chargingLogs,
                chargingPresets = chargingPresets,
                hasChargingPresets = hasChargingPresets
            )
        } catch (e: Exception) {
            throw IllegalArgumentException("Corrupted EV Speed backup structure: ${e.message ?: "invalid field"}")
        }
    }
}
