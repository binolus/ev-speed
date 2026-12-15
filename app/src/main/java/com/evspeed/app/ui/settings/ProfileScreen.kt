package com.evspeed.app.ui.settings

import android.app.DatePickerDialog
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.room.withTransaction
import com.evspeed.app.data.AppDatabase
import com.evspeed.app.data.AppPreferences
import com.evspeed.app.data.BikeEntity
import com.evspeed.app.media.AvatarCropDialog
import com.evspeed.app.media.AvatarStorage
import com.evspeed.app.media.LocalAvatarImage
import com.evspeed.app.service.DocUrgency
import com.evspeed.app.service.DocumentReminderEvaluator
import com.evspeed.app.service.DocumentType
import com.evspeed.app.service.ServiceStatusCalculator
import com.evspeed.app.tracking.EvRangeMath
import com.evspeed.app.tracking.TrackingRepository
import com.evspeed.app.ui.Formatters
import com.evspeed.app.ui.i18n.LocalAppStrings
import com.evspeed.app.ui.service.BaseOdometerDialog
import com.evspeed.app.ui.theme.EvTheme
import com.evspeed.app.widget.EvSpeedWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Halaman Profil untuk identitas pengendara, garasi multi-motor, spesifikasi motor aktif,
 * serta pengingat masa berlaku dokumen kendaraan.
 */
