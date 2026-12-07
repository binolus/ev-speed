package com.evspeed.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BikeDao {

    @Query("SELECT * FROM bikes ORDER BY id ASC")
    fun observeAllBikes(): Flow<List<BikeEntity>>

    @Query("SELECT * FROM bikes WHERE id = :bikeId LIMIT 1")
    fun observeBikeById(bikeId: Long): Flow<BikeEntity?>

    @Query("SELECT * FROM bikes ORDER BY id ASC")
    suspend fun getAllBikesOnce(): List<BikeEntity>

    @Query("SELECT * FROM bikes WHERE id = :bikeId LIMIT 1")
    suspend fun getBikeByIdOnce(bikeId: Long): BikeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBike(bike: BikeEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBikes(bikes: List<BikeEntity>)

    @Update
    suspend fun updateBike(bike: BikeEntity)

    @Query("DELETE FROM bikes WHERE id = :bikeId")
    suspend fun deleteBikeById(bikeId: Long)

    @Query("DELETE FROM bikes")
    suspend fun clearAllBikes()
}
