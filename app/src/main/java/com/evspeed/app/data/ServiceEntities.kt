package com.evspeed.app.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "service_items",
    indices = [Index(value = ["bikeId"])]
)
data class ServiceItemEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val intervalKm: Int?,
    val intervalDays: Int?,
    val lastServiceOdometerKm: Double,
    val lastServiceDateMillis: Long,
    val notes: String = "",
    val bikeId: Long = 1L
)

@Entity(
    tableName = "service_logs",
    indices = [Index(value = ["bikeId", "serviceDateMillis"])]
)
data class ServiceLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val serviceItemId: Long,
    val itemName: String,
    val serviceDateMillis: Long,
    val odometerKm: Double,
    val costIdr: Long = 0L,
    val notes: String = "",
    val bikeId: Long = 1L
)
