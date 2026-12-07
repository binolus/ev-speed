package com.evspeed.app.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.evspeed.app.BuildConfig
import com.evspeed.app.data.AppDatabase
import com.evspeed.app.data.AppLanguage
import com.evspeed.app.data.AppPreferences
import com.evspeed.app.data.RideMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class BackupSummary(
    val tripCount: Int,
    val serviceItemCount: Int,
    val serviceLogCount: Int,
    val chargingLogCount: Int
)

object BackupManager {

    suspend fun exportToUri(context: Context, uri: Uri): BackupSummary {
        return withContext(Dispatchers.IO) {
            AppPreferences.init(context)
            val db = AppDatabase.getInstance(context)
            val settings = AppPreferences.settings.value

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
                rideModeCode = settings.rideMode.code,
                lastSocPct = settings.lastSocPct,
                electricityTariffIdr = settings.electricityTariffIdr,
                speedoRefPanelKmh = settings.speedoRefPanelKmh,
                speedoRefGpsKmh = settings.speedoRefGpsKmh,
                trips = trips,
                serviceItems = items,
                serviceLogs = logs,
                chargingLogs = chargingLogs
            )
            val json = BackupCodec.encode(payload)

            val outStream = context.contentResolver.openOutputStream(uri)
                ?: throw IllegalStateException("Cannot write to selected file URI.")
            outStream.use { stream ->
                stream.write(json.toByteArray(Charsets.UTF_8))
                stream.flush()
            }

            BackupSummary(
                tripCount = trips.size,
                serviceItemCount = items.size,
                serviceLogCount = logs.size,
                chargingLogCount = chargingLogs.size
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
            val tripDao = db.tripDao()
            val serviceDao = db.serviceDao()
            val chargingDao = db.chargingDao()

            db.withTransaction {
                tripDao.clearAllTrips()
                serviceDao.clearAllItems()
                serviceDao.clearAllLogs()
                chargingDao.clearAllLogs()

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

            AppPreferences.setBaseOdometerKm(payload.baseOdometerKm)
            AppPreferences.setDarkTheme(payload.isDarkTheme)
            AppPreferences.setGithubRepo(payload.githubRepo)
            AppPreferences.setLanguage(AppLanguage.fromCode(payload.languageCode))
            AppPreferences.setBatterySpec(payload.batteryVoltage, payload.batteryAh)
            AppPreferences.setRideMode(RideMode.fromCode(payload.rideModeCode))
            AppPreferences.setLastSocPct(payload.lastSocPct)
            AppPreferences.setElectricityTariffIdr(payload.electricityTariffIdr)
            AppPreferences.setSpeedoCalibration(payload.speedoRefPanelKmh, payload.speedoRefGpsKmh)
            AppPreferences.markEvItemsSeeded()

            BackupSummary(
                tripCount = payload.trips.size,
                serviceItemCount = payload.serviceItems.size,
                serviceLogCount = payload.serviceLogs.size,
                chargingLogCount = payload.chargingLogs.size
            )
        }
    }
}
