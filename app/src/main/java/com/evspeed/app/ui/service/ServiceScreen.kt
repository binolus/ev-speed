package com.evspeed.app.ui.service

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.evspeed.app.data.AppDatabase
import com.evspeed.app.data.AppLanguage
import com.evspeed.app.data.AppPreferences
import com.evspeed.app.data.BikeEntity
import com.evspeed.app.data.ChargingLogEntity
import com.evspeed.app.data.ChargingPresetEntity
import com.evspeed.app.data.ServiceItemEntity
import com.evspeed.app.data.ServiceLogEntity
import com.evspeed.app.service.ServiceStatus
import com.evspeed.app.service.ServiceStatusCalculator
import com.evspeed.app.service.ServiceUrgency
import com.evspeed.app.share.CsvExporter
import com.evspeed.app.tracking.EvRangeMath
import com.evspeed.app.tracking.TrackingRepository
import com.evspeed.app.ui.Formatters
import com.evspeed.app.ui.i18n.DefaultServiceLocalization
import com.evspeed.app.ui.i18n.LocalAppStrings
import com.evspeed.app.ui.theme.EvTheme
import com.evspeed.app.ui.theme.TabularMetricStyle
import com.evspeed.app.widget.EvSpeedWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun ServiceScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    val db = remember(context) { AppDatabase.getInstance(context) }
    val serviceDao = remember(db) { db.serviceDao() }
    val chargingDao = remember(db) { db.chargingDao() }
    val chargingPresetDao = remember(db) { db.chargingPresetDao() }
    val tripDao = remember(db) { db.tripDao() }
    val bikeDao = remember(db) { db.bikeDao() }
    val scope = rememberCoroutineScope()

    val settings by AppPreferences.settings.collectAsStateWithLifecycle()
    val activeBikeId = settings.activeBikeId
    val activeBike by bikeDao.observeBikeById(activeBikeId).collectAsStateWithLifecycle(initialValue = null)
    val gpsMetersNullable by tripDao.observeTotalDistanceMetersByBike(activeBikeId).collectAsStateWithLifecycle(initialValue = 0.0)
    val items by serviceDao.observeItemsByBike(activeBikeId).collectAsStateWithLifecycle(initialValue = emptyList())
    val logs by serviceDao.observeLogsByBike(activeBikeId).collectAsStateWithLifecycle(initialValue = emptyList())
    val chargingLogs by chargingDao.observeLogsByBike(activeBikeId).collectAsStateWithLifecycle(initialValue = emptyList())
    val chargingPresets by chargingPresetDao.observeAllPresets().collectAsStateWithLifecycle(initialValue = emptyList())

    val baseOdoKm = activeBike?.baseOdometerKm ?: settings.baseOdometerKm
    val batteryCapWh = activeBike?.batteryCapacityWh ?: settings.batteryCapacityWh
    val gpsKm = (gpsMetersNullable ?: 0.0) / 1000.0
    val currentOdoKm = baseOdoKm + gpsKm

    // Seed default charging presets once
    LaunchedEffect(settings.chargingPresetsSeeded) {
        if (!settings.chargingPresetsSeeded) {
            withContext(Dispatchers.IO) {
                if (chargingPresetDao.getAllPresetsOnce().isEmpty()) {
                    chargingPresetDao.insertPresets(
                        ChargingPresetEntity.defaultPresets(
                            language = settings.language,
                            defaultPlnTariff = settings.electricityTariffIdr
                        )
                    )
                }
                AppPreferences.markChargingPresetsSeeded()
            }
        }
    }

    // Seed 8 default EV items for the primary bike if not yet seeded
    LaunchedEffect(activeBikeId, settings.evItemsSeeded) {
        if (activeBikeId == 1L && !settings.evItemsSeeded) {
            withContext(Dispatchers.IO) {
                if (serviceDao.getItemsByBikeOnce(1L).isEmpty()) {
                    val primaryBike = bikeDao.getBikeByIdOnce(1L)
                    val primaryGpsKm = (tripDao.getTotalDistanceMetersByBikeOnce(1L) ?: 0.0) / 1000.0
                    val trueOdoKm = (primaryBike?.baseOdometerKm ?: settings.baseOdometerKm) + primaryGpsKm
                    serviceDao.insertItems(
                        ServiceStatusCalculator.defaultEvServiceItems(
                            currentOdometerKm = trueOdoKm,
                            bikeId = 1L
                        )
                    )
                }
                AppPreferences.markEvItemsSeeded()
            }
        }
    }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var chargingPeriod by rememberSaveable { mutableIntStateOf(0) } // 0 = This Month, 1 = All Time
    var showAddDialog by remember { mutableStateOf(false) }
    var showAddChargeDialog by remember { mutableStateOf(false) }
    var showManagePresetsDialog by remember { mutableStateOf(false) }
    var showBaseOdoDialog by remember { mutableStateOf(false) }
    var itemToEdit by remember { mutableStateOf<ServiceItemEntity?>(null) }
    var itemToLog by remember { mutableStateOf<ServiceItemEntity?>(null) }
    var itemToDelete by remember { mutableStateOf<ServiceItemEntity?>(null) }
    var logToEdit by remember { mutableStateOf<ServiceLogEntity?>(null) }
    var logToDelete by remember { mutableStateOf<ServiceLogEntity?>(null) }
    var chargeToEdit by remember { mutableStateOf<ChargingLogEntity?>(null) }
    var chargeToDelete by remember { mutableStateOf<ChargingLogEntity?>(null) }
    var exportError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(activeBikeId) {
        showAddDialog = false
        showAddChargeDialog = false
        showBaseOdoDialog = false
        itemToEdit = null
        itemToLog = null
        itemToDelete = null
        logToEdit = null
        logToDelete = null
        chargeToEdit = null
        chargeToDelete = null
    }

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

    val evaluatedItems = remember(items, currentOdoKm, todayEpochDay) {
        val now = System.currentTimeMillis()
        items.map { it to ServiceStatusCalculator.evaluate(it, currentOdoKm, now) }
            .sortedWith(
                compareBy<Pair<ServiceItemEntity, ServiceStatus>> { it.second.urgency.ordinal }
                    .thenByDescending { it.second.progressFraction }
            )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .padding(horizontal = 16.dp, vertical = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = strings.serviceTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary
                )
                if (activeBike != null) {
                    Text(
                        text = activeBike!!.name,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.accentText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (selectedTab != 1) {
                OutlinedButton(
                    onClick = {
                        if (selectedTab == 2) showAddChargeDialog = true else showAddDialog = true
                    },
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(1.dp, palette.border),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.heightIn(min = 44.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = palette.accentText
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (selectedTab == 2) strings.logChargeShort else strings.addComponentShort,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.accentText
                    )
                }
            }
        }

        exportError?.let { err ->
            Spacer(modifier = Modifier.height(6.dp))
            Text(text = err, style = MaterialTheme.typography.bodySmall, color = palette.dangerText)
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
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = strings.currentMotoOdometer,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary
                    )
                    Text(
                        text = "${Formatters.formatOdometerKm(currentOdoKm, settings.language)} km",
                        style = TabularMetricStyle.copy(fontSize = 24.sp),
                        color = palette.textPrimary
                    )
                    Text(
                        text = "GPS ${Formatters.formatOdometerKm(gpsKm, settings.language)} km",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = palette.textSecondary
                    )
                }
                TextButton(
                    onClick = { showBaseOdoDialog = true },
                    modifier = Modifier.heightIn(min = 44.dp)
                ) {
                    Text(strings.setOdoAction, color = palette.accentText)
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(4.dp))
                .background(palette.surface)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            SegmentTabButton(
                title = "${strings.scheduleTabPrefix} (${evaluatedItems.size})",
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                modifier = Modifier.weight(1f)
            )
            SegmentTabButton(
                title = "${strings.historyTabPrefix} (${logs.size})",
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                modifier = Modifier.weight(1f)
            )
            SegmentTabButton(
                title = "${strings.chargingTabPrefix} (${chargingLogs.size})",
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        when (selectedTab) {
            0 -> {
                if (evaluatedItems.isEmpty()) {
                    EmptyServiceBlock(
                        title = strings.emptyServiceTitle,
                        body = strings.emptyServiceBody,
                        actionLabel = strings.addComponentAction,
                        onAction = { showAddDialog = true }
                    )
                } else {
                    val overdueCount = evaluatedItems.count { it.second.urgency == ServiceUrgency.OVERDUE }
                    val soonCount = evaluatedItems.count { it.second.urgency == ServiceUrgency.DUE_SOON }
                    val okCount = evaluatedItems.count { it.second.urgency == ServiceUrgency.OK }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        item(key = "schedule_urgency_strip") {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = palette.surface,
                                border = BorderStroke(1.dp, palette.border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "$overdueCount ${strings.statusOverdue}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        color = if (overdueCount > 0) palette.dangerText else palette.textSecondary,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "$soonCount ${strings.statusDueSoon}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        color = if (soonCount > 0) palette.warning else palette.textSecondary,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "$okCount ${strings.statusOk}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        color = palette.accentText,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        items(evaluatedItems, key = { it.first.id }) { (item, status) ->
                            val displayName = DefaultServiceLocalization.localizeName(item.name, settings.language)
                            val displayNotes = DefaultServiceLocalization.localizeNotes(item.notes, settings.language)
                            ServiceItemRow(
                                item = item,
                                displayName = displayName,
                                displayNotes = displayNotes,
                                status = status,
                                language = settings.language,
                                onEdit = { itemToEdit = item },
                                onLogService = { itemToLog = item },
                                onDelete = { itemToDelete = item }
                            )
                        }
                    }
                }
            }
            1 -> {
                val totalServiceCost = remember(logs) { logs.sumOf { it.costIdr } }
                if (logs.isEmpty()) {
                    EmptyServiceBlock(
                        title = strings.emptyLogsTitle,
                        body = strings.emptyLogsBody,
                        actionLabel = strings.viewScheduleAction,
                        onAction = { selectedTab = 0 }
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(0.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        item(key = "service_cost_summary") {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = palette.surface,
                                border = BorderStroke(1.dp, palette.border),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text(
                                            text = strings.totalServicesCountLabel,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = palette.textSecondary
                                        )
                                        Text(
                                            text = "${logs.size}x",
                                            style = TabularMetricStyle.copy(fontSize = 18.sp),
                                            color = palette.accentText
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = strings.totalServiceCostLabel,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = palette.textSecondary
                                        )
                                        Text(
                                            text = Formatters.formatRupiah(totalServiceCost, settings.language),
                                            style = TabularMetricStyle.copy(fontSize = 18.sp),
                                            color = palette.textPrimary
                                        )
                                    }
                                }
                            }
                        }

                        items(logs, key = { it.id }) { log ->
                            val displayName = DefaultServiceLocalization.localizeName(log.itemName, settings.language)
                            Column {
                                ServiceLogRow(
                                    displayName = displayName,
                                    log = log,
                                    language = settings.language,
                                    onEdit = { logToEdit = log },
                                    onDelete = { logToDelete = log }
                                )
                                HorizontalDivider(color = palette.border, thickness = 1.dp)
                            }
                        }
                        item(key = "export_service_csv") {
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedButton(
                                onClick = {
                                    exportError = null
                                    scope.launch {
                                        try {
                                            val csv = CsvExporter.buildServiceLogsCsv(
                                                logs = logs,
                                                bikesById = activeBike?.let { mapOf(it.id to it) } ?: emptyMap(),
                                                nameMapper = { raw -> DefaultServiceLocalization.localizeName(raw, settings.language) }
                                            )
                                            CsvExporter.exportAndShare(
                                                context = context,
                                                fileName = "evspeed_service_logs.csv",
                                                csvContent = csv,
                                                chooserTitle = strings.exportCsvCta
                                            )
                                        } catch (e: Exception) {
                                            exportError = "${strings.exportCsvFailedPrefix} ${e.message ?: "error"}"
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(4.dp),
                                border = BorderStroke(1.dp, palette.border),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Text(strings.exportCsvCta)
                            }
                        }
                    }
                }
            }
            else -> {
                val zone = remember { ZoneId.systemDefault() }
                val monthStartMillis = remember(todayEpochDay) {
                    ZonedDateTime.now(zone).withDayOfMonth(1).toLocalDate().atStartOfDay(zone).toInstant().toEpochMilli()
                }
                val periodChargingLogs = remember(chargingLogs, chargingPeriod, monthStartMillis) {
                    if (chargingPeriod == 0) chargingLogs.filter { it.chargedAtMillis >= monthStartMillis } else chargingLogs
                }
                val periodAnalytics = remember(periodChargingLogs, batteryCapWh) {
                    EvRangeMath.computeChargingAnalytics(periodChargingLogs, batteryCapWh)
                }
                val allTimeAnalytics = remember(chargingLogs, batteryCapWh) {
                    EvRangeMath.computeChargingAnalytics(chargingLogs, batteryCapWh)
                }
                val effectiveEfficiency = remember(allTimeAnalytics.chargerEfficiencyPct) {
                    val pct = allTimeAnalytics.chargerEfficiencyPct
                    if (pct != null && pct in 60.0..98.0) pct / 100.0 else EvRangeMath.DEFAULT_CHARGER_EFFICIENCY
                }
                val initialCycles = activeBike?.initialBatteryCycles ?: 0.0
                val ratedCycles = activeBike?.ratedCycles ?: BikeEntity.DEFAULT_NMC_RATED_CYCLES
                val chemistry = activeBike?.batteryChemistry ?: BikeEntity.BATTERY_CHEM_NMC
                val efc = remember(initialCycles, chargingLogs) {
                    EvRangeMath.computeEquivalentFullCycles(initialCycles, chargingLogs)
                }
                val estSohPct = remember(efc, ratedCycles) {
                    EvRangeMath.estimateBatteryHealthPct(efc, ratedCycles)
                }
                val bikeLastSoc = activeBike?.lastSocPct ?: settings.lastSocPct
                val bikeChargerWatt = activeBike?.chargerWattage ?: 0

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    item(key = "charging_analytics_card") {
                        ChargingAnalyticsCard(
                            summary = periodAnalytics,
                            selectedPeriod = chargingPeriod,
                            onPeriodChange = { chargingPeriod = it },
                            language = settings.language
                        )
                    }

                    item(key = "battery_health_card") {
                        BatteryHealthCard(
                            chemistry = chemistry,
                            efc = efc,
                            ratedCycles = ratedCycles,
                            estSohPct = estSohPct,
                            language = settings.language
                        )
                    }

                    item(key = "charge_time_calculator_card") {
                        ChargeTimeCalculatorCard(
                            bikeId = activeBikeId,
                            initialSocPct = bikeLastSoc,
                            capacityWh = batteryCapWh,
                            savedChargerWattage = bikeChargerWatt,
                            tariffIdrPerKwh = settings.electricityTariffIdr,
                            efficiencyFraction = effectiveEfficiency,
                            isMeasuredEfficiency = allTimeAnalytics.chargerEfficiencyPct?.let { it in 60.0..98.0 } == true,
                            language = settings.language,
                            onSaveChargerWattage = { watt ->
                                scope.launch(Dispatchers.IO) {
                                    val freshBike = bikeDao.getBikeByIdOnce(activeBikeId) ?: activeBike
                                    if (freshBike != null) {
                                        bikeDao.updateBike(freshBike.copy(chargerWattage = watt))
                                    }
                                }
                            }
                        )
                    }

                    if (chargingLogs.isEmpty()) {
                        item(key = "charging_empty_block") {
                            EmptyServiceBlock(
                                title = strings.emptyChargingTitle,
                                body = strings.emptyChargingBody,
                                actionLabel = strings.logChargeAction,
                                onAction = { showAddChargeDialog = true }
                            )
                        }
                    } else {
                        items(chargingLogs, key = { it.id }) { charge ->
                            Column {
                                ChargingLogRow(
                                    charge = charge,
                                    language = settings.language,
                                    onEdit = { chargeToEdit = charge },
                                    onDelete = { chargeToDelete = charge }
                                )
                                HorizontalDivider(color = palette.border, thickness = 1.dp)
                            }
                        }
                        item(key = "export_charging_csv") {
                            Spacer(modifier = Modifier.height(4.dp))
                            OutlinedButton(
                                onClick = {
                                    exportError = null
                                    scope.launch {
                                        try {
                                            val csv = CsvExporter.buildChargingLogsCsv(
                                                logs = chargingLogs,
                                                bikesById = activeBike?.let { mapOf(it.id to it) } ?: emptyMap()
                                            )
                                            CsvExporter.exportAndShare(
                                                context = context,
                                                fileName = "evspeed_charging_logs.csv",
                                                csvContent = csv,
                                                chooserTitle = strings.exportCsvCta
                                            )
                                        } catch (e: Exception) {
                                            exportError = "${strings.exportCsvFailedPrefix} ${e.message ?: "error"}"
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(4.dp),
                                border = BorderStroke(1.dp, palette.border),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Text(strings.exportCsvCta)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showBaseOdoDialog) {
        BaseOdometerDialog(
            currentTotalKm = currentOdoKm,
            recordedGpsKm = gpsKm,
            onDismiss = { showBaseOdoDialog = false },
            onSave = { newBaseKm ->
                showBaseOdoDialog = false
                if (activeBikeId == AppPreferences.settings.value.activeBikeId) {
                    AppPreferences.setBaseOdometerKm(newBaseKm)
                }
                scope.launch(Dispatchers.IO) {
                    val freshBike = bikeDao.getBikeByIdOnce(activeBikeId) ?: activeBike
                    if (freshBike != null) {
                        bikeDao.updateBike(freshBike.copy(baseOdometerKm = newBaseKm))
                    }
                    EvSpeedWidgetProvider.requestUpdate(context)
                }
            }
        )
    }

    if (showAddDialog) {
        ServiceItemEditorDialog(
            dialogKey = "add_${activeBikeId}",
            title = strings.addComponentTitle,
            initialName = "",
            initialIntervalKm = "5000",
            initialIntervalDays = "180",
            initialLastOdometerKm = Formatters.formatDecimalInput(currentOdoKm),
            initialNotes = "",
            onDismiss = { showAddDialog = false },
            onSave = { name, intervalKm, intervalDays, lastOdoKm, notes ->
                showAddDialog = false
                scope.launch(Dispatchers.IO) {
                    serviceDao.insertItem(
                        ServiceItemEntity(
                            name = name,
                            intervalKm = intervalKm,
                            intervalDays = intervalDays,
                            lastServiceOdometerKm = lastOdoKm,
                            lastServiceDateMillis = System.currentTimeMillis(),
                            notes = notes,
                            bikeId = activeBikeId
                        )
                    )
                }
            }
        )
    }

    if (showAddChargeDialog) {
        val currentTracking by TrackingRepository.uiState.collectAsStateWithLifecycle()
        AddChargeDialog(
            capacityWh = batteryCapWh,
            defaultTariffIdr = settings.electricityTariffIdr,
            currentOdometerKm = currentOdoKm,
            latestLat = currentTracking.lastLat,
            latestLng = currentTracking.lastLng,
            presets = chargingPresets,
            onManagePresets = { showManagePresetsDialog = true },
            defaultStartSocPct = activeBike?.lastSocPct ?: settings.lastSocPct,
            onDismiss = { showAddChargeDialog = false },
            onSave = { startSoc, endSoc, energyKwh, durationMin, tariff, notes, locationLabel, lat, lng ->
                showAddChargeDialog = false
                val costIdr = EvRangeMath.calculateChargeCostIdr(energyKwh, tariff)
                if (activeBikeId == AppPreferences.settings.value.activeBikeId) {
                    AppPreferences.setLastSocPct(endSoc)
                }
                scope.launch(Dispatchers.IO) {
                    val freshBike = bikeDao.getBikeByIdOnce(activeBikeId) ?: activeBike
                    if (freshBike != null) {
                        bikeDao.updateBike(freshBike.copy(lastSocPct = endSoc))
                    }
                    chargingDao.insertLog(
                        ChargingLogEntity(
                            chargedAtMillis = System.currentTimeMillis(),
                            startSocPct = startSoc,
                            endSocPct = endSoc,
                            energyKwh = energyKwh,
                            tariffIdrPerKwh = tariff,
                            costIdr = costIdr,
                            durationMinutes = durationMin,
                            odometerKm = currentOdoKm,
                            notes = notes,
                            bikeId = activeBikeId,
                            locationLabel = locationLabel,
                            latitude = lat,
                            longitude = lng
                        )
                    )
                    EvSpeedWidgetProvider.requestUpdate(context)
                }
            }
        )
    }

    chargeToEdit?.let { editing ->
        val currentTracking by TrackingRepository.uiState.collectAsStateWithLifecycle()
        AddChargeDialog(
            capacityWh = batteryCapWh,
            defaultTariffIdr = settings.electricityTariffIdr,
            currentOdometerKm = editing.odometerKm,
            latestLat = currentTracking.lastLat,
            latestLng = currentTracking.lastLng,
            presets = chargingPresets,
            onManagePresets = { showManagePresetsDialog = true },
            defaultStartSocPct = editing.startSocPct,
            initialLog = editing,
            onDismiss = { chargeToEdit = null },
            onSave = { startSoc, endSoc, energyKwh, durationMin, tariff, notes, locationLabel, lat, lng ->
                chargeToEdit = null
                val costIdr = EvRangeMath.calculateChargeCostIdr(energyKwh, tariff)
                scope.launch(Dispatchers.IO) {
                    chargingDao.insertLog(
                        editing.copy(
                            startSocPct = startSoc,
                            endSocPct = endSoc,
                            energyKwh = energyKwh,
                            tariffIdrPerKwh = tariff,
                            costIdr = costIdr,
                            durationMinutes = durationMin,
                            notes = notes,
                            locationLabel = locationLabel,
                            latitude = lat,
                            longitude = lng
                        )
                    )
                    EvSpeedWidgetProvider.requestUpdate(context)
                }
            }
        )
    }

    itemToEdit?.let { editing ->
        val initName = DefaultServiceLocalization.localizeName(editing.name, settings.language)
        val initNotes = DefaultServiceLocalization.localizeNotes(editing.notes, settings.language)
        ServiceItemEditorDialog(
            dialogKey = "edit_${editing.id}",
            title = strings.editComponentTitle,
            initialName = initName,
            initialIntervalKm = editing.intervalKm?.toString().orEmpty(),
            initialIntervalDays = editing.intervalDays?.toString().orEmpty(),
            initialLastOdometerKm = Formatters.formatDecimalInput(editing.lastServiceOdometerKm),
            initialNotes = initNotes,
            onDismiss = { itemToEdit = null },
            onSave = { name, intervalKm, intervalDays, lastOdoKm, notes ->
                itemToEdit = null
                scope.launch(Dispatchers.IO) {
                    serviceDao.updateItem(
                        editing.copy(
                            name = name,
                            intervalKm = intervalKm,
                            intervalDays = intervalDays,
                            lastServiceOdometerKm = lastOdoKm,
                            notes = notes
                        )
                    )
                }
            }
        )
    }

    itemToLog?.let { target ->
        val displayName = DefaultServiceLocalization.localizeName(target.name, settings.language)
        LogServiceDialog(
            dialogKey = "log_${target.id}",
            displayName = displayName,
            suggestedOdometerKm = currentOdoKm,
            onDismiss = { itemToLog = null },
            onConfirm = { odoKm, costIdr, notes ->
                itemToLog = null
                val now = System.currentTimeMillis()
                scope.launch(Dispatchers.IO) {
                    serviceDao.insertLog(
                        ServiceLogEntity(
                            serviceItemId = target.id,
                            itemName = target.name,
                            serviceDateMillis = now,
                            odometerKm = odoKm,
                            costIdr = costIdr,
                            notes = notes,
                            bikeId = target.bikeId
                        )
                    )
                    val freshItem = serviceDao.getItemByIdOnce(target.id) ?: target
                    serviceDao.updateItem(
                        freshItem.copy(
                            lastServiceOdometerKm = odoKm,
                            lastServiceDateMillis = now
                        )
                    )
                }
            }
        )
    }

    logToEdit?.let { editing ->
        val displayName = DefaultServiceLocalization.localizeName(editing.itemName, settings.language)
        LogServiceDialog(
            dialogKey = "edit_log_${editing.id}",
            displayName = displayName,
            suggestedOdometerKm = editing.odometerKm,
            initialCostIdr = editing.costIdr,
            initialNotes = editing.notes,
            isEditing = true,
            onDismiss = { logToEdit = null },
            onConfirm = { odoKm, costIdr, notes ->
                logToEdit = null
                scope.launch(Dispatchers.IO) {
                    serviceDao.insertLog(
                        editing.copy(
                            odometerKm = odoKm,
                            costIdr = costIdr,
                            notes = notes
                        )
                    )
                    if (editing.serviceItemId > 0L) {
                        val parent = serviceDao.getItemByIdOnce(editing.serviceItemId)
                        val latestLog = serviceDao.getLogsByItemOnce(editing.serviceItemId).firstOrNull()
                        if (parent != null && latestLog != null) {
                            serviceDao.updateItem(
                                parent.copy(
                                    lastServiceOdometerKm = latestLog.odometerKm,
                                    lastServiceDateMillis = latestLog.serviceDateMillis
                                )
                            )
                        }
                    }
                }
            }
        )
    }

    itemToDelete?.let { target ->
        val displayName = DefaultServiceLocalization.localizeName(target.name, settings.language)
        AlertDialog(
            onDismissRequest = { itemToDelete = null },
            shape = RoundedCornerShape(4.dp),
            containerColor = palette.surface,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            title = { Text(strings.deleteComponentTitle) },
            text = { Text("$displayName ${strings.deleteComponentBodySuffix}") },
            confirmButton = {
                TextButton(
                    onClick = {
                        itemToDelete = null
                        scope.launch(Dispatchers.IO) {
                            serviceDao.deleteItemById(target.id)
                        }
                    }
                ) {
                    Text(strings.deleteAction, color = palette.dangerText)
                }
            },
            dismissButton = {
                TextButton(onClick = { itemToDelete = null }) {
                    Text(strings.cancelAction)
                }
            }
        )
    }

    logToDelete?.let { target ->
        val displayName = DefaultServiceLocalization.localizeName(target.itemName, settings.language)
        AlertDialog(
            onDismissRequest = { logToDelete = null },
            shape = RoundedCornerShape(4.dp),
            containerColor = palette.surface,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            title = { Text(strings.deleteLogTitle) },
            text = {
                Text("$displayName (${Formatters.formatDateOnly(target.serviceDateMillis, settings.language)})\n\n${strings.deleteLogBody}")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        logToDelete = null
                        scope.launch(Dispatchers.IO) {
                            serviceDao.deleteLogById(target.id)
                            if (target.serviceItemId > 0L) {
                                val parent = serviceDao.getItemByIdOnce(target.serviceItemId)
                                val latestLog = serviceDao.getLogsByItemOnce(target.serviceItemId).firstOrNull()
                                if (parent != null && latestLog != null) {
                                    serviceDao.updateItem(
                                        parent.copy(
                                            lastServiceOdometerKm = latestLog.odometerKm,
                                            lastServiceDateMillis = latestLog.serviceDateMillis
                                        )
                                    )
                                }
                            }
                        }
                    }
                ) {
                    Text(strings.deleteAction, color = palette.dangerText)
                }
            },
            dismissButton = {
                TextButton(onClick = { logToDelete = null }) {
                    Text(strings.cancelAction)
                }
            }
        )
    }

    if (showManagePresetsDialog) {
        ManageChargingPresetsDialog(
            presets = chargingPresets,
            defaultPlnTariff = settings.electricityTariffIdr,
            language = settings.language,
            onDismiss = { showManagePresetsDialog = false },
            onSavePreset = { preset ->
                scope.launch(Dispatchers.IO) {
                    if (preset.id == 0L) {
                        chargingPresetDao.insertPreset(preset)
                    } else {
                        chargingPresetDao.updatePreset(preset)
                    }
                }
            },
            onDeletePreset = { presetId ->
                scope.launch(Dispatchers.IO) {
                    chargingPresetDao.deletePresetById(presetId)
                }
            }
        )
    }

    chargeToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { chargeToDelete = null },
            shape = RoundedCornerShape(4.dp),
            containerColor = palette.surface,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            title = { Text(strings.deleteChargeTitle) },
            text = {
                Text("${target.startSocPct}% → ${target.endSocPct}% (${Formatters.formatDateOnly(target.chargedAtMillis, settings.language)})\n\n${strings.deleteChargeBody}")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        chargeToDelete = null
                        scope.launch(Dispatchers.IO) {
                            chargingDao.deleteLogById(target.id)
                        }
                    }
                ) {
                    Text(strings.deleteAction, color = palette.dangerText)
                }
            },
            dismissButton = {
                TextButton(onClick = { chargeToDelete = null }) {
                    Text(strings.cancelAction)
                }
            }
        )
    }
}

@Composable
private fun SegmentTabButton(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = EvTheme.colors
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(4.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (selected) palette.accent else palette.surface,
            contentColor = if (selected) palette.onAccent else palette.textSecondary
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
        modifier = modifier.heightIn(min = 44.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ServiceItemRow(
    item: ServiceItemEntity,
    displayName: String,
    displayNotes: String,
    status: ServiceStatus,
    language: AppLanguage,
    onEdit: () -> Unit,
    onLogService: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    val isEnglish = language == AppLanguage.EN
    val statusColor = when (status.urgency) {
        ServiceUrgency.OVERDUE -> palette.dangerText
        ServiceUrgency.DUE_SOON -> palette.warning
        ServiceUrgency.OK -> palette.accentText
        ServiceUrgency.NONE -> palette.textSecondary
    }
    val barColor = when (status.urgency) {
        ServiceUrgency.OVERDUE -> palette.danger
        ServiceUrgency.DUE_SOON -> palette.warning
        ServiceUrgency.OK -> palette.accent
        ServiceUrgency.NONE -> palette.border
    }
    val statusLabel = when (status.urgency) {
        ServiceUrgency.OVERDUE -> strings.statusOverdue
        ServiceUrgency.DUE_SOON -> strings.statusDueSoon
        ServiceUrgency.OK -> strings.statusOk
        ServiceUrgency.NONE -> strings.noIntervalStatus
    }

    Surface(
        shape = RoundedCornerShape(4.dp),
        color = palette.surface,
        border = BorderStroke(1.dp, palette.border),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary
                    )
                    if (displayNotes.isNotBlank()) {
                        Text(
                            text = displayNotes,
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textSecondary
                        )
                    }
                }
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = statusColor
                )
            }

            if (status.urgency != ServiceUrgency.NONE) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(palette.border)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(status.progressFraction)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(barColor)
                    )
                }
            }

            val kmText = status.remainingKm?.let { rem ->
                val absRounded = abs(rem).roundToInt()
                when {
                    rem <= 0.0 && absRounded == 0 -> strings.dueNowLabel
                    rem <= 0.0 -> "${strings.overdueByKmPrefix} $absRounded km"
                    isEnglish -> "$absRounded km left"
                    else -> "${strings.remainingKmPrefix} $absRounded km"
                }
            }
            val dayText = status.remainingDays?.let { rem ->
                val absDays = abs(rem)
                val unit = if (isEnglish && absDays == 1L) "day" else strings.daysUnit
                when {
                    rem <= 0L && absDays == 0L -> strings.dueNowLabel
                    rem <= 0L -> "${strings.overdueByDaysPrefix} $absDays $unit"
                    isEnglish -> "$absDays $unit left"
                    else -> "${strings.remainingDaysPrefix} $absDays $unit"
                }
            }
            val summary = listOfNotNull(kmText, dayText).distinct().joinToString(" · ")
            Text(
                text = summary.ifEmpty { strings.noIntervalLabel },
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = palette.textSecondary
            )

            if (item.lastServiceDateMillis > 0L) {
                Text(
                    text = "${strings.lastServicedPrefix} ${Formatters.formatDateOnly(item.lastServiceDateMillis, language)} · ${Formatters.formatOdometerKm(item.lastServiceOdometerKm, language)} km",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = palette.textSecondary
                )
            }

            HorizontalDivider(color = palette.border, thickness = 1.dp)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onEdit, modifier = Modifier.size(44.dp)) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "${strings.editComponentAction} $displayName",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(44.dp)) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "${strings.deleteAction} $displayName",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                TextButton(
                    onClick = onLogService,
                    modifier = Modifier.heightIn(min = 44.dp)
                ) {
                    Text(strings.logServiceAction, color = palette.accentText)
                }
            }
        }
    }
}

