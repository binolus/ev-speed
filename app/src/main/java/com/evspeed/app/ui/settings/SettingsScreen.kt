package com.evspeed.app.ui.settings

import android.content.Intent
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.evspeed.app.BuildConfig
import com.evspeed.app.backup.BackupManager
import com.evspeed.app.backup.BackupPayload
import com.evspeed.app.backup.BackupReminderScheduler
import com.evspeed.app.backup.RestoreMode
import com.evspeed.app.data.AppLanguage
import com.evspeed.app.data.AppPreferences
import com.evspeed.app.navigation.NavigationNotificationListener
import com.evspeed.app.ui.Formatters
import com.evspeed.app.ui.components.ReleaseNotesView
import com.evspeed.app.ui.i18n.LocalAppStrings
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenChangelog: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    val settings by AppPreferences.settings.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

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

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = palette.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                title = {
                    Text(
                        text = strings.settingsTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.textPrimary
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = strings.backContentDesc,
                            tint = palette.textPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = palette.background,
                    titleContentColor = palette.textPrimary
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.background)
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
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
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (notifListenerGranted) strings.gmapsPermissionGranted else strings.gmapsPermissionMissing,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (notifListenerGranted) palette.accent else palette.warning
                        )
                        OutlinedButton(
                            onClick = { NavigationNotificationListener.openSettings(context) },
                            shape = RoundedCornerShape(4.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 44.dp)
                        ) {
                            Text(
                                text = strings.grantNotificationAccess,
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.accent,
                                textAlign = TextAlign.Center,
                                maxLines = 2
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

        // Section 5: Modular Cockpit Display Toggles
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = palette.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = strings.cockpitDisplayTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary
                )
                Text(
                    text = strings.cockpitDisplayBody,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
                CockpitToggleRow(
                    label = strings.toggleBikeSpeedoLabel,
                    checked = settings.showPanelSpeedoEstimate,
                    onCheckedChange = { AppPreferences.setShowPanelSpeedoEstimate(it) }
                )
                HorizontalDivider(color = palette.border, thickness = 1.dp)
                CockpitToggleRow(
                    label = strings.toggleCockpitTripLabel,
                    checked = settings.showCockpitTrip,
                    onCheckedChange = { AppPreferences.setShowCockpitTrip(it) }
                )
                HorizontalDivider(color = palette.border, thickness = 1.dp)
                CockpitToggleRow(
                    label = strings.toggleCockpitDurationLabel,
                    checked = settings.showCockpitDuration,
                    onCheckedChange = { AppPreferences.setShowCockpitDuration(it) }
                )
                HorizontalDivider(color = palette.border, thickness = 1.dp)
                CockpitToggleRow(
                    label = strings.toggleCockpitBatteryLabel,
                    checked = settings.showCockpitBattery,
                    onCheckedChange = { AppPreferences.setShowCockpitBattery(it) }
                )
                HorizontalDivider(color = palette.border, thickness = 1.dp)
                CockpitToggleRow(
                    label = strings.toggleCockpitRangeLabel,
                    checked = settings.showCockpitRange,
                    onCheckedChange = { AppPreferences.setShowCockpitRange(it) }
                )
                HorizontalDivider(color = palette.border, thickness = 1.dp)
                CockpitToggleRow(
                    label = strings.toggleCockpitAvgEffLabel,
                    checked = settings.showCockpitAvgEfficiency,
                    onCheckedChange = { AppPreferences.setShowCockpitAvgEfficiency(it) }
                )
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

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { openExternalUrl(context, "https://github.com/binolus/ev-speed") },
                shape = RoundedCornerShape(4.dp),
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
            ) {
                Text(
                    text = strings.githubRepoLinkLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.accent,
                    maxLines = 1
                )
            }
            OutlinedButton(
                onClick = { openExternalUrl(context, "https://binolus.github.io/ev-speed/") },
                shape = RoundedCornerShape(4.dp),
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
            ) {
                Text(
                    text = strings.websiteLinkLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.accent,
                    maxLines = 1
                )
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
    }

    if (showUpdateDialog) {
        AlertDialog(
            onDismissRequest = {
                if (!isDownloadingApk) showUpdateDialog = false
            },
            shape = RoundedCornerShape(4.dp),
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
        var selectedMode by remember(payload) { mutableStateOf(RestoreMode.MERGE) }
        AlertDialog(
            onDismissRequest = { pendingRestorePayload = null },
            shape = RoundedCornerShape(4.dp),
            containerColor = palette.surface,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            title = { Text(strings.restoreDialogTitle) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val summaryLine = if (settings.language == AppLanguage.EN) {
                        "Backup from ${Formatters.formatDateTime(payload.exportedAtMillis, settings.language)} contains ${payload.bikes.size.coerceAtLeast(1)} bikes, ${payload.trips.size} trips, ${payload.serviceItems.size} service items, and ${payload.chargingLogs.size} charges."
                    } else {
                        "Backup dari ${Formatters.formatDateTime(payload.exportedAtMillis, settings.language)} berisi ${payload.bikes.size.coerceAtLeast(1)} motor, ${payload.trips.size} trip, ${payload.serviceItems.size} komponen servis, dan ${payload.chargingLogs.size} catatan cas."
                    }
                    Text(summaryLine, style = MaterialTheme.typography.bodyMedium)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OptionButton(
                            label = strings.restoreModeMergeLabel,
                            selected = selectedMode == RestoreMode.MERGE,
                            onClick = { selectedMode = RestoreMode.MERGE },
                            modifier = Modifier.weight(1f)
                        )
                        OptionButton(
                            label = strings.restoreModeReplaceLabel,
                            selected = selectedMode == RestoreMode.REPLACE,
                            onClick = { selectedMode = RestoreMode.REPLACE },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Text(
                        text = if (selectedMode == RestoreMode.MERGE) strings.restoreMergeHint else strings.restoreReplaceHint,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selectedMode == RestoreMode.REPLACE) palette.warning else palette.textSecondary
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val toRestore = payload
                        val modeToRun = selectedMode
                        pendingRestorePayload = null
                        isBackupBusy = true
                        scope.launch {
                            try {
                                val summary = BackupManager.restorePayload(context, toRestore, modeToRun)
                                backupStatus = if (modeToRun == RestoreMode.MERGE) {
                                    if (settings.language == AppLanguage.EN) {
                                        "Merged (+${summary.bikeCount} bikes, +${summary.tripCount} trips, +${summary.serviceItemCount} items, +${summary.chargingLogCount} charges; ${summary.skippedDuplicates} duplicates skipped)."
                                    } else {
                                        "Berhasil digabung (+${summary.bikeCount} motor, +${summary.tripCount} trip, +${summary.serviceItemCount} servis, +${summary.chargingLogCount} cas; ${summary.skippedDuplicates} duplikat dilewati)."
                                    }
                                } else {
                                    if (settings.language == AppLanguage.EN) {
                                        "Restore completed (${summary.bikeCount} bikes, ${summary.tripCount} trips, ${summary.serviceItemCount} items, ${summary.chargingLogCount} charges)."
                                    } else {
                                        "Restore berhasil (${summary.bikeCount} motor, ${summary.tripCount} trip, ${summary.serviceItemCount} servis, ${summary.chargingLogCount} cas)."
                                    }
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
private fun CockpitToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = EvTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textPrimary,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.onAccent,
                checkedTrackColor = palette.accent
            )
        )
    }
}

private fun openExternalUrl(context: android.content.Context, url: String) {
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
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
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
        modifier = modifier.height(48.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) palette.onAccent else palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
