package com.evspeed.app.ui.history

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.evspeed.app.data.AppDatabase
import com.evspeed.app.data.AppPreferences
import com.evspeed.app.data.ChargingLogEntity
import com.evspeed.app.data.TripEntity
import com.evspeed.app.share.CsvExporter
import com.evspeed.app.tracking.EvRangeMath
import com.evspeed.app.ui.Formatters
import com.evspeed.app.ui.i18n.LocalAppStrings
import com.evspeed.app.ui.theme.EvTheme
import com.evspeed.app.ui.theme.TabularMetricStyle
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun HistoryScreen(
    onOpenTrip: (Long) -> Unit,
    onGoToCockpit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    val scope = rememberCoroutineScope()
    val settings by AppPreferences.settings.collectAsStateWithLifecycle()
    val db = remember(context) { AppDatabase.getInstance(context) }
    val dao = remember(db) { db.tripDao() }
    val bikeDao = remember(db) { db.bikeDao() }
    val chargingDao = remember(db) { db.chargingDao() }

    val bikes by bikeDao.observeAllBikes().collectAsStateWithLifecycle(initialValue = emptyList())
    val activeBike = remember(bikes, settings.activeBikeId) {
        bikes.firstOrNull { it.id == settings.activeBikeId } ?: bikes.firstOrNull()
    }
    val trips by dao.observeTripsByBike(settings.activeBikeId).collectAsStateWithLifecycle(initialValue = emptyList())
    val chargingLogs by chargingDao.observeLogsByBike(settings.activeBikeId).collectAsStateWithLifecycle(initialValue = emptyList())

    var selectedSubTab by remember { mutableIntStateOf(0) } // 0 = list, 1 = analytics

    val totalDistanceMeters = remember(trips) { trips.sumOf { it.distanceMeters } }
    val dateGroups = remember(trips, settings.language) {
        groupTripsByDate(trips, language = settings.language)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = strings.historyTitle,
                style = MaterialTheme.typography.titleLarge,
                color = palette.textPrimary
            )
            if (trips.isNotEmpty()) {
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            val bikeMap = bikes.associateBy { it.id }
                            val csv = CsvExporter.buildTripsCsv(trips, bikeMap)
                            CsvExporter.exportAndShare(
                                context = context,
                                fileName = "evspeed_trips.csv",
                                csvContent = csv,
                                chooserTitle = strings.exportCsvCta
                            )
                        }
                    },
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(1.dp, palette.border),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Text(
                        text = strings.exportCsvCta,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textPrimary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                0 to strings.navHistory,
                1 to strings.analyticsTabLabel
            ).forEach { (idx, label) ->
                val selected = selectedSubTab == idx
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = if (selected) palette.accent else palette.surface,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { selectedSubTab = idx }
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) palette.onAccent else palette.textSecondary,
                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 12.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (selectedSubTab == 1) {
            AnalyticsSection(
                trips = trips,
                chargingLogs = chargingLogs,
                avgWhPerKm = activeBike?.avgWhPerKm ?: settings.avgWhPerKm
            )
        } else {
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = palette.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        val bikeSuffix = activeBike?.name?.let { " ($it)" }.orEmpty()
                        Text(
                            text = "${strings.storedGpsOdometer}$bikeSuffix",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textSecondary
                        )
                        Text(
                            text = "${Formatters.formatDistanceKm(totalDistanceMeters)} km",
                            style = TabularMetricStyle.copy(fontSize = 26.sp),
                            color = palette.textPrimary
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = strings.totalTripsLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textSecondary
                        )
                        Text(
                            text = "${trips.size}",
                            style = TabularMetricStyle.copy(fontSize = 26.sp),
                            color = palette.accent
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (trips.isEmpty()) {
                EmptyHistoryState(onGoToCockpit = onGoToCockpit)
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    dateGroups.forEach { group ->
                        item(key = "header_${group.dateKey}") {
                            DateGroupHeader(group = group)
                        }
                        items(group.trips, key = { it.id }) { trip ->
                            TripRowItem(
                                trip = trip,
                                onClick = { onOpenTrip(trip.id) }
                            )
                            HorizontalDivider(color = palette.border, thickness = 1.dp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalyticsSection(
    trips: List<TripEntity>,
    chargingLogs: List<ChargingLogEntity>,
    avgWhPerKm: Double
) {
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    val zone = remember { ZoneId.systemDefault() }
    val nowZdt = remember { ZonedDateTime.now(zone) }
    val monthStartMillis = remember(nowZdt) {
        nowZdt.withDayOfMonth(1).toLocalDate().atStartOfDay(zone).toInstant().toEpochMilli()
    }

    val monthTrips = remember(trips, monthStartMillis) {
        trips.filter { it.startedAtMillis >= monthStartMillis }
    }
    val monthCharges = remember(chargingLogs, monthStartMillis) {
        chargingLogs.filter { it.chargedAtMillis >= monthStartMillis }
    }
    val monthKm = remember(monthTrips) { monthTrips.sumOf { it.distanceMeters } / 1000.0 }
    val monthChargeCostIdr = remember(monthCharges) { monthCharges.sumOf { it.costIdr } }
    val savings = remember(monthKm, monthChargeCostIdr) {
        EvRangeMath.calculateEvVsPetrolSavings(
            totalDistanceKm = monthKm,
            totalChargingCostIdr = monthChargeCostIdr
        )
    }

    val weeklyKm = remember(trips, nowZdt) {
        val bins = DoubleArray(4)
        val nowMs = nowZdt.toInstant().toEpochMilli()
        val weekMs = 7L * 86_400_000L
        trips.forEach { t ->
            val ageWeeks = ((nowMs - t.startedAtMillis) / weekMs).toInt()
            if (ageWeeks in 0..3) {
                bins[3 - ageWeeks] += t.distanceMeters / 1000.0
            }
        }
        bins.toList()
    }

    val idrFmt = remember { NumberFormat.getNumberInstance(Locale("in", "ID")) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = palette.surface,
            border = BorderStroke(1.dp, palette.accent),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = strings.evSavingsTitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary
                )
                Text(
                    text = "Rp ${idrFmt.format(savings.savingsIdr.coerceAtLeast(0L))}",
                    style = TabularMetricStyle.copy(fontSize = 28.sp, fontWeight = FontWeight.SemiBold),
                    color = palette.accent
                )
                Text(
                    text = "${strings.evSavingsComparePrefix} Rp ${idrFmt.format(savings.evCostPerKmIdr)}/km vs Rp ${idrFmt.format(savings.petrolCostPerKmIdr)}/km",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = palette.textSecondary
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = palette.surface,
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(strings.monthlyDistanceLabel, style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                    Text(
                        text = "${String.format(Locale.US, "%.1f", monthKm)} km",
                        style = TabularMetricStyle.copy(fontSize = 20.sp),
                        color = palette.textPrimary
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = palette.surface,
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(strings.avgWhKmStatLabel, style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                    Text(
                        text = "${avgWhPerKm.roundToInt()} Wh/km",
                        style = TabularMetricStyle.copy(fontSize = 20.sp),
                        color = palette.textPrimary
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(4.dp),
            color = palette.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(strings.monthlyDistanceLabel, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                    Text(
                        text = "${monthCharges.size}x cas · Rp ${idrFmt.format(monthChargeCostIdr)}",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = palette.textSecondary
                    )
                }

                val maxWeekKm = max(weeklyKm.maxOrNull() ?: 1.0, 1.0)
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                ) {
                    val slotW = size.width / 4f
                    val barW = slotW * 0.48f
                    weeklyKm.forEachIndexed { idx, km ->
                        val ratio = (km / maxWeekKm).toFloat().coerceIn(0.06f, 1f)
                        val barH = size.height * ratio
                        val left = idx * slotW + (slotW - barW) / 2f
                        drawRoundRect(
                            color = palette.accent,
                            topLeft = Offset(left, size.height - barH),
                            size = Size(barW, barH),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    weeklyKm.forEachIndexed { idx, km ->
                        val label = "W${idx + 1}: ${String.format(Locale.US, "%.0f", km)} km"
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = palette.textSecondary
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun DateGroupHeader(group: TripDateGroup) {
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 14.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = group.headerLabel,
            style = MaterialTheme.typography.titleMedium,
            color = palette.textPrimary
        )
        Text(
            text = "${group.trips.size} ${strings.tripCountUnit} · ${Formatters.formatDistanceKm(group.totalDistanceMeters)} km",
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            color = palette.textSecondary
        )
    }
}

@Composable
private fun TripRowItem(
    trip: TripEntity,
    onClick: () -> Unit
) {
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Text(
                text = "${trip.startAddress} -> ${trip.endAddress}",
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp)
            )
            Text(
                text = "${Formatters.formatDistanceKm(trip.distanceMeters)} km",
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                color = palette.accent
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val batteryNote = if (trip.startSocPct != null && trip.endSocPct != null) {
                " · ${trip.startSocPct}%->${trip.endSocPct}%"
            } else {
                ""
            }
            Text(
                text = "${Formatters.formatTimeOnly(trip.startedAtMillis)}$batteryNote",
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = palette.textSecondary
            )
            Text(
                text = "${strings.durationShortLabel} ${Formatters.formatDuration(trip.durationMillis)} · ${strings.topShortLabel} ${Formatters.formatSpeedInt(trip.topSpeedKmh)} ${strings.speedUnit}",
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = palette.textSecondary
            )
        }
    }
}

@Composable
private fun EmptyHistoryState(onGoToCockpit: () -> Unit) {
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = palette.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = strings.emptyHistoryTitle,
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary
            )
            Text(
                text = strings.emptyHistoryBody,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onGoToCockpit,
                shape = RoundedCornerShape(4.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                ),
                modifier = Modifier.height(48.dp)
            ) {
                Text(
                    text = strings.openCockpitCta,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.onAccent
                )
            }
        }
    }
}
