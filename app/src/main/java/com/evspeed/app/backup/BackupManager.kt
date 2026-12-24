package com.evspeed.app.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.evspeed.app.BuildConfig
import com.evspeed.app.data.AppDatabase
import com.evspeed.app.data.AppLanguage
import com.evspeed.app.data.AppPreferences
import com.evspeed.app.data.BikeEntity
import com.evspeed.app.media.AvatarStorage
import com.evspeed.app.update.UpdateScheduler
import com.evspeed.app.widget.EvSpeedWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class BackupSummary(
    val tripCount: Int,
    val serviceItemCount: Int,
    val serviceLogCount: Int,
    val chargingLogCount: Int,
    val bikeCount: Int,
    val skippedDuplicates: Int = 0
)

object BackupManager {

    suspend fun exportToUri(context: Context, uri: Uri): BackupSummary {
        return withContext(Dispatchers.IO) {
            AppPreferences.init(context)
            val db = AppDatabase.getInstance(context)
            val settings = AppPreferences.settings.value

            val bikes = db.bikeDao().getAllBikesOnce()
            val trips = db.tripDao().getAllTripsOnce()
            val items = db.serviceDao().getAllItemsOnce()
            val logs = db.serviceDao().getAllLogsOnce()
            val chargingLogs = db.chargingDao().getAllLogsOnce()
            val chargingPresets = db.chargingPresetDao().getAllPresetsOnce()

            val payload = BackupPayload(
                exportedAtMillis = System.currentTimeMillis(),
                appVersion = BuildConfig.VERSION_NAME,
                baseOdometerKm = settings.baseOdometerKm,
                isDarkTheme = settings.isDarkTheme,
                githubRepo = settings.githubRepo,
                languageCode = settings.language.code,
                batteryVoltage = settings.batteryVoltage,
                batteryAh = settings.batteryAh,
                avgWhPerKm = settings.avgWhPerKm,
                lastSocPct = settings.lastSocPct,
                electricityTariffIdr = settings.electricityTariffIdr,
                speedoRefPanelKmh = settings.speedoRefPanelKmh,
                speedoRefGpsKmh = settings.speedoRefGpsKmh,
                activeBikeId = settings.activeBikeId,
                autoPauseEnabled = settings.autoPauseEnabled,
                autoPauseThresholdSec = settings.autoPauseThresholdSec,
                riderName = settings.riderName,
                gmapsHudEnabled = settings.gmapsHudEnabled,
                autoCalibrateWhKm = settings.autoCalibrateWhKm,
                speedLimitKmh = settings.speedLimitKmh,
                lowBatteryAlertPct = settings.lowBatteryAlertPct,
                smartKeepScreenOn = settings.smartKeepScreenOn,
                backupReminderEnabled = settings.backupReminderEnabled,
                inclinometerZeroDeg = settings.inclinometerZeroDeg,
                autoUpdateNotifyEnabled = settings.autoUpdateNotifyEnabled,
                showPanelSpeedoEstimate = settings.showPanelSpeedoEstimate,
                showCockpitTrip = settings.showCockpitTrip,
                showCockpitDuration = settings.showCockpitDuration,
                showCockpitBattery = settings.showCockpitBattery,
                showCockpitRange = settings.showCockpitRange,
                showCockpitAvgEfficiency = settings.showCockpitAvgEfficiency,
                riderSimExpiryMillis = settings.riderSimExpiryMillis,
                petrolKmPerLiter = settings.petrolKmPerLiter,
                petrolPriceIdrPerLiter = settings.petrolPriceIdrPerLiter,
                bikes = bikes,
                trips = trips,
                serviceItems = items,
                serviceLogs = logs,
                chargingLogs = chargingLogs,
                chargingPresets = chargingPresets,
                hasChargingPresets = true
            )
            val json = BackupCodec.encode(payload)

            val outStream = (runCatching { context.contentResolver.openOutputStream(uri, "wt") }.getOrNull()
                ?: context.contentResolver.openOutputStream(uri))
                ?: throw IllegalStateException("Cannot write to selected file URI.")
            outStream.use { stream ->
                stream.write(json.toByteArray(Charsets.UTF_8))
                stream.flush()
            }
            AppPreferences.setLastBackupAtMillis(System.currentTimeMillis())

            BackupSummary(
                tripCount = trips.size,
                serviceItemCount = items.size,
                serviceLogCount = logs.size,
                chargingLogCount = chargingLogs.size,
                bikeCount = bikes.size
            )
        }
    }

