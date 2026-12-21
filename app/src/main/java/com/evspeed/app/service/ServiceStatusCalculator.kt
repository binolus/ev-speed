package com.evspeed.app.service

import com.evspeed.app.data.ServiceItemEntity
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.max
import kotlin.math.min

enum class ServiceUrgency {
    OVERDUE,
    DUE_SOON,
    OK,
    NONE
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

        if (intervalKm == null && intervalDays == null) {
            return ServiceStatus(
                urgency = ServiceUrgency.NONE,
                remainingKm = null,
                remainingDays = null,
                progressFraction = 0f
            )
        }

        val safeCurrentOdo = if (currentOdometerKm.isFinite()) currentOdometerKm else 0.0
        val safeLastOdo = if (item.lastServiceOdometerKm.isFinite()) item.lastServiceOdometerKm else 0.0
        val kmUsed = (safeCurrentOdo - safeLastOdo).coerceAtLeast(0.0)
        val remainingKm = intervalKm?.let { it.toDouble() - kmUsed }
        val kmFraction = intervalKm?.let { (kmUsed / it.toDouble()).toFloat() } ?: 0f

        val zone = ZoneId.systemDefault()
        val lastDate = Instant.ofEpochMilli(item.lastServiceDateMillis.coerceAtLeast(0L)).atZone(zone).toLocalDate()
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        val elapsedDays = ChronoUnit.DAYS.between(lastDate, today).coerceAtLeast(0L)
        val remainingDays = intervalDays?.let { it.toLong() - elapsedDays }
        val dayFraction = intervalDays?.let { (elapsedDays.toDouble() / it.toDouble()).toFloat() } ?: 0f

        val progress = max(kmFraction, dayFraction).coerceIn(0f, 1f)

        val isOverdueKm = remainingKm != null && remainingKm <= 0.0
        val isOverdueDays = remainingDays != null && remainingDays <= 0L

        val soonKmThreshold = intervalKm?.let {
            val base = max(it * DUE_SOON_KM_FRACTION, DUE_SOON_MIN_KM)
            min(base, it * 0.5)
        }
        val soonDaysThreshold = intervalDays?.let {
            min(DUE_SOON_DAYS, max(1L, it.toLong() / 4L))
        }
        val isDueSoonKm = remainingKm != null && soonKmThreshold != null && remainingKm <= soonKmThreshold
        val isDueSoonDays = remainingDays != null && soonDaysThreshold != null && remainingDays <= soonDaysThreshold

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
