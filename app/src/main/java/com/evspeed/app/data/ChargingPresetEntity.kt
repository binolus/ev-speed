package com.evspeed.app.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "charging_presets")
data class ChargingPresetEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val label: String,
    val tariffIdrPerKwh: Int,
    val usesDefaultTariff: Boolean = false,
    val locationLabel: String = "",
    val sortOrder: Int = 0
) {
    fun resolveTariff(defaultPlnTariff: Int): Int {
        return if (usesDefaultTariff) defaultPlnTariff.coerceAtLeast(0) else tariffIdrPerKwh.coerceAtLeast(0)
    }

    companion object {
        const val DEFAULT_SPKLU_TARIFF_IDR = 2466

        fun defaultPresets(language: AppLanguage, defaultPlnTariff: Int): List<ChargingPresetEntity> {
            return if (language == AppLanguage.EN) {
                listOf(
                    ChargingPresetEntity(
                        label = "Home PLN",
                        tariffIdrPerKwh = defaultPlnTariff.coerceAtLeast(0),
                        usesDefaultTariff = true,
                        locationLabel = "Home",
                        sortOrder = 0
                    ),
                    ChargingPresetEntity(
                        label = "Office Free",
                        tariffIdrPerKwh = 0,
                        usesDefaultTariff = false,
                        locationLabel = "Office",
                        sortOrder = 1
                    ),
                    ChargingPresetEntity(
                        label = "SPKLU",
                        tariffIdrPerKwh = DEFAULT_SPKLU_TARIFF_IDR,
                        usesDefaultTariff = false,
                        locationLabel = "SPKLU",
                        sortOrder = 2
                    )
                )
            } else {
                listOf(
                    ChargingPresetEntity(
                        label = "Rumah PLN",
                        tariffIdrPerKwh = defaultPlnTariff.coerceAtLeast(0),
                        usesDefaultTariff = true,
                        locationLabel = "Rumah",
                        sortOrder = 0
                    ),
                    ChargingPresetEntity(
                        label = "Kantor Gratis",
                        tariffIdrPerKwh = 0,
                        usesDefaultTariff = false,
                        locationLabel = "Kantor",
                        sortOrder = 1
                    ),
                    ChargingPresetEntity(
                        label = "SPKLU",
                        tariffIdrPerKwh = DEFAULT_SPKLU_TARIFF_IDR,
                        usesDefaultTariff = false,
                        locationLabel = "SPKLU",
                        sortOrder = 2
                    )
                )
            }
        }
    }
}

@Dao
interface ChargingPresetDao {

    @Query("SELECT * FROM charging_presets ORDER BY sortOrder ASC, id ASC")
    fun observeAllPresets(): Flow<List<ChargingPresetEntity>>

    @Query("SELECT * FROM charging_presets ORDER BY sortOrder ASC, id ASC")
    suspend fun getAllPresetsOnce(): List<ChargingPresetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPreset(preset: ChargingPresetEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPresets(presets: List<ChargingPresetEntity>)

    @Update
    suspend fun updatePreset(preset: ChargingPresetEntity)

    @Query("DELETE FROM charging_presets WHERE id = :presetId")
    suspend fun deletePresetById(presetId: Long)

    @Query("DELETE FROM charging_presets")
    suspend fun clearAllPresets()
}
