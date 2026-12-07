package com.evspeed.app.backup

import com.evspeed.app.data.ChargingLogEntity
import com.evspeed.app.data.RideMode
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
    val rideModeCode: String = RideMode.NORMAL.code,
    val lastSocPct: Int = 100,
    val electricityTariffIdr: Int = 1699,
    val speedoRefPanelKmh: Float = 0f,
    val speedoRefGpsKmh: Float = 0f,
    val trips: List<TripEntity>,
    val serviceItems: List<ServiceItemEntity>,
    val serviceLogs: List<ServiceLogEntity>,
    val chargingLogs: List<ChargingLogEntity> = emptyList()
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 2
    }
}

object BackupCodec {

    fun encode(payload: BackupPayload): String {
        val root = JSONObject().apply {
            put("schemaVersion", payload.schemaVersion)
            put("exportedAtMillis", payload.exportedAtMillis)
            put("appVersion", payload.appVersion)
            put("settings", JSONObject().apply {
                put("baseOdometerKm", payload.baseOdometerKm)
                put("isDarkTheme", payload.isDarkTheme)
                put("githubRepo", payload.githubRepo)
                put("language", payload.languageCode)
                put("batteryVoltage", payload.batteryVoltage)
                put("batteryAh", payload.batteryAh)
                put("rideMode", payload.rideModeCode)
                put("lastSocPct", payload.lastSocPct)
                put("electricityTariffIdr", payload.electricityTariffIdr)
                put("speedoRefPanelKmh", payload.speedoRefPanelKmh.toDouble())
                put("speedoRefGpsKmh", payload.speedoRefGpsKmh.toDouble())
            })
            put("trips", JSONArray().apply {
                payload.trips.forEach { t ->
                    put(JSONObject().apply {
                        put("id", t.id)
                        put("startedAtMillis", t.startedAtMillis)
                        put("endedAtMillis", t.endedAtMillis)
                        put("distanceMeters", t.distanceMeters)
                        put("durationMillis", t.durationMillis)
                        put("avgSpeedKmh", t.avgSpeedKmh.toDouble())
                        put("topSpeedKmh", t.topSpeedKmh.toDouble())
                        put("startLat", t.startLat)
                        put("startLng", t.startLng)
                        put("endLat", t.endLat)
                        put("endLng", t.endLng)
                        put("startAddress", t.startAddress)
                        put("endAddress", t.endAddress)
                        put("routeJson", t.routeJson)
                        if (t.startSocPct != null) put("startSocPct", t.startSocPct) else put("startSocPct", JSONObject.NULL)
                        if (t.endSocPct != null) put("endSocPct", t.endSocPct) else put("endSocPct", JSONObject.NULL)
                    })
                }
            })
            put("serviceItems", JSONArray().apply {
                payload.serviceItems.forEach { item ->
                    put(JSONObject().apply {
                        put("id", item.id)
                        put("name", item.name)
                        if (item.intervalKm != null) put("intervalKm", item.intervalKm) else put("intervalKm", JSONObject.NULL)
                        if (item.intervalDays != null) put("intervalDays", item.intervalDays) else put("intervalDays", JSONObject.NULL)
                        put("lastServiceOdometerKm", item.lastServiceOdometerKm)
                        put("lastServiceDateMillis", item.lastServiceDateMillis)
                        put("notes", item.notes)
                    })
                }
            })
            put("serviceLogs", JSONArray().apply {
                payload.serviceLogs.forEach { log ->
                    put(JSONObject().apply {
                        put("id", log.id)
                        put("serviceItemId", log.serviceItemId)
                        put("itemName", log.itemName)
                        put("serviceDateMillis", log.serviceDateMillis)
                        put("odometerKm", log.odometerKm)
                        put("costIdr", log.costIdr)
                        put("notes", log.notes)
                    })
                }
            })
            put("chargingLogs", JSONArray().apply {
                payload.chargingLogs.forEach { c ->
                    put(JSONObject().apply {
                        put("id", c.id)
                        put("chargedAtMillis", c.chargedAtMillis)
                        put("startSocPct", c.startSocPct)
                        put("endSocPct", c.endSocPct)
                        put("energyKwh", c.energyKwh)
                        put("tariffIdrPerKwh", c.tariffIdrPerKwh)
                        put("costIdr", c.costIdr)
                        put("durationMinutes", c.durationMinutes)
                        put("odometerKm", c.odometerKm)
                        put("notes", c.notes)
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
        val appVersion = root.optString("appVersion", "0.3.0")

        val settingsObj = root.optJSONObject("settings") ?: JSONObject()
        val baseOdometerKm = settingsObj.optDouble("baseOdometerKm", 0.0).let {
            if (it.isFinite() && it >= 0.0) it else 0.0
        }
        val isDarkTheme = settingsObj.optBoolean("isDarkTheme", true)
        val githubRepo = settingsObj.optString("githubRepo", "binolus/ev-speed")
            .ifBlank { "binolus/ev-speed" }
        val languageCode = settingsObj.optString("language", "id").ifBlank { "id" }
        val batteryVoltage = settingsObj.optDouble("batteryVoltage", 72.0).let {
            if (it.isFinite() && it > 0.0) it else 72.0
        }
        val batteryAh = settingsObj.optDouble("batteryAh", 48.0).let {
            if (it.isFinite() && it > 0.0) it else 48.0
        }
        val rideModeCode = settingsObj.optString("rideMode", RideMode.NORMAL.code)
        val lastSocPct = settingsObj.optInt("lastSocPct", 100).coerceIn(0, 100)
        val electricityTariffIdr = settingsObj.optInt("electricityTariffIdr", 1699).coerceAtLeast(0)
        val speedoRefPanelKmh = settingsObj.optDouble("speedoRefPanelKmh", 0.0).toFloat().coerceAtLeast(0f)
        val speedoRefGpsKmh = settingsObj.optDouble("speedoRefGpsKmh", 0.0).toFloat().coerceAtLeast(0f)

        val tripsArr = root.optJSONArray("trips") ?: JSONArray()
        val trips = ArrayList<TripEntity>(tripsArr.length())
        for (i in 0 until tripsArr.length()) {
            val o = tripsArr.getJSONObject(i)
            val startSoc = if (o.has("startSocPct") && !o.isNull("startSocPct")) o.optInt("startSocPct") else null
            val endSoc = if (o.has("endSocPct") && !o.isNull("endSocPct")) o.optInt("endSocPct") else null
            trips.add(
                TripEntity(
                    id = o.optLong("id", 0L),
                    startedAtMillis = o.getLong("startedAtMillis"),
                    endedAtMillis = o.getLong("endedAtMillis"),
                    distanceMeters = o.getDouble("distanceMeters"),
                    durationMillis = o.getLong("durationMillis"),
                    avgSpeedKmh = o.optDouble("avgSpeedKmh", 0.0).toFloat(),
                    topSpeedKmh = o.optDouble("topSpeedKmh", 0.0).toFloat(),
                    startLat = o.getDouble("startLat"),
                    startLng = o.getDouble("startLng"),
                    endLat = o.getDouble("endLat"),
                    endLng = o.getDouble("endLng"),
                    startAddress = o.optString("startAddress", ""),
                    endAddress = o.optString("endAddress", ""),
                    routeJson = o.optString("routeJson", "[]"),
                    startSocPct = startSoc,
                    endSocPct = endSoc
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
                    id = o.optLong("id", 0L),
                    name = o.getString("name"),
                    intervalKm = intervalKm,
                    intervalDays = intervalDays,
                    lastServiceOdometerKm = o.optDouble("lastServiceOdometerKm", 0.0),
                    lastServiceDateMillis = o.optLong("lastServiceDateMillis", 0L),
                    notes = o.optString("notes", "")
                )
            )
        }

        val logsArr = root.optJSONArray("serviceLogs") ?: JSONArray()
        val serviceLogs = ArrayList<ServiceLogEntity>(logsArr.length())
        for (i in 0 until logsArr.length()) {
            val o = logsArr.getJSONObject(i)
            serviceLogs.add(
                ServiceLogEntity(
                    id = o.optLong("id", 0L),
                    serviceItemId = o.optLong("serviceItemId", 0L),
                    itemName = o.getString("itemName"),
                    serviceDateMillis = o.optLong("serviceDateMillis", 0L),
                    odometerKm = o.optDouble("odometerKm", 0.0),
                    costIdr = o.optLong("costIdr", 0L),
                    notes = o.optString("notes", "")
                )
            )
        }

        val chargingArr = root.optJSONArray("chargingLogs") ?: JSONArray()
        val chargingLogs = ArrayList<ChargingLogEntity>(chargingArr.length())
        for (i in 0 until chargingArr.length()) {
            val o = chargingArr.getJSONObject(i)
            chargingLogs.add(
                ChargingLogEntity(
                    id = o.optLong("id", 0L),
                    chargedAtMillis = o.optLong("chargedAtMillis", 0L),
                    startSocPct = o.optInt("startSocPct", 0),
                    endSocPct = o.optInt("endSocPct", 100),
                    energyKwh = o.optDouble("energyKwh", 0.0),
                    tariffIdrPerKwh = o.optInt("tariffIdrPerKwh", 1699),
                    costIdr = o.optLong("costIdr", 0L),
                    durationMinutes = o.optInt("durationMinutes", 0),
                    odometerKm = o.optDouble("odometerKm", 0.0),
                    notes = o.optString("notes", "")
                )
            )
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
            rideModeCode = rideModeCode,
            lastSocPct = lastSocPct,
            electricityTariffIdr = electricityTariffIdr,
            speedoRefPanelKmh = speedoRefPanelKmh,
            speedoRefGpsKmh = speedoRefGpsKmh,
            trips = trips,
            serviceItems = serviceItems,
            serviceLogs = serviceLogs,
            chargingLogs = chargingLogs
        )
    }
}
