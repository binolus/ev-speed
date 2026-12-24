package com.evspeed.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        TripEntity::class,
        ServiceItemEntity::class,
        ServiceLogEntity::class,
        ChargingLogEntity::class,
        ChargingPresetEntity::class,
        BikeEntity::class
    ],
    version = 8,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun tripDao(): TripDao
    abstract fun serviceDao(): ServiceDao
    abstract fun chargingDao(): ChargingDao
    abstract fun chargingPresetDao(): ChargingPresetDao
    abstract fun bikeDao(): BikeDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `service_items` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `intervalKm` INTEGER,
                        `intervalDays` INTEGER,
                        `lastServiceOdometerKm` REAL NOT NULL,
                        `lastServiceDateMillis` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `service_logs` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `serviceItemId` INTEGER NOT NULL,
                        `itemName` TEXT NOT NULL,
                        `serviceDateMillis` INTEGER NOT NULL,
                        `odometerKm` REAL NOT NULL,
                        `costIdr` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `trips` ADD COLUMN `startSocPct` INTEGER")
                db.execSQL("ALTER TABLE `trips` ADD COLUMN `endSocPct` INTEGER")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `charging_logs` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `chargedAtMillis` INTEGER NOT NULL,
                        `startSocPct` INTEGER NOT NULL,
                        `endSocPct` INTEGER NOT NULL,
                        `energyKwh` REAL NOT NULL,
                        `tariffIdrPerKwh` INTEGER NOT NULL,
                        `costIdr` INTEGER NOT NULL,
                        `durationMinutes` INTEGER NOT NULL,
                        `odometerKm` REAL NOT NULL,
                        `notes` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `bikes` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `plateNumber` TEXT NOT NULL,
                        `baseOdometerKm` REAL NOT NULL,
                        `batteryVoltage` REAL NOT NULL,
                        `batteryAh` REAL NOT NULL,
                        `avgWhPerKm` REAL NOT NULL,
                        `lastSocPct` INTEGER NOT NULL,
                        `speedoRefPanelKmh` REAL NOT NULL,
                        `speedoRefGpsKmh` REAL NOT NULL,
                        `stnkExpiryMillis` INTEGER,
                        `plateExpiryMillis` INTEGER,
                        `simExpiryMillis` INTEGER
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `bikes` (
                        `id`, `name`, `plateNumber`, `baseOdometerKm`, `batteryVoltage`, `batteryAh`,
                        `avgWhPerKm`, `lastSocPct`, `speedoRefPanelKmh`, `speedoRefGpsKmh`,
                        `stnkExpiryMillis`, `plateExpiryMillis`, `simExpiryMillis`
                    ) VALUES (1, 'Motor EV Utama', '', 0.0, 72.0, 48.0, 24.0, 100, 0.0, 0.0, NULL, NULL, NULL)
                    """.trimIndent()
                )
                db.execSQL("ALTER TABLE `trips` ADD COLUMN `bikeId` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `service_items` ADD COLUMN `bikeId` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `service_logs` ADD COLUMN `bikeId` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `charging_logs` ADD COLUMN `bikeId` INTEGER NOT NULL DEFAULT 1")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `bikes` ADD COLUMN `photoPath` TEXT")
                db.execSQL("ALTER TABLE `charging_logs` ADD COLUMN `locationLabel` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `charging_logs` ADD COLUMN `latitude` REAL")
                db.execSQL("ALTER TABLE `charging_logs` ADD COLUMN `longitude` REAL")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_trips_bikeId_startedAtMillis` ON `trips` (`bikeId`, `startedAtMillis`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_service_items_bikeId` ON `service_items` (`bikeId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_service_logs_bikeId_serviceDateMillis` ON `service_logs` (`bikeId`, `serviceDateMillis`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_charging_logs_bikeId_chargedAtMillis` ON `charging_logs` (`bikeId`, `chargedAtMillis`)")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `trips` ADD COLUMN `whKmCalibrated` INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `bikes` ADD COLUMN `batteryChemistry` TEXT NOT NULL DEFAULT 'NMC'")
                db.execSQL("ALTER TABLE `bikes` ADD COLUMN `ratedCycles` INTEGER NOT NULL DEFAULT 800")
                db.execSQL("ALTER TABLE `bikes` ADD COLUMN `initialBatteryCycles` REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE `bikes` ADD COLUMN `chargerWattage` INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `charging_presets` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `label` TEXT NOT NULL,
                        `tariffIdrPerKwh` INTEGER NOT NULL,
                        `usesDefaultTariff` INTEGER NOT NULL DEFAULT 0,
                        `locationLabel` TEXT NOT NULL DEFAULT '',
                        `sortOrder` INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "ev_speed.db"
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8
                    )
                    .build()
                    .also { instance = it }
            }
        }
    }
}
