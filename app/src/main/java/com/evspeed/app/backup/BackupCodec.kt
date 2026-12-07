package com.evspeed.app.backup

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
    val trips: List<TripEntity>,
    val serviceItems: List<ServiceItemEntity>,
    val serviceLogs: List<ServiceLogEntity>
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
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
        }
        return root.toString(2)
    }

    fun decode(rawJson: String): BackupPayload {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) {
            throw IllegalArgumentException("File backup kosong.")
        }
        val root = try {
            JSONObject(trimmed)
        } catch (e: Exception) {
            throw IllegalArgumentException("Format file bukan JSON backup EV Speed yang valid.")
        }

        val schemaVersion = root.optInt("schemaVersion", -1)
        if (schemaVersion <= 0 || schemaVersion > BackupPayload.CURRENT_SCHEMA_VERSION) {
            throw IllegalArgumentException("Versi backup ($schemaVersion) tidak didukung.")
        }

        val exportedAtMillis = root.optLong("exportedAtMillis", System.currentTimeMillis())
        val appVersion = root.optString("appVersion", "0.2.0")

        val settingsObj = root.optJSONObject("settings") ?: JSONObject()
        val baseOdometerKm = settingsObj.optDouble("baseOdometerKm", 0.0).let {
            if (it.isFinite() && it >= 0.0) it else 0.0
        }
        val isDarkTheme = settingsObj.optBoolean("isDarkTheme", true)
        val githubRepo = settingsObj.optString("githubRepo", "binolus/ev-speed")
            .ifBlank { "binolus/ev-speed" }
        val languageCode = settingsObj.optString("language", "id").ifBlank { "id" }

        val tripsArr = root.optJSONArray("trips") ?: JSONArray()
        val trips = ArrayList<TripEntity>(tripsArr.length())
        for (i in 0 until tripsArr.length()) {
            val o = tripsArr.getJSONObject(i)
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
                    routeJson = o.optString("routeJson", "[]")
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

        return BackupPayload(
            schemaVersion = schemaVersion,
            exportedAtMillis = exportedAtMillis,
            appVersion = appVersion,
            baseOdometerKm = baseOdometerKm,
            isDarkTheme = isDarkTheme,
            githubRepo = githubRepo,
            languageCode = languageCode,
            trips = trips,
            serviceItems = serviceItems,
            serviceLogs = serviceLogs
        )
    }
}
