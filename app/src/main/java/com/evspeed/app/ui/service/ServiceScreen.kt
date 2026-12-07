package com.evspeed.app.ui.service

import androidx.compose.foundation.background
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

    // Seed 8 EV-specific items once when user first opens v0.2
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
                text = "Perawatan EV",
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
                    text = " Komponen",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.accent
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Odometer summary block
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
                        text = "Odometer Motor Saat Ini",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary
                    )
                    Text(
                        text = "${Formatters.formatOdometerKm(currentOdoKm)} km",
                        style = TabularMetricStyle.copy(fontSize = 24.sp),
                        color = palette.textPrimary
                    )
                    Text(
                        text = "Odo awal ${Formatters.formatOdometerKm(settings.baseOdometerKm)} + GPS ${Formatters.formatOdometerKm(gpsKm)} km",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = palette.textSecondary
                    )
                }
                TextButton(onClick = { showBaseOdoDialog = true }) {
                    Text("Atur Odo", color = palette.accent)
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Segmented switch: Jadwal vs Riwayat Servis
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(4.dp))
                .background(palette.surface)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            SegmentTabButton(
                title = "Jadwal (${evaluatedItems.size})",
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                modifier = Modifier.weight(1f)
            )
            SegmentTabButton(
                title = "Riwayat (${logs.size})",
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (selectedTab == 0) {
            if (evaluatedItems.isEmpty()) {
                EmptyServiceBlock(
                    title = "Belum ada komponen terpantau",
                    body = "Tambahkan komponen perawatan motor listrik untuk memantau jadwal servis berdasarkan kilometer GPS.",
                    actionLabel = "Tambah Komponen",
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
                            onLogService = { itemToLog = item },
                            onDelete = { itemToDelete = item }
                        )
                    }
                }
            }
        } else {
            if (logs.isEmpty()) {
                EmptyServiceBlock(
                    title = "Belum ada catatan servis",
                    body = "Saat kamu menekan Catat Servis pada salah satu komponen di tab Jadwal, riwayat tanggal, kilometer, dan biayanya akan tersimpan di sini.",
                    actionLabel = "Lihat Jadwal",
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
        AddServiceItemDialog(
            currentOdometerKm = currentOdoKm,
            onDismiss = { showAddDialog = false },
            onSave = { newItem ->
                showAddDialog = false
                scope.launch(Dispatchers.IO) {
                    serviceDao.insertItem(newItem)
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
            title = { Text("Hapus Komponen?") },
            text = { Text("${target.name} akan dihapus dari daftar pemantauan servis.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        itemToDelete = null
                        scope.launch(Dispatchers.IO) {
                            serviceDao.deleteItemById(target.id)
                        }
                    }
                ) {
                    Text("Hapus", color = palette.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { itemToDelete = null }) {
                    Text("Batal", color = palette.textPrimary)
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
            title = { Text("Hapus Riwayat Servis?") },
            text = { Text("Catatan servis ${target.itemName} pada ${Formatters.formatDateOnly(target.serviceDateMillis)} akan dihapus.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        logToDelete = null
                        scope.launch(Dispatchers.IO) {
                            serviceDao.deleteLogById(target.id)
                        }
                    }
                ) {
                    Text("Hapus", color = palette.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { logToDelete = null }) {
                    Text("Batal", color = palette.textPrimary)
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
    onLogService: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = EvTheme.colors
    val statusColor = when (status.urgency) {
        ServiceUrgency.OVERDUE -> palette.danger
        ServiceUrgency.DUE_SOON -> palette.warning
        ServiceUrgency.OK -> palette.accent
    }
    val statusLabel = when (status.urgency) {
        ServiceUrgency.OVERDUE -> "Lewat Jadwal"
        ServiceUrgency.DUE_SOON -> "Segera Servis"
        ServiceUrgency.OK -> "Aman"
    }

    Surface(
        shape = RoundedCornerShape(4.dp),
        color = palette.surface,
        modifier = Modifier.fillMaxWidth()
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

            // Progress bar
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
                    if (rem <= 0.0) "Lewat ${(-rem).roundToInt()} km" else "Sisa ${rem.roundToInt()} km"
                }
                val dayText = status.remainingDays?.let { rem ->
                    if (rem <= 0L) "Lewat ${-rem} hari" else "Sisa $rem hari"
                }
                val summary = listOfNotNull(kmText, dayText).joinToString(" · ")

                Text(
                    text = summary.ifEmpty { "Tanpa batas interval" },
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = palette.textSecondary,
                    modifier = Modifier.weight(1f)
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Hapus ${item.name}",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    TextButton(onClick = onLogService) {
                        Text("Catat Servis", color = palette.accent)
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
                contentDescription = "Hapus riwayat",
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
    var input by remember { mutableStateOf(Formatters.formatOdometerKm(currentBaseKm)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        title = { Text("Atur Odometer Awal Motor") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Masukkan angka odometer awal motor sebelum memakai aplikasi ini (km). Total odometer EV akan otomatis ditambah jarak GPS dari semua trip.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text("Odometer Awal (km)") },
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
                Text("Simpan", color = palette.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = palette.textPrimary)
            }
        }
    )
}

@Composable
private fun AddServiceItemDialog(
    currentOdometerKm: Double,
    onDismiss: () -> Unit,
    onSave: (ServiceItemEntity) -> Unit
) {
    val palette = EvTheme.colors
    var name by remember { mutableStateOf("") }
    var intervalKmText by remember { mutableStateOf("5000") }
    var intervalDaysText by remember { mutableStateOf("180") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        title = { Text("Tambah Komponen EV") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama komponen") },
                    placeholder = { Text("Contoh: Kampas Rem Depan") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = intervalKmText,
                    onValueChange = { intervalKmText = it },
                    label = { Text("Interval jarak (km)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                OutlinedTextField(
                    value = intervalDaysText,
                    onValueChange = { intervalDaysText = it },
                    label = { Text("Interval waktu (hari)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Catatan (opsional)") },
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
                    onSave(
                        ServiceItemEntity(
                            name = name.trim(),
                            intervalKm = kmInt,
                            intervalDays = daysInt,
                            lastServiceOdometerKm = currentOdometerKm,
                            lastServiceDateMillis = System.currentTimeMillis(),
                            notes = notes.trim()
                        )
                    )
                }
            ) {
                Text("Simpan", color = palette.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = palette.textPrimary)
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
    var odoInput by remember { mutableStateOf(Formatters.formatOdometerKm(suggestedOdometerKm)) }
    var costInput by remember { mutableStateOf("") }
    var notesInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        title = { Text("Catat Servis: ${item.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = odoInput,
                    onValueChange = { odoInput = it },
                    label = { Text("Odometer saat servis (km)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                OutlinedTextField(
                    value = costInput,
                    onValueChange = { costInput = it },
                    label = { Text("Biaya Rp (opsional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                OutlinedTextField(
                    value = notesInput,
                    onValueChange = { notesInput = it },
                    label = { Text("Catatan bengkel / part (opsional)") },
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
                Text("Simpan Servis", color = palette.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = palette.textPrimary)
            }
        }
    )
}
