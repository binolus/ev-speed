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
        ChargingLogEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun tripDao(): TripDao
    abstract fun serviceDao(): ServiceDao
    abstract fun chargingDao(): ChargingDao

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

        fun getInstance(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "ev_speed.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
