package com.evspeed.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ServiceDao {

    @Query("SELECT * FROM service_items ORDER BY id ASC")
    fun observeAllItems(): Flow<List<ServiceItemEntity>>

    @Query("SELECT * FROM service_items ORDER BY id ASC")
    suspend fun getAllItemsOnce(): List<ServiceItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItem(item: ServiceItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<ServiceItemEntity>)

    @Update
    suspend fun updateItem(item: ServiceItemEntity)

    @Query("DELETE FROM service_items WHERE id = :itemId")
    suspend fun deleteItemById(itemId: Long)

    @Query("DELETE FROM service_items")
    suspend fun clearAllItems()

    @Query("SELECT * FROM service_logs ORDER BY serviceDateMillis DESC")
    fun observeAllLogs(): Flow<List<ServiceLogEntity>>

    @Query("SELECT * FROM service_logs ORDER BY serviceDateMillis DESC")
    suspend fun getAllLogsOnce(): List<ServiceLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: ServiceLogEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLogs(logs: List<ServiceLogEntity>)

    @Query("DELETE FROM service_logs WHERE id = :logId")
    suspend fun deleteLogById(logId: Long)

    @Query("DELETE FROM service_logs")
    suspend fun clearAllLogs()
}
