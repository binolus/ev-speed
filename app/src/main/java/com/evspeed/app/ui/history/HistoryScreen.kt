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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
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
import com.evspeed.app.ui.components.PetrolBaselineDialog
import com.evspeed.app.ui.i18n.LocalAppStrings
import com.evspeed.app.ui.theme.EvTheme
import com.evspeed.app.ui.theme.TabularMetricStyle
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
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
    val effectiveBikeId = activeBike?.id ?: settings.activeBikeId
    val trips by dao.observeTripsByBike(effectiveBikeId).collectAsStateWithLifecycle(initialValue = emptyList())
    val chargingLogs by chargingDao.observeLogsByBike(effectiveBikeId).collectAsStateWithLifecycle(initialValue = emptyList())

    var selectedSubTab by rememberSaveable { mutableIntStateOf(0) } // 0 = list, 1 = analytics
    var selectedPeriod by rememberSaveable { mutableIntStateOf(0) } // 0 = This Month, 1 = All Time
    var isExportingCsv by remember { mutableStateOf(false) }
    var csvError by remember { mutableStateOf<String?>(null) }

    var todayEpochDay by remember { mutableLongStateOf(LocalDate.now().toEpochDay()) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                todayEpochDay = LocalDate.now().toEpochDay()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val totalDistanceMeters = remember(trips) {
        trips.sumOf { if (it.distanceMeters.isFinite() && it.distanceMeters >= 0.0) it.distanceMeters else 0.0 }
    }
    val dateGroups = remember(trips, settings.language, todayEpochDay) {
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
                        color = palette.accentText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (trips.isNotEmpty()) {
                OutlinedButton(
                    onClick = {
                        if (isExportingCsv) return@OutlinedButton
                        isExportingCsv = true
                        csvError = null
                        scope.launch {
                            try {
                                val bikeMap = bikes.associateBy { it.id }
                                val csv = CsvExporter.buildTripsCsv(trips, bikeMap)
                                CsvExporter.exportAndShare(
                                    context = context,
                                    fileName = "evspeed_trips.csv",
                                    csvContent = csv,
                                    chooserTitle = strings.exportCsvCta
                                )
                            } catch (e: Exception) {
                                csvError = "${strings.exportCsvFailedPrefix} ${e.message ?: "error"}"
                            } finally {
                                isExportingCsv = false
                            }
                        }
                    },
                    enabled = !isExportingCsv,
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(1.dp, palette.border),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.heightIn(min = 44.dp)
                ) {
                    if (isExportingCsv) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            color = palette.textPrimary,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(
                        text = strings.exportCsvCta,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }

        csvError?.let { err ->
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = err,
                style = MaterialTheme.typography.bodySmall,
                color = palette.dangerText
            )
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
                            .heightIn(min = 44.dp)
                            .clickable { selectedSubTab = idx }
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = if (selected) palette.onAccent else palette.textSecondary,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (selectedSubTab == 1) {
            if (trips.isEmpty()) {
                EmptyHistoryState(onGoToCockpit = onGoToCockpit)
            } else {
                AnalyticsSection(
                    trips = trips,
                    chargingLogs = chargingLogs,
                    avgWhPerKm = activeBike?.avgWhPerKm ?: settings.avgWhPerKm,
                    capacityWh = activeBike?.batteryCapacityWh ?: settings.batteryCapacityWh,
                    tariffIdrPerKwh = settings.electricityTariffIdr,
                    petrolKmPerLiter = settings.petrolKmPerLiter,
                    petrolPriceIdrPerLiter = settings.petrolPriceIdrPerLiter,
                    language = settings.language,
                    selectedPeriod = selectedPeriod,
                    onPeriodChange = { selectedPeriod = it },
                    todayEpochDay = todayEpochDay
                )
            }
        } else {
            if (trips.isEmpty()) {
                HistorySummaryCard(
                    totalDistanceMeters = totalDistanceMeters,
                    tripCount = trips.size,
                    language = settings.language
                )
                Spacer(modifier = Modifier.height(12.dp))
                EmptyHistoryState(onGoToCockpit = onGoToCockpit)
            } else {
                val activeCapacityWh = activeBike?.batteryCapacityWh ?: settings.batteryCapacityWh
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    item(key = "summary") {
                        HistorySummaryCard(
                            totalDistanceMeters = totalDistanceMeters,
                            tripCount = trips.size,
                            language = settings.language
                        )
                    }
                    items(dateGroups, key = { "group_${it.dateKey}" }) { group ->
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            DateGroupHeader(group = group, language = settings.language)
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
                                            capacityWh = activeCapacityWh,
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
    tripCount: Int,
    language: AppLanguage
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
                    text = "${Formatters.formatDistanceKm(totalDistanceMeters, language)} km",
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
                    color = palette.accentText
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
    petrolKmPerLiter: Double,
    petrolPriceIdrPerLiter: Long,
    language: AppLanguage,
    selectedPeriod: Int,
    onPeriodChange: (Int) -> Unit,
    todayEpochDay: Long
) {
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    val isEnglish = language == AppLanguage.EN
    var showPetrolBaselineDialog by remember { mutableStateOf(false) }

    val zone = remember { ZoneId.systemDefault() }
    val nowZdt = remember(todayEpochDay) { ZonedDateTime.now(zone) }
    val monthStartMillis = remember(nowZdt) {
        nowZdt.withDayOfMonth(1).toLocalDate().atStartOfDay(zone).toInstant().toEpochMilli()
    }

    val periodTrips = remember(trips, selectedPeriod, monthStartMillis) {
        if (selectedPeriod == 0) trips.filter { it.startedAtMillis >= monthStartMillis } else trips
    }
    val periodCharges = remember(chargingLogs, selectedPeriod, monthStartMillis) {
        if (selectedPeriod == 0) chargingLogs.filter { it.chargedAtMillis >= monthStartMillis } else chargingLogs
    }

    val periodKm = remember(periodTrips) {
        periodTrips.sumOf { if (it.distanceMeters.isFinite() && it.distanceMeters >= 0.0) it.distanceMeters else 0.0 } / 1000.0
    }
    val avgKmPerTrip = if (periodTrips.isNotEmpty()) periodKm / periodTrips.size else 0.0
    val periodChargeCostIdr = remember(periodCharges) { periodCharges.sumOf { it.costIdr.coerceAtLeast(0L) } }

    val actualWhPerKm = remember(periodTrips, capacityWh) {
        val validSamples = periodTrips.mapNotNull { t ->
            val distKm = (if (t.distanceMeters.isFinite() && t.distanceMeters >= 0.0) t.distanceMeters else 0.0) / 1000.0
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
    val safeBaselineWhKm = if (avgWhPerKm.isFinite() && avgWhPerKm > 0.0) avgWhPerKm else 24.0
    val effectiveWhPerKm = actualWhPerKm?.takeIf { it.isFinite() && it > 0.0 } ?: safeBaselineWhKm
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
    val savings = remember(periodKm, estimatedEvCostIdr, petrolKmPerLiter, petrolPriceIdrPerLiter) {
        EvRangeMath.calculateEvVsPetrolSavings(
            totalDistanceKm = periodKm,
            totalChargingCostIdr = estimatedEvCostIdr,
            petrolKmPerLiter = petrolKmPerLiter,
            petrolPriceIdrPerLiter = petrolPriceIdrPerLiter
        )
    }
    val co2SavedKg = remember(periodKm, petrolKmPerLiter) {
        EvRangeMath.estimateCo2SavedKg(periodKm, petrolKmPerLiter = petrolKmPerLiter)
    }
    val petrolLitersSaved = remember(periodKm, petrolKmPerLiter) {
        if (periodKm > 0.0 && petrolKmPerLiter > 0.0) periodKm / petrolKmPerLiter else 0.0
    }

    val weeklyKm = remember(trips, nowZdt) {
        val bins = DoubleArray(4)
        val nowMs = nowZdt.toInstant().toEpochMilli()
        val weekMs = 7L * 86_400_000L
        trips.forEach { t ->
            val deltaMs = nowMs - t.startedAtMillis
            if (deltaMs >= 0L) {
                val ageWeeks = (deltaMs / weekMs).toInt()
                if (ageWeeks in 0..3 && t.distanceMeters.isFinite() && t.distanceMeters > 0.0) {
                    bins[3 - ageWeeks] += t.distanceMeters / 1000.0
                }
            }
        }
        bins.toList()
    }
    val weekLabels = remember(isEnglish, strings.thisWeekShortLabel) {
        if (isEnglish) listOf("-3w", "-2w", "-1w", strings.thisWeekShortLabel)
        else listOf("-3m", "-2m", "-1m", strings.thisWeekShortLabel)
    }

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
                            .heightIn(min = 44.dp)
                            .clickable { onPeriodChange(idx) }
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = if (selected) palette.onAccent else palette.textSecondary,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        if (selectedPeriod == 0 && periodTrips.isEmpty() && trips.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = palette.surface,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.periodEmptyHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = { onPeriodChange(1) },
                        modifier = Modifier.heightIn(min = 44.dp)
                    ) {
                        Text(strings.switchToAllTimeCta, color = palette.accentText)
                    }
                }
            }
        }

        // Hero Savings Card (Distance-based EV cost vs Petrol)
        val isNegativeSavings = savings.savingsIdr < 0L
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = palette.surface,
            border = BorderStroke(1.dp, if (isNegativeSavings) palette.danger else palette.accent),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = if (selectedPeriod == 0) strings.evSavingsTitle else strings.evSavingsAllTimeTitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary
                )
                Text(
                    text = Formatters.formatRupiah(savings.savingsIdr, language),
                    style = TabularMetricStyle.copy(fontSize = 28.sp, fontWeight = FontWeight.SemiBold),
                    color = if (isNegativeSavings) palette.dangerText else palette.accentText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (isNegativeSavings) {
                    Text(
                        text = strings.evMoreCostlyLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.dangerText
                    )
                }
                Text(
                    text = "${strings.evSavingsComparePrefix} ${Formatters.formatRupiah(savings.evCostPerKmIdr, language)}/km vs ${Formatters.formatRupiah(savings.petrolCostPerKmIdr, language)}/km",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = palette.textPrimary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val dynamicRefText = if (isEnglish) {
                        "Ref. petrol ${Formatters.formatRupiah(petrolPriceIdrPerLiter, language)}/L (${Formatters.formatDecimalInput(petrolKmPerLiter)} km/L) · EV cost based on distance & tariff"
                    } else {
                        "Ref. bensin ${Formatters.formatRupiah(petrolPriceIdrPerLiter, language)}/L (${Formatters.formatDecimalInput(petrolKmPerLiter)} km/L) · biaya EV berdasar jarak & tarif PLN"
                    }
                    Text(
                        text = dynamicRefText,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = { showPetrolBaselineDialog = true },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 44.dp)
                    ) {
                        Text(
                            text = strings.editBaselineAction,
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.accentText
                        )
                    }
                }
            }
        }

        // 2x2 EV KPI Grid
        val tripUnit = if (isEnglish && periodTrips.size == 1) "trip" else strings.tripCountUnit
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
                        text = if (selectedPeriod == 0) strings.monthlyDistanceLabel else strings.allTimeDistanceLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${Formatters.formatDecimal(periodKm, 1, language)} km",
                        style = TabularMetricStyle.copy(fontSize = 20.sp),
                        color = palette.textPrimary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${periodTrips.size} $tripUnit · ${strings.avgShortLabel} ${Formatters.formatDecimal(avgKmPerTrip, 1, language)} km",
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
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${effectiveWhPerKm.roundToInt()} Wh/km",
                        style = TabularMetricStyle.copy(fontSize = 20.sp),
                        color = palette.textPrimary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${strings.baselinePrefix} ${safeBaselineWhKm.roundToInt()} Wh/km",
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
                    Text(
                        strings.estimatedEnergyLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${Formatters.formatDecimal(estimatedEnergyKwh, 2, language)} kWh",
                        style = TabularMetricStyle.copy(fontSize = 20.sp),
                        color = palette.textPrimary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${strings.estPrefix} ${Formatters.formatRupiah(estimatedEvCostIdr, language)}",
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
                        strings.co2SavedLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${Formatters.formatDecimal(co2SavedKg, 1, language)} kg",
                        style = TabularMetricStyle.copy(fontSize = 20.sp),
                        color = palette.success,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    val fuelEqText = if (isEnglish) "≈ ${Formatters.formatDecimal(petrolLitersSaved, 1, language)} L petrol"
                    else "≈ ${Formatters.formatDecimal(petrolLitersSaved, 1, language)} L bensin"
                    Text(
                        text = fuelEqText,
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Dedicated compact Logged Charges summary row
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = palette.surface,
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.loggedChargesLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary
                )
                Text(
                    text = "${periodCharges.size}x · ${Formatters.formatRupiah(periodChargeCostIdr, language)}",
                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                    color = palette.textPrimary
                )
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
                        text = "${Formatters.formatDecimal(weeklyKm.sum(), 1, language)} km",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = palette.accentText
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
                                color = if (idx == 3) palette.accentText else palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${Formatters.formatDecimal(km, 1, language)} km",
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }

    if (showPetrolBaselineDialog) {
        PetrolBaselineDialog(
            initialKmPerLiter = petrolKmPerLiter,
            initialPriceIdrPerLiter = petrolPriceIdrPerLiter,
            onDismiss = { showPetrolBaselineDialog = false },
            onSave = { kmL, price ->
                showPetrolBaselineDialog = false
                AppPreferences.setPetrolBaseline(kmL, price)
            }
        )
    }
}

@Composable
private fun DateGroupHeader(group: TripDateGroup, language: AppLanguage) {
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
            text = "${group.trips.size} ${if (group.trips.size == 1) "trip" else strings.tripCountUnit} · ${Formatters.formatDistanceKm(group.totalDistanceMeters, language)} km",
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
    capacityWh: Double,
    language: AppLanguage,
    onClick: () -> Unit
) {
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    val destPrefix = if (language == AppLanguage.EN) "To" else "Ke"
    val destLabel = compactDestinationLabel(trip.endAddress)
    val tripActualWhKm = remember(trip.distanceMeters, trip.startSocPct, trip.endSocPct, capacityWh) {
        val distKm = if (trip.distanceMeters.isFinite() && trip.distanceMeters > 0.0) trip.distanceMeters / 1000.0 else 0.0
        EvRangeMath.calculateActualWhPerKm(
            distanceKm = distKm,
            startSocPct = trip.startSocPct,
            endSocPct = trip.endSocPct,
            capacityWh = capacityWh
        )
    }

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
                        text = Formatters.formatTimeRange(trip.startedAtMillis, trip.endedAtMillis, language),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
                        color = palette.textPrimary
                    )
                    Text(
                        text = "· #$tripNumber",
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
                text = "${Formatters.formatDistanceKm(trip.distanceMeters, language)} km",
                style = TabularMetricStyle.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
                color = palette.accentText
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
                    textColor = palette.accentText
                )
            } else if (trip.endSocPct != null) {
                HistoryMetricChip(
                    text = "${strings.batteryLabel} ${trip.endSocPct}%",
                    textColor = palette.accentText
                )
            }
            if (tripActualWhKm != null) {
                HistoryMetricChip(
                    text = "${Formatters.formatDecimal(tripActualWhKm, 1, language)} Wh/km",
                    textColor = palette.accentText
                )
            }
        }
    }
}

private fun compactDestinationLabel(rawAddress: String): String {
    val parts = rawAddress.split(",").map { it.trim() }.filter { it.isNotBlank() }
    if (parts.isEmpty()) return "-"
    if (parts.size == 2 && parts[0].toDoubleOrNull() != null && parts[1].toDoubleOrNull() != null) {
        return "${parts[0]}, ${parts[1]}"
    }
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
