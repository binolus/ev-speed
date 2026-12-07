package com.evspeed.app.service

import com.evspeed.app.data.ServiceItemEntity
import java.util.concurrent.TimeUnit
import kotlin.math.max

enum class ServiceUrgency {
    OVERDUE,
    DUE_SOON,
    OK
}

data class ServiceStatus(
    val urgency: ServiceUrgency,
    val remainingKm: Double?,
    val remainingDays: Long?,
    val progressFraction: Float
)

object ServiceStatusCalculator {

    private const val DUE_SOON_KM_FRACTION = 0.15
    private const val DUE_SOON_MIN_KM = 200.0
    private const val DUE_SOON_DAYS = 14L

    fun evaluate(
        item: ServiceItemEntity,
        currentOdometerKm: Double,
        nowMillis: Long = System.currentTimeMillis()
    ): ServiceStatus {
        val intervalKm = item.intervalKm?.takeIf { it > 0 }
        val intervalDays = item.intervalDays?.takeIf { it > 0 }

        val kmUsed = (currentOdometerKm - item.lastServiceOdometerKm).coerceAtLeast(0.0)
        val remainingKm = intervalKm?.let { it.toDouble() - kmUsed }
        val kmFraction = intervalKm?.let { (kmUsed / it.toDouble()).toFloat() } ?: 0f

        val elapsedDays = TimeUnit.MILLISECONDS.toDays((nowMillis - item.lastServiceDateMillis).coerceAtLeast(0L))
        val remainingDays = intervalDays?.let { it.toLong() - elapsedDays }
        val dayFraction = intervalDays?.let { (elapsedDays.toDouble() / it.toDouble()).toFloat() } ?: 0f

        val progress = max(kmFraction, dayFraction).coerceIn(0f, 1f)

        val isOverdueKm = remainingKm != null && remainingKm <= 0.0
        val isOverdueDays = remainingDays != null && remainingDays <= 0L

        val soonKmThreshold = intervalKm?.let { max(it * DUE_SOON_KM_FRACTION, DUE_SOON_MIN_KM).coerceAtMost(it.toDouble()) }
        val isDueSoonKm = remainingKm != null && soonKmThreshold != null && remainingKm <= soonKmThreshold
        val isDueSoonDays = remainingDays != null && remainingDays <= DUE_SOON_DAYS

        val urgency = when {
            isOverdueKm || isOverdueDays -> ServiceUrgency.OVERDUE
            isDueSoonKm || isDueSoonDays -> ServiceUrgency.DUE_SOON
            else -> ServiceUrgency.OK
        }

        return ServiceStatus(
            urgency = urgency,
            remainingKm = remainingKm,
            remainingDays = remainingDays,
            progressFraction = progress
        )
    }

    fun defaultEvServiceItems(
        currentOdometerKm: Double,
        nowMillis: Long = System.currentTimeMillis(),
        bikeId: Long = 1L
    ): List<ServiceItemEntity> {
        return listOf(
            ServiceItemEntity(
                name = "Kampas Rem Depan",
                intervalKm = 6000,
                intervalDays = 180,
                lastServiceOdometerKm = currentOdometerKm,
                lastServiceDateMillis = nowMillis,
                notes = "Cek ketebalan kampas dan cakram",
                bikeId = bikeId
            ),
            ServiceItemEntity(
                name = "Kampas Rem Belakang",
                intervalKm = 6000,
                intervalDays = 180,
                lastServiceOdometerKm = currentOdometerKm,
                lastServiceDateMillis = nowMillis,
                notes = "Cek ketebalan kampas / tromol",
                bikeId = bikeId
            ),
            ServiceItemEntity(
                name = "Minyak Rem",
                intervalKm = 12000,
                intervalDays = 365,
                lastServiceOdometerKm = currentOdometerKm,
                lastServiceDateMillis = nowMillis,
                notes = "Kuras DOT 3 / DOT 4 secara berkala",
                bikeId = bikeId
            ),
            ServiceItemEntity(
                name = "Ban & Tekanan Angin",
                intervalKm = 1000,
                intervalDays = 30,
                lastServiceOdometerKm = currentOdometerKm,
                lastServiceDateMillis = nowMillis,
                notes = "Cek tekanan PSI dan keausan tapak",
                bikeId = bikeId
            ),
            ServiceItemEntity(
                name = "Bearing Roda & Komstir",
                intervalKm = 10000,
                intervalDays = 365,
                lastServiceOdometerKm = currentOdometerKm,
                lastServiceDateMillis = nowMillis,
                notes = "Periksa getaran atau bunyi di roda",
                bikeId = bikeId
            ),
            ServiceItemEntity(
                name = "Sokbreker & Kaki-kaki",
                intervalKm = 12000,
                intervalDays = 365,
                lastServiceOdometerKm = currentOdometerKm,
                lastServiceDateMillis = nowMillis,
                notes = "Cek kebocoran seal dan redaman",
                bikeId = bikeId
            ),
            ServiceItemEntity(
                name = "V-Belt / Rantai (Mid-Drive)",
                intervalKm = 8000,
                intervalDays = 240,
                lastServiceOdometerKm = currentOdometerKm,
                lastServiceDateMillis = nowMillis,
                notes = "Lewati atau hapus jika pakai hub motor",
                bikeId = bikeId
            ),
            ServiceItemEntity(
                name = "Cek Kelistrikan & Controller",
                intervalKm = 10000,
                intervalDays = 180,
                lastServiceOdometerKm = currentOdometerKm,
                lastServiceDateMillis = nowMillis,
                notes = "Cek konektor baterai, MCB, dan firmware",
                bikeId = bikeId
            )
        )
    }
}
