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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.room.withTransaction
import com.evspeed.app.data.AppDatabase
import com.evspeed.app.data.AppPreferences
import com.evspeed.app.data.BikeEntity
import com.evspeed.app.media.AvatarCropDialog
import com.evspeed.app.media.AvatarStorage
import com.evspeed.app.media.LocalAvatarImage
import com.evspeed.app.navigation.NavigationNotificationListener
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
    var notifListenerGranted by remember { mutableStateOf(NavigationNotificationListener.isEnabled(context)) }
    val focusManager = LocalFocusManager.current
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notifListenerGranted = NavigationNotificationListener.isEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            val trimmed = riderNameDraft.trim()
            if (trimmed.isNotEmpty() && trimmed != AppPreferences.settings.value.riderName) {
                AppPreferences.setRiderName(trimmed)
            }
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
    val showGearDot = settings.gmapsHudEnabled && !notifListenerGranted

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
            Box {
                IconButton(
                    onClick = {
                        val trimmed = riderNameDraft.trim()
                        if (trimmed.isNotEmpty() && trimmed != settings.riderName) {
                            AppPreferences.setRiderName(trimmed)
                        }
                        onOpenSettings()
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = strings.settingsTitle,
                        tint = palette.textPrimary
                    )
                }
                if (showGearDot) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 10.dp, end = 10.dp)
                            .size(8.dp)
                            .background(palette.warning, CircleShape)
                    )
                }
            }
        }

        // Card 1: Rider Identity
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = palette.surface,
            border = BorderStroke(1.dp, palette.border),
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
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { riderPhotoLauncher.launch("image/*") },
                            shape = RoundedCornerShape(4.dp),
                            border = BorderStroke(1.dp, palette.border),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.heightIn(min = 44.dp)
                        ) {
                            Text(
                                strings.pickPhotoAction,
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.accentText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (!settings.riderPhotoPath.isNullOrBlank()) {
                            IconButton(
                                onClick = {
                                    AvatarStorage.deletePhoto(settings.riderPhotoPath)
                                    AppPreferences.setRiderPhotoPath(null)
                                },
                                modifier = Modifier.size(44.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = strings.removePhotoAction,
                                    tint = palette.dangerText,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                val nameDirty = riderNameDraft.trim().isNotEmpty() && riderNameDraft.trim() != settings.riderName
                OutlinedTextField(
                    value = riderNameDraft,
                    onValueChange = { riderNameDraft = it },
                    label = { Text(strings.riderNameLabel) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (riderNameDraft.trim().isNotEmpty()) {
                                AppPreferences.setRiderName(riderNameDraft)
                            } else {
                                riderNameDraft = settings.riderName
                            }
                            focusManager.clearFocus()
                        }
                    ),
                    trailingIcon = {
                        if (nameDirty) {
                            IconButton(
                                onClick = {
                                    AppPreferences.setRiderName(riderNameDraft)
                                    focusManager.clearFocus()
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = strings.saveAction,
                                    tint = palette.accentText
                                )
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { focusState ->
                            if (!focusState.isFocused && riderNameDraft.trim().isNotEmpty() && riderNameDraft.trim() != settings.riderName) {
                                AppPreferences.setRiderName(riderNameDraft)
                            }
                        }
                )
            }
        }

        // Card 2: Multi-Motor Garage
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
                    Text(
                        text = strings.garageTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary
                    )
                    OutlinedButton(
                        onClick = { showAddBikeDialog = true },
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, palette.border),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.heightIn(min = 44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            tint = palette.accentText,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = strings.addBikeCta,
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.accentText,
                            maxLines = 1
                        )
                    }
                }

                bikes.forEach { bike ->
                    val isSelected = bike.id == activeBikeId
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = palette.background,
                        border = if (isSelected) BorderStroke(1.dp, palette.accent) else BorderStroke(1.dp, palette.border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !isRecording) {
                                AppPreferences.setActiveBikeId(bike.id)
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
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
                                            color = palette.accentText
                                        )
                                    }
                                }
                                val sub = buildList {
                                    if (bike.plateNumber.isNotBlank()) add(bike.plateNumber)
                                    add("${formatDecimalInput(bike.batteryVoltage)}V ${formatDecimalInput(bike.batteryAh)}Ah")
                                    add("${formatDecimalInput(bike.avgWhPerKm)} Wh/km")
                                }.joinToString(" · ")
                                Text(
                                    text = sub,
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    color = palette.textSecondary
                                )
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = {
                                        scope.launch {
                                            val bikeGpsKm = withContext(Dispatchers.IO) {
                                                (tripDao.getTotalDistanceMetersByBikeOnce(bike.id) ?: 0.0) / 1000.0
                                            }
                                            bikeToEdit = bike to bikeGpsKm
                                        }
                                    },
                                    enabled = !(isRecording && isSelected),
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = strings.editBikeTitle,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                if (bikes.size > 1) {
                                    IconButton(
                                        onClick = { bikeToDelete = bike },
                                        enabled = !isRecording,
                                        modifier = Modifier.size(44.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = strings.deleteBikeTitle,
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
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                activeBike?.let { b ->
                    Text(
                        text = "${strings.activeBadge}: ${b.name}",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.accentText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(bottom = 10.dp)
                    )
                }
                val volt = activeBike?.batteryVoltage ?: settings.batteryVoltage
                val ah = activeBike?.batteryAh ?: settings.batteryAh
                val whPerKm = activeBike?.avgWhPerKm ?: settings.avgWhPerKm
                val capWh = (volt * ah).roundToInt()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                        val chemText = activeBike?.batteryChemistry ?: BikeEntity.BATTERY_CHEM_NMC
                        val wattText = (activeBike?.chargerWattage ?: 0).takeIf { it > 0 }?.let { " · ${it}W" }.orEmpty()
                        Text(
                            text = "${formatDecimalInput(volt)}V ${formatDecimalInput(ah)}Ah ($capWh Wh) · $chemText$wattText · ${formatDecimalInput(whPerKm)} Wh/km · ${Formatters.formatRupiah(settings.electricityTariffIdr.toLong(), settings.language)}/kWh",
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = palette.textSecondary
                        )
                    }
                    TextButton(
                        enabled = !isRecording,
                        onClick = { showBatteryDialog = true },
                        modifier = Modifier.heightIn(min = 44.dp)
                    ) {
                        Text(strings.changeAction)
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                            "${strings.panelShortLabel} ${panelRef.roundToInt()} vs GPS ${gpsRef.roundToInt()} ($sign${devPct.roundToInt()}%)"
                        } else {
                            strings.calibrationEmptyBody
                        }
                        Text(
                            text = calText,
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = palette.textSecondary
                        )
                    }
                    TextButton(
                        onClick = { showCalibrationDialog = true },
                        modifier = Modifier.heightIn(min = 44.dp)
                    ) {
                        Text(strings.changeAction, color = palette.accentText)
                    }
                }

                HorizontalDivider(
                    color = palette.border,
                    thickness = 1.dp,
                    modifier = Modifier.padding(vertical = 10.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                            text = "${Formatters.formatOdometerKm(totalOdoKm, settings.language)} km · GPS ${Formatters.formatOdometerKm(gpsKm, settings.language)} km",
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = palette.textSecondary
                        )
                    }
                    TextButton(
                        enabled = !isRecording,
                        onClick = { showBaseOdoDialog = true },
                        modifier = Modifier.heightIn(min = 44.dp)
                    ) {
                        Text(strings.changeAction)
                    }
                }
            }
        }

        // Card 4: Documents & Tax (Vehicle docs per bike + Rider SIM shared)
        if (activeBike != null) {
            val effectiveSimMillis = settings.riderSimExpiryMillis ?: activeBike.simExpiryMillis
            val stnkStatus = DocumentReminderEvaluator.evaluateExpiry(DocumentType.STNK_ANNUAL, activeBike.stnkExpiryMillis)
            val plateStatus = DocumentReminderEvaluator.evaluateExpiry(DocumentType.PLATE_5YEAR, activeBike.plateExpiryMillis)
            val simStatus = DocumentReminderEvaluator.evaluateExpiry(DocumentType.SIM_LICENSE, effectiveSimMillis)
            val dueCount = listOfNotNull(stnkStatus, plateStatus, simStatus).count { it.urgency != DocUrgency.OK }

            Surface(
                shape = RoundedCornerShape(4.dp),
                color = palette.surface,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${strings.documentsTitle} (${activeBike.name})",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (dueCount > 0) {
                            Text(
                                text = "$dueCount ${strings.statusDueSoon}",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.warning
                            )
                        }
                    }

                    DocumentRow(
                        label = strings.docStnkLabel,
                        docType = DocumentType.STNK_ANNUAL,
                        expiryMillis = activeBike.stnkExpiryMillis,
                        onPickDate = {
                            openDatePicker(context, activeBike.stnkExpiryMillis, palette.isDark) { picked ->
                                scope.launch(Dispatchers.IO) {
                                    val fresh = bikeDao.getBikeByIdOnce(activeBike.id) ?: activeBike
                                    bikeDao.updateBike(fresh.copy(stnkExpiryMillis = picked))
                                }
                            }
                        },
                        onClearDate = {
                            scope.launch(Dispatchers.IO) {
                                val fresh = bikeDao.getBikeByIdOnce(activeBike.id) ?: activeBike
                                bikeDao.updateBike(fresh.copy(stnkExpiryMillis = null))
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
                            openDatePicker(context, activeBike.plateExpiryMillis, palette.isDark) { picked ->
                                scope.launch(Dispatchers.IO) {
                                    val fresh = bikeDao.getBikeByIdOnce(activeBike.id) ?: activeBike
                                    bikeDao.updateBike(fresh.copy(plateExpiryMillis = picked))
                                }
                            }
                        },
                        onClearDate = {
                            scope.launch(Dispatchers.IO) {
                                val fresh = bikeDao.getBikeByIdOnce(activeBike.id) ?: activeBike
                                bikeDao.updateBike(fresh.copy(plateExpiryMillis = null))
                            }
                        }
                    )
                    HorizontalDivider(
                        color = palette.border,
                        thickness = 1.dp,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )

                    DocumentRow(
                        label = "${strings.docSimLabel} (${settings.riderName})",
                        docType = DocumentType.SIM_LICENSE,
                        expiryMillis = effectiveSimMillis,
                        onPickDate = {
                            openDatePicker(context, effectiveSimMillis, palette.isDark) { picked ->
                                AppPreferences.setRiderSimExpiryMillis(picked)
                            }
                        },
                        onClearDate = {
                            AppPreferences.setRiderSimExpiryMillis(null)
                            scope.launch(Dispatchers.IO) {
                                val fresh = bikeDao.getBikeByIdOnce(activeBike.id) ?: activeBike
                                if (fresh.simExpiryMillis != null) {
                                    bikeDao.updateBike(fresh.copy(simExpiryMillis = null))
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
            initialChemistry = activeBike?.batteryChemistry ?: BikeEntity.BATTERY_CHEM_NMC,
            initialRatedCycles = activeBike?.ratedCycles ?: BikeEntity.DEFAULT_NMC_RATED_CYCLES,
            initialCycles = activeBike?.initialBatteryCycles ?: 0.0,
            initialChargerWattage = activeBike?.chargerWattage ?: 0,
            onDismiss = { showBatteryDialog = false },
            onSave = { v, ah, avgWh, tariff, chemistry, ratedCycles, initCycles, chargerWatt ->
                showBatteryDialog = false
                AppPreferences.setBatterySpec(v, ah)
                AppPreferences.setAvgWhPerKm(avgWh)
                AppPreferences.setElectricityTariffIdr(tariff)
                activeBike?.let { bike ->
                    scope.launch(Dispatchers.IO) {
                        val fresh = bikeDao.getBikeByIdOnce(bike.id) ?: bike
                        bikeDao.updateBike(
                            fresh.copy(
                                batteryVoltage = v,
                                batteryAh = ah,
                                avgWhPerKm = avgWh,
                                batteryChemistry = chemistry,
                                ratedCycles = ratedCycles,
                                initialBatteryCycles = initCycles,
                                chargerWattage = chargerWatt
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
                            if (remaining.isNotEmpty() && AppPreferences.settings.value.activeBikeId == target.id) {
                                AppPreferences.setActiveBikeId(remaining.first().id)
                            }
                            EvSpeedWidgetProvider.requestUpdate(context)
                        }
                    }
                ) {
                    Text(strings.deleteAction, color = palette.dangerText)
                }
            },
            dismissButton = {
                TextButton(onClick = { bikeToDelete = null }) {
                    Text(strings.cancelAction)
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
    onPickDate: () -> Unit,
    onClearDate: () -> Unit
) {
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    val status = DocumentReminderEvaluator.evaluateExpiry(docType, expiryMillis)

    val statusColor = when (status?.urgency) {
        DocUrgency.EXPIRED -> palette.dangerText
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
        horizontalArrangement = Arrangement.spacedBy(4.dp),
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
        if (expiryMillis != null && expiryMillis > 0L) {
            IconButton(
                onClick = onClearDate,
                modifier = Modifier.size(44.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = strings.clearAction,
                    tint = palette.textSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        TextButton(
            onClick = onPickDate,
            modifier = Modifier.heightIn(min = 44.dp)
        ) {
            Text(strings.changeAction, color = palette.accentText)
        }
    }
}

private fun openDatePicker(
    context: Context,
    currentMillis: Long?,
    isDark: Boolean,
    onDateSelected: (Long) -> Unit
) {
    val cal = Calendar.getInstance()
    if (currentMillis != null && currentMillis > 0L) {
        cal.timeInMillis = currentMillis
    }
    val themeRes = if (isDark) {
        android.R.style.Theme_DeviceDefault_Dialog_Alert
    } else {
        android.R.style.Theme_DeviceDefault_Light_Dialog_Alert
    }
    DatePickerDialog(
        context,
        themeRes,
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

private fun formatDecimalInput(value: Double): String = Formatters.formatDecimalInput(value)

@Composable
private fun BatteryConfigDialog(
    initialVoltage: Double,
    initialAh: Double,
    initialAvgWhPerKm: Double,
    initialTariff: Int,
    initialChemistry: String = BikeEntity.BATTERY_CHEM_NMC,
    initialRatedCycles: Int = BikeEntity.DEFAULT_NMC_RATED_CYCLES,
    initialCycles: Double = 0.0,
    initialChargerWattage: Int = 0,
    onDismiss: () -> Unit,
    onSave: (
        voltage: Double,
        ah: Double,
        avgWhPerKm: Double,
        tariff: Int,
        chemistry: String,
        ratedCycles: Int,
        initialCycles: Double,
        chargerWattage: Int
    ) -> Unit
) {
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    val settings by AppPreferences.settings.collectAsStateWithLifecycle()
    val batteryDialogKey = "${initialVoltage}_${initialAh}_${initialAvgWhPerKm}_${initialTariff}_${initialChemistry}_${initialRatedCycles}_${initialCycles}_${initialChargerWattage}"
    var voltInput by remember(batteryDialogKey) { mutableStateOf(formatDecimalInput(initialVoltage)) }
    var ahInput by remember(batteryDialogKey) { mutableStateOf(formatDecimalInput(initialAh)) }
    var whPerKmInput by remember(batteryDialogKey) { mutableStateOf(formatDecimalInput(initialAvgWhPerKm)) }
    var tariffInput by remember(batteryDialogKey) { mutableStateOf(initialTariff.toString()) }
    var chemistry by remember(batteryDialogKey) { mutableStateOf(initialChemistry) }
    var ratedCyclesInput by remember(batteryDialogKey) { mutableStateOf(initialRatedCycles.toString()) }
    var initialCyclesInput by remember(batteryDialogKey) {
        mutableStateOf(if (initialCycles > 0.0) formatDecimalInput(initialCycles) else "")
    }
    var chargerWattInput by remember(batteryDialogKey) {
        mutableStateOf(if (initialChargerWattage > 0) initialChargerWattage.toString() else "")
    }

    val parsedV = Formatters.parseFlexibleDouble(voltInput)
    val parsedAh = Formatters.parseFlexibleDouble(ahInput)
    val parsedWhKm = Formatters.parseFlexibleDouble(whPerKmInput)
    val parsedTariff = tariffInput.toIntOrNull()
    val parsedRatedCycles = ratedCyclesInput.toIntOrNull()
    val parsedInitCycles = if (initialCyclesInput.isBlank()) 0.0 else Formatters.parseFlexibleDouble(initialCyclesInput)
    val parsedChargerWatt = if (chargerWattInput.isBlank()) 0 else chargerWattInput.toIntOrNull()

    val voltError = parsedV == null || parsedV !in 12.0..200.0
    val ahError = parsedAh == null || parsedAh !in 1.0..500.0
    val whKmError = parsedWhKm == null || parsedWhKm !in 5.0..120.0
    val tariffError = tariffInput.isNotBlank() && (parsedTariff == null || parsedTariff < 0)
    val ratedCyclesError = parsedRatedCycles == null || parsedRatedCycles !in 100..10_000
    val initCyclesError = initialCyclesInput.isNotBlank() && (parsedInitCycles == null || parsedInitCycles < 0.0 || parsedInitCycles > 20_000.0)
    val chargerWattError = chargerWattInput.isNotBlank() && (parsedChargerWatt == null || parsedChargerWatt !in 50..22_000)
    val canSave = !voltError && !ahError && !whKmError && !tariffError && !ratedCyclesError && !initCyclesError && !chargerWattError
    val previewWh = if (!voltError && !ahError) {
        EvRangeMath.capacityWh(parsedV!!, parsedAh!!).roundToInt()
    } else null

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
                        isError = voltError,
                        supportingText = if (voltError) ({ Text("12–200 V") }) else null,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = ahInput,
                        onValueChange = { ahInput = it },
                        label = { Text(strings.batteryAhLabel) },
                        isError = ahError,
                        supportingText = if (ahError) ({ Text("1–500 Ah") }) else null,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = whPerKmInput,
                    onValueChange = { whPerKmInput = it },
                    label = { Text(strings.avgWhPerKmLabel) },
                    isError = whKmError,
                    supportingText = if (whKmError) ({ Text("5–120 Wh/km") }) else null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = tariffInput,
                    onValueChange = { tariffInput = it.filter { ch -> ch.isDigit() }.take(7) },
                    label = { Text(strings.tariffShortLabel) },
                    isError = tariffError,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth()
                )
                val previewLabel = if (previewWh != null) {
                    "${strings.totalPrefix} = $previewWh Wh (${Formatters.formatDecimal(previewWh / 1000.0, 2, settings.language)} kWh)"
                } else {
                    "${strings.totalPrefix} = —"
                }
                Text(
                    text = previewLabel,
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = palette.accentText
                )

                HorizontalDivider(color = palette.border, thickness = 1.dp, modifier = Modifier.padding(vertical = 2.dp))

                Text(
                    text = strings.batteryChemistryLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        BikeEntity.BATTERY_CHEM_NMC to "NMC",
                        BikeEntity.BATTERY_CHEM_LFP to "LFP",
                        BikeEntity.BATTERY_CHEM_CUSTOM to strings.chemCustomLabel
                    ).forEach { (code, label) ->
                        val selected = chemistry == code
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = if (selected) palette.accent else palette.background,
                            border = BorderStroke(1.dp, if (selected) palette.accent else palette.border),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .clickable {
                                    chemistry = code
                                    if (code == BikeEntity.BATTERY_CHEM_NMC) {
                                        ratedCyclesInput = BikeEntity.DEFAULT_NMC_RATED_CYCLES.toString()
                                    } else if (code == BikeEntity.BATTERY_CHEM_LFP) {
                                        ratedCyclesInput = BikeEntity.DEFAULT_LFP_RATED_CYCLES.toString()
                                    }
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) palette.onAccent else palette.textPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = ratedCyclesInput,
                        onValueChange = {
                            ratedCyclesInput = it.filter { ch -> ch.isDigit() }.take(5)
                            if (chemistry != BikeEntity.BATTERY_CHEM_CUSTOM) {
                                chemistry = BikeEntity.BATTERY_CHEM_CUSTOM
                            }
                        },
                        label = { Text(strings.ratedCyclesLabel) },
                        isError = ratedCyclesError,
                        supportingText = if (ratedCyclesError) ({ Text("100–10000") }) else null,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = initialCyclesInput,
                        onValueChange = { initialCyclesInput = it },
                        label = { Text(strings.initialCyclesLabel) },
                        isError = initCyclesError,
                        supportingText = if (initCyclesError) ({ Text("0–20000") }) else null,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = chargerWattInput,
                    onValueChange = { chargerWattInput = it.filter { ch -> ch.isDigit() }.take(5) },
                    label = { Text(strings.chargerWattageLabel) },
                    isError = chargerWattError,
                    supportingText = if (chargerWattError) ({ Text("50–22000 W") }) else null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = canSave,
                onClick = {
                    val tariff = if (tariffInput.isBlank()) 0 else parsedTariff!!.coerceAtLeast(0)
                    onSave(
                        parsedV!!,
                        parsedAh!!,
                        parsedWhKm!!,
                        tariff,
                        chemistry,
                        parsedRatedCycles!!,
                        parsedInitCycles ?: 0.0,
                        parsedChargerWatt ?: 0
                    )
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
    var odoInput by remember { mutableStateOf(formatDecimalInput(initialBaseOdoKm)) }

    val parsedV = Formatters.parseFlexibleDouble(voltInput)
    val parsedAh = Formatters.parseFlexibleDouble(ahInput)
    val parsedWh = Formatters.parseFlexibleDouble(whPerKmInput)
    val parsedOdo = Formatters.parseFlexibleDouble(odoInput)
    val vErr = parsedV == null || parsedV !in 12.0..200.0
    val ahErr = parsedAh == null || parsedAh !in 1.0..500.0
    val whErr = parsedWh == null || parsedWh !in 5.0..120.0
    val odoErr = odoInput.isNotBlank() && parsedOdo == null
    val canSave = name.trim().isNotEmpty() && !vErr && !ahErr && !whErr && !odoErr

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
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = plate,
                    onValueChange = { plate = it },
                    label = { Text(strings.bikePlateLabel) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = voltInput,
                        onValueChange = { voltInput = it },
                        label = { Text(strings.batteryVoltageLabel) },
                        isError = vErr,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = ahInput,
                        onValueChange = { ahInput = it },
                        label = { Text(strings.batteryAhLabel) },
                        isError = ahErr,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = whPerKmInput,
                        onValueChange = { whPerKmInput = it },
                        label = { Text(strings.avgWhPerKmLabel) },
                        isError = whErr,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = odoInput,
                        onValueChange = { odoInput = it },
                        label = { Text(strings.baseOdoField) },
                        isError = odoErr,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = canSave,
                onClick = {
                    onSave(name.trim(), plate.trim(), parsedV!!, parsedAh!!, parsedWh!!, parsedOdo ?: 0.0)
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

    val pParsed = Formatters.parseFlexibleDouble(panelInput)?.toFloat()
    val gParsed = Formatters.parseFlexibleDouble(gpsInput)?.toFloat()
    val bothPositive = (pParsed ?: 0f) > 0f && (gParsed ?: 0f) > 0f
    val hasPartialOrInvalid = (panelInput.isNotBlank() || gpsInput.isNotBlank()) && !bothPositive
    val devPct = if (bothPositive) EvRangeMath.calculateSpeedoDeviationPct(pParsed!!, gParsed!!) else null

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
                    isError = panelInput.isNotBlank() && (pParsed == null || pParsed <= 0f),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = gpsInput,
                    onValueChange = { gpsInput = it },
                    label = { Text(strings.calibrationGpsField) },
                    isError = gpsInput.isNotBlank() && (gParsed == null || gParsed <= 0f),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth()
                )
                if (devPct != null) {
                    val sign = if (devPct >= 0f) "+" else ""
                    Text(
                        text = "${strings.deviationPrefix} $sign${String.format(Locale.US, "%.1f", devPct)}%",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = palette.accentText
                    )
                } else if (hasPartialOrInvalid) {
                    Text(
                        text = strings.invalidNumberError,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.dangerText
                    )
                }
                if (initialPanelKmh > 0f || initialGpsKmh > 0f) {
                    OutlinedButton(
                        onClick = { onSave(0f, 0f) },
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
                    ) {
                        Text(strings.resetAction, color = palette.dangerText)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = bothPositive,
                onClick = { onSave(pParsed!!, gParsed!!) }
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
