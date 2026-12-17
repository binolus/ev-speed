package com.evspeed.app.ui.history

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.evspeed.app.data.AppDatabase
import com.evspeed.app.data.AppLanguage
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

    var selectedSubTab by rememberSaveable { mutableIntStateOf(0) } // 0 = list, 1 = analytics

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
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = strings.historyTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary
                )
                activeBike?.let { bike ->
                    Text(
                        text = bike.name,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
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

        Spacer(modifier = Modifier.height(12.dp))

        Surface(
            shape = RoundedCornerShape(4.dp),
            color = palette.surface,
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(
                    0 to strings.navHistory,
                    1 to strings.analyticsTabLabel
                ).forEach { (idx, label) ->
                    val selected = selectedSubTab == idx
                    Surface(
                        shape = RoundedCornerShape(3.dp),
                        color = if (selected) palette.accent else Color.Transparent,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { selectedSubTab = idx }
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = if (selected) palette.onAccent else palette.textSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp, horizontal = 10.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (selectedSubTab == 1) {
            AnalyticsSection(
                trips = trips,
                chargingLogs = chargingLogs,
                avgWhPerKm = activeBike?.avgWhPerKm ?: settings.avgWhPerKm,
                capacityWh = activeBike?.batteryCapacityWh ?: settings.batteryCapacityWh,
                tariffIdrPerKwh = settings.electricityTariffIdr,
                isEnglish = settings.language == AppLanguage.EN
            )
        } else {
            if (trips.isEmpty()) {
                HistorySummaryCard(
                    totalDistanceMeters = totalDistanceMeters,
                    tripCount = trips.size
                )
                Spacer(modifier = Modifier.height(12.dp))
                EmptyHistoryState(onGoToCockpit = onGoToCockpit)
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    item(key = "summary") {
                        HistorySummaryCard(
                            totalDistanceMeters = totalDistanceMeters,
                            tripCount = trips.size
                        )
                    }
                    items(dateGroups, key = { "group_${it.dateKey}" }) { group ->
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            DateGroupHeader(group = group)
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = palette.surface,
                                border = BorderStroke(1.dp, palette.border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    group.trips.forEachIndexed { index, trip ->
                                        TripRowItem(
                                            trip = trip,
                                            tripNumber = group.trips.size - index,
                                            language = settings.language,
                                            onClick = { onOpenTrip(trip.id) }
                                        )
                                        if (index < group.trips.lastIndex) {
                                            HorizontalDivider(
                                                color = palette.border,
                                                thickness = 1.dp,
                                                modifier = Modifier.padding(horizontal = 14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistorySummaryCard(
    totalDistanceMeters: Double,
    tripCount: Int
) {
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = palette.surface,
        border = BorderStroke(1.dp, palette.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = strings.storedGpsOdometer,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary
                )
                Text(
                    text = "${Formatters.formatDistanceKm(totalDistanceMeters)} km",
                    style = TabularMetricStyle.copy(fontSize = 22.sp, fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary
                )
            }
            VerticalDivider(
                modifier = Modifier
                    .height(36.dp)
                    .padding(horizontal = 14.dp),
                thickness = 1.dp,
                color = palette.border
            )
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = strings.totalTripsLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary
                )
                Text(
                    text = "$tripCount",
                    style = TabularMetricStyle.copy(fontSize = 22.sp, fontWeight = FontWeight.SemiBold),
                    color = palette.accent
                )
            }
        }
    }
}

@Composable
private fun AnalyticsSection(
    trips: List<TripEntity>,
    chargingLogs: List<ChargingLogEntity>,
    avgWhPerKm: Double,
    capacityWh: Double,
    tariffIdrPerKwh: Int,
    isEnglish: Boolean
) {
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    var selectedPeriod by rememberSaveable { mutableIntStateOf(0) } // 0 = This Month, 1 = All Time

    val zone = remember { ZoneId.systemDefault() }
    val nowZdt = remember(trips.size) { ZonedDateTime.now(zone) }
    val monthStartMillis = remember(nowZdt) {
        nowZdt.withDayOfMonth(1).toLocalDate().atStartOfDay(zone).toInstant().toEpochMilli()
    }

    val periodTrips = remember(trips, selectedPeriod, monthStartMillis) {
        if (selectedPeriod == 0) trips.filter { it.startedAtMillis >= monthStartMillis } else trips
    }
    val periodCharges = remember(chargingLogs, selectedPeriod, monthStartMillis) {
        if (selectedPeriod == 0) chargingLogs.filter { it.chargedAtMillis >= monthStartMillis } else chargingLogs
    }

    val periodKm = remember(periodTrips) { periodTrips.sumOf { it.distanceMeters } / 1000.0 }
    val avgKmPerTrip = if (periodTrips.isNotEmpty()) periodKm / periodTrips.size else 0.0
    val periodChargeCostIdr = remember(periodCharges) { periodCharges.sumOf { it.costIdr } }

    val actualWhPerKm = remember(periodTrips, capacityWh) {
        val validSamples = periodTrips.mapNotNull { t ->
            val distKm = t.distanceMeters / 1000.0
            val whKm = EvRangeMath.calculateActualWhPerKm(
                distanceKm = distKm,
                startSocPct = t.startSocPct,
                endSocPct = t.endSocPct,
                capacityWh = capacityWh
            )
            if (whKm != null) distKm to whKm else null
        }
        EvRangeMath.computeWeightedActualWhPerKm(validSamples)
    }
    val effectiveWhPerKm = actualWhPerKm ?: avgWhPerKm
    val estimatedEnergyKwh = remember(periodKm, effectiveWhPerKm) {
        (periodKm * effectiveWhPerKm) / 1000.0
    }
    val estimatedEvCostIdr = remember(periodKm, effectiveWhPerKm, tariffIdrPerKwh) {
        EvRangeMath.estimateElectricCostIdr(
            distanceKm = periodKm,
            whPerKm = effectiveWhPerKm,
            tariffIdrPerKwh = tariffIdrPerKwh
        )
    }
    val savings = remember(periodKm, estimatedEvCostIdr) {
        EvRangeMath.calculateEvVsPetrolSavings(
            totalDistanceKm = periodKm,
            totalChargingCostIdr = estimatedEvCostIdr
        )
    }
    val co2SavedKg = remember(periodKm) {
        EvRangeMath.estimateCo2SavedKg(periodKm)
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
    val weekLabels = remember(isEnglish, strings.thisWeekShortLabel) {
        if (isEnglish) listOf("-3w", "-2w", "-1w", strings.thisWeekShortLabel)
        else listOf("-3m", "-2m", "-1m", strings.thisWeekShortLabel)
    }

    val idrFmt = remember { NumberFormat.getNumberInstance(Locale("in", "ID")) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Period Filter: This Month | All Time
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = palette.surface,
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(
                    0 to strings.periodThisMonthLabel,
                    1 to strings.periodAllTimeLabel
                ).forEach { (idx, label) ->
                    val selected = selectedPeriod == idx
                    Surface(
                        shape = RoundedCornerShape(3.dp),
                        color = if (selected) palette.accent else Color.Transparent,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { selectedPeriod = idx }
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = if (selected) palette.onAccent else palette.textSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 7.dp, horizontal = 8.dp)
                        )
                    }
                }
            }
        }

        // Hero Savings Card (Distance-based EV cost vs Petrol)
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
                    color = palette.textPrimary
                )
                Text(
                    text = strings.petrolRefFootnote,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
        }

        // 2x2 EV KPI Grid
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = palette.surface,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = if (selectedPeriod == 0) strings.monthlyDistanceLabel else strings.distanceLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary
                    )
                    Text(
                        text = "${String.format(Locale.US, "%.1f", periodKm)} km",
                        style = TabularMetricStyle.copy(fontSize = 20.sp),
                        color = palette.textPrimary
                    )
                    Text(
                        text = "${periodTrips.size} ${strings.tripCountUnit} · ${strings.avgShortLabel} ${String.format(Locale.US, "%.1f", avgKmPerTrip)} km",
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = palette.surface,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = if (actualWhPerKm != null) strings.actualEfficiencyLabel else strings.avgWhKmStatLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary
                    )
                    Text(
                        text = "${effectiveWhPerKm.roundToInt()} Wh/km",
                        style = TabularMetricStyle.copy(fontSize = 20.sp),
                        color = palette.textPrimary
                    )
                    Text(
                        text = "Baseline ${avgWhPerKm.roundToInt()} Wh/km",
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = palette.surface,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(strings.estimatedEnergyLabel, style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                    Text(
                        text = "${String.format(Locale.US, "%.2f", estimatedEnergyKwh)} kWh",
                        style = TabularMetricStyle.copy(fontSize = 20.sp),
                        color = palette.textPrimary
                    )
                    Text(
                        text = "Est. Rp ${idrFmt.format(estimatedEvCostIdr)}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = palette.surface,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(strings.co2SavedLabel, style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                    Text(
                        text = "${String.format(Locale.US, "%.1f", co2SavedKg)} kg",
                        style = TabularMetricStyle.copy(fontSize = 20.sp),
                        color = palette.success
                    )
                    Text(
                        text = "${strings.loggedChargesLabel}: ${periodCharges.size}x · Rp ${idrFmt.format(periodChargeCostIdr)}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(4.dp),
            color = palette.surface,
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(strings.weeklyChartTitle, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                    Text(
                        text = "${String.format(Locale.US, "%.0f", weeklyKm.sum())} km",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = palette.accent
                    )
                }

                val maxWeekKm = max(weeklyKm.maxOrNull() ?: 1.0, 1.0)
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                ) {
                    val slotW = size.width / 4f
                    val barW = slotW * 0.44f
                    weeklyKm.forEachIndexed { idx, km ->
                        val left = idx * slotW + (slotW - barW) / 2f
                        if (km <= 0.0) {
                            val tickH = 2.dp.toPx()
                            drawRoundRect(
                                color = palette.border,
                                topLeft = Offset(left, size.height - tickH),
                                size = Size(barW, tickH),
                                cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
                            )
                        } else {
                            val ratio = (km / maxWeekKm).toFloat().coerceIn(0.06f, 1f)
                            val barH = size.height * ratio
                            drawRoundRect(
                                color = palette.accent,
                                topLeft = Offset(left, size.height - barH),
                                size = Size(barW, barH),
                                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                            )
                        }
                    }
                    drawLine(
                        color = palette.border,
                        start = Offset(0f, size.height),
                        end = Offset(size.width, size.height),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                Row(modifier = Modifier.fillMaxWidth()) {
                    weeklyKm.forEachIndexed { idx, km ->
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = weekLabels[idx],
                                style = MaterialTheme.typography.labelMedium,
                                color = if (idx == 3) palette.accent else palette.textSecondary,
                                maxLines = 1
                            )
                            Text(
                                text = "${String.format(Locale.US, "%.0f", km)} km",
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = palette.textPrimary
                            )
                        }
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
            .padding(top = 6.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = group.headerLabel,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "${group.trips.size} ${strings.tripCountUnit} · ${Formatters.formatDistanceKm(group.totalDistanceMeters)} km",
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            color = palette.textSecondary,
            maxLines = 1,
            softWrap = false
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TripRowItem(
    trip: TripEntity,
    tripNumber: Int,
    language: AppLanguage,
    onClick: () -> Unit
) {
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    val destPrefix = if (language == AppLanguage.EN) "To" else "Ke"
    val destLabel = compactDestinationLabel(trip.endAddress)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Trip #$tripNumber",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                    Text(
                        text = "· ${Formatters.formatTimeOnly(trip.startedAtMillis, language)}",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = palette.textSecondary
                    )
                }
                Text(
                    text = "$destPrefix $destLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = "${Formatters.formatDistanceKm(trip.distanceMeters)} km",
                style = TabularMetricStyle.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
                color = palette.accent
            )
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            HistoryMetricChip(
                text = "${strings.durationShortLabel} ${Formatters.formatDuration(trip.durationMillis)}",
                textColor = palette.textSecondary
            )
            HistoryMetricChip(
                text = "${strings.avgShortLabel} ${Formatters.formatSpeedInt(trip.avgSpeedKmh)} ${strings.speedUnit}",
                textColor = palette.textSecondary
            )
            if (trip.startSocPct != null && trip.endSocPct != null) {
                HistoryMetricChip(
                    text = "${trip.startSocPct}%→${trip.endSocPct}%",
                    textColor = palette.accent
                )
            } else if (trip.endSocPct != null) {
                HistoryMetricChip(
                    text = "${strings.batteryLabel} ${trip.endSocPct}%",
                    textColor = palette.accent
                )
            }
        }
    }
}

private fun compactDestinationLabel(rawAddress: String): String {
    val parts = rawAddress.split(",").map { it.trim() }.filter { it.isNotBlank() }
    if (parts.isEmpty()) return "-"
    val first = parts[0]
    val isCodeOrTooShort = first.contains("+") || first.all { it.isDigit() } || first.length < 3
    return if (isCodeOrTooShort && parts.size > 1) parts[1] else first
}

@Composable
private fun HistoryMetricChip(
    text: String,
    textColor: Color
) {
    val palette = EvTheme.colors
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = palette.background
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            color = textColor,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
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
