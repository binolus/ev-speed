package com.evspeed.app.ui

import com.evspeed.app.data.AppLanguage
import com.evspeed.app.data.AppPreferences
import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object Formatters {

    private val localeId = Locale("id", "ID")
    private val dateTimeId = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm", localeId)
    private val dateTimeEn = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm", Locale.US)
    private val dateOnlyId = DateTimeFormatter.ofPattern("dd MMM yyyy", localeId)
    private val dateOnlyEn = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.US)
    private val timeOnlyFmt = DateTimeFormatter.ofPattern("HH:mm", Locale.US)
    private val rupiahNumberFormat = ThreadLocal.withInitial {
        NumberFormat.getNumberInstance(localeId)
    }

    fun formatSpeedInt(speedKmh: Float): String {
        val safe = if (speedKmh.isFinite() && speedKmh >= 0f) speedKmh else 0f
        return String.format(Locale.US, "%.0f", safe)
    }

    fun formatSpeedOneDecimal(speedKmh: Float): String {
        val safe = if (speedKmh.isFinite() && speedKmh >= 0f) speedKmh else 0f
        return String.format(Locale.US, "%.1f", safe)
    }

    fun formatDistanceKm(distanceMeters: Double): String {
        val km = (distanceMeters / 1000.0).coerceAtLeast(0.0)
        return String.format(Locale.US, "%.2f", km)
    }

    fun formatOdometerKm(km: Double): String {
        val safe = if (km.isFinite() && km >= 0.0) km else 0.0
        return String.format(Locale.US, "%.1f", safe)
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

    fun formatRupiah(amount: Long): String {
        val nf = rupiahNumberFormat.get() ?: NumberFormat.getNumberInstance(localeId)
        return "Rp ${nf.format(amount.coerceAtLeast(0L))}"
    }
}
