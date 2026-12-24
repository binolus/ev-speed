package com.evspeed.app.ui.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.evspeed.app.BuildConfig
import com.evspeed.app.backup.BackupManager
import com.evspeed.app.backup.BackupPayload
import com.evspeed.app.backup.BackupReminderScheduler
import com.evspeed.app.backup.BackupSummary
import com.evspeed.app.backup.RestoreMode
import com.evspeed.app.data.AppLanguage
import com.evspeed.app.data.AppPreferences
import com.evspeed.app.navigation.NavigationNotificationListener
import com.evspeed.app.ui.Formatters
import com.evspeed.app.ui.components.PetrolBaselineDialog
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

private sealed interface BackupStatusState {
    data object Preparing : BackupStatusState
    data object Reading : BackupStatusState
    data object Restoring : BackupStatusState
    data class Exported(val summary: BackupSummary) : BackupStatusState
    data class Merged(val summary: BackupSummary) : BackupStatusState
    data class Replaced(val summary: BackupSummary) : BackupStatusState
    data class ExportError(val message: String) : BackupStatusState
    data class InvalidFile(val message: String) : BackupStatusState
    data class RestoreError(val message: String) : BackupStatusState
}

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
    var postNotifGranted by remember { mutableStateOf(hasPostNotificationPermission(context)) }
    var showNotifPermHint by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notifListenerGranted = NavigationNotificationListener.isEnabled(context)
                postNotifGranted = hasPostNotificationPermission(context)
                if (postNotifGranted) showNotifPermHint = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        postNotifGranted = granted
        showNotifPermHint = !granted
    }

    val ensureNotificationPermission: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasPostNotificationPermission(context)) {
            notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    var backupStatusState by remember { mutableStateOf<BackupStatusState?>(null) }
    var isBackupBusy by remember { mutableStateOf(false) }
    var pendingRestorePayload by remember { mutableStateOf<BackupPayload?>(null) }
    var cockpitExpanded by rememberSaveable { mutableStateOf(false) }
    var showPetrolBaselineDialog by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        isBackupBusy = true
        backupStatusState = BackupStatusState.Preparing
        scope.launch {
            try {
                val summary = BackupManager.exportToUri(context, uri)
                backupStatusState = BackupStatusState.Exported(summary)
            } catch (e: Exception) {
                backupStatusState = BackupStatusState.ExportError(e.message.orEmpty())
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
        backupStatusState = BackupStatusState.Reading
        scope.launch {
            try {
                val payload = BackupManager.parseFromUri(context, uri)
                pendingRestorePayload = payload
                backupStatusState = null
            } catch (e: Exception) {
                backupStatusState = BackupStatusState.InvalidFile(e.message.orEmpty())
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

    val isEnglish = settings.language == AppLanguage.EN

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
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. GENERAL (Theme + Language combined)
            SectionHeader(strings.settingsSectionGeneral)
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
                        text = strings.appearanceTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary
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

                    HorizontalDivider(color = palette.border, thickness = 1.dp)

                    Text(
                        text = strings.languageTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary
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

            // 2. RIDING & ALERTS
            Spacer(modifier = Modifier.height(2.dp))
            SectionHeader(strings.settingsSectionRiding)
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
                    SettingsSwitchRow(
                        title = strings.autoPauseTitle,
                        body = strings.autoPauseBody,
                        checked = settings.autoPauseEnabled,
                        onCheckedChange = { AppPreferences.setAutoPause(it, settings.autoPauseThresholdSec) }
                    )
                    if (settings.autoPauseEnabled) {
                        Text(
                            text = strings.autoPauseThresholdLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textSecondary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(5, 10, 15, 30).forEach { sec ->
                                CompactChoiceButton(
                                    label = "${sec}s",
                                    selected = settings.autoPauseThresholdSec == sec,
                                    onClick = { AppPreferences.setAutoPause(true, sec) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = palette.border, thickness = 1.dp)

                    SettingsSwitchRow(
                        title = strings.gmapsHudTitle,
                        body = strings.gmapsHudBody,
                        checked = settings.gmapsHudEnabled,
                        onCheckedChange = { AppPreferences.setGmapsHudEnabled(it) }
                    )
                    if (settings.gmapsHudEnabled) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = if (notifListenerGranted) strings.gmapsPermissionGranted else strings.gmapsPermissionMissing,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (notifListenerGranted) palette.accentText else palette.warning
                            )
                            OutlinedButton(
                                onClick = { NavigationNotificationListener.openSettings(context) },
                                shape = RoundedCornerShape(4.dp),
                                border = BorderStroke(1.dp, palette.border),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 44.dp)
                            ) {
                                Text(
                                    text = strings.grantNotificationAccess,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.accentText,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = palette.border, thickness = 1.dp)

                    SettingsSwitchRow(
                        title = strings.autoCalibrateTitle,
                        body = strings.autoCalibrateBody,
                        checked = settings.autoCalibrateWhKm,
                        onCheckedChange = { AppPreferences.setAutoCalibrateWhKm(it) }
                    )

                    HorizontalDivider(color = palette.border, thickness = 1.dp)

                    SettingsSwitchRow(
                        title = strings.smartScreenTitle,
                        body = strings.smartScreenBody,
                        checked = settings.smartKeepScreenOn,
                        onCheckedChange = { AppPreferences.setSmartKeepScreenOn(it) }
                    )

                    HorizontalDivider(color = palette.border, thickness = 1.dp)

                    Text(strings.speedLimitLabel, style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(0, 60, 70, 80, 90).forEach { limit ->
                            CompactChoiceButton(
                                label = if (limit == 0) strings.alertOffLabel else "$limit",
                                selected = settings.speedLimitKmh == limit,
                                onClick = { AppPreferences.setSpeedLimitKmh(limit) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Text(strings.lowBatteryAlertLabel, style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(0, 15, 20, 25).forEach { pct ->
                            CompactChoiceButton(
                                label = if (pct == 0) strings.alertOffLabel else "$pct%",
                                selected = settings.lowBatteryAlertPct == pct,
                                onClick = { AppPreferences.setLowBatteryAlertPct(pct) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    HorizontalDivider(color = palette.border, thickness = 1.dp)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = strings.petrolBaselineTitle,
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.textPrimary
                            )
                            Text(
                                text = "${Formatters.formatDecimalInput(settings.petrolKmPerLiter)} km/L · ${Formatters.formatRupiah(settings.petrolPriceIdrPerLiter, settings.language)}/L",
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = palette.textSecondary
                            )
                        }
                        TextButton(
                            onClick = { showPetrolBaselineDialog = true },
                            modifier = Modifier.heightIn(min = 44.dp)
                        ) {
                            Text(strings.changeAction, color = palette.accentText)
                        }
                    }
                }
            }

            // 3. COCKPIT DISPLAY (Collapsible, collapsed by default)
            val cockpitShownCount = listOf(
                settings.showPanelSpeedoEstimate,
                settings.showCockpitTrip,
                settings.showCockpitDuration,
                settings.showCockpitBattery,
                settings.showCockpitRange,
                settings.showCockpitAvgEfficiency
            ).count { it }

            Surface(
                shape = RoundedCornerShape(4.dp),
                color = palette.surface,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { cockpitExpanded = !cockpitExpanded }
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.cockpitDisplayTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary
                            )
                            Text(
                                text = "$cockpitShownCount/6 ${if (isEnglish) "shown" else "tampil"}",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textSecondary
                            )
                        }
                        Icon(
                            imageVector = if (cockpitExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null,
                            tint = palette.textSecondary
                        )
                    }

                    AnimatedVisibility(visible = cockpitExpanded) {
                        Column(
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = strings.cockpitDisplayBody,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                            CockpitToggleRow(strings.toggleBikeSpeedoLabel, settings.showPanelSpeedoEstimate) {
                                AppPreferences.setShowPanelSpeedoEstimate(it)
                            }
                            HorizontalDivider(color = palette.border, thickness = 1.dp)
                            CockpitToggleRow(strings.toggleCockpitTripLabel, settings.showCockpitTrip) {
                                AppPreferences.setShowCockpitTrip(it)
                            }
                            HorizontalDivider(color = palette.border, thickness = 1.dp)
                            CockpitToggleRow(strings.toggleCockpitDurationLabel, settings.showCockpitDuration) {
                                AppPreferences.setShowCockpitDuration(it)
                            }
                            HorizontalDivider(color = palette.border, thickness = 1.dp)
                            CockpitToggleRow(strings.toggleCockpitBatteryLabel, settings.showCockpitBattery) {
                                AppPreferences.setShowCockpitBattery(it)
                            }
                            HorizontalDivider(color = palette.border, thickness = 1.dp)
                            CockpitToggleRow(strings.toggleCockpitRangeLabel, settings.showCockpitRange) {
                                AppPreferences.setShowCockpitRange(it)
                            }
                            HorizontalDivider(color = palette.border, thickness = 1.dp)
                            CockpitToggleRow(strings.toggleCockpitAvgEffLabel, settings.showCockpitAvgEfficiency) {
                                AppPreferences.setShowCockpitAvgEfficiency(it)
                            }
                        }
                    }
                }
            }

            // 4. DATA & BACKUP
            Spacer(modifier = Modifier.height(2.dp))
            SectionHeader(strings.settingsSectionData)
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
                        text = strings.backupRestoreTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary
                    )
                    Text(
                        text = strings.backupRestoreBody,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                    val lastBackupText = if (settings.lastBackupAtMillis > 0L) {
                        "${strings.lastBackupPrefix} ${Formatters.formatDateTime(settings.lastBackupAtMillis, settings.language)}"
                    } else {
                        strings.noBackupYetLabel
                    }
                    Text(
                        text = lastBackupText,
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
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
                            Text(strings.exportJsonCta, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                            Text(strings.restoreJsonCta, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    if (isBackupBusy || backupStatusState != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (isBackupBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = palette.accent,
                                    strokeWidth = 2.dp
                                )
                            }
                            backupStatusState?.let { status ->
                                val isErr = status is BackupStatusState.ExportError ||
                                    status is BackupStatusState.InvalidFile ||
                                    status is BackupStatusState.RestoreError
                                Text(
                                    text = formatBackupStatus(status, settings.language, strings),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isErr) palette.dangerText else palette.textPrimary
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = palette.border, thickness = 1.dp)

                    SettingsSwitchRow(
                        title = strings.backupReminderTitle,
                        body = strings.backupReminderBody,
                        checked = settings.backupReminderEnabled,
                        onCheckedChange = { enabled ->
                            AppPreferences.setBackupReminderEnabled(enabled)
                            BackupReminderScheduler.sync(context, enabled)
                            if (enabled) ensureNotificationPermission()
                        }
                    )
                    if (showNotifPermHint && !postNotifGranted) {
                        Text(
                            text = strings.notificationPermissionHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.warning
                        )
                    }
                }
            }

            // 5. UPDATES & ABOUT
            Spacer(modifier = Modifier.height(2.dp))
            SectionHeader(strings.settingsSectionAbout)
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = palette.surface,
                border = BorderStroke(1.dp, palette.border),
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
                                tint = palette.accentText,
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
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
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
                                color = palette.accentText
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
                                tint = palette.accentText,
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
                                tint = palette.accentText,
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
                                if (enabled) ensureNotificationPermission()
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = palette.onAccent,
                                checkedTrackColor = palette.accent
                            )
                        )
                    }

                    HorizontalDivider(color = palette.border, thickness = 1.dp)

                    Box(modifier = Modifier.padding(16.dp)) {
                        OutlinedButton(
                            onClick = { AppPreferences.setOnboardingCompleted(false) },
                            shape = RoundedCornerShape(4.dp),
                            border = BorderStroke(1.dp, palette.border),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
                        ) {
                            Text(strings.reopenOnboardingCta, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            if (isDownloadingApk) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = palette.surface,
                    border = BorderStroke(1.dp, palette.accent),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        LinearProgressIndicator(
                            progress = { downloadProgress / 100f },
                            color = palette.accent,
                            trackColor = palette.border,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = "${strings.downloadingBgHint} $downloadProgress%",
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = palette.textSecondary
                        )
                    }
                }
            }

            val repoUrl = "https://github.com/${settings.githubRepo}"
            val websiteUrl = "https://binolus.github.io/ev-speed/"
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { openExternalUrl(context, repoUrl) },
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                ) {
                    Text(
                        text = strings.githubRepoLinkLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.accentText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = { openExternalUrl(context, websiteUrl) },
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                ) {
                    Text(
                        text = strings.websiteLinkLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.accentText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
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
            onDismissRequest = { showUpdateDialog = false },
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
                                    color = palette.dangerText
                                )
                            }
                            is UpdateCheckResult.UpdateAvailable -> {
                                Text(
                                    text = "${strings.newVersionAvailablePrefix} ${result.releaseName} (${result.tagName})",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.accentText
                                )
                                ReleaseNotesView(markdown = result.changelog)

                                if (isDownloadingApk) {
                                    LinearProgressIndicator(
                                        progress = { downloadProgress / 100f },
                                        color = palette.accent,
                                        trackColor = palette.border,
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
                                    updateActionMessage = "${strings.downloadFailedPrefix} ${e.message.orEmpty()}".trim()
                                } finally {
                                    isDownloadingApk = false
                                }
                            }
                        }
                    ) {
                        Text(strings.downloadAndInstallCta, color = palette.accentText)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showUpdateDialog = false }) {
                    Text(strings.closeAction)
                }
            }
        )
    }

    if (showPetrolBaselineDialog) {
        PetrolBaselineDialog(
            initialKmPerLiter = settings.petrolKmPerLiter,
            initialPriceIdrPerLiter = settings.petrolPriceIdrPerLiter,
            onDismiss = { showPetrolBaselineDialog = false },
            onSave = { kmL, price ->
                showPetrolBaselineDialog = false
                AppPreferences.setPetrolBaseline(kmL, price)
            }
        )
    }

    pendingRestorePayload?.let { payload ->
        var selectedMode by remember(payload) { mutableStateOf(RestoreMode.MERGE) }
        val isReplace = selectedMode == RestoreMode.REPLACE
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
                    val bikesCount = payload.bikes.size.coerceAtLeast(1)
                    val bikeWord = if (isEnglish) (if (bikesCount == 1) "bike" else "bikes") else "motor"
                    val tripWord = if (isEnglish) (if (payload.trips.size == 1) "trip" else "trips") else "trip"
                    val summaryLine = if (isEnglish) {
                        "Backup from ${Formatters.formatDateTime(payload.exportedAtMillis, settings.language)} contains $bikesCount $bikeWord, ${payload.trips.size} $tripWord, ${payload.serviceItems.size} service items, ${payload.serviceLogs.size} service logs, and ${payload.chargingLogs.size} charges."
                    } else {
                        "Backup dari ${Formatters.formatDateTime(payload.exportedAtMillis, settings.language)} berisi $bikesCount $bikeWord, ${payload.trips.size} $tripWord, ${payload.serviceItems.size} komponen servis, ${payload.serviceLogs.size} riwayat servis, dan ${payload.chargingLogs.size} catatan cas."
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
                        Button(
                            onClick = { selectedMode = RestoreMode.REPLACE },
                            shape = RoundedCornerShape(4.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isReplace) palette.danger else palette.background,
                                contentColor = if (isReplace) palette.onDanger else palette.textPrimary
                            ),
                            elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text(
                                text = strings.restoreModeReplaceLabel,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Text(
                        text = if (isReplace) strings.restoreReplaceHint else strings.restoreMergeHint,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isReplace) palette.dangerText else palette.textSecondary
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
                        backupStatusState = BackupStatusState.Restoring
                        scope.launch {
                            try {
                                val summary = BackupManager.restorePayload(context, toRestore, modeToRun)
                                backupStatusState = if (modeToRun == RestoreMode.MERGE) {
                                    BackupStatusState.Merged(summary)
                                } else {
                                    BackupStatusState.Replaced(summary)
                                }
                            } catch (e: Exception) {
                                backupStatusState = BackupStatusState.RestoreError(e.message.orEmpty())
                            } finally {
                                isBackupBusy = false
                            }
                        }
                    }
                ) {
                    Text(
                        text = if (isReplace) strings.restoreConfirmReplaceAction else strings.restoreNowAction,
                        color = if (isReplace) palette.dangerText else palette.accentText
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestorePayload = null }) {
                    Text(strings.cancelAction)
                }
            }
        )
    }
}