@Composable
fun ProfileScreen(
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    val settings by AppPreferences.settings.collectAsStateWithLifecycle()
    val db = remember(context) { AppDatabase.getInstance(context) }
    val tripDao = remember(db) { db.tripDao() }
    val bikeDao = remember(db) { db.bikeDao() }
    val serviceDao = remember(db) { db.serviceDao() }
    val chargingDao = remember(db) { db.chargingDao() }

    val bikes by bikeDao.observeAllBikes().collectAsStateWithLifecycle(initialValue = emptyList())
    val activeBike = remember(bikes, settings.activeBikeId) {
        bikes.firstOrNull { it.id == settings.activeBikeId } ?: bikes.firstOrNull()
    }
    val activeBikeId = activeBike?.id ?: settings.activeBikeId
    val gpsMetersNullable by tripDao.observeTotalDistanceMetersByBike(activeBikeId)
        .collectAsStateWithLifecycle(initialValue = 0.0)
    val isRecording by remember {
        TrackingRepository.uiState.map { it.isRecording }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = TrackingRepository.uiState.value.isRecording)
    val scope = rememberCoroutineScope()

    var riderNameDraft by remember(settings.riderName) { mutableStateOf(settings.riderName) }
    var pendingCropBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val riderPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val bmp = AvatarStorage.loadPreviewBitmap(
                    context = context,
                    sourceUri = uri
                )
                if (bmp != null) {
                    pendingCropBitmap = bmp
                }
            }
        }
    }

    val baseOdoKm = activeBike?.baseOdometerKm ?: settings.baseOdometerKm
    val gpsKm = (gpsMetersNullable ?: 0.0) / 1000.0
    val totalOdoKm = baseOdoKm + gpsKm

    var showBaseOdoDialog by remember { mutableStateOf(false) }
    var showBatteryDialog by remember { mutableStateOf(false) }
    var showCalibrationDialog by remember { mutableStateOf(false) }
    var showAddBikeDialog by remember { mutableStateOf(false) }
    var bikeToEdit by remember { mutableStateOf<Pair<BikeEntity, Double>?>(null) }
    var bikeToDelete by remember { mutableStateOf<BikeEntity?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = strings.navSettings,
                style = MaterialTheme.typography.titleLarge,
                color = palette.textPrimary
            )
            IconButton(onClick = onOpenSettings) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = strings.settingsTitle,
                    tint = palette.textPrimary
                )
            }
        }

        // Card 1: Rider Identity
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = palette.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = strings.riderProfileTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LocalAvatarImage(
                        photoPath = settings.riderPhotoPath,
                        fallbackText = settings.riderName,
                        size = 56.dp,
                        backgroundColor = palette.accent,
                        textColor = Color.White
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedTextField(
                            value = riderNameDraft,
                            onValueChange = { riderNameDraft = it },
                            label = { Text(strings.riderNameLabel) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(
                                onClick = { riderPhotoLauncher.launch("image/*") },
                                shape = RoundedCornerShape(4.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(34.dp)
                            ) {
                                Text(
                                    strings.pickPhotoAction,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.accent
                                )
                            }
                            if (!settings.riderPhotoPath.isNullOrBlank()) {
                                IconButton(
                                    onClick = {
                                        AvatarStorage.deletePhoto(settings.riderPhotoPath)
                                        AppPreferences.setRiderPhotoPath(null)
                                    },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = strings.removePhotoAction,
                                        tint = palette.danger,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            if (riderNameDraft.trim().isNotEmpty() && riderNameDraft.trim() != settings.riderName) {
                                TextButton(
                                    onClick = { AppPreferences.setRiderName(riderNameDraft) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    modifier = Modifier.height(34.dp)
                                ) {
                                    Text(
                                        strings.saveAction,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.accent
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Card 2: Multi-Motor Garage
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
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.garageTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary
                    )
                    OutlinedButton(
                        onClick = { showAddBikeDialog = true },
                        shape = RoundedCornerShape(4.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.height(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = " ${strings.addBikeCta}",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.accent
                        )
                    }
                }

                bikes.forEach { bike ->
                    val isSelected = bike.id == activeBikeId
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = palette.background,
                        border = if (isSelected) BorderStroke(1.dp, palette.accent) else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !isRecording) {
                                AppPreferences.setActiveBikeId(bike.id)
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = bike.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (isSelected) {
                                        Text(
                                            text = strings.activeBadge,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = palette.accent
                                        )
                                    }
                                }
                                val sub = buildList {
                                    if (bike.plateNumber.isNotBlank()) add(bike.plateNumber)
                                    add("${bike.batteryVoltage.roundToInt()}V ${bike.batteryAh.roundToInt()}Ah")
                                    add("${bike.avgWhPerKm.roundToInt()} Wh/km")
                                }.joinToString(" · ")
                                Text(
                                    text = sub,
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    color = palette.textSecondary
                                )
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        scope.launch {
                                            val bikeGpsKm = withContext(Dispatchers.IO) {
                                                (tripDao.getTotalDistanceMetersByBikeOnce(bike.id) ?: 0.0) / 1000.0
                                            }
                                            bikeToEdit = bike to bikeGpsKm
                                        }
                                    },
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = strings.editBikeTitle,
                                        tint = palette.textSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                if (bikes.size > 1) {
                                    IconButton(
                                        onClick = { bikeToDelete = bike },
                                        enabled = !isRecording,
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = strings.deleteBikeTitle,
                                            tint = palette.textSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Card 3: Active Bike Specs (Battery, Speedometer Calibration, Total EV Odometer)
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = palette.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                val volt = activeBike?.batteryVoltage ?: settings.batteryVoltage
                val ah = activeBike?.batteryAh ?: settings.batteryAh
                val whPerKm = activeBike?.avgWhPerKm ?: settings.avgWhPerKm
                val capWh = (volt * ah).roundToInt()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = strings.batteryConfigTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "${volt.roundToInt()}V ${ah.roundToInt()}Ah ($capWh Wh) · ${whPerKm.roundToInt()} Wh/km · ${Formatters.formatRupiah(settings.electricityTariffIdr.toLong())}/kWh",
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = palette.textSecondary
                        )
                    }
                    TextButton(onClick = { showBatteryDialog = true }) {
                        Text(strings.changeAction, color = palette.accent)
                    }
                }

                HorizontalDivider(
                    color = palette.border,
                    thickness = 1.dp,
                    modifier = Modifier.padding(vertical = 10.dp)
                )

                val panelRef = activeBike?.speedoRefPanelKmh ?: settings.speedoRefPanelKmh
                val gpsRef = activeBike?.speedoRefGpsKmh ?: settings.speedoRefGpsKmh
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = strings.calibrationTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary
                        )
                        val devPct = EvRangeMath.calculateSpeedoDeviationPct(panelRef, gpsRef)
                        val calText = if (devPct != null) {
                            val sign = if (devPct >= 0f) "+" else ""
                            "Panel ${panelRef.roundToInt()} vs GPS ${gpsRef.roundToInt()} ($sign${devPct.roundToInt()}%)"
                        } else {
                            strings.calibrationEmptyBody
                        }
                        Text(
                            text = calText,
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = palette.textSecondary
                        )
                    }
                    TextButton(onClick = { showCalibrationDialog = true }) {
                        Text(strings.changeAction, color = palette.accent)
                    }
                }

                HorizontalDivider(
                    color = palette.border,
                    thickness = 1.dp,
                    modifier = Modifier.padding(vertical = 10.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = strings.totalEvOdometerTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "${Formatters.formatOdometerKm(totalOdoKm)} km · GPS ${Formatters.formatOdometerKm(gpsKm)} km",
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = palette.textSecondary
                        )
                    }
                    TextButton(onClick = { showBaseOdoDialog = true }) {
                        Text(strings.changeAction, color = palette.accent)
                    }
                }
            }
        }

        // Card 4: Documents & Tax
        if (activeBike != null) {
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = palette.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "${strings.documentsTitle} (${activeBike.name})",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )

                    DocumentRow(
                        label = strings.docStnkLabel,
                        docType = DocumentType.STNK_ANNUAL,
                        expiryMillis = activeBike.stnkExpiryMillis,
                        onPickDate = {
                            openDatePicker(context, activeBike.stnkExpiryMillis) { picked ->
                                scope.launch(Dispatchers.IO) {
                                    bikeDao.updateBike(activeBike.copy(stnkExpiryMillis = picked))
                                }
                            }
                        }
                    )
                    HorizontalDivider(
                        color = palette.border,
                        thickness = 1.dp,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )

                    DocumentRow(
                        label = strings.docPlateLabel,
                        docType = DocumentType.PLATE_5YEAR,
                        expiryMillis = activeBike.plateExpiryMillis,
                        onPickDate = {
                            openDatePicker(context, activeBike.plateExpiryMillis) { picked ->
                                scope.launch(Dispatchers.IO) {
                                    bikeDao.updateBike(activeBike.copy(plateExpiryMillis = picked))
                                }
                            }
                        }
                    )
                    HorizontalDivider(
                        color = palette.border,
                        thickness = 1.dp,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )

                    DocumentRow(
                        label = strings.docSimLabel,
                        docType = DocumentType.SIM_LICENSE,
                        expiryMillis = activeBike.simExpiryMillis,
                        onPickDate = {
                            openDatePicker(context, activeBike.simExpiryMillis) { picked ->
                                scope.launch(Dispatchers.IO) {
                                    bikeDao.updateBike(activeBike.copy(simExpiryMillis = picked))
                                }
                            }
                        }
                    )
                }
            }
        }
    }

    pendingCropBitmap?.let { bmp ->
        AvatarCropDialog(
            bitmap = bmp,
            onDismiss = {
                pendingCropBitmap = null
            },
            onConfirm = { zoom, panXRatio, panYRatio ->
                pendingCropBitmap = null
                scope.launch {
                    val saved = AvatarStorage.saveCroppedImage(
                        context = context,
                        sourceBitmap = bmp,
                        zoom = zoom,
                        panXRatio = panXRatio,
                        panYRatio = panYRatio,
                        prefix = "rider",
                        previousPath = settings.riderPhotoPath
                    )
                    if (saved != null) {
                        AppPreferences.setRiderPhotoPath(saved)
                    }
                }
            }
        )
    }

    if (showBaseOdoDialog) {
        BaseOdometerDialog(
            currentTotalKm = totalOdoKm,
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

    if (showBatteryDialog) {
        BatteryConfigDialog(
            initialVoltage = activeBike?.batteryVoltage ?: settings.batteryVoltage,
            initialAh = activeBike?.batteryAh ?: settings.batteryAh,
            initialAvgWhPerKm = activeBike?.avgWhPerKm ?: settings.avgWhPerKm,
            initialTariff = settings.electricityTariffIdr,
            onDismiss = { showBatteryDialog = false },
            onSave = { v, ah, avgWh, tariff ->
                showBatteryDialog = false
                AppPreferences.setBatterySpec(v, ah)
                AppPreferences.setAvgWhPerKm(avgWh)
                AppPreferences.setElectricityTariffIdr(tariff)
                activeBike?.let { bike ->
                    scope.launch(Dispatchers.IO) {
                        bikeDao.updateBike(
                            bike.copy(
                                batteryVoltage = v,
                                batteryAh = ah,
                                avgWhPerKm = avgWh
                            )
                        )
                        EvSpeedWidgetProvider.requestUpdate(context)
                    }
                }
            }
        )
    }

    if (showCalibrationDialog) {
        SpeedoCalibrationDialog(
            initialPanelKmh = activeBike?.speedoRefPanelKmh ?: settings.speedoRefPanelKmh,
            initialGpsKmh = activeBike?.speedoRefGpsKmh ?: settings.speedoRefGpsKmh,
            onDismiss = { showCalibrationDialog = false },
            onSave = { panelKmh, gpsKmh ->
                showCalibrationDialog = false
                AppPreferences.setSpeedoCalibration(panelKmh, gpsKmh)
                activeBike?.let { bike ->
                    scope.launch(Dispatchers.IO) {
                        bikeDao.updateBike(
                            bike.copy(
                                speedoRefPanelKmh = panelKmh,
                                speedoRefGpsKmh = gpsKmh
                            )
                        )
                    }
                }
            }
        )
    }

    if (showAddBikeDialog) {
        BikeEditorDialog(
            title = strings.addBikeTitle,
            initialName = "",
            initialPlate = "",
            initialVoltage = 72.0,
            initialAh = 48.0,
            initialAvgWhPerKm = 24.0,
            initialBaseOdoKm = 0.0,
            onDismiss = { showAddBikeDialog = false },
            onSave = { name, plate, volt, ah, whPerKm, odo ->
                showAddBikeDialog = false
                scope.launch(Dispatchers.IO) {
                    val newId = bikeDao.insertBike(
                        BikeEntity(
                            name = name,
                            plateNumber = plate,
                            baseOdometerKm = odo,
                            batteryVoltage = volt,
                            batteryAh = ah,
                            avgWhPerKm = whPerKm
                        )
                    )
                    serviceDao.insertItems(
                        ServiceStatusCalculator.defaultEvServiceItems(
                            currentOdometerKm = odo,
                            bikeId = newId
                        )
                    )
                    AppPreferences.setActiveBikeId(newId)
                }
            }
        )
    }

    bikeToEdit?.let { (editing, editGpsKm) ->
        BikeEditorDialog(
            title = strings.editBikeTitle,
            initialName = editing.name,
            initialPlate = editing.plateNumber,
            initialVoltage = editing.batteryVoltage,
            initialAh = editing.batteryAh,
            initialAvgWhPerKm = editing.avgWhPerKm,
            initialBaseOdoKm = editing.baseOdometerKm + editGpsKm,
            onDismiss = { bikeToEdit = null },
            onSave = { name, plate, volt, ah, whPerKm, odo ->
                bikeToEdit = null
                val storedBaseOdo = EvRangeMath.computeBaseOdometerFromTotal(
                    enteredTotalKm = odo,
                    recordedGpsKm = editGpsKm
                )
                scope.launch(Dispatchers.IO) {
                    if (editing.id == activeBikeId) AppPreferences.setBaseOdometerKm(storedBaseOdo)
                    bikeDao.updateBike(
                        editing.copy(
                            name = name,
                            plateNumber = plate,
                            batteryVoltage = volt,
                            batteryAh = ah,
                            avgWhPerKm = whPerKm,
                            baseOdometerKm = storedBaseOdo
                        )
                    )
                    EvSpeedWidgetProvider.requestUpdate(context)
                }
            }
        )
    }

    bikeToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { bikeToDelete = null },
            shape = RoundedCornerShape(4.dp),
            containerColor = palette.surface,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            title = { Text("${strings.deleteBikeTitle} (${target.name})") },
            text = { Text(strings.deleteBikeBody) },
            confirmButton = {
                TextButton(
                    onClick = {
                        bikeToDelete = null
                        scope.launch(Dispatchers.IO) {
                            db.withTransaction {
                                tripDao.deleteTripsByBike(target.id)
                                serviceDao.deleteItemsByBike(target.id)
                                serviceDao.deleteLogsByBike(target.id)
                                chargingDao.deleteLogsByBike(target.id)
                                bikeDao.deleteBikeById(target.id)
                            }
                            AvatarStorage.deletePhoto(target.photoPath)
                            val remaining = bikeDao.getAllBikesOnce()
                            if (remaining.isNotEmpty() && settings.activeBikeId == target.id) {
                                AppPreferences.setActiveBikeId(remaining.first().id)
                            }
                            EvSpeedWidgetProvider.requestUpdate(context)
                        }
                    }
                ) {
                    Text(strings.deleteAction, color = palette.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { bikeToDelete = null }) {
                    Text(strings.cancelAction, color = palette.textPrimary)
                }
            }
        )
    }
}

