package com.evspeed.app.ui

import com.evspeed.app.data.AppLanguage
import com.evspeed.app.data.AppPreferences
import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object Formatters {

    private val localeId = Locale.forLanguageTag("id-ID")
    private val dateTimeId = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm", localeId)
    private val dateTimeEn = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm", Locale.US)
    private val dateOnlyId = DateTimeFormatter.ofPattern("dd MMM yyyy", localeId)
    private val dateOnlyEn = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.US)
    private val timeOnlyFmt = DateTimeFormatter.ofPattern("HH:mm", Locale.US)
    private val rupiahNumberFormatId = ThreadLocal.withInitial {
        NumberFormat.getNumberInstance(localeId)
    }
    private val rupiahNumberFormatEn = ThreadLocal.withInitial {
        NumberFormat.getNumberInstance(Locale.US)
    }

    fun formatSpeedInt(speedKmh: Float): String {
        val safe = if (speedKmh.isFinite() && speedKmh >= 0f) speedKmh else 0f
        return String.format(Locale.US, "%.0f", safe)
    }

    fun formatSpeedOneDecimal(
        speedKmh: Float,
        language: AppLanguage = AppPreferences.settings.value.language
    ): String {
        val safe = if (speedKmh.isFinite() && speedKmh >= 0f) speedKmh else 0f
        val loc = if (language == AppLanguage.EN) Locale.US else localeId
        return String.format(loc, "%.1f", safe)
    }

    fun formatDistanceKm(
        distanceMeters: Double,
        language: AppLanguage = AppPreferences.settings.value.language
    ): String {
        val safeMeters = if (distanceMeters.isFinite() && distanceMeters >= 0.0) distanceMeters else 0.0
        val km = safeMeters / 1000.0
        val loc = if (language == AppLanguage.EN) Locale.US else localeId
        return String.format(loc, "%.2f", km)
    }

    fun formatOdometerKm(
        km: Double,
        language: AppLanguage = AppPreferences.settings.value.language
    ): String {
        val safe = if (km.isFinite() && km >= 0.0) km else 0.0
        val loc = if (language == AppLanguage.EN) Locale.US else localeId
        return String.format(loc, "%.1f", safe)
    }

    fun formatDecimal(
        value: Double,
        decimals: Int = 1,
        language: AppLanguage = AppPreferences.settings.value.language
    ): String {
        val safe = if (value.isFinite()) value else 0.0
        val loc = if (language == AppLanguage.EN) Locale.US else localeId
        return String.format(loc, "%.${decimals.coerceIn(0, 4)}f", safe)
    }

    fun formatDecimalInput(value: Double): String {
        val safe = if (value.isFinite()) value else 0.0
        val rounded = kotlin.math.round(safe * 10.0) / 10.0
        return if (rounded % 1.0 == 0.0) {
            rounded.toLong().toString()
        } else {
            String.format(Locale.US, "%.1f", rounded)
        }
    }

    fun formatDurationMinutes(
        minutes: Int,
        language: AppLanguage = AppPreferences.settings.value.language
    ): String {
        val safe = minutes.coerceAtLeast(0)
        return if (language == AppLanguage.EN) "${safe} min" else "${safe} mnt"
    }

    /**
     * Parses numeric input allowing either dot or comma decimals, while rejecting
     * malformed strings like "12.3.4" or negatives when [allowNegative] is false.
     * Three-digit fractional parts such as "0.500" or "1.250" are treated as decimals
     * unless [allowThousands] is explicitly true (and never when the integer part is "0").
     */
    fun parseFlexibleDouble(
        raw: String,
        allowNegative: Boolean = false,
        allowThousands: Boolean = false
    ): Double? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val dotCount = trimmed.count { it == '.' }
        val commaCount = trimmed.count { it == ',' }
        val normalized = when {
            dotCount == 1 && commaCount == 0 -> {
                val beforeDot = trimmed.substringBefore('.')
                val afterDot = trimmed.substringAfter('.')
                if (allowThousands && beforeDot != "0" && afterDot.length == 3 && beforeDot.length in 1..3 && trimmed.all { it.isDigit() || it == '.' }) {
                    trimmed.replace(".", "")
                } else {
                    trimmed
                }
            }
            commaCount == 1 && dotCount == 0 -> {
                val beforeComma = trimmed.substringBefore(',')
                val afterComma = trimmed.substringAfter(',')
                if (allowThousands && beforeComma != "0" && afterComma.length == 3 && beforeComma.length in 1..3 && trimmed.all { it.isDigit() || it == ',' }) {
                    trimmed.replace(",", "")
                } else {
                    trimmed.replace(',', '.')
                }
            }
            dotCount > 1 && commaCount == 0 -> return null
            commaCount > 1 && dotCount == 0 -> return null
            dotCount >= 1 && commaCount == 1 && trimmed.lastIndexOf(',') > trimmed.lastIndexOf('.') -> {
                trimmed.replace(".", "").replace(',', '.')
            }
            commaCount >= 1 && dotCount == 1 && trimmed.lastIndexOf('.') > trimmed.lastIndexOf(',') -> {
                trimmed.replace(",", "")
            }
            else -> trimmed
        }
        val parsed = normalized.toDoubleOrNull() ?: return null
        if (!parsed.isFinite()) return null
        if (!allowNegative && parsed < 0.0) return null
        return parsed
    }

    fun formatDuration(durationMillis: Long): String {
        val totalSeconds = (durationMillis / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatDateTime(
        timestampMillis: Long,
        language: AppLanguage = AppPreferences.settings.value.language
    ): String {
        val fmt = if (language == AppLanguage.EN) dateTimeEn else dateTimeId
        return Instant.ofEpochMilli(timestampMillis)
            .atZone(ZoneId.systemDefault())
            .format(fmt)
    }

    fun formatDateOnly(
        timestampMillis: Long,
        language: AppLanguage = AppPreferences.settings.value.language
    ): String {
        val fmt = if (language == AppLanguage.EN) dateOnlyEn else dateOnlyId
        return Instant.ofEpochMilli(timestampMillis)
            .atZone(ZoneId.systemDefault())
            .format(fmt)
    }

    fun formatTimeOnly(
        timestampMillis: Long,
        language: AppLanguage = AppPreferences.settings.value.language
    ): String {
        return Instant.ofEpochMilli(timestampMillis)
            .atZone(ZoneId.systemDefault())
            .format(timeOnlyFmt)
    }

    fun formatTimeRange(
        startMillis: Long,
        endMillis: Long,
        language: AppLanguage = AppPreferences.settings.value.language
    ): String {
        val start = formatTimeOnly(startMillis, language)
        if (endMillis <= 0L || endMillis < startMillis) return start
        val end = formatTimeOnly(endMillis, language)
        return "$start–$end"
    }

    fun formatDateTimeRange(
        startMillis: Long,
        endMillis: Long,
        language: AppLanguage = AppPreferences.settings.value.language
    ): String {
        val date = formatDateOnly(startMillis, language)
        val range = formatTimeRange(startMillis, endMillis, language)
        return "$date, $range"
    }

    fun formatRupiah(
        amount: Long,
        language: AppLanguage = AppPreferences.settings.value.language
    ): String {
        val nf = if (language == AppLanguage.EN) {
            rupiahNumberFormatEn.get() ?: NumberFormat.getNumberInstance(Locale.US)
        } else {
            rupiahNumberFormatId.get() ?: NumberFormat.getNumberInstance(localeId)
        }
        val sign = if (amount < 0L) "-" else ""
        val abs = kotlin.math.abs(amount)
        return "${sign}Rp ${nf.format(abs)}"
    }
}
