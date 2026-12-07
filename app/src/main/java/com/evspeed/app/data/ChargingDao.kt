package com.evspeed.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ChargingDao {

    @Query("SELECT * FROM charging_logs ORDER BY chargedAtMillis DESC")
    fun observeAllLogs(): Flow<List<ChargingLogEntity>>

    @Query("SELECT * FROM charging_logs WHERE bikeId = :bikeId ORDER BY chargedAtMillis DESC")
    fun observeLogsByBike(bikeId: Long): Flow<List<ChargingLogEntity>>

    @Query("SELECT * FROM charging_logs ORDER BY chargedAtMillis DESC")
    suspend fun getAllLogsOnce(): List<ChargingLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: ChargingLogEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLogs(logs: List<ChargingLogEntity>)

    @Query("DELETE FROM charging_logs WHERE id = :logId")
    suspend fun deleteLogById(logId: Long)

    @Query("DELETE FROM charging_logs WHERE bikeId = :bikeId")
    suspend fun deleteLogsByBike(bikeId: Long)

    @Query("DELETE FROM charging_logs")
    suspend fun clearAllLogs()
}