@Composable
private fun ServiceLogRow(
    displayName: String,
    log: ServiceLogEntity,
    language: AppLanguage,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    val dateStr = Formatters.formatDateOnly(log.serviceDateMillis, language)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = displayName,
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary
            )
            Text(
                text = "$dateStr · Odo ${Formatters.formatOdometerKm(log.odometerKm, language)} km",
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = palette.textSecondary
            )
            if (log.costIdr > 0L || log.notes.isNotBlank()) {
                val details = buildList {
                    if (log.costIdr > 0L) add(Formatters.formatRupiah(log.costIdr, language))
                    if (log.notes.isNotBlank()) add(log.notes)
                }.joinToString(" · ")
                Text(
                    text = details,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary
                )
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onEdit, modifier = Modifier.size(44.dp)) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = "${strings.editServiceLogTitlePrefix} $displayName ($dateStr)",
                    tint = palette.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(44.dp)) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "${strings.deleteAction} $displayName ($dateStr)",
                    tint = palette.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun ChargingLogRow(
    charge: ChargingLogEntity,
    language: AppLanguage,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    val dateStr = Formatters.formatDateTime(charge.chargedAtMillis, language)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = "${charge.startSocPct}% → ${charge.endSocPct}% (${Formatters.formatDecimal(charge.energyKwh, 2, language)} kWh)",
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                color = palette.textPrimary
            )
            val durPart = if (charge.durationMinutes > 0) {
                val powerPart = if (charge.energyKwh > 0.0) {
                    val avgKw = charge.energyKwh / (charge.durationMinutes / 60.0)
                    when {
                        !avgKw.isFinite() || avgKw < 0.05 || avgKw > 22.0 -> ""
                        avgKw >= 1.0 -> " (~${Formatters.formatDecimal(avgKw, 2, language)} kW)"
                        else -> " (~${(avgKw * 1000.0).roundToInt()} W)"
                    }
                } else {
                    ""
                }
                " · ${Formatters.formatDurationMinutes(charge.durationMinutes, language)}$powerPart"
            } else {
                ""
            }
            Text(
                text = "$dateStr$durPart · ${Formatters.formatRupiah(charge.costIdr, language)}",
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = palette.textSecondary
            )
            Text(
                text = "${strings.odoShortPrefix} ${Formatters.formatOdometerKm(charge.odometerKm, language)} km",
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = palette.textSecondary
            )
            if (charge.locationLabel.isNotBlank() || (charge.latitude != null && charge.longitude != null)) {
                val pinCoords = if (charge.latitude != null && charge.longitude != null) {
                    String.format(Locale.US, "%.4f, %.4f", charge.latitude, charge.longitude)
                } else {
                    ""
                }
                val pinLine = listOf(charge.locationLabel, pinCoords).filter { it.isNotBlank() }.joinToString(" · ")
                Text(
                    text = "${strings.gpsPinnedPrefix} $pinLine",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = palette.accentText
                )
            }
            if (charge.notes.isNotBlank()) {
                Text(
                    text = charge.notes,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary
                )
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onEdit, modifier = Modifier.size(44.dp)) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = "${strings.editChargeTitle} ($dateStr)",
                    tint = palette.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(44.dp)) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "${strings.deleteAction} ${charge.startSocPct}% → ${charge.endSocPct}% ($dateStr)",
                    tint = palette.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun EmptyServiceBlock(
    title: String,
    body: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    val palette = EvTheme.colors
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = palette.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
            Text(text = body, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
            Button(
                onClick = onAction,
                shape = RoundedCornerShape(4.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                ),
                modifier = Modifier.height(48.dp)
            ) {
                Text(actionLabel, color = palette.onAccent)
            }
        }
    }
}