    suspend fun parseFromUri(context: Context, uri: Uri): BackupPayload {
        return withContext(Dispatchers.IO) {
            val inStream = context.contentResolver.openInputStream(uri)
                ?: throw IllegalStateException("Cannot read selected backup file.")
            val raw = inStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            BackupCodec.decode(raw)
        }
    }

    suspend fun restorePayload(
        context: Context,
        payload: BackupPayload,
        mode: RestoreMode = RestoreMode.REPLACE
    ): BackupSummary {
        return withContext(Dispatchers.IO) {
            AppPreferences.init(context)
            val db = AppDatabase.getInstance(context)
            val bikeDao = db.bikeDao()
            val tripDao = db.tripDao()
            val serviceDao = db.serviceDao()
            val chargingDao = db.chargingDao()
            val chargingPresetDao = db.chargingPresetDao()

            val effectiveBikes = if (payload.bikes.isNotEmpty()) {
                payload.bikes
            } else {
                listOf(
                    BikeEntity(
                        id = 1L,
                        name = if (payload.languageCode == "en") "Primary EV Bike" else "Motor EV Utama",
                        baseOdometerKm = payload.baseOdometerKm,
                        batteryVoltage = payload.batteryVoltage,
                        batteryAh = payload.batteryAh,
                        avgWhPerKm = payload.avgWhPerKm,
                        lastSocPct = payload.lastSocPct,
                        speedoRefPanelKmh = payload.speedoRefPanelKmh,
                        speedoRefGpsKmh = payload.speedoRefGpsKmh
                    )
                )
            }

            if (mode == RestoreMode.MERGE) {
                var insertedBikes = 0
                var insertedTrips = 0
                var insertedItems = 0
                var insertedLogs = 0
                var insertedCharges = 0
                var skippedCount = 0

                db.withTransaction {
                    val plan = BackupMerger.computeMergePlan(
                        existingBikes = bikeDao.getAllBikesOnce(),
                        existingTrips = tripDao.getAllTripsOnce(),
                        existingServiceItems = serviceDao.getAllItemsOnce(),
                        existingServiceLogs = serviceDao.getAllLogsOnce(),
                        existingChargingLogs = chargingDao.getAllLogsOnce(),
                        incomingBikes = effectiveBikes,
                        incomingTrips = payload.trips,
                        incomingServiceItems = payload.serviceItems,
                        incomingServiceLogs = payload.serviceLogs,
                        incomingChargingLogs = payload.chargingLogs,
                        existingChargingPresets = chargingPresetDao.getAllPresetsOnce(),
                        incomingChargingPresets = payload.chargingPresets
                    )
                    if (plan.bikesToInsert.isNotEmpty()) bikeDao.insertBikes(plan.bikesToInsert)
                    if (plan.tripsToInsert.isNotEmpty()) tripDao.insertTrips(plan.tripsToInsert)
                    if (plan.serviceItemsToInsert.isNotEmpty()) serviceDao.insertItems(plan.serviceItemsToInsert)
                    if (plan.serviceLogsToInsert.isNotEmpty()) serviceDao.insertLogs(plan.serviceLogsToInsert)
                    if (plan.chargingLogsToInsert.isNotEmpty()) chargingDao.insertLogs(plan.chargingLogsToInsert)
                    if (plan.chargingPresetsToInsert.isNotEmpty()) chargingPresetDao.insertPresets(plan.chargingPresetsToInsert)

                    insertedBikes = plan.bikesToInsert.size
                    insertedTrips = plan.tripsToInsert.size
                    insertedItems = plan.serviceItemsToInsert.size
                    insertedLogs = plan.serviceLogsToInsert.size
                    insertedCharges = plan.chargingLogsToInsert.size
                    skippedCount = plan.skippedDuplicates
                }

                EvSpeedWidgetProvider.requestUpdate(context)

                return@withContext BackupSummary(
                    tripCount = insertedTrips,
                    serviceItemCount = insertedItems,
                    serviceLogCount = insertedLogs,
                    chargingLogCount = insertedCharges,
                    bikeCount = insertedBikes,
                    skippedDuplicates = skippedCount
                )
            }

            val oldBikePhotos = bikeDao.getAllBikesOnce().mapNotNull { it.photoPath }
            db.withTransaction {
                bikeDao.clearAllBikes()
                tripDao.clearAllTrips()
                serviceDao.clearAllItems()
                serviceDao.clearAllLogs()
                chargingDao.clearAllLogs()
                val shouldReplacePresets = payload.hasChargingPresets || payload.chargingPresets.isNotEmpty()
                if (shouldReplacePresets) {
                    chargingPresetDao.clearAllPresets()
                }

                bikeDao.insertBikes(effectiveBikes)
                if (payload.trips.isNotEmpty()) {
                    tripDao.insertTrips(payload.trips)
                }
                if (payload.serviceItems.isNotEmpty()) {
                    serviceDao.insertItems(payload.serviceItems)
                }
                if (payload.serviceLogs.isNotEmpty()) {
                    serviceDao.insertLogs(payload.serviceLogs)
                }
                if (payload.chargingLogs.isNotEmpty()) {
                    chargingDao.insertLogs(payload.chargingLogs)
                }
                if (payload.chargingPresets.isNotEmpty()) {
                    chargingPresetDao.insertPresets(payload.chargingPresets)
                }
            }
            oldBikePhotos.forEach { AvatarStorage.deletePhoto(it) }

            val validActiveBikeId = effectiveBikes.firstOrNull { it.id == payload.activeBikeId }?.id
                ?: effectiveBikes.first().id

            AppPreferences.setBaseOdometerKm(payload.baseOdometerKm)
            AppPreferences.setDarkTheme(payload.isDarkTheme)
            AppPreferences.setGithubRepo(payload.githubRepo)
            AppPreferences.setLanguage(AppLanguage.fromCode(payload.languageCode))
            AppPreferences.setBatterySpec(payload.batteryVoltage, payload.batteryAh)
            AppPreferences.setAvgWhPerKm(payload.avgWhPerKm)
            AppPreferences.setLastSocPct(payload.lastSocPct)
            AppPreferences.setElectricityTariffIdr(payload.electricityTariffIdr)
            AppPreferences.setSpeedoCalibration(payload.speedoRefPanelKmh, payload.speedoRefGpsKmh)
            AppPreferences.setActiveBikeId(validActiveBikeId)
            AppPreferences.setAutoPause(payload.autoPauseEnabled, payload.autoPauseThresholdSec)
            AppPreferences.setRiderName(payload.riderName)
            AppPreferences.setGmapsHudEnabled(payload.gmapsHudEnabled)
            AppPreferences.setAutoCalibrateWhKm(payload.autoCalibrateWhKm)
            AppPreferences.setSpeedLimitKmh(payload.speedLimitKmh)
            AppPreferences.setLowBatteryAlertPct(payload.lowBatteryAlertPct)
            AppPreferences.setSmartKeepScreenOn(payload.smartKeepScreenOn)
            AppPreferences.setBackupReminderEnabled(payload.backupReminderEnabled)
            AppPreferences.setInclinometerZeroDeg(payload.inclinometerZeroDeg)
            AppPreferences.setAutoUpdateNotifyEnabled(payload.autoUpdateNotifyEnabled)
            AppPreferences.setShowPanelSpeedoEstimate(payload.showPanelSpeedoEstimate)
            AppPreferences.setShowCockpitTrip(payload.showCockpitTrip)
            AppPreferences.setShowCockpitDuration(payload.showCockpitDuration)
            AppPreferences.setShowCockpitBattery(payload.showCockpitBattery)
            AppPreferences.setShowCockpitRange(payload.showCockpitRange)
            AppPreferences.setShowCockpitAvgEfficiency(payload.showCockpitAvgEfficiency)
            val fallbackSim = payload.riderSimExpiryMillis ?: effectiveBikes.firstNotNullOfOrNull { it.simExpiryMillis }
            AppPreferences.setRiderSimExpiryMillis(fallbackSim)
            AppPreferences.setPetrolBaseline(payload.petrolKmPerLiter, payload.petrolPriceIdrPerLiter)
            if (payload.hasChargingPresets || payload.chargingPresets.isNotEmpty()) {
                AppPreferences.markChargingPresetsSeeded()
            }
            AppPreferences.setOnboardingCompleted(true)
            AppPreferences.markBikeSettingsMigrated()
            AppPreferences.markEvItemsSeeded()

            BackupReminderScheduler.sync(context, payload.backupReminderEnabled)
            UpdateScheduler.sync(context, payload.autoUpdateNotifyEnabled)
            EvSpeedWidgetProvider.requestUpdate(context)

            BackupSummary(
                tripCount = payload.trips.size,
                serviceItemCount = payload.serviceItems.size,
                serviceLogCount = payload.serviceLogs.size,
                chargingLogCount = payload.chargingLogs.size,
                bikeCount = effectiveBikes.size
            )
        }
    }
}
