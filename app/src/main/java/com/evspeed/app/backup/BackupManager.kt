package com.evspeed.app.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.evspeed.app.BuildConfig
import com.evspeed.app.data.AppDatabase
import com.evspeed.app.data.AppLanguage
import com.evspeed.app.data.AppPreferences
import com.evspeed.app.data.BikeEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class BackupSummary(
    val tripCount: Int,
    val serviceItemCount: Int,
    val serviceLogCount: Int,
    val chargingLogCount: Int,
    val bikeCount: Int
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
                bikes = bikes,
                trips = trips,
                serviceItems = items,
                serviceLogs = logs,
                chargingLogs = chargingLogs
            )
            val json = BackupCodec.encode(payload)

            val outStream = (context.contentResolver.openOutputStream(uri, "wt")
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

    suspend fun restorePayload(context: Context, payload: BackupPayload): BackupSummary {
        return withContext(Dispatchers.IO) {
            AppPreferences.init(context)
            val db = AppDatabase.getInstance(context)
            val bikeDao = db.bikeDao()
            val tripDao = db.tripDao()
            val serviceDao = db.serviceDao()
            val chargingDao = db.chargingDao()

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

            db.withTransaction {
                bikeDao.clearAllBikes()
                tripDao.clearAllTrips()
                serviceDao.clearAllItems()
                serviceDao.clearAllLogs()
                chargingDao.clearAllLogs()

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
            }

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
            AppPreferences.setOnboardingCompleted(true)
            AppPreferences.markBikeSettingsMigrated()
            AppPreferences.markEvItemsSeeded()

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
