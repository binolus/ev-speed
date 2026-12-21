package com.evspeed.app.ui.history

import com.evspeed.app.data.AppLanguage
import com.evspeed.app.data.TripEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class TripDateGroup(
    val dateKey: String,
    val headerLabel: String,
    val totalDistanceMeters: Double,
    val trips: List<TripEntity>
)

private val idDateFormatter = DateTimeFormatter.ofPattern("EEEE, dd MMM yyyy", Locale.forLanguageTag("id-ID"))
private val enDateFormatter = DateTimeFormatter.ofPattern("EEEE, dd MMM yyyy", Locale.ENGLISH)

fun groupTripsByDate(
    trips: List<TripEntity>,
    nowMillis: Long = System.currentTimeMillis(),
    zoneId: ZoneId = ZoneId.systemDefault(),
    language: AppLanguage = AppLanguage.ID
): List<TripDateGroup> {
    if (trips.isEmpty()) return emptyList()

    val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
    val yesterday = today.minusDays(1)

    return trips
        .sortedByDescending { it.startedAtMillis }
        .groupBy { trip ->
            Instant.ofEpochMilli(trip.startedAtMillis).atZone(zoneId).toLocalDate()
        }
        .entries
        .sortedByDescending { it.key }
        .map { (date, dayTrips) ->
            val label = formatDateHeaderLabel(date, today, yesterday, language)
            TripDateGroup(
                dateKey = date.toString(),
                headerLabel = label,
                totalDistanceMeters = dayTrips.sumOf { if (it.distanceMeters.isFinite() && it.distanceMeters >= 0.0) it.distanceMeters else 0.0 },
                trips = dayTrips
            )
        }
}

private fun formatDateHeaderLabel(
    date: LocalDate,
    today: LocalDate,
    yesterday: LocalDate,
    language: AppLanguage
): String {
    return when (date) {
        today -> if (language == AppLanguage.EN) "Today" else "Hari Ini"
        yesterday -> if (language == AppLanguage.EN) "Yesterday" else "Kemarin"
        else -> {
            val fmt = if (language == AppLanguage.EN) enDateFormatter else idDateFormatter
            date.format(fmt)
        }
    }
}
