package com.evspeed.app.ui.settings

import android.app.DatePickerDialog
import android.content.Context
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.room.withTransaction
import com.evspeed.app.BuildConfig
import com.evspeed.app.backup.BackupManager
import com.evspeed.app.backup.BackupPayload
import com.evspeed.app.backup.BackupReminderScheduler
import com.evspeed.app.data.AppDatabase
import com.evspeed.app.data.AppLanguage
import com.evspeed.app.data.AppPreferences
import com.evspeed.app.data.BikeEntity
import com.evspeed.app.media.AvatarStorage
import com.evspeed.app.media.LocalAvatarImage
import com.evspeed.app.navigation.NavigationNotificationListener
import com.evspeed.app.service.DocUrgency
import com.evspeed.app.service.DocumentReminderEvaluator
import com.evspeed.app.service.DocumentType
import com.evspeed.app.service.ServiceStatusCalculator
import com.evspeed.app.tracking.EvRangeMath
import com.evspeed.app.ui.Formatters
import com.evspeed.app.ui.components.ReleaseNotesView
import com.evspeed.app.ui.i18n.LocalAppStrings
import com.evspeed.app.ui.service.BaseOdometerDialog
import com.evspeed.app.ui.theme.EvTheme
import com.evspeed.app.update.DownloadOutcome
import com.evspeed.app.update.GitHubUpdateManager
import com.evspeed.app.update.UpdateCheckResult
import com.evspeed.app.update.UpdateDownloadManager
import com.evspeed.app.update.UpdateScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    onOpenChangelog: () -> Unit,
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
    val gpsMetersNullable by tripDao.observeTotalDistanceMetersByBike(activeBikeId).collectAsStateWithLifecycle(initialValue = 0.0)
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    var riderNameDraft by remember(settings.riderName) { mutableStateOf(settings.riderName) }
    var notifListenerGranted by remember { mutableStateOf(NavigationNotificationListener.isEnabled(context)) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notifListenerGranted = NavigationNotificationListener.isEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val riderPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val saved = AvatarStorage.savePickedImage(
                    context = context,
                    sourceUri = uri,
                    prefix = "rider",
                    previousPath = settings.riderPhotoPath
                )
                if (saved != null) {
                    AppPreferences.setRiderPhotoPath(saved)
                }
            }
        }
    }

    val bikePhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        val targetBike = activeBike
        if (uri != null && targetBike != null) {
            scope.launch {
                val saved = AvatarStorage.savePickedImage(
                    context = context,
                    sourceUri = uri,
                    prefix = "bike_${targetBike.id}",
                    previousPath = targetBike.photoPath
                )
                if (saved != null) {
                    withContext(Dispatchers.IO) {
                        bikeDao.updateBike(targetBike.copy(photoPath = saved))
                    }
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
    var bikeToEdit by remember { mutableStateOf<BikeEntity?>(null) }
    var bikeToDelete by remember { mutableStateOf<BikeEntity?>(null) }

    var backupStatus by remember { mutableStateOf<String?>(null) }
    var isBackupBusy by remember { mutableStateOf(false) }
    var pendingRestorePayload by remember { mutableStateOf<BackupPayload?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        isBackupBusy = true
        backupStatus = strings.preparingBackup
        scope.launch {
            try {
                val summary = BackupManager.exportToUri(context, uri)
                backupStatus = if (settings.language == AppLanguage.EN) {
                    "Backup saved (${summary.bikeCount} bikes, ${summary.tripCount} trips, ${summary.serviceItemCount} items, ${summary.chargingLogCount} charges)."
                } else {
                    "Backup tersimpan (${summary.bikeCount} motor, ${summary.tripCount} trip, ${summary.serviceItemCount} servis, ${summary.chargingLogCount} cas)."
                }
            } catch (e: Exception) {
                backupStatus = "Error: ${e.message ?: "export failed"}"
            } finally {
                isBackupBusy = false
            }
        }
    }

    val restorePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        isBackupBusy = true
        backupStatus = strings.readingBackup
        scope.launch {
            try {
                val payload = BackupManager.parseFromUri(context, uri)
                pendingRestorePayload = payload
                backupStatus = null
            } catch (e: Exception) {
                backupStatus = "Error: ${e.message ?: "invalid file"}"
            } finally {
                isBackupBusy = false
            }
        }
    }

    // Updater dialog state
    var showUpdateDialog by remember { mutableStateOf(false) }
    var isCheckingUpdate by remember { mutableStateOf(false) }
    var updateResult by remember { mutableStateOf<UpdateCheckResult?>(null) }
    var isDownloadingApk by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableIntStateOf(0) }
    var updateActionMessage by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = strings.navSettings,
            style = MaterialTheme.typography.titleLarge,
            color = palette.textPrimary
        )

        // Section 0: Rider & Motorcycle Profile with Photo (Catat Sehat Pattern)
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
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        OutlinedTextField(
                            value = riderNameDraft,
                            onValueChange = { riderNameDraft = it },
                            label = { Text(strings.riderNameLabel) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { riderPhotoLauncher.launch("image/*") },
                                shape = RoundedCornerShape(4.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(34.dp)
                            ) {
                                Text(strings.pickPhotoAction, style = MaterialTheme.typography.labelMedium, color = palette.accent)
                            }
                            if (!settings.riderPhotoPath.isNullOrBlank()) {
                                TextButton(
                                    onClick = {
                                        AvatarStorage.deletePhoto(settings.riderPhotoPath)
                                        AppPreferences.setRiderPhotoPath(null)
                                    },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                    modifier = Modifier.height(34.dp)
                                ) {
                                    Text(strings.removePhotoAction, style = MaterialTheme.typography.labelMedium, color = palette.danger)
                                }
                            }
                            if (riderNameDraft.trim().isNotEmpty() && riderNameDraft.trim() != settings.riderName) {
                                TextButton(
                                    onClick = { AppPreferences.setRiderName(riderNameDraft) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    modifier = Modifier.height(34.dp)
                                ) {
                                    Text(strings.saveAction, style = MaterialTheme.typography.labelMedium, color = palette.accent)
                                }
                            }
                        }
                    }
                }

                if (activeBike != null) {
                    HorizontalDivider(color = palette.border, thickness = 1.dp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LocalAvatarImage(
                            photoPath = activeBike.photoPath,
                            fallbackText = activeBike.name,
                            size = 46.dp,
                            backgroundColor = palette.background,
                            textColor = palette.textPrimary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeBike.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary
                            )
                            Text(
                                text = strings.bikePhotoHint,
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textSecondary
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            OutlinedButton(
                                onClick = { bikePhotoLauncher.launch("image/*") },
                                shape = RoundedCornerShape(4.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(34.dp)
                            ) {
                                Text(strings.pickPhotoAction, style = MaterialTheme.typography.labelMedium, color = palette.accent)
                            }
                            if (!activeBike.photoPath.isNullOrBlank()) {
                                IconButton(
                                    onClick = {
                                        AvatarStorage.deletePhoto(activeBike.photoPath)
                                        scope.launch(Dispatchers.IO) {
                                            bikeDao.updateBike(activeBike.copy(photoPath = null))
                                        }
                                    },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = strings.removePhotoAction,
                                        tint = palette.danger,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Section 1: Theme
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
                    text = strings.appearanceTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary
                )
                Text(
                    text = strings.appearanceBody,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OptionButton(
                        label = strings.themeNightLabel,
                        selected = settings.isDarkTheme,
                        onClick = { AppPreferences.setDarkTheme(true) },
                        modifier = Modifier.weight(1f)
                    )
                    OptionButton(
                        label = strings.themeDayLabel,
                        selected = !settings.isDarkTheme,
                        onClick = { AppPreferences.setDarkTheme(false) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Section 2: Language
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
                    text = strings.languageTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary
                )
                Text(
                    text = strings.languageBody,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OptionButton(
                        label = "Bahasa Indonesia",
                        selected = settings.language == AppLanguage.ID,
                        onClick = { AppPreferences.setLanguage(AppLanguage.ID) },
                        modifier = Modifier.weight(1f)
                    )
                    OptionButton(
                        label = "English",
                        selected = settings.language == AppLanguage.EN,
                        onClick = { AppPreferences.setLanguage(AppLanguage.EN) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Section 3: Multi-Motor Garage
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
                            .clickable { AppPreferences.setActiveBikeId(bike.id) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LocalAvatarImage(
                                photoPath = bike.photoPath,
                                fallbackText = bike.name,
                                size = 38.dp,
                                backgroundColor = palette.surface,
                                textColor = palette.textPrimary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = bike.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = palette.textPrimary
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
                                    onClick = { bikeToEdit = bike },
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

        // Section 4: Traffic-Light Auto-Pause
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.autoPauseTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary
                        )
                        Text(
                            text = strings.autoPauseBody,
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textSecondary
                        )
                    }
                    Switch(
                        checked = settings.autoPauseEnabled,
                        onCheckedChange = { enabled ->
                            AppPreferences.setAutoPause(enabled, settings.autoPauseThresholdSec)
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = palette.onAccent,
                            checkedTrackColor = palette.accent
                        )
                    )
                }

                if (settings.autoPauseEnabled) {
                    Text(
                        text = strings.autoPauseThresholdLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(5, 10, 15, 30).forEach { sec ->
                            val selected = settings.autoPauseThresholdSec == sec
                            Button(
                                onClick = { AppPreferences.setAutoPause(true, sec) },
                                shape = RoundedCornerShape(4.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (selected) palette.accent else palette.background,
                                    contentColor = if (selected) palette.onAccent else palette.textPrimary
                                ),
                                elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                                contentPadding = PaddingValues(vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                            ) {
                                Text(
                                    text = "${sec}s",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    color = if (selected) palette.onAccent else palette.textPrimary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Section 4B: Google Maps HUD, Alerts & Smart Cockpit v1.0.0
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = palette.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.gmapsHudTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary
                        )
                        Text(
                            text = strings.gmapsHudBody,
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textSecondary
                        )
                    }
                    Switch(
                        checked = settings.gmapsHudEnabled,
                        onCheckedChange = { AppPreferences.setGmapsHudEnabled(it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = palette.onAccent,
                            checkedTrackColor = palette.accent
                        )
                    )
                }

                if (settings.gmapsHudEnabled) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (notifListenerGranted) strings.gmapsPermissionGranted else strings.gmapsPermissionMissing,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (notifListenerGranted) palette.accent else palette.warning
                        )
                        OutlinedButton(
                            onClick = { NavigationNotificationListener.openSettings(context) },
                            shape = RoundedCornerShape(4.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Text(strings.grantNotificationAccess, style = MaterialTheme.typography.labelMedium, color = palette.accent)
                        }
                    }
                }

                HorizontalDivider(color = palette.border, thickness = 1.dp)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.autoCalibrateTitle, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                        Text(strings.autoCalibrateBody, style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                    }
                    Switch(
                        checked = settings.autoCalibrateWhKm,
                        onCheckedChange = { AppPreferences.setAutoCalibrateWhKm(it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = palette.onAccent,
                            checkedTrackColor = palette.accent
                        )
                    )
                }

                HorizontalDivider(color = palette.border, thickness = 1.dp)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.smartScreenTitle, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                        Text(strings.smartScreenBody, style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                    }
                    Switch(
                        checked = settings.smartKeepScreenOn,
                        onCheckedChange = { AppPreferences.setSmartKeepScreenOn(it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = palette.onAccent,
                            checkedTrackColor = palette.accent
                        )
                    )
                }

                HorizontalDivider(color = palette.border, thickness = 1.dp)

                Text(strings.speedLimitLabel, style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(0, 60, 70, 80, 90).forEach { limit ->
                        val selected = settings.speedLimitKmh == limit
                        Button(
                            onClick = { AppPreferences.setSpeedLimitKmh(limit) },
                            shape = RoundedCornerShape(4.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (selected) palette.accent else palette.background,
                                contentColor = if (selected) palette.onAccent else palette.textPrimary
                            ),
                            elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                            contentPadding = PaddingValues(vertical = 4.dp),
                            modifier = Modifier.weight(1f).height(36.dp)
                        ) {
                            Text(
                                text = if (limit == 0) strings.alertOffLabel else "$limit",
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = if (selected) palette.onAccent else palette.textPrimary
                            )
                        }
                    }
                }

                Text(strings.lowBatteryAlertLabel, style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(0, 15, 20, 25).forEach { pct ->
                        val selected = settings.lowBatteryAlertPct == pct
                        Button(
                            onClick = { AppPreferences.setLowBatteryAlertPct(pct) },
                            shape = RoundedCornerShape(4.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (selected) palette.accent else palette.background,
                                contentColor = if (selected) palette.onAccent else palette.textPrimary
                            ),
                            elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                            contentPadding = PaddingValues(vertical = 4.dp),
                            modifier = Modifier.weight(1f).height(36.dp)
                        ) {
                            Text(
                                text = if (pct == 0) strings.alertOffLabel else "$pct%",
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = if (selected) palette.onAccent else palette.textPrimary
                            )
                        }
                    }
                }

                HorizontalDivider(color = palette.border, thickness = 1.dp)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.backupReminderTitle, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                        Text(strings.backupReminderBody, style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                    }
                    Switch(
                        checked = settings.backupReminderEnabled,
                        onCheckedChange = { enabled ->
                            AppPreferences.setBackupReminderEnabled(enabled)
                            BackupReminderScheduler.sync(context, enabled)
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = palette.onAccent,
                            checkedTrackColor = palette.accent
                        )
                    )
                }

                OutlinedButton(
                    onClick = { AppPreferences.setOnboardingCompleted(false) },
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier.fillMaxWidth().height(40.dp)
                ) {
                    Text(strings.reopenOnboardingCta, style = MaterialTheme.typography.labelMedium, color = palette.textPrimary)
                }
            }
        }

        // Section 5: Documents & Tax (active bike)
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
                    HorizontalDivider(color = palette.border, thickness = 1.dp, modifier = Modifier.padding(vertical = 8.dp))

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
                    HorizontalDivider(color = palette.border, thickness = 1.dp, modifier = Modifier.padding(vertical = 8.dp))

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

        // Section 6: Battery Pack, Calibration & Odometer (active bike)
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
                            text = "${Formatters.formatOdometerKm(totalOdoKm)} km (${Formatters.formatOdometerKm(baseOdoKm)} + GPS ${Formatters.formatOdometerKm(gpsKm)} km)",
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

        // Section 7: Backup & Restore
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
                    text = strings.backupRestoreTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary
                )
                Text(
                    text = strings.backupRestoreBody,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val dateStamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                            exportLauncher.launch("evspeed-backup-$dateStamp.json")
                        },
                        enabled = !isBackupBusy,
                        shape = RoundedCornerShape(4.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text(strings.exportJsonCta, color = palette.onAccent)
                    }
                    OutlinedButton(
                        onClick = {
                            restorePickerLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        enabled = !isBackupBusy,
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text(strings.restoreJsonCta, color = palette.textPrimary)
                    }
                }

                if (backupStatus != null) {
                    Text(
                        text = backupStatus.orEmpty(),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textPrimary
                    )
                }
            }
        }

        // Section 8: Updater & Changelog Card
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = palette.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            showUpdateDialog = true
                            isCheckingUpdate = true
                            updateResult = null
                            updateActionMessage = null
                            scope.launch {
                                updateResult = GitHubUpdateManager.checkLatestRelease(
                                    repo = settings.githubRepo,
                                    currentVersion = BuildConfig.VERSION_NAME
                                )
                                isCheckingUpdate = false
                            }
                        }
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(palette.background),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.SystemUpdate,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.checkUpdatesRowTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "${strings.checkUpdatesRowSubtitlePrefix} · ${settings.githubRepo}",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textSecondary
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(palette.background)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "v${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = palette.accent
                        )
                    }
                }

                HorizontalDivider(color = palette.border, thickness = 1.dp)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenChangelog)
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(palette.background),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Description,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.changelogRowTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary
                        )
                        Text(
                            text = strings.changelogRowSubtitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textSecondary
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = palette.textSecondary
                    )
                }

                HorizontalDivider(color = palette.border, thickness = 1.dp)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(palette.background),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Notifications,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.autoUpdateNotifyTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary
                        )
                        Text(
                            text = strings.autoUpdateNotifyBody,
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textSecondary
                        )
                    }
                    Switch(
                        checked = settings.autoUpdateNotifyEnabled,
                        onCheckedChange = { enabled ->
                            AppPreferences.setAutoUpdateNotifyEnabled(enabled)
                            UpdateScheduler.sync(context, enabled)
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = palette.onAccent,
                            checkedTrackColor = palette.accent
                        )
                    )
                }
            }
        }

        Text(
            text = "EV Speed v${BuildConfig.VERSION_NAME} · ${strings.settingsFooterSuffix}",
            style = MaterialTheme.typography.labelMedium,
            color = palette.textSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
        )
    }

    if (showBaseOdoDialog) {
        BaseOdometerDialog(
            currentBaseKm = baseOdoKm,
            onDismiss = { showBaseOdoDialog = false },
            onSave = { newBaseKm ->
                showBaseOdoDialog = false
                if (activeBikeId == 1L) AppPreferences.setBaseOdometerKm(newBaseKm)
                activeBike?.let { bike ->
                    scope.launch(Dispatchers.IO) {
                        bikeDao.updateBike(bike.copy(baseOdometerKm = newBaseKm))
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
                if (activeBikeId == 1L) {
                    AppPreferences.setBatterySpec(v, ah)
                    AppPreferences.setAvgWhPerKm(avgWh)
                }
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
                if (activeBikeId == 1L) {
                    AppPreferences.setSpeedoCalibration(panelKmh, gpsKmh)
                }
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

    bikeToEdit?.let { editing ->
        BikeEditorDialog(
            title = strings.editBikeTitle,
            initialName = editing.name,
            initialPlate = editing.plateNumber,
            initialVoltage = editing.batteryVoltage,
            initialAh = editing.batteryAh,
            initialAvgWhPerKm = editing.avgWhPerKm,
            initialBaseOdoKm = editing.baseOdometerKm,
            onDismiss = { bikeToEdit = null },
            onSave = { name, plate, volt, ah, whPerKm, odo ->
                bikeToEdit = null
                scope.launch(Dispatchers.IO) {
                    bikeDao.updateBike(
                        editing.copy(
                            name = name,
                            plateNumber = plate,
                            batteryVoltage = volt,
                            batteryAh = ah,
                            avgWhPerKm = whPerKm,
                            baseOdometerKm = odo
                        )
                    )
                }
            }
        )
    }

    bikeToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { bikeToDelete = null },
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
                            val remaining = bikeDao.getAllBikesOnce()
                            if (remaining.isNotEmpty() && settings.activeBikeId == target.id) {
                                AppPreferences.setActiveBikeId(remaining.first().id)
                            }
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

    if (showUpdateDialog) {
        AlertDialog(
            onDismissRequest = {
                if (!isDownloadingApk) showUpdateDialog = false
            },
            containerColor = palette.surface,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            title = { Text(strings.checkUpdatesRowTitle) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isCheckingUpdate) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = palette.accent,
                                strokeWidth = 2.dp
                            )
                            Text(strings.checkingGithub, style = MaterialTheme.typography.bodyMedium)
                        }
                    } else {
                        when (val result = updateResult) {
                            is UpdateCheckResult.UpToDate -> {
                                Text(
                                    text = "${strings.appUpToDatePrefix} (v${result.currentVersion}).",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.success
                                )
                            }
                            is UpdateCheckResult.NoReleaseYet -> {
                                Text(
                                    text = "${strings.noReleaseYetPrefix} ${result.repo}.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textSecondary
                                )
                            }
                            is UpdateCheckResult.Error -> {
                                Text(
                                    text = result.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.danger
                                )
                            }
                            is UpdateCheckResult.UpdateAvailable -> {
                                Text(
                                    text = "${strings.newVersionAvailablePrefix} ${result.releaseName} (${result.tagName})",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.accent
                                )
                                ReleaseNotesView(markdown = result.changelog)

                                if (isDownloadingApk) {
                                    LinearProgressIndicator(
                                        progress = { downloadProgress / 100f },
                                        color = palette.accent,
                                        trackColor = palette.background,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Text(
                                        text = "${strings.downloadingBgHint} $downloadProgress%",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        color = palette.textSecondary
                                    )
                                }
                            }
                            null -> Unit
                        }
                    }

                    if (updateActionMessage != null) {
                        Text(
                            text = updateActionMessage.orEmpty(),
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.warning
                        )
                    }
                }
            },
            confirmButton = {
                val avail = updateResult as? UpdateCheckResult.UpdateAvailable
                if (avail != null && !isCheckingUpdate && !isDownloadingApk) {
                    TextButton(
                        onClick = {
                            isDownloadingApk = true
                            downloadProgress = 0
                            updateActionMessage = null
                            scope.launch {
                                try {
                                    val (dlId, targetFile) = UpdateDownloadManager.enqueueAndTrack(
                                        context = context,
                                        apkUrl = avail.apkUrl,
                                        tagName = avail.tagName
                                    )
                                    when (val outcome = UpdateDownloadManager.awaitCompletion(
                                        context = context,
                                        downloadId = dlId,
                                        targetFile = targetFile,
                                        onProgress = { pct -> downloadProgress = pct }
                                    )) {
                                        is DownloadOutcome.Ready -> {
                                            val launched = UpdateDownloadManager.launchApkInstaller(
                                                context,
                                                outcome.apkFile
                                            )
                                            if (!launched) {
                                                updateActionMessage = strings.unknownSourcesHint
                                            }
                                        }
                                        is DownloadOutcome.Failed -> {
                                            updateActionMessage = outcome.reason
                                        }
                                    }
                                } catch (e: Exception) {
                                    updateActionMessage = "Error: ${e.message ?: "download failed"}"
                                } finally {
                                    isDownloadingApk = false
                                }
                            }
                        }
                    ) {
                        Text(strings.downloadAndInstallCta, color = palette.accent)
                    }
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isDownloadingApk,
                    onClick = { showUpdateDialog = false }
                ) {
                    Text(strings.closeAction, color = palette.textPrimary)
                }
            }
        )
    }

    pendingRestorePayload?.let { payload ->
        AlertDialog(
            onDismissRequest = { pendingRestorePayload = null },
            containerColor = palette.surface,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            title = { Text(strings.restoreDialogTitle) },
            text = {
                val msg = if (settings.language == AppLanguage.EN) {
                    "Backup from ${Formatters.formatDateTime(payload.exportedAtMillis)} contains ${payload.bikes.size.coerceAtLeast(1)} bikes, ${payload.trips.size} trips, ${payload.serviceItems.size} service items, and ${payload.chargingLogs.size} charges. Current data will be replaced."
                } else {
                    "Backup dari ${Formatters.formatDateTime(payload.exportedAtMillis)} berisi ${payload.bikes.size.coerceAtLeast(1)} motor, ${payload.trips.size} trip, ${payload.serviceItems.size} komponen servis, dan ${payload.chargingLogs.size} catatan cas. Data saat ini akan diganti."
                }
                Text(msg)
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val toRestore = payload
                        pendingRestorePayload = null
                        isBackupBusy = true
                        scope.launch {
                            try {
                                val summary = BackupManager.restorePayload(context, toRestore)
                                backupStatus = if (settings.language == AppLanguage.EN) {
                                    "Restore completed (${summary.bikeCount} bikes, ${summary.tripCount} trips, ${summary.serviceItemCount} items, ${summary.chargingLogCount} charges)."
                                } else {
                                    "Restore berhasil (${summary.bikeCount} motor, ${summary.tripCount} trip, ${summary.serviceItemCount} servis, ${summary.chargingLogCount} cas)."
                                }
                            } catch (e: Exception) {
                                backupStatus = "Error: ${e.message ?: "restore failed"}"
                            } finally {
                                isBackupBusy = false
                            }
                        }
                    }
                ) {
                    Text(strings.restoreNowAction, color = palette.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestorePayload = null }) {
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
    var voltInput by remember { mutableStateOf(initialVoltage.roundToInt().toString()) }
    var ahInput by remember { mutableStateOf(initialAh.roundToInt().toString()) }
    var whPerKmInput by remember { mutableStateOf(initialAvgWhPerKm.roundToInt().toString()) }
    var tariffInput by remember { mutableStateOf(initialTariff.toString()) }

    val previewV = voltInput.replace(',', '.').toDoubleOrNull() ?: initialVoltage
    val previewAh = ahInput.replace(',', '.').toDoubleOrNull() ?: initialAh
    val previewWh = EvRangeMath.capacityWh(previewV, previewAh).roundToInt()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        title = { Text(strings.batteryConfigTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
    var voltInput by remember { mutableStateOf(initialVoltage.roundToInt().toString()) }
    var ahInput by remember { mutableStateOf(initialAh.roundToInt().toString()) }
    var whPerKmInput by remember { mutableStateOf(initialAvgWhPerKm.roundToInt().toString()) }
    var odoInput by remember { mutableStateOf(Formatters.formatOdometerKm(initialBaseOdoKm)) }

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
        mutableStateOf(if (initialPanelKmh > 0f) initialPanelKmh.roundToInt().toString() else "")
    }
    var gpsInput by remember {
        mutableStateOf(if (initialGpsKmh > 0f) initialGpsKmh.roundToInt().toString() else "")
    }

    val pVal = panelInput.replace(',', '.').toFloatOrNull() ?: 0f
    val gVal = gpsInput.replace(',', '.').toFloatOrNull() ?: 0f
    val devPct = EvRangeMath.calculateSpeedoDeviationPct(pVal, gVal)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        title = { Text(strings.calibrationTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                        text = "Deviasi: $sign${String.format(Locale.US, "%.1f", devPct)}%",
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

@Composable
private fun OptionButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = EvTheme.colors
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(4.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (selected) palette.accent else palette.background,
            contentColor = if (selected) palette.onAccent else palette.textPrimary
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
        modifier = modifier.height(48.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) palette.onAccent else palette.textPrimary
        )
    }
}
