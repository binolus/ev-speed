package com.evspeed.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object BikeBootstrap {

    suspend fun ensureDefaultBikeSynced(context: Context) {
        withContext(Dispatchers.IO) {
            AppPreferences.init(context)
            val settings = AppPreferences.settings.value
            val bikeDao = AppDatabase.getInstance(context).bikeDao()
            val bikes = bikeDao.getAllBikesOnce()

            if (bikes.isEmpty()) {
                val defaultBike = BikeEntity(
                    id = 1L,
                    name = if (settings.language == AppLanguage.EN) "Primary EV Bike" else "Motor EV Utama",
                    baseOdometerKm = settings.baseOdometerKm,
                    batteryVoltage = settings.batteryVoltage,
                    batteryAh = settings.batteryAh,
                    avgWhPerKm = settings.avgWhPerKm,
                    lastSocPct = settings.lastSocPct,
                    speedoRefPanelKmh = settings.speedoRefPanelKmh,
                    speedoRefGpsKmh = settings.speedoRefGpsKmh
                )
                val id = bikeDao.insertBike(defaultBike)
                AppPreferences.setActiveBikeId(id)
                AppPreferences.markBikeSettingsMigrated()
                return@withContext
            }

            if (!settings.bikeSettingsMigrated) {
                val first = bikes.first()
                bikeDao.updateBike(
                    first.copy(
                        baseOdometerKm = if (first.baseOdometerKm == 0.0) settings.baseOdometerKm else first.baseOdometerKm,
                        batteryVoltage = settings.batteryVoltage,
                        batteryAh = settings.batteryAh,
                        avgWhPerKm = settings.avgWhPerKm,
                        lastSocPct = settings.lastSocPct,
                        speedoRefPanelKmh = settings.speedoRefPanelKmh,
                        speedoRefGpsKmh = settings.speedoRefGpsKmh
                    )
                )
                AppPreferences.markBikeSettingsMigrated()
            }

            if (bikes.none { it.id == settings.activeBikeId }) {
                AppPreferences.setActiveBikeId(bikes.first().id)
            }
        }
    }
}