@Composable
private fun DocumentRow(
    label: String,
    docType: DocumentType,
    expiryMillis: Long?,
    onPickDate: () -> Unit
) {
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    val status = DocumentReminderEvaluator.evaluateExpiry(docType, expiryMillis)

    val statusColor = when (status?.urgency) {
        DocUrgency.EXPIRED -> palette.danger
        DocUrgency.DUE_SOON -> palette.warning
        DocUrgency.OK -> palette.success
        null -> palette.textSecondary
    }
    val subText = if (status == null) {
        strings.docNotSet
    } else {
        val dateStr = Formatters.formatDateOnly(status.expiryMillis)
        val remStr = if (status.remainingDays < 0L) {
            "${strings.docExpiredPrefix} ${-status.remainingDays} ${strings.daysUnit}"
        } else {
            "${strings.docDueInPrefix} ${status.remainingDays} ${strings.daysUnit}"
        }
        "$dateStr · $remStr"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPickDate)
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary
            )
            Text(
                text = subText,
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = statusColor
            )
        }
        TextButton(onClick = onPickDate) {
            Text(strings.changeAction, color = palette.accent)
        }
    }
}

private fun openDatePicker(
    context: Context,
    currentMillis: Long?,
    onDateSelected: (Long) -> Unit
) {
    val cal = Calendar.getInstance()
    if (currentMillis != null && currentMillis > 0L) {
        cal.timeInMillis = currentMillis
    }
    DatePickerDialog(
        context,
        { _, year, month, day ->
            val picked = Calendar.getInstance().apply {
                set(year, month, day, 23, 59, 0)
                set(Calendar.MILLISECOND, 0)
            }
            onDateSelected(picked.timeInMillis)
        },
        cal.get(Calendar.YEAR),
        cal.get(Calendar.MONTH),
        cal.get(Calendar.DAY_OF_MONTH)
    ).show()
}

