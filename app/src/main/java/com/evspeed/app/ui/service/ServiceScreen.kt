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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.evspeed.app.data.AppDatabase
import com.evspeed.app.data.AppPreferences
import com.evspeed.app.data.ServiceItemEntity
import com.evspeed.app.data.ServiceLogEntity
import com.evspeed.app.service.ServiceStatus
import com.evspeed.app.service.ServiceStatusCalculator
import com.evspeed.app.service.ServiceUrgency
import com.evspeed.app.ui.Formatters
import com.evspeed.app.ui.i18n.LocalAppStrings
import com.evspeed.app.ui.theme.EvTheme
import com.evspeed.app.ui.theme.TabularMetricStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
fun ServiceScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    val db = remember(context) { AppDatabase.getInstance(context) }
    val serviceDao = remember(db) { db.serviceDao() }
    val tripDao = remember(db) { db.tripDao() }
    val scope = rememberCoroutineScope()

    val settings by AppPreferences.settings.collectAsStateWithLifecycle()
    val gpsMetersNullable by tripDao.observeTotalDistanceMeters().collectAsStateWithLifecycle(initialValue = 0.0)
    val items by serviceDao.observeAllItems().collectAsStateWithLifecycle(initialValue = emptyList())
    val logs by serviceDao.observeAllLogs().collectAsStateWithLifecycle(initialValue = emptyList())

    val gpsKm = (gpsMetersNullable ?: 0.0) / 1000.0
    val currentOdoKm = settings.baseOdometerKm + gpsKm

    LaunchedEffect(settings.evItemsSeeded) {
        if (!settings.evItemsSeeded) {
            withContext(Dispatchers.IO) {
                if (serviceDao.getAllItemsOnce().isEmpty()) {
                    serviceDao.insertItems(
                        ServiceStatusCalculator.defaultEvServiceItems(currentOdometerKm = currentOdoKm)
                    )
                }
                AppPreferences.markEvItemsSeeded()
            }
        }
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showBaseOdoDialog by remember { mutableStateOf(false) }
    var itemToEdit by remember { mutableStateOf<ServiceItemEntity?>(null) }
    var itemToLog by remember { mutableStateOf<ServiceItemEntity?>(null) }
    var itemToDelete by remember { mutableStateOf<ServiceItemEntity?>(null) }
    var logToDelete by remember { mutableStateOf<ServiceLogEntity?>(null) }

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
            Text(
                text = strings.serviceTitle,
                style = MaterialTheme.typography.titleLarge,
                color = palette.textPrimary
            )
            OutlinedButton(
                onClick = { showAddDialog = true },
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
                    text = " ${strings.addComponentShort}",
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
                        text = "${Formatters.formatOdometerKm(settings.baseOdometerKm)} + GPS ${Formatters.formatOdometerKm(gpsKm)} km",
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
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (selectedTab == 0) {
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
                        ServiceItemRow(
                            item = item,
                            status = status,
                            onEdit = { itemToEdit = item },
                            onLogService = { itemToLog = item },
                            onDelete = { itemToDelete = item }
                        )
                    }
                }
            }
        } else {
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
                    items(logs, key = { it.id }) { log ->
                        ServiceLogRow(
                            log = log,
                            onDelete = { logToDelete = log }
                        )
                        HorizontalDivider(color = palette.border, thickness = 1.dp)
                    }
                }
            }
        }
    }

    if (showBaseOdoDialog) {
        BaseOdometerDialog(
            currentBaseKm = settings.baseOdometerKm,
            onDismiss = { showBaseOdoDialog = false },
            onSave = { newBaseKm ->
                AppPreferences.setBaseOdometerKm(newBaseKm)
                showBaseOdoDialog = false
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
                            notes = notes
                        )
                    )
                }
            }
        )
    }

    itemToEdit?.let { editing ->
        ServiceItemEditorDialog(
            title = strings.editComponentTitle,
            initialName = editing.name,
            initialIntervalKm = editing.intervalKm?.toString().orEmpty(),
            initialIntervalDays = editing.intervalDays?.toString().orEmpty(),
            initialLastOdometerKm = Formatters.formatOdometerKm(editing.lastServiceOdometerKm),
            initialNotes = editing.notes,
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
        LogServiceDialog(
            item = target,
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
                            notes = notes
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

    itemToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { itemToDelete = null },
            containerColor = palette.surface,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            title = { Text(strings.deleteComponentTitle) },
            text = { Text("${target.name} ${strings.deleteComponentBodySuffix}") },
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
        AlertDialog(
            onDismissRequest = { logToDelete = null },
            containerColor = palette.surface,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            title = { Text(strings.deleteLogTitle) },
            text = { Text("${target.itemName} (${Formatters.formatDateOnly(target.serviceDateMillis)})") },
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
        contentPadding = PaddingValues(vertical = 8.dp),
        modifier = modifier.height(40.dp)
    ) {
        Text(text = title, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun ServiceItemRow(
    item: ServiceItemEntity,
    status: ServiceStatus,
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
                        text = item.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary
                    )
                    if (item.notes.isNotBlank()) {
                        Text(
                            text = item.notes,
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
                            contentDescription = "${strings.editComponentAction} ${item.name}",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "${strings.deleteAction} ${item.name}",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    TextButton(onClick = onLogService) {
                        Text(strings.logServiceAction, color = palette.accent)
                    }
                }
            }
        }
    }
}

@Composable
private fun ServiceLogRow(
    log: ServiceLogEntity,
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
                text = log.itemName,
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary
            )
            Text(
                text = "${Formatters.formatDateOnly(log.serviceDateMillis)} · Odo ${Formatters.formatOdometerKm(log.odometerKm)} km",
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
        IconButton(onClick = onDelete, modifier = Modifier.size(44.dp)) {
            Icon(
                imageVector = Icons.Default.Delete,
                contentDescription = strings.deleteAction,
                tint = palette.textSecondary,
                modifier = Modifier.size(18.dp)
            )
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
    currentBaseKm: Double,
    onDismiss: () -> Unit,
    onSave: (Double) -> Unit
) {
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    var input by remember { mutableStateOf(Formatters.formatOdometerKm(currentBaseKm)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        title = { Text(strings.baseOdoTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = strings.baseOdoBody,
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
                    val parsed = input.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                    onSave(parsed)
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
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
    item: ServiceItemEntity,
    suggestedOdometerKm: Double,
    onDismiss: () -> Unit,
    onConfirm: (odometerKm: Double, costIdr: Long, notes: String) -> Unit
) {
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    var odoInput by remember { mutableStateOf(Formatters.formatOdometerKm(suggestedOdometerKm)) }
    var costInput by remember { mutableStateOf("") }
    var notesInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        title = { Text("${strings.logServiceTitlePrefix} ${item.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