@Composable
fun BaseOdometerDialog(
    currentTotalKm: Double,
    recordedGpsKm: Double,
    onDismiss: () -> Unit,
    onSave: (Double) -> Unit,
    titleOverride: String? = null,
    bodyOverride: String? = null
) {
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    var input by remember {
        mutableStateOf(Formatters.formatDecimalInput(currentTotalKm))
    }
    val parsedTotal = Formatters.parseFlexibleDouble(input)
    val isInvalid = input.isBlank() || parsedTotal == null

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(4.dp),
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        title = { Text(titleOverride ?: strings.baseOdoTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = bodyOverride ?: strings.baseOdoBody,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text(strings.baseOdoField) },
                    isError = isInvalid,
                    supportingText = if (isInvalid) ({ Text(strings.invalidNumberError) }) else null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isInvalid,
                onClick = {
                    val computedBase = EvRangeMath.computeBaseOdometerFromTotal(
                        enteredTotalKm = parsedTotal!!,
                        recordedGpsKm = recordedGpsKm
                    )
                    onSave(computedBase)
                }
            ) {
                Text(strings.saveAction)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancelAction)
            }
        }
    )
}

@Composable
private fun ServiceItemEditorDialog(
    dialogKey: String,
    title: String,
    initialName: String,
    initialIntervalKm: String,
    initialIntervalDays: String,
    initialLastOdometerKm: String,
    initialNotes: String,
    onDismiss: () -> Unit,
    onSave: (name: String, intervalKm: Int?, intervalDays: Int?, lastOdometerKm: Double, notes: String) -> Unit
) {
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    var name by remember(dialogKey) { mutableStateOf(initialName) }
    var intervalKmText by remember(dialogKey) { mutableStateOf(initialIntervalKm) }
    var intervalDaysText by remember(dialogKey) { mutableStateOf(initialIntervalDays) }
    var lastOdoText by remember(dialogKey) { mutableStateOf(initialLastOdometerKm) }
    var notes by remember(dialogKey) { mutableStateOf(initialNotes) }

    val parsedLastOdo = Formatters.parseFlexibleDouble(lastOdoText)
    val lastOdoInvalid = lastOdoText.isNotBlank() && parsedLastOdo == null
    val kmInvalid = intervalKmText.isNotBlank() && (intervalKmText.toIntOrNull() ?: -1) <= 0
    val daysInvalid = intervalDaysText.isNotBlank() && (intervalDaysText.toIntOrNull() ?: -1) <= 0
    val canSave = name.trim().isNotEmpty() && !lastOdoInvalid && !kmInvalid && !daysInvalid

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(4.dp),
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(strings.componentNameLabel) },
                    placeholder = { Text(strings.componentNameHint) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = intervalKmText,
                    onValueChange = { intervalKmText = it.filter { ch -> ch.isDigit() }.take(7) },
                    label = { Text(strings.intervalKmLabel) },
                    isError = kmInvalid,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = intervalDaysText,
                    onValueChange = { intervalDaysText = it.filter { ch -> ch.isDigit() }.take(5) },
                    label = { Text(strings.intervalDaysLabel) },
                    isError = daysInvalid,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = lastOdoText,
                    onValueChange = { lastOdoText = it },
                    label = { Text(strings.lastServiceOdoLabel) },
                    isError = lastOdoInvalid,
                    supportingText = if (lastOdoInvalid) ({ Text(strings.invalidNumberError) }) else null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(strings.notesOptionalLabel) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = canSave,
                onClick = {
                    val kmInt = intervalKmText.toIntOrNull()?.takeIf { it > 0 }
                    val daysInt = intervalDaysText.toIntOrNull()?.takeIf { it > 0 }
                    val lastOdo = parsedLastOdo ?: 0.0
                    onSave(name.trim(), kmInt, daysInt, lastOdo, notes.trim())
                }
            ) {
                Text(strings.saveAction)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancelAction)
            }
        }
    )
}

