package com.evspeed.app.ui.history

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

private val dateHeaderFormatter = DateTimeFormatter.ofPattern("EEEE, dd MMM yyyy", Locale("id", "ID"))

fun groupTripsByDate(
    trips: List<TripEntity>,
    nowMillis: Long = System.currentTimeMillis(),
    zoneId: ZoneId = ZoneId.systemDefault()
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
            val label = formatDateHeaderLabel(date, today, yesterday)
            TripDateGroup(
                dateKey = date.toString(),
                headerLabel = label,
                totalDistanceMeters = dayTrips.sumOf { it.distanceMeters },
                trips = dayTrips
            )
        }
}

private fun formatDateHeaderLabel(
    date: LocalDate,
    today: LocalDate,
    yesterday: LocalDate
): String {
    return when (date) {
        today -> "Hari Ini"
        yesterday -> "Kemarin"
        else -> date.format(dateHeaderFormatter)
    }
}
