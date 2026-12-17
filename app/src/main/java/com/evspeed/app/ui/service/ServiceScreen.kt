package com.evspeed.app.ui.service

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.evspeed.app.data.AppDatabase
import com.evspeed.app.data.AppLanguage
import com.evspeed.app.data.AppPreferences
import com.evspeed.app.data.ChargingLogEntity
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
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun ServiceScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    val db = remember(context) { AppDatabase.getInstance(context) }
    val serviceDao = remember(db) { db.serviceDao() }
    val chargingDao = remember(db) { db.chargingDao() }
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

    val baseOdoKm = activeBike?.baseOdometerKm ?: settings.baseOdometerKm
    val batteryCapWh = activeBike?.batteryCapacityWh ?: settings.batteryCapacityWh
    val gpsKm = (gpsMetersNullable ?: 0.0) / 1000.0
    val currentOdoKm = baseOdoKm + gpsKm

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
    var showAddDialog by remember { mutableStateOf(false) }
    var showAddChargeDialog by remember { mutableStateOf(false) }
    var showBaseOdoDialog by remember { mutableStateOf(false) }
    var itemToEdit by remember { mutableStateOf<ServiceItemEntity?>(null) }
    var itemToLog by remember { mutableStateOf<ServiceItemEntity?>(null) }
    var itemToDelete by remember { mutableStateOf<ServiceItemEntity?>(null) }
    var logToEdit by remember { mutableStateOf<ServiceLogEntity?>(null) }
    var logToDelete by remember { mutableStateOf<ServiceLogEntity?>(null) }
    var chargeToEdit by remember { mutableStateOf<ChargingLogEntity?>(null) }
    var chargeToDelete by remember { mutableStateOf<ChargingLogEntity?>(null) }

    val evaluatedItems = remember(items, currentOdoKm) {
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
            .padding(horizontal = 20.dp, vertical = 16.dp)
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
                        color = palette.accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            OutlinedButton(
                onClick = {
                    if (selectedTab == 2) showAddChargeDialog = true else showAddDialog = true
                },
                shape = RoundedCornerShape(4.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.height(40.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = palette.accent
                )
                Text(
                    text = if (selectedTab == 2) " ${strings.logChargeShort}" else " ${strings.addComponentShort}",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.accent
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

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
                    Text(
                        text = strings.currentMotoOdometer,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary
                    )
                    Text(
                        text = "${Formatters.formatOdometerKm(currentOdoKm)} km",
                        style = TabularMetricStyle.copy(fontSize = 24.sp),
                        color = palette.textPrimary
                    )
                    Text(
                        text = "GPS ${Formatters.formatOdometerKm(gpsKm)} km",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = palette.textSecondary
                    )
                }
                TextButton(onClick = { showBaseOdoDialog = true }) {
                    Text(strings.setOdoAction, color = palette.accent)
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
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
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
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        item(key = "service_cost_summary") {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = palette.surface,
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
                                            color = palette.accent
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = strings.totalServiceCostLabel,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = palette.textSecondary
                                        )
                                        Text(
                                            text = Formatters.formatRupiah(totalServiceCost),
                                            style = TabularMetricStyle.copy(fontSize = 18.sp),
                                            color = palette.textPrimary
                                        )
                                    }
                                }
                            }
                        }

                        items(logs, key = { it.id }) { log ->
                            val displayName = DefaultServiceLocalization.localizeName(log.itemName, settings.language)
                            ServiceLogRow(
                                displayName = displayName,
                                log = log,
                                language = settings.language,
                                onEdit = { logToEdit = log },
                                onDelete = { logToDelete = log }
                            )
                            HorizontalDivider(color = palette.border, thickness = 1.dp)
                        }
                        item(key = "export_service_csv") {
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        val csv = CsvExporter.buildServiceLogsCsv(
                                            logs = logs,
                                            bikesById = activeBike?.let { mapOf(it.id to it) } ?: emptyMap()
                                        )
                                        CsvExporter.exportAndShare(
                                            context = context,
                                            fileName = "evspeed_service_logs.csv",
                                            csvContent = csv,
                                            chooserTitle = strings.exportCsvCta
                                        )
                                    }
                                },
                                shape = RoundedCornerShape(4.dp),
                                modifier = Modifier.fillMaxWidth().height(44.dp)
                            ) {
                                Text(strings.exportCsvCta, color = palette.textPrimary)
                            }
                        }
                    }
                }
            }
            else -> {
                val totalKwh = remember(chargingLogs) { chargingLogs.sumOf { it.energyKwh } }
                val totalCost = remember(chargingLogs) { chargingLogs.sumOf { it.costIdr } }

                if (chargingLogs.isEmpty()) {
                    EmptyServiceBlock(
                        title = strings.emptyChargingTitle,
                        body = strings.emptyChargingBody,
                        actionLabel = strings.logChargeAction,
                        onAction = { showAddChargeDialog = true }
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        item(key = "charging_summary") {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = palette.surface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 6.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text(
                                            text = strings.totalChargingEnergyLabel,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = palette.textSecondary
                                        )
                                        Text(
                                            text = String.format(Locale.US, "%.2f kWh", totalKwh),
                                            style = TabularMetricStyle.copy(fontSize = 18.sp),
                                            color = palette.accent
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = strings.totalChargingCostLabel,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = palette.textSecondary
                                        )
                                        Text(
                                            text = Formatters.formatRupiah(totalCost),
                                            style = TabularMetricStyle.copy(fontSize = 18.sp),
                                            color = palette.textPrimary
                                        )
                                    }
                                }
                            }
                        }

                        items(chargingLogs, key = { it.id }) { charge ->
                            ChargingLogRow(
                                charge = charge,
                                language = settings.language,
                                onEdit = { chargeToEdit = charge },
                                onDelete = { chargeToDelete = charge }
                            )
                            HorizontalDivider(color = palette.border, thickness = 1.dp)
                        }
                        item(key = "export_charging_csv") {
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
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
                                    }
                                },
                                shape = RoundedCornerShape(4.dp),
                                modifier = Modifier.fillMaxWidth().height(44.dp)
                            ) {
                                Text(strings.exportCsvCta, color = palette.textPrimary)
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
                AppPreferences.setBaseOdometerKm(newBaseKm)
                activeBike?.let { bike ->
                    scope.launch(Dispatchers.IO) {
                        bikeDao.updateBike(bike.copy(baseOdometerKm = newBaseKm))
                        EvSpeedWidgetProvider.requestUpdate(context)
                    }
                }
            }
        )
    }

    if (showAddDialog) {
        ServiceItemEditorDialog(
            title = strings.addComponentTitle,
            initialName = "",
            initialIntervalKm = "5000",
            initialIntervalDays = "180",
            initialLastOdometerKm = Formatters.formatOdometerKm(currentOdoKm),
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
        val currentTracking = TrackingRepository.uiState.value
        AddChargeDialog(
            capacityWh = batteryCapWh,
            defaultTariffIdr = settings.electricityTariffIdr,
            currentOdometerKm = currentOdoKm,
            latestLat = currentTracking.lastLat,
            latestLng = currentTracking.lastLng,
            onDismiss = { showAddChargeDialog = false },
            onSave = { startSoc, endSoc, energyKwh, durationMin, tariff, notes, locationLabel, lat, lng ->
                showAddChargeDialog = false
                val costIdr = EvRangeMath.calculateChargeCostIdr(energyKwh, tariff)
                AppPreferences.setLastSocPct(endSoc)
                AppPreferences.setElectricityTariffIdr(tariff)
                scope.launch(Dispatchers.IO) {
                    activeBike?.let { bike ->
                        bikeDao.updateBike(bike.copy(lastSocPct = endSoc))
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
        val currentTracking = TrackingRepository.uiState.value
        AddChargeDialog(
            capacityWh = batteryCapWh,
            defaultTariffIdr = settings.electricityTariffIdr,
            currentOdometerKm = editing.odometerKm,
            latestLat = currentTracking.lastLat,
            latestLng = currentTracking.lastLng,
            initialLog = editing,
            onDismiss = { chargeToEdit = null },
            onSave = { startSoc, endSoc, energyKwh, durationMin, tariff, notes, locationLabel, lat, lng ->
                chargeToEdit = null
                val costIdr = EvRangeMath.calculateChargeCostIdr(energyKwh, tariff)
                AppPreferences.setElectricityTariffIdr(tariff)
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
            title = strings.editComponentTitle,
            initialName = initName,
            initialIntervalKm = editing.intervalKm?.toString().orEmpty(),
            initialIntervalDays = editing.intervalDays?.toString().orEmpty(),
            initialLastOdometerKm = Formatters.formatOdometerKm(editing.lastServiceOdometerKm),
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
                            bikeId = activeBikeId
                        )
                    )
                    serviceDao.updateItem(
                        target.copy(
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
                    Text(strings.deleteAction, color = palette.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { itemToDelete = null }) {
                    Text(strings.cancelAction, color = palette.textPrimary)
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
            text = { Text("$displayName (${Formatters.formatDateOnly(target.serviceDateMillis, settings.language)})") },
            confirmButton = {
                TextButton(
                    onClick = {
                        logToDelete = null
                        scope.launch(Dispatchers.IO) {
                            serviceDao.deleteLogById(target.id)
                        }
                    }
                ) {
                    Text(strings.deleteAction, color = palette.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { logToDelete = null }) {
                    Text(strings.cancelAction, color = palette.textPrimary)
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
            text = { Text("${target.startSocPct}% -> ${target.endSocPct}% (${Formatters.formatDateOnly(target.chargedAtMillis, settings.language)})") },
            confirmButton = {
                TextButton(
                    onClick = {
                        chargeToDelete = null
                        scope.launch(Dispatchers.IO) {
                            chargingDao.deleteLogById(target.id)
                        }
                    }
                ) {
                    Text(strings.deleteAction, color = palette.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { chargeToDelete = null }) {
                    Text(strings.cancelAction, color = palette.textPrimary)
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
        modifier = modifier.height(40.dp)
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
    val statusColor = when (status.urgency) {
        ServiceUrgency.OVERDUE -> palette.danger
        ServiceUrgency.DUE_SOON -> palette.warning
        ServiceUrgency.OK -> palette.accent
    }
    val statusLabel = when (status.urgency) {
        ServiceUrgency.OVERDUE -> strings.statusOverdue
        ServiceUrgency.DUE_SOON -> strings.statusDueSoon
        ServiceUrgency.OK -> strings.statusOk
    }

    Surface(
        shape = RoundedCornerShape(4.dp),
        color = palette.surface,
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
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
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

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(palette.background)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(status.progressFraction)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(statusColor)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val kmText = status.remainingKm?.let { rem ->
                    if (rem <= 0.0) {
                        "${strings.overdueByKmPrefix} ${(-rem).roundToInt()} km"
                    } else {
                        "${strings.remainingKmPrefix} ${rem.roundToInt()} km"
                    }
                }
                val dayText = status.remainingDays?.let { rem ->
                    if (rem <= 0L) {
                        "${strings.overdueByDaysPrefix} ${-rem} ${strings.daysUnit}"
                    } else {
                        "${strings.remainingDaysPrefix} $rem ${strings.daysUnit}"
                    }
                }
                val summary = listOfNotNull(kmText, dayText).joinToString(" · ")

                Text(
                    text = summary.ifEmpty { strings.noIntervalLabel },
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = palette.textSecondary,
                    modifier = Modifier.weight(1f)
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onEdit, modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "${strings.editComponentAction} $displayName",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "${strings.deleteAction} $displayName",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    TextButton(onClick = onLogService) {
                        Text(strings.logServiceAction, color = palette.accent)
                    }
                }
            }

            if (item.lastServiceDateMillis > 0L) {
                Text(
                    text = "${strings.lastServicedPrefix} ${Formatters.formatDateOnly(item.lastServiceDateMillis, language)} · ${Formatters.formatOdometerKm(item.lastServiceOdometerKm)} km",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = palette.textSecondary
                )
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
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
                text = "${Formatters.formatDateOnly(log.serviceDateMillis, language)} · Odo ${Formatters.formatOdometerKm(log.odometerKm)} km",
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = palette.textSecondary
            )
            if (log.costIdr > 0L || log.notes.isNotBlank()) {
                val details = buildList {
                    if (log.costIdr > 0L) add(Formatters.formatRupiah(log.costIdr))
                    if (log.notes.isNotBlank()) add(log.notes)
                }.joinToString(" · ")
                Text(
                    text = details,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onEdit, modifier = Modifier.size(40.dp)) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = "${strings.editServiceLogTitlePrefix} $displayName",
                    tint = palette.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = strings.deleteAction,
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = "${charge.startSocPct}% -> ${charge.endSocPct}% (${String.format(Locale.US, "%.2f kWh", charge.energyKwh)})",
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                color = palette.textPrimary
            )
            val durPart = if (charge.durationMinutes > 0) {
                val powerPart = if (charge.energyKwh > 0.0) {
                    val avgKw = charge.energyKwh / (charge.durationMinutes / 60.0)
                    if (avgKw >= 1.0) String.format(Locale.US, " (~%.2f kW)", avgKw)
                    else " (~${(avgKw * 1000.0).roundToInt()} W)"
                } else {
                    ""
                }
                " · ${charge.durationMinutes}m$powerPart"
            } else {
                ""
            }
            Text(
                text = "${Formatters.formatDateTime(charge.chargedAtMillis, language)}$durPart · ${Formatters.formatRupiah(charge.costIdr)}",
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
                    color = palette.accent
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
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onEdit, modifier = Modifier.size(40.dp)) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = strings.editChargeTitle,
                    tint = palette.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = strings.deleteAction,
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
    var input by remember(currentTotalKm) {
        mutableStateOf(Formatters.formatOdometerKm(currentTotalKm))
    }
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
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val parsedTotal = input.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0)
                        ?: currentTotalKm.coerceAtLeast(0.0)
                    val computedBase = EvRangeMath.computeBaseOdometerFromTotal(
                        enteredTotalKm = parsedTotal,
                        recordedGpsKm = recordedGpsKm
                    )
                    onSave(computedBase)
                }
            ) {
                Text(strings.saveAction, color = palette.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancelAction, color = palette.textPrimary)
            }
        }
    )
}

@Composable
private fun ServiceItemEditorDialog(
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
    var name by remember { mutableStateOf(initialName) }
    var intervalKmText by remember { mutableStateOf(initialIntervalKm) }
    var intervalDaysText by remember { mutableStateOf(initialIntervalDays) }
    var lastOdoText by remember { mutableStateOf(initialLastOdometerKm) }
    var notes by remember { mutableStateOf(initialNotes) }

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
                    singleLine = true
                )
                OutlinedTextField(
                    value = intervalKmText,
                    onValueChange = { intervalKmText = it },
                    label = { Text(strings.intervalKmLabel) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                OutlinedTextField(
                    value = intervalDaysText,
                    onValueChange = { intervalDaysText = it },
                    label = { Text(strings.intervalDaysLabel) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                OutlinedTextField(
                    value = lastOdoText,
                    onValueChange = { lastOdoText = it },
                    label = { Text(strings.lastServiceOdoLabel) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(strings.notesOptionalLabel) },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.trim().isNotEmpty(),
                onClick = {
                    val kmInt = intervalKmText.toIntOrNull()?.takeIf { it > 0 }
                    val daysInt = intervalDaysText.toIntOrNull()?.takeIf { it > 0 }
                    val lastOdo = lastOdoText.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                    onSave(name.trim(), kmInt, daysInt, lastOdo, notes.trim())
                }
            ) {
                Text(strings.saveAction, color = palette.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancelAction, color = palette.textPrimary)
            }
        }
    )
}

@Composable
private fun LogServiceDialog(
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
    var odoInput by remember(suggestedOdometerKm) {
        mutableStateOf(Formatters.formatOdometerKm(suggestedOdometerKm))
    }
    var costInput by remember(initialCostIdr) {
        mutableStateOf(if (initialCostIdr > 0L) initialCostIdr.toString() else "")
    }
    var notesInput by remember(initialNotes) { mutableStateOf(initialNotes) }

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
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                OutlinedTextField(
                    value = costInput,
                    onValueChange = { costInput = it },
                    label = { Text(strings.costOptionalLabel) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                OutlinedTextField(
                    value = notesInput,
                    onValueChange = { notesInput = it },
                    label = { Text(strings.workshopNotesLabel) },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val odo = odoInput.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0)
                        ?: suggestedOdometerKm
                    val cost = costInput.filter { it.isDigit() }.toLongOrNull() ?: 0L
                    onConfirm(odo, cost, notesInput.trim())
                }
            ) {
                Text(strings.saveServiceAction, color = palette.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancelAction, color = palette.textPrimary)
            }
        }
    )
}

@Composable
private fun AddChargeDialog(
    capacityWh: Double,
    defaultTariffIdr: Int,
    currentOdometerKm: Double,
    latestLat: Double?,
    latestLng: Double?,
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
    var startText by remember(initialLog) { mutableStateOf((initialLog?.startSocPct ?: 25).toString()) }
    var endText by remember(initialLog) { mutableStateOf((initialLog?.endSocPct ?: 100).toString()) }
    var isKwhManuallyEdited by remember(initialLog) { mutableStateOf(initialLog != null) }
    var kwhText by remember(initialLog) {
        val seed = initialLog?.energyKwh ?: EvRangeMath.calculateChargeKwh(25, 100, capacityWh)
        mutableStateOf(String.format(Locale.US, "%.2f", seed))
    }
    var durationText by remember(initialLog) {
        mutableStateOf(if ((initialLog?.durationMinutes ?: 0) > 0) initialLog!!.durationMinutes.toString() else "")
    }
    var tariffText by remember(initialLog) {
        mutableStateOf((initialLog?.tariffIdrPerKwh ?: defaultTariffIdr).toString())
    }
    var locationLabelText by remember(initialLog) { mutableStateOf(initialLog?.locationLabel.orEmpty()) }
    var pinnedLat by remember(initialLog) { mutableStateOf(initialLog?.latitude) }
    var pinnedLng by remember(initialLog) { mutableStateOf(initialLog?.longitude) }
    var notesText by remember(initialLog) { mutableStateOf(initialLog?.notes.orEmpty()) }

    val startVal = startText.toIntOrNull()?.coerceIn(0, 100) ?: 0
    val endVal = endText.toIntOrNull()?.coerceIn(0, 100) ?: 0
    val tariffVal = tariffText.toIntOrNull()?.coerceAtLeast(0) ?: defaultTariffIdr
    val manualKwhVal = if (isKwhManuallyEdited) kwhText.replace(',', '.').toDoubleOrNull() else null
    val effectiveKwh = EvRangeMath.resolveChargeKwh(manualKwhVal, startVal, endVal, capacityWh)
    val estCost = EvRangeMath.calculateChargeCostIdr(effectiveKwh, tariffVal)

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
                            val clean = raw.filter { ch -> ch.isDigit() }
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
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endText,
                        onValueChange = { raw ->
                            val clean = raw.filter { ch -> ch.isDigit() }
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
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = kwhText,
                    onValueChange = {
                        kwhText = it
                        isKwhManuallyEdited = true
                    },
                    label = { Text(strings.chargeKwhField) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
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
                                    color = palette.accent,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = durationText,
                    onValueChange = { durationText = it.filter { ch -> ch.isDigit() } },
                    label = { Text(strings.chargeDurationField) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                OutlinedTextField(
                    value = tariffText,
                    onValueChange = { tariffText = it.filter { ch -> ch.isDigit() } },
                    label = { Text(strings.tariffField) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                OutlinedTextField(
                    value = locationLabelText,
                    onValueChange = { locationLabelText = it },
                    label = { Text(strings.chargingLocationLabel) },
                    singleLine = true
                )
                if (latestLat != null && latestLng != null) {
                    OutlinedButton(
                        onClick = {
                            pinnedLat = latestLat
                            pinnedLng = latestLng
                        },
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val label = if (pinnedLat != null && pinnedLng != null) {
                            "${strings.gpsPinnedPrefix} ${String.format(Locale.US, "%.4f, %.4f", pinnedLat, pinnedLng)}"
                        } else {
                            strings.pinCurrentGpsCta
                        }
                        Text(label, color = palette.accent)
                    }
                }
                OutlinedTextField(
                    value = notesText,
                    onValueChange = { notesText = it },
                    label = { Text(strings.notesOptionalLabel) },
                    singleLine = true
                )
                Text(
                    text = "${String.format(Locale.US, "%.2f kWh", effectiveKwh)} · ${Formatters.formatRupiah(estCost)} · Odo ${Formatters.formatOdometerKm(currentOdometerKm)} km",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = palette.accent
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = endVal > startVal || (manualKwhVal ?: 0.0) > 0.0,
                onClick = {
                    val dur = durationText.toIntOrNull()?.coerceAtLeast(0) ?: 0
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
                Text(strings.saveChargeAction, color = palette.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancelAction, color = palette.textPrimary)
            }
        }
    )
}