private fun formatBackupStatus(
    state: BackupStatusState,
    language: AppLanguage,
    strings: com.evspeed.app.ui.i18n.AppStrings
): String {
    val isEn = language == AppLanguage.EN
    return when (state) {
        BackupStatusState.Preparing -> strings.preparingBackup
        BackupStatusState.Reading -> strings.readingBackup
        BackupStatusState.Restoring -> strings.restoringBackupStatus
        is BackupStatusState.Exported -> {
            val s = state.summary
            val bw = if (isEn) (if (s.bikeCount == 1) "bike" else "bikes") else "motor"
            if (isEn) {
                "Backup saved (${s.bikeCount} $bw, ${s.tripCount} trips, ${s.serviceItemCount} items, ${s.serviceLogCount} logs, ${s.chargingLogCount} charges)."
            } else {
                "Backup tersimpan (${s.bikeCount} $bw, ${s.tripCount} trip, ${s.serviceItemCount} komponen, ${s.serviceLogCount} log servis, ${s.chargingLogCount} cas)."
            }
        }
        is BackupStatusState.Merged -> {
            val s = state.summary
            if (isEn) {
                "Merged (+${s.bikeCount} bikes, +${s.tripCount} trips, +${s.serviceItemCount} items, +${s.serviceLogCount} logs, +${s.chargingLogCount} charges; ${s.skippedDuplicates} duplicates skipped)."
            } else {
                "Berhasil digabung (+${s.bikeCount} motor, +${s.tripCount} trip, +${s.serviceItemCount} komponen, +${s.serviceLogCount} log servis, +${s.chargingLogCount} cas; ${s.skippedDuplicates} duplikat dilewati)."
            }
        }
        is BackupStatusState.Replaced -> {
            val s = state.summary
            if (isEn) {
                "Restore completed (${s.bikeCount} bikes, ${s.tripCount} trips, ${s.serviceItemCount} items, ${s.serviceLogCount} logs, ${s.chargingLogCount} charges)."
            } else {
                "Restore berhasil (${s.bikeCount} motor, ${s.tripCount} trip, ${s.serviceItemCount} komponen, ${s.serviceLogCount} log servis, ${s.chargingLogCount} cas)."
            }
        }
        is BackupStatusState.ExportError -> "${strings.backupExportFailedPrefix} ${state.message}".trim()
        is BackupStatusState.InvalidFile -> "${strings.backupInvalidFilePrefix} ${state.message}".trim()
        is BackupStatusState.RestoreError -> "${strings.backupRestoreFailedPrefix} ${state.message}".trim()
    }
}

private fun hasPostNotificationPermission(context: android.content.Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    } else {
        true
    }
}

@Composable
private fun SectionHeader(title: String) {
    val palette = EvTheme.colors
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        color = palette.textSecondary,
        modifier = Modifier.padding(horizontal = 4.dp)
    )
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    body: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = EvTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
            Text(text = body, style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
        }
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

@Composable
private fun CompactChoiceButton(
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
        contentPadding = PaddingValues(vertical = 6.dp, horizontal = 4.dp),
        modifier = modifier.heightIn(min = 44.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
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
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