@Composable
private fun LogServiceDialog(
    dialogKey: String,
    displayName: String,
    suggestedOdometerKm: Double,
    initialCostIdr: Long = 0L,
    initialNotes: String = "",
    isEditing: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (odometerKm: Double, costIdr: Long, notes: String) -> Unit
) {
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    var odoInput by remember(dialogKey) {
        mutableStateOf(Formatters.formatDecimalInput(suggestedOdometerKm))
    }
    var costInput by remember(dialogKey) {
        mutableStateOf(if (initialCostIdr > 0L) initialCostIdr.toString() else "")
    }
    var notesInput by remember(dialogKey) { mutableStateOf(initialNotes) }

    val parsedOdo = Formatters.parseFlexibleDouble(odoInput)
    val odoInvalid = odoInput.isNotBlank() && parsedOdo == null

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(4.dp),
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        title = {
            Text(
                if (isEditing) "${strings.editServiceLogTitlePrefix} $displayName"
                else "${strings.logServiceTitlePrefix} $displayName"
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = odoInput,
                    onValueChange = { odoInput = it },
                    label = { Text(strings.serviceOdoLabel) },
                    isError = odoInvalid,
                    supportingText = if (odoInvalid) ({ Text(strings.invalidNumberError) }) else null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = costInput,
                    onValueChange = { costInput = it.filter { ch -> ch.isDigit() }.take(12) },
                    label = { Text(strings.costOptionalLabel) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notesInput,
                    onValueChange = { notesInput = it },
                    label = { Text(strings.workshopNotesLabel) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = !odoInvalid,
                onClick = {
                    val odo = parsedOdo ?: suggestedOdometerKm
                    val cost = costInput.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
                    onConfirm(odo, cost, notesInput.trim())
                }
            ) {
                Text(if (isEditing) strings.saveAction else strings.saveServiceAction)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancelAction)
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddChargeDialog(
    capacityWh: Double,
    defaultTariffIdr: Int,
    currentOdometerKm: Double,
    latestLat: Double?,
    latestLng: Double?,
    presets: List<ChargingPresetEntity> = emptyList(),
    onManagePresets: () -> Unit = {},
    defaultStartSocPct: Int = 25,
    initialLog: ChargingLogEntity? = null,
    onDismiss: () -> Unit,
    onSave: (
        startSoc: Int,
        endSoc: Int,
        energyKwh: Double,
        durationMin: Int,
        tariff: Int,
        notes: String,
        locationLabel: String,
        lat: Double?,
        lng: Double?
    ) -> Unit
) {
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    val settings by AppPreferences.settings.collectAsStateWithLifecycle()
    val initialKey = initialLog?.id ?: -1L
    val seedStart = (initialLog?.startSocPct ?: defaultStartSocPct).coerceIn(0, 100)
    val seedEnd = (initialLog?.endSocPct ?: 100).coerceIn(0, 100)
    var startText by remember(initialKey) { mutableStateOf(seedStart.toString()) }
    var endText by remember(initialKey) { mutableStateOf(seedEnd.toString()) }
    var isKwhManuallyEdited by remember(initialKey) {
        val manual = if (initialLog != null) {
            val est = EvRangeMath.calculateChargeKwh(initialLog.startSocPct, initialLog.endSocPct, capacityWh)
            abs(initialLog.energyKwh - est) > 0.05
        } else false
        mutableStateOf(manual)
    }
    var kwhText by remember(initialKey) {
        val seed = initialLog?.energyKwh ?: EvRangeMath.calculateChargeKwh(seedStart, seedEnd, capacityWh)
        mutableStateOf(String.format(Locale.US, "%.2f", seed))
    }
    var durationText by remember(initialKey) {
        mutableStateOf(if ((initialLog?.durationMinutes ?: 0) > 0) initialLog!!.durationMinutes.toString() else "")
    }
    var tariffText by remember(initialKey) {
        mutableStateOf((initialLog?.tariffIdrPerKwh ?: defaultTariffIdr).toString())
    }
    var locationLabelText by remember(initialKey) { mutableStateOf(initialLog?.locationLabel.orEmpty()) }
    var pinnedLat by remember(initialKey) { mutableStateOf(initialLog?.latitude) }
    var pinnedLng by remember(initialKey) { mutableStateOf(initialLog?.longitude) }
    var notesText by remember(initialKey) { mutableStateOf(initialLog?.notes.orEmpty()) }

    val rawStart = startText.toIntOrNull()
    val rawEnd = endText.toIntOrNull()
    val startInvalid = startText.isBlank() || rawStart == null || rawStart !in 0..100
    val endInvalid = endText.isBlank() || rawEnd == null || rawEnd !in 0..100
    val startVal = (rawStart ?: 0).coerceIn(0, 100)
    val endVal = (rawEnd ?: 0).coerceIn(0, 100)
    val socInverted = !startInvalid && !endInvalid && endVal < startVal
    val tariffInvalid = tariffText.isNotBlank() && tariffText.toIntOrNull() == null
    val tariffVal = if (tariffText.isBlank()) 0 else (tariffText.toIntOrNull()?.coerceAtLeast(0) ?: 0)
    val parsedManualKwh = if (isKwhManuallyEdited) Formatters.parseFlexibleDouble(kwhText) else null
    val kwhInvalid = isKwhManuallyEdited && (kwhText.isBlank() || parsedManualKwh == null || parsedManualKwh <= 0.0)
    val effectiveKwh = EvRangeMath.resolveChargeKwh(parsedManualKwh, startVal, endVal, capacityWh)
    val estCost = EvRangeMath.calculateChargeCostIdr(effectiveKwh, tariffVal)
    val canSave = !startInvalid && !endInvalid && !socInverted && !tariffInvalid && !kwhInvalid &&
        (endVal > startVal || (parsedManualKwh ?: 0.0) > 0.0)

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(4.dp),
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        title = { Text(if (initialLog != null) strings.editChargeTitle else strings.logChargeTitle) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startText,
                        onValueChange = { raw ->
                            val clean = raw.filter { ch -> ch.isDigit() }.take(3)
                            startText = clean
                            if (!isKwhManuallyEdited) {
                                val s = clean.toIntOrNull()?.coerceIn(0, 100) ?: 0
                                kwhText = String.format(
                                    Locale.US,
                                    "%.2f",
                                    EvRangeMath.calculateChargeKwh(s, endVal, capacityWh)
                                )
                            }
                        },
                        label = { Text(strings.startSocField) },
                        isError = startInvalid || socInverted,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endText,
                        onValueChange = { raw ->
                            val clean = raw.filter { ch -> ch.isDigit() }.take(3)
                            endText = clean
                            if (!isKwhManuallyEdited) {
                                val e = clean.toIntOrNull()?.coerceIn(0, 100) ?: 0
                                kwhText = String.format(
                                    Locale.US,
                                    "%.2f",
                                    EvRangeMath.calculateChargeKwh(startVal, e, capacityWh)
                                )
                            }
                        },
                        label = { Text(strings.endSocField) },
                        isError = endInvalid || socInverted,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                        modifier = Modifier.weight(1f)
                    )
                }
                if (socInverted) {
                    Text(
                        text = strings.invalidNumberError,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.dangerText
                    )
                }
                OutlinedTextField(
                    value = kwhText,
                    onValueChange = {
                        kwhText = it
                        isKwhManuallyEdited = true
                    },
                    label = { Text(strings.chargeKwhField) },
                    isError = kwhInvalid,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                    trailingIcon = {
                        if (isKwhManuallyEdited) {
                            TextButton(
                                onClick = {
                                    isKwhManuallyEdited = false
                                    kwhText = String.format(
                                        Locale.US,
                                        "%.2f",
                                        EvRangeMath.calculateChargeKwh(startVal, endVal, capacityWh)
                                    )
                                }
                            ) {
                                Text(
                                    strings.autoLabel,
                                    color = palette.accentText,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = durationText,
                    onValueChange = { durationText = it.filter { ch -> ch.isDigit() }.take(5) },
                    label = { Text(strings.chargeDurationField) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.chargingPresetsLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary
                    )
                    TextButton(
                        onClick = onManagePresets,
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                        modifier = Modifier.heightIn(min = 44.dp)
                    ) {
                        Text(
                            text = strings.managePresetsAction,
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.accentText
                        )
                    }
                }
                if (presets.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        presets.forEach { preset ->
                            val resolvedTariff = preset.resolveTariff(defaultTariffIdr)
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = palette.background,
                                border = BorderStroke(1.dp, palette.border),
                                modifier = Modifier.clickable {
                                    tariffText = resolvedTariff.toString()
                                    if (preset.locationLabel.isNotBlank()) {
                                        locationLabelText = preset.locationLabel
                                    }
                                }
                            ) {
                                Text(
                                    text = "${preset.label} · ${Formatters.formatRupiah(resolvedTariff.toLong(), settings.language)}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    color = palette.textPrimary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = tariffText,
                    onValueChange = { tariffText = it.filter { ch -> ch.isDigit() }.take(7) },
                    label = { Text(strings.tariffField) },
                    isError = tariffInvalid,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = locationLabelText,
                    onValueChange = { locationLabelText = it },
                    label = { Text(strings.chargingLocationLabel) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth()
                )
                if (pinnedLat != null && pinnedLng != null) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = palette.background,
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${strings.gpsPinnedPrefix} ${String.format(Locale.US, "%.4f, %.4f", pinnedLat, pinnedLng)}",
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = palette.accentText,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    pinnedLat = null
                                    pinnedLng = null
                                },
                                modifier = Modifier.size(44.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = strings.clearPinAction,
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
                if (latestLat != null && latestLng != null) {
                    OutlinedButton(
                        onClick = {
                            pinnedLat = latestLat
                            pinnedLng = latestLng
                        },
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
                    ) {
                        Text(strings.pinCurrentGpsCta, color = palette.accentText)
                    }
                }
                OutlinedTextField(
                    value = notesText,
                    onValueChange = { notesText = it },
                    label = { Text(strings.notesOptionalLabel) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "${Formatters.formatDecimal(effectiveKwh, 2, settings.language)} kWh · ${Formatters.formatRupiah(estCost, settings.language)} · Odo ${Formatters.formatOdometerKm(currentOdometerKm, settings.language)} km",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = palette.accentText
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = canSave,
                onClick = {
                    val dur = durationText.toIntOrNull()?.coerceIn(0, 14400) ?: 0
                    onSave(
                        startVal,
                        endVal,
                        effectiveKwh,
                        dur,
                        tariffVal,
                        notesText.trim(),
                        locationLabelText.trim(),
                        pinnedLat,
                        pinnedLng
                    )
                }
            ) {
                Text(strings.saveChargeAction)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancelAction)
            }
        }
    )
}
