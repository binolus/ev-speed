package com.evspeed.app.backup

import com.evspeed.app.data.BikeEntity
import com.evspeed.app.data.ChargingLogEntity
import com.evspeed.app.data.ServiceItemEntity
import com.evspeed.app.data.ServiceLogEntity
import com.evspeed.app.data.TripEntity

enum class RestoreMode {
    REPLACE,
    MERGE
}

data class BackupMergePlan(
    val bikesToInsert: List<BikeEntity>,
    val tripsToInsert: List<TripEntity>,
    val serviceItemsToInsert: List<ServiceItemEntity>,
    val serviceLogsToInsert: List<ServiceLogEntity>,
    val chargingLogsToInsert: List<ChargingLogEntity>,
    val skippedDuplicates: Int
)

object BackupMerger {

    fun computeMergePlan(
        existingBikes: List<BikeEntity>,
        existingTrips: List<TripEntity>,
        existingServiceItems: List<ServiceItemEntity>,
        existingServiceLogs: List<ServiceLogEntity>,
        existingChargingLogs: List<ChargingLogEntity>,
        incomingBikes: List<BikeEntity>,
        incomingTrips: List<TripEntity>,
        incomingServiceItems: List<ServiceItemEntity>,
        incomingServiceLogs: List<ServiceLogEntity>,
        incomingChargingLogs: List<ChargingLogEntity>
    ): BackupMergePlan {
        var skipped = 0

        // 1. Match incoming bikes to existing bikes by (name, plate) or name when plate is blank
        val bikeIdMap = HashMap<Long, Long>()
        val bikesToInsert = ArrayList<BikeEntity>()
        var nextBikeId = (existingBikes.maxOfOrNull { it.id } ?: 0L) + 1L

        val availableExistingBikes = existingBikes.toMutableList()
        for (incBike in incomingBikes) {
            val incName = incBike.name.trim().lowercase()
            val incPlate = incBike.plateNumber.trim().lowercase()
            val match = availableExistingBikes.firstOrNull { ex ->
                val exName = ex.name.trim().lowercase()
                val exPlate = ex.plateNumber.trim().lowercase()
                if (incPlate.isNotEmpty() && exPlate.isNotEmpty()) {
                    exName == incName && exPlate == incPlate
                } else {
                    exName == incName
                }
            }
            if (match != null) {
                bikeIdMap[incBike.id] = match.id
                skipped++
            } else {
                val assignedId = nextBikeId++
                bikeIdMap[incBike.id] = assignedId
                val newBike = incBike.copy(id = assignedId)
                bikesToInsert.add(newBike)
                availableExistingBikes.add(newBike)
            }
        }

        val fallbackBikeId = existingBikes.firstOrNull()?.id
            ?: bikesToInsert.firstOrNull()?.id
            ?: 1L

        fun remapBikeId(rawBikeId: Long): Long = bikeIdMap[rawBikeId] ?: fallbackBikeId

        // 2. Deduplicate trips by (remappedBikeId, startedAtMillis, endedAtMillis)
        val existingTripKeys = existingTrips
            .mapTo(HashSet()) { Triple(it.bikeId, it.startedAtMillis, it.endedAtMillis) }
        val tripsToInsert = ArrayList<TripEntity>()
        for (trip in incomingTrips) {
            val mappedBikeId = remapBikeId(trip.bikeId)
            val key = Triple(mappedBikeId, trip.startedAtMillis, trip.endedAtMillis)
            if (existingTripKeys.add(key)) {
                tripsToInsert.add(trip.copy(id = 0L, bikeId = mappedBikeId))
            } else {
                skipped++
            }
        }

        // 3. Deduplicate service items by (remappedBikeId, normalizedName)
        val existingItemKeys = HashMap<Pair<Long, String>, Long>()
        for (item in existingServiceItems) {
            existingItemKeys[item.bikeId to item.name.trim().lowercase()] = item.id
        }
        val itemIdMap = HashMap<Long, Long>()
        val serviceItemsToInsert = ArrayList<ServiceItemEntity>()
        var nextItemId = (existingServiceItems.maxOfOrNull { it.id } ?: 0L) + 1L

        for (item in incomingServiceItems) {
            val mappedBikeId = remapBikeId(item.bikeId)
            val key = mappedBikeId to item.name.trim().lowercase()
            val existingId = existingItemKeys[key]
            if (existingId != null) {
                itemIdMap[item.id] = existingId
                skipped++
            } else {
                val assignedId = nextItemId++
                existingItemKeys[key] = assignedId
                itemIdMap[item.id] = assignedId
                serviceItemsToInsert.add(item.copy(id = assignedId, bikeId = mappedBikeId))
            }
        }

        // 4. Deduplicate service logs by (remappedBikeId, serviceDateMillis, normalizedItemName)
        val existingLogKeys = existingServiceLogs
            .mapTo(HashSet()) { Triple(it.bikeId, it.serviceDateMillis, it.itemName.trim().lowercase()) }
        val serviceLogsToInsert = ArrayList<ServiceLogEntity>()
        for (log in incomingServiceLogs) {
            val mappedBikeId = remapBikeId(log.bikeId)
            val mappedItemId = itemIdMap[log.serviceItemId] ?: log.serviceItemId
            val key = Triple(mappedBikeId, log.serviceDateMillis, log.itemName.trim().lowercase())
            if (existingLogKeys.add(key)) {
                serviceLogsToInsert.add(
                    log.copy(
                        id = 0L,
                        bikeId = mappedBikeId,
                        serviceItemId = mappedItemId
                    )
                )
            } else {
                skipped++
            }
        }

        // 5. Deduplicate charging logs by (remappedBikeId, chargedAtMillis, startSocPct, endSocPct)
        val existingChargeKeys = existingChargingLogs
            .mapTo(HashSet()) { ChargeKey(it.bikeId, it.chargedAtMillis, it.startSocPct, it.endSocPct) }
        val chargingLogsToInsert = ArrayList<ChargingLogEntity>()
        for (charge in incomingChargingLogs) {
            val mappedBikeId = remapBikeId(charge.bikeId)
            val key = ChargeKey(mappedBikeId, charge.chargedAtMillis, charge.startSocPct, charge.endSocPct)
            if (existingChargeKeys.add(key)) {
                chargingLogsToInsert.add(charge.copy(id = 0L, bikeId = mappedBikeId))
            } else {
                skipped++
            }
        }

        return BackupMergePlan(
            bikesToInsert = bikesToInsert,
            tripsToInsert = tripsToInsert,
            serviceItemsToInsert = serviceItemsToInsert,
            serviceLogsToInsert = serviceLogsToInsert,
            chargingLogsToInsert = chargingLogsToInsert,
            skippedDuplicates = skipped
        )
    }

    private data class ChargeKey(
        val bikeId: Long,
        val chargedAtMillis: Long,
        val startSocPct: Int,
        val endSocPct: Int
    )
}
