package com.evspeed.app.service

import com.evspeed.app.data.BikeEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

enum class DocumentType {
    STNK_ANNUAL,
    PLATE_5YEAR,
    SIM_LICENSE
}

enum class DocUrgency {
    EXPIRED,
    DUE_SOON,
    OK
}

data class DocumentStatus(
    val type: DocumentType,
    val expiryMillis: Long,
    val remainingDays: Long,
    val urgency: DocUrgency
)

object DocumentReminderEvaluator {

    private const val DUE_SOON_DAYS = 30L

    fun evaluateExpiry(
        type: DocumentType,
        expiryMillis: Long?,
        nowMillis: Long = System.currentTimeMillis()
    ): DocumentStatus? {
        if (expiryMillis == null || expiryMillis <= 0L) return null
        val zone = ZoneId.systemDefault()
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        val expiryDate = Instant.ofEpochMilli(expiryMillis).atZone(zone).toLocalDate()
        val remainingDays = ChronoUnit.DAYS.between(today, expiryDate)
        val urgency = when {
            remainingDays < 0L -> DocUrgency.EXPIRED
            remainingDays <= DUE_SOON_DAYS -> DocUrgency.DUE_SOON
            else -> DocUrgency.OK
        }
        return DocumentStatus(
            type = type,
            expiryMillis = expiryMillis,
            remainingDays = remainingDays,
            urgency = urgency
        )
    }

    fun evaluateBikeDocuments(
        bike: BikeEntity,
        nowMillis: Long = System.currentTimeMillis(),
        includeSim: Boolean = true
    ): List<DocumentStatus> {
        return listOfNotNull(
            evaluateExpiry(DocumentType.STNK_ANNUAL, bike.stnkExpiryMillis, nowMillis),
            evaluateExpiry(DocumentType.PLATE_5YEAR, bike.plateExpiryMillis, nowMillis),
            if (includeSim) evaluateExpiry(DocumentType.SIM_LICENSE, bike.simExpiryMillis, nowMillis) else null
        )
    }
}