private fun formatDecimalInput(value: Double): String {
    if (!value.isFinite()) return "0"
    val roundedInt = value.roundToInt()
    return if (kotlin.math.abs(value - roundedInt) < 0.05) {
        roundedInt.toString()
    } else {
        String.format(Locale.US, "%.1f", value)
    }
}

@Composable
private fun BatteryConfigDialog(
    initialVoltage: Double,
    initialAh: Double,
    initialAvgWhPerKm: Double,
    initialTariff: Int,
    onDismiss: () -> Unit,
    onSave: (voltage: Double, ah: Double, avgWhPerKm: Double, tariff: Int) -> Unit
) {
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    var voltInput by remember { mutableStateOf(formatDecimalInput(initialVoltage)) }
    var ahInput by remember { mutableStateOf(formatDecimalInput(initialAh)) }
    var whPerKmInput by remember { mutableStateOf(formatDecimalInput(initialAvgWhPerKm)) }
    var tariffInput by remember { mutableStateOf(initialTariff.toString()) }

    val previewV = voltInput.replace(',', '.').toDoubleOrNull() ?: initialVoltage
    val previewAh = ahInput.replace(',', '.').toDoubleOrNull() ?: initialAh
    val previewWh = EvRangeMath.capacityWh(previewV, previewAh).roundToInt()

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(4.dp),
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        title = { Text(strings.batteryConfigTitle) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = voltInput,
                        onValueChange = { voltInput = it },
                        label = { Text(strings.batteryVoltageLabel) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = ahInput,
                        onValueChange = { ahInput = it },
                        label = { Text(strings.batteryAhLabel) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = whPerKmInput,
                    onValueChange = { whPerKmInput = it },
                    label = { Text(strings.avgWhPerKmLabel) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                OutlinedTextField(
                    value = tariffInput,
                    onValueChange = { tariffInput = it.filter { ch -> ch.isDigit() } },
                    label = { Text(strings.tariffShortLabel) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                Text(
                    text = "Total = $previewWh Wh (${String.format(Locale.US, "%.2f kWh", previewWh / 1000.0)})",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = palette.accent
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val v = voltInput.replace(',', '.').toDoubleOrNull()?.coerceIn(12.0, 200.0) ?: initialVoltage
                    val ah = ahInput.replace(',', '.').toDoubleOrNull()?.coerceIn(1.0, 500.0) ?: initialAh
                    val whPerKm = whPerKmInput.replace(',', '.').toDoubleOrNull()?.coerceIn(5.0, 120.0) ?: initialAvgWhPerKm
                    val tariff = tariffInput.toIntOrNull()?.coerceAtLeast(0) ?: initialTariff
                    onSave(v, ah, whPerKm, tariff)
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
private fun BikeEditorDialog(
    title: String,
    initialName: String,
    initialPlate: String,
    initialVoltage: Double,
    initialAh: Double,
    initialAvgWhPerKm: Double,
    initialBaseOdoKm: Double,
    onDismiss: () -> Unit,
    onSave: (name: String, plate: String, volt: Double, ah: Double, whPerKm: Double, odoKm: Double) -> Unit
) {
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    var name by remember { mutableStateOf(initialName) }
    var plate by remember { mutableStateOf(initialPlate) }
    var voltInput by remember { mutableStateOf(formatDecimalInput(initialVoltage)) }
    var ahInput by remember { mutableStateOf(formatDecimalInput(initialAh)) }
    var whPerKmInput by remember { mutableStateOf(formatDecimalInput(initialAvgWhPerKm)) }
    var odoInput by remember { mutableStateOf(Formatters.formatOdometerKm(initialBaseOdoKm)) }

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
                    label = { Text(strings.bikeNameLabel) },
                    singleLine = true
                )
                OutlinedTextField(
                    value = plate,
                    onValueChange = { plate = it },
                    label = { Text(strings.bikePlateLabel) },
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = voltInput,
                        onValueChange = { voltInput = it },
                        label = { Text(strings.batteryVoltageLabel) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = ahInput,
                        onValueChange = { ahInput = it },
                        label = { Text(strings.batteryAhLabel) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = whPerKmInput,
                        onValueChange = { whPerKmInput = it },
                        label = { Text(strings.avgWhPerKmLabel) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = odoInput,
                        onValueChange = { odoInput = it },
                        label = { Text(strings.baseOdoField) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.trim().isNotEmpty(),
                onClick = {
                    val v = voltInput.replace(',', '.').toDoubleOrNull()?.coerceIn(12.0, 200.0) ?: initialVoltage
                    val ah = ahInput.replace(',', '.').toDoubleOrNull()?.coerceIn(1.0, 500.0) ?: initialAh
                    val wh = whPerKmInput.replace(',', '.').toDoubleOrNull()?.coerceIn(5.0, 120.0) ?: initialAvgWhPerKm
                    val odo = odoInput.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0) ?: initialBaseOdoKm
                    onSave(name.trim(), plate.trim(), v, ah, wh, odo)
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
private fun SpeedoCalibrationDialog(
    initialPanelKmh: Float,
    initialGpsKmh: Float,
    onDismiss: () -> Unit,
    onSave: (panelKmh: Float, gpsKmh: Float) -> Unit
) {
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    var panelInput by remember {
        mutableStateOf(if (initialPanelKmh > 0f) formatDecimalInput(initialPanelKmh.toDouble()) else "")
    }
    var gpsInput by remember {
        mutableStateOf(if (initialGpsKmh > 0f) formatDecimalInput(initialGpsKmh.toDouble()) else "")
    }

    val pVal = panelInput.replace(',', '.').toFloatOrNull() ?: 0f
    val gVal = gpsInput.replace(',', '.').toFloatOrNull() ?: 0f
    val devPct = EvRangeMath.calculateSpeedoDeviationPct(pVal, gVal)

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(4.dp),
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        title = { Text(strings.calibrationTitle) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = strings.calibrationEmptyBody,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
                OutlinedTextField(
                    value = panelInput,
                    onValueChange = { panelInput = it },
                    label = { Text(strings.calibrationPanelField) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                OutlinedTextField(
                    value = gpsInput,
                    onValueChange = { gpsInput = it },
                    label = { Text(strings.calibrationGpsField) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                if (devPct != null) {
                    val sign = if (devPct >= 0f) "+" else ""
                    Text(
                        text = "${strings.deviationPrefix} $sign${String.format(Locale.US, "%.1f", devPct)}%",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = palette.accent
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(pVal, gVal) }) {
                Text(strings.saveAction, color = palette.accent)
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { onSave(0f, 0f) }) {
                    Text("Reset", color = palette.danger)
                }
                TextButton(onClick = onDismiss) {
                    Text(strings.cancelAction, color = palette.textPrimary)
                }
            }
        }
    )
}
