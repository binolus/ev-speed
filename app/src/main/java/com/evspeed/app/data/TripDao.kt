package com.evspeed.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TripDao {

    @Query("SELECT * FROM trips ORDER BY startedAtMillis DESC")
    fun observeAllTrips(): Flow<List<TripEntity>>

    @Query("SELECT * FROM trips WHERE bikeId = :bikeId ORDER BY startedAtMillis DESC")
    fun observeTripsByBike(bikeId: Long): Flow<List<TripEntity>>

    @Query("SELECT * FROM trips ORDER BY startedAtMillis DESC")
    suspend fun getAllTripsOnce(): List<TripEntity>

    @Query("SELECT SUM(distanceMeters) FROM trips")
    fun observeTotalDistanceMeters(): Flow<Double?>

    @Query("SELECT SUM(distanceMeters) FROM trips WHERE bikeId = :bikeId")
    fun observeTotalDistanceMetersByBike(bikeId: Long): Flow<Double?>

    @Query("SELECT SUM(distanceMeters) FROM trips")
    suspend fun getTotalDistanceMetersOnce(): Double?

    @Query("SELECT SUM(distanceMeters) FROM trips WHERE bikeId = :bikeId")
    suspend fun getTotalDistanceMetersByBikeOnce(bikeId: Long): Double?

    @Query("SELECT * FROM trips WHERE id = :tripId LIMIT 1")
    fun observeTripById(tripId: Long): Flow<TripEntity?>

    @Query("SELECT id FROM trips WHERE bikeId = :bikeId ORDER BY startedAtMillis DESC LIMIT 1")
    suspend fun getLatestTripIdByBikeOnce(bikeId: Long): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrip(trip: TripEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrips(trips: List<TripEntity>)

    @Query("UPDATE trips SET startAddress = :startAddress, endAddress = :endAddress WHERE id = :tripId")
    suspend fun updateAddresses(tripId: Long, startAddress: String, endAddress: String)

    @Query("UPDATE trips SET endSocPct = :endSocPct WHERE id = :tripId")
    suspend fun updateEndSocPct(tripId: Long, endSocPct: Int)

    @Query("UPDATE trips SET endSocPct = :endSocPct, whKmCalibrated = :calibrated WHERE id = :tripId")
    suspend fun updateEndSocAndCalibration(tripId: Long, endSocPct: Int, calibrated: Boolean)

    @Query("UPDATE trips SET whKmCalibrated = :calibrated WHERE id = :tripId")
    suspend fun markWhKmCalibrated(tripId: Long, calibrated: Boolean = true)

    @Query("DELETE FROM trips WHERE id = :tripId")
    suspend fun deleteTripById(tripId: Long)

    @Query("DELETE FROM trips WHERE bikeId = :bikeId")
    suspend fun deleteTripsByBike(bikeId: Long)

    @Query("DELETE FROM trips")
    suspend fun clearAllTrips()
}
