package com.evspeed.app.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.evspeed.app.BuildConfig
import com.evspeed.app.backup.BackupManager
import com.evspeed.app.backup.BackupPayload
import com.evspeed.app.data.AppDatabase
import com.evspeed.app.data.AppLanguage
import com.evspeed.app.data.AppPreferences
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
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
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
    val tripDao = remember(context) { AppDatabase.getInstance(context).tripDao() }
    val gpsMetersNullable by tripDao.observeTotalDistanceMeters().collectAsStateWithLifecycle(initialValue = 0.0)
    val scope = rememberCoroutineScope()

    val gpsKm = (gpsMetersNullable ?: 0.0) / 1000.0
    val totalOdoKm = settings.baseOdometerKm + gpsKm

    var showBaseOdoDialog by remember { mutableStateOf(false) }
    var showBatteryDialog by remember { mutableStateOf(false) }
    var showCalibrationDialog by remember { mutableStateOf(false) }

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
                    "Backup saved (${summary.tripCount} trips, ${summary.serviceItemCount} items, ${summary.serviceLogCount} logs, ${summary.chargingLogCount} charges)."
                } else {
                    "Backup tersimpan (${summary.tripCount} trip, ${summary.serviceItemCount} komponen, ${summary.serviceLogCount} servis, ${summary.chargingLogCount} cas)."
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
            text = strings.settingsTitle,
            style = MaterialTheme.typography.titleLarge,
            color = palette.textPrimary
        )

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

        // Section 3: Battery Pack, Calibration & Odometer
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = palette.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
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
                        val capWh = settings.batteryCapacityWh.roundToInt()
                        Text(
                            text = "${settings.batteryVoltage.roundToInt()}V ${settings.batteryAh.roundToInt()}Ah ($capWh Wh) · ${Formatters.formatRupiah(settings.electricityTariffIdr.toLong())}/kWh",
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
                        val devPct = EvRangeMath.calculateSpeedoDeviationPct(
                            settings.speedoRefPanelKmh,
                            settings.speedoRefGpsKmh
                        )
                        val calText = if (devPct != null) {
                            val sign = if (devPct >= 0f) "+" else ""
                            "Panel ${settings.speedoRefPanelKmh.roundToInt()} vs GPS ${settings.speedoRefGpsKmh.roundToInt()} ($sign${devPct.roundToInt()}%)"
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
                            text = "${Formatters.formatOdometerKm(totalOdoKm)} km (${Formatters.formatOdometerKm(settings.baseOdometerKm)} + GPS ${Formatters.formatOdometerKm(gpsKm)} km)",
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

        // Section 4: Backup & Restore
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

        // Section 5: catat-sehat style 3-row Updater & Changelog Card
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = palette.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                // Row 1: Check for App Updates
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

                // Row 2: Release Notes (Offline Changelog)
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

                // Row 3: Automatic Update Notifications toggle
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

        // Clean Footer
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
            currentBaseKm = settings.baseOdometerKm,
            onDismiss = { showBaseOdoDialog = false },
            onSave = { newBaseKm ->
                AppPreferences.setBaseOdometerKm(newBaseKm)
                showBaseOdoDialog = false
            }
        )
    }

    if (showBatteryDialog) {
        BatteryConfigDialog(
            initialVoltage = settings.batteryVoltage,
            initialAh = settings.batteryAh,
            initialTariff = settings.electricityTariffIdr,
            onDismiss = { showBatteryDialog = false },
            onSave = { v, ah, tariff ->
                AppPreferences.setBatterySpec(v, ah)
                AppPreferences.setElectricityTariffIdr(tariff)
                showBatteryDialog = false
            }
        )
    }

    if (showCalibrationDialog) {
        SpeedoCalibrationDialog(
            initialPanelKmh = settings.speedoRefPanelKmh,
            initialGpsKmh = settings.speedoRefGpsKmh,
            onDismiss = { showCalibrationDialog = false },
            onSave = { panelKmh, gpsKmh ->
                AppPreferences.setSpeedoCalibration(panelKmh, gpsKmh)
                showCalibrationDialog = false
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
                    "Backup from ${Formatters.formatDateTime(payload.exportedAtMillis)} contains ${payload.trips.size} trips, ${payload.serviceItems.size} service items, ${payload.serviceLogs.size} logs, and ${payload.chargingLogs.size} charges. Current data will be replaced."
                } else {
                    "Backup dari ${Formatters.formatDateTime(payload.exportedAtMillis)} berisi ${payload.trips.size} trip, ${payload.serviceItems.size} komponen servis, ${payload.serviceLogs.size} riwayat servis, dan ${payload.chargingLogs.size} catatan cas. Data saat ini akan diganti dengan isi backup ini."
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
                                    "Restore completed (${summary.tripCount} trips, ${summary.serviceItemCount} items, ${summary.serviceLogCount} logs, ${summary.chargingLogCount} charges)."
                                } else {
                                    "Restore berhasil (${summary.tripCount} trip, ${summary.serviceItemCount} komponen, ${summary.serviceLogCount} servis, ${summary.chargingLogCount} cas)."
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
private fun BatteryConfigDialog(
    initialVoltage: Double,
    initialAh: Double,
    initialTariff: Int,
    onDismiss: () -> Unit,
    onSave: (voltage: Double, ah: Double, tariff: Int) -> Unit
) {
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    var voltInput by remember { mutableStateOf(initialVoltage.roundToInt().toString()) }
    var ahInput by remember { mutableStateOf(initialAh.roundToInt().toString()) }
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
                    val v = voltInput.replace(',', '.').toDoubleOrNull() ?: initialVoltage
                    val ah = ahInput.replace(',', '.').toDoubleOrNull() ?: initialAh
                    val tariff = tariffInput.toIntOrNull() ?: initialTariff
                    onSave(v, ah, tariff)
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
