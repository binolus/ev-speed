package com.evspeed.app.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.evspeed.app.BuildConfig
import com.evspeed.app.backup.BackupManager
import com.evspeed.app.backup.BackupPayload
import com.evspeed.app.data.AppDatabase
import com.evspeed.app.data.AppLanguage
import com.evspeed.app.data.AppPreferences
import com.evspeed.app.ui.Formatters
import com.evspeed.app.ui.i18n.LocalAppStrings
import com.evspeed.app.ui.service.BaseOdometerDialog
import com.evspeed.app.ui.theme.EvTheme
import com.evspeed.app.update.GitHubUpdateManager
import com.evspeed.app.update.UpdateCheckResult
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsScreen(modifier: Modifier = Modifier) {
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
                    "Backup saved (${summary.tripCount} trips, ${summary.serviceItemCount} items, ${summary.serviceLogCount} logs)."
                } else {
                    "Backup tersimpan (${summary.tripCount} trip, ${summary.serviceItemCount} komponen, ${summary.serviceLogCount} log servis)."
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

    var repoInput by remember(settings.githubRepo) { mutableStateOf(settings.githubRepo) }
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
        verticalArrangement = Arrangement.spacedBy(16.dp)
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

        // Section 3: EV Odometer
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
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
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

        // Section 5: GitHub Releases Auto-Update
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
                    Text(
                        text = strings.githubUpdateTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = palette.accent
                    )
                }

                OutlinedTextField(
                    value = repoInput,
                    onValueChange = { repoInput = it },
                    label = { Text(strings.githubRepoLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        if (isCheckingUpdate || isDownloadingApk) return@Button
                        AppPreferences.setGithubRepo(repoInput)
                        isCheckingUpdate = true
                        updateActionMessage = null
                        scope.launch {
                            val cleanRepo = AppPreferences.settings.value.githubRepo
                            updateResult = GitHubUpdateManager.checkLatestRelease(
                                repo = cleanRepo,
                                currentVersion = BuildConfig.VERSION_NAME
                            )
                            isCheckingUpdate = false
                        }
                    },
                    enabled = !isCheckingUpdate && !isDownloadingApk,
                    shape = RoundedCornerShape(4.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    if (isCheckingUpdate) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = palette.onAccent,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.checkingGithub, color = palette.onAccent)
                    } else {
                        Text(strings.checkUpdateCta, color = palette.onAccent)
                    }
                }

                when (val result = updateResult) {
                    is UpdateCheckResult.UpToDate -> {
                        Text(
                            text = "${strings.appUpToDatePrefix} (v${result.currentVersion}).",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.success
                        )
                    }
                    is UpdateCheckResult.NoReleaseYet -> {
                        Text(
                            text = "${strings.noReleaseYetPrefix} ${result.repo}.",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textSecondary
                        )
                    }
                    is UpdateCheckResult.Error -> {
                        Text(
                            text = result.message,
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.danger
                        )
                    }
                    is UpdateCheckResult.UpdateAvailable -> {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "${strings.newVersionAvailablePrefix} ${result.releaseName} (${result.tagName})",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.accent
                            )
                            Text(
                                text = result.changelog,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary
                            )

                            if (isDownloadingApk) {
                                LinearProgressIndicator(
                                    progress = { downloadProgress / 100f },
                                    color = palette.accent,
                                    trackColor = palette.background,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text(
                                    text = "${strings.downloadingApkPrefix} $downloadProgress%",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    color = palette.textSecondary
                                )
                            } else {
                                Button(
                                    onClick = {
                                        isDownloadingApk = true
                                        downloadProgress = 0
                                        updateActionMessage = null
                                        scope.launch {
                                            try {
                                                val apkFile = GitHubUpdateManager.downloadApk(
                                                    context = context,
                                                    apkUrl = result.apkUrl,
                                                    onProgress = { pct -> downloadProgress = pct }
                                                )
                                                val launched = GitHubUpdateManager.launchApkInstaller(context, apkFile)
                                                if (!launched) {
                                                    updateActionMessage = strings.unknownSourcesHint
                                                }
                                            } catch (e: Exception) {
                                                updateActionMessage = "Error: ${e.message ?: "install failed"}"
                                            } finally {
                                                isDownloadingApk = false
                                            }
                                        }
                                    },
                                    shape = RoundedCornerShape(4.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.accent,
                                        contentColor = palette.onAccent
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                ) {
                                    Text(strings.downloadAndInstallCta, color = palette.onAccent)
                                }
                            }
                        }
                    }
                    null -> Unit
                }

                if (updateActionMessage != null) {
                    Text(
                        text = updateActionMessage.orEmpty(),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.warning
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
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

    pendingRestorePayload?.let { payload ->
        AlertDialog(
            onDismissRequest = { pendingRestorePayload = null },
            containerColor = palette.surface,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            title = { Text(strings.restoreDialogTitle) },
            text = {
                val msg = if (settings.language == AppLanguage.EN) {
                    "Backup from ${Formatters.formatDateTime(payload.exportedAtMillis)} contains ${payload.trips.size} trips, ${payload.serviceItems.size} service items, and ${payload.serviceLogs.size} logs. Current data will be replaced."
                } else {
                    "Backup dari ${Formatters.formatDateTime(payload.exportedAtMillis)} berisi ${payload.trips.size} trip, ${payload.serviceItems.size} komponen servis, dan ${payload.serviceLogs.size} riwayat servis. Data saat ini akan diganti dengan isi backup ini."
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
                                    "Restore completed (${summary.tripCount} trips, ${summary.serviceItemCount} items, ${summary.serviceLogCount} logs)."
                                } else {
                                    "Restore berhasil (${summary.tripCount} trip, ${summary.serviceItemCount} komponen, ${summary.serviceLogCount} log servis)."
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
