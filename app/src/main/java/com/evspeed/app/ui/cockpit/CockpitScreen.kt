package com.evspeed.app.ui.cockpit

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.evspeed.app.data.AppPreferences
import com.evspeed.app.tracking.GpsSignalState
import com.evspeed.app.tracking.LocationTrackingService
import com.evspeed.app.tracking.TrackingRepository
import com.evspeed.app.ui.Formatters
import com.evspeed.app.ui.i18n.LocalAppStrings
import com.evspeed.app.ui.theme.EvTheme
import com.evspeed.app.ui.theme.TabularHeroStyle
import com.evspeed.app.ui.theme.TabularMetricStyle
import kotlin.math.roundToInt

@Composable
fun CockpitScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val state by TrackingRepository.uiState.collectAsStateWithLifecycle()
    val settings by AppPreferences.settings.collectAsStateWithLifecycle()
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current

    var hasFineLocation by remember { mutableStateOf(hasFinePermission(context)) }
    var hasBackgroundLocation by remember { mutableStateOf(hasBackgroundPermission(context)) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasFineLocation = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            hasFinePermission(context)
        hasBackgroundLocation = hasBackgroundPermission(context)
        if (hasFineLocation) {
            LocationTrackingService.sendAction(context, LocationTrackingService.ACTION_START_PASSIVE)
        }
    }

    DisposableEffect(context) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasFineLocation = hasFinePermission(context)
                hasBackgroundLocation = hasBackgroundPermission(context)
                if (hasFineLocation) {
                    LocationTrackingService.sendAction(
                        context,
                        LocationTrackingService.ACTION_START_PASSIVE
                    )
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(Unit) {
        val toRequest = mutableListOf<String>()
        if (!hasFinePermission(context)) {
            toRequest.add(Manifest.permission.ACCESS_FINE_LOCATION)
            toRequest.add(Manifest.permission.ACCESS_COARSE_LOCATION)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            toRequest.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (toRequest.isNotEmpty()) {
            permissionLauncher.launch(toRequest.toTypedArray())
        } else {
            LocationTrackingService.sendAction(context, LocationTrackingService.ACTION_START_PASSIVE)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top status bar with spaced EV SPEED wordmark & quick Day/Night toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "EV SPEED",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 2.8.sp
                ),
                color = palette.textPrimary
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (state.isRecording) {
                    RecordingStatusBadge()
                }
                GpsStatusChip(
                    hasPermission = hasFineLocation,
                    gpsSignal = state.gpsSignal,
                    accuracyMeters = state.accuracyMeters
                )
                IconButton(
                    onClick = { AppPreferences.setDarkTheme(!settings.isDarkTheme) },
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = if (settings.isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                        contentDescription = if (settings.isDarkTheme) strings.switchToLight else strings.switchToDark,
                        tint = palette.textSecondary
                    )
                }
            }
        }

        // Main hero telemetry
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!hasFineLocation) {
                PermissionCard(
                    onGrantClick = {
                        permissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    }
                )
            } else {
                Text(
                    text = Formatters.formatSpeedInt(state.currentSpeedKmh),
                    style = TabularHeroStyle,
                    color = palette.textPrimary,
                    maxLines = 1
                )
                Text(
                    text = strings.speedUnit,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )

                Spacer(modifier = Modifier.height(24.dp))

                SpeedProgressBar(speedKmh = state.currentSpeedKmh, maxSpeedKmh = 120f)
            }
        }

        // Bottom telemetry + controls
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (state.errorMessage != null) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = palette.surface,
                    border = BorderStroke(1.dp, palette.danger),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = state.errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { TrackingRepository.clearError() }) {
                            Text(strings.closeAction, color = palette.accent)
                        }
                    }
                }
            }

            if (hasFineLocation && !hasBackgroundLocation) {
                BackgroundLocationBanner(
                    onOpenSettings = { openAppLocationSettings(context) }
                )
            }

            Surface(
                shape = RoundedCornerShape(4.dp),
                color = palette.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp, horizontal = 12.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    TelemetryCell(
                        label = strings.tripLabel,
                        value = "${Formatters.formatDistanceKm(state.distanceMeters)} km",
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryCell(
                        label = strings.topSpeedLabel,
                        value = "${Formatters.formatSpeedInt(state.topSpeedKmh)} ${strings.speedUnit}",
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryCell(
                        label = strings.durationLabel,
                        value = Formatters.formatDuration(state.elapsedMillis),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            val isRecording = state.isRecording
            val isSaving = state.isSaving
            Button(
                onClick = {
                    if (!hasFineLocation) {
                        permissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    } else if (isRecording) {
                        LocationTrackingService.sendAction(
                            context,
                            LocationTrackingService.ACTION_STOP_RECORDING
                        )
                    } else {
                        LocationTrackingService.sendAction(
                            context,
                            LocationTrackingService.ACTION_START_RECORDING,
                            foreground = true
                        )
                    }
                },
                enabled = !isSaving,
                shape = RoundedCornerShape(4.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isRecording) palette.danger else palette.accent,
                    contentColor = if (isRecording) palette.onDanger else palette.onAccent,
                    disabledContainerColor = palette.surface,
                    disabledContentColor = palette.textSecondary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = palette.textPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = strings.savingRoute,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary
                    )
                } else {
                    Text(
                        text = when {
                            !hasFineLocation -> strings.enableLocationCta
                            isRecording -> strings.stopAndSaveCta
                            else -> strings.startRouteCta
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = if (isRecording) palette.onDanger else palette.onAccent
                    )
                }
            }
        }
    }
}

@Composable
private fun RecordingStatusBadge() {
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(palette.surface)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(palette.danger)
        )
        Text(
            text = strings.recordingBadge,
            style = MaterialTheme.typography.labelMedium,
            color = palette.textPrimary
        )
    }
}

@Composable
private fun GpsStatusChip(
    hasPermission: Boolean,
    gpsSignal: GpsSignalState,
    accuracyMeters: Float?
) {
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    val (label, dotColor) = when {
        !hasPermission || gpsSignal == GpsSignalState.PERMISSION_REQUIRED ->
            strings.gpsPermissionNeededChip to palette.danger
        gpsSignal == GpsSignalState.READY && accuracyMeters != null ->
            "GPS ${accuracyMeters.roundToInt()}m" to palette.accent
        gpsSignal == GpsSignalState.WEAK && accuracyMeters != null ->
            "GPS ${accuracyMeters.roundToInt()}m" to palette.warning
        else ->
            strings.gpsSearchingChip to palette.warning
    }

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(palette.surface)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = palette.textPrimary
        )
    }
}

@Composable
private fun SpeedProgressBar(speedKmh: Float, maxSpeedKmh: Float) {
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    val fraction = (speedKmh / maxSpeedKmh).coerceIn(0f, 1f)
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(palette.surface)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .height(6.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(palette.accent)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("0", style = MaterialTheme.typography.labelMedium)
            Text("60", style = MaterialTheme.typography.labelMedium)
            Text("120 ${strings.speedUnit}", style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun TelemetryCell(label: String, value: String, modifier: Modifier = Modifier) {
    val palette = EvTheme.colors
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = palette.textSecondary
        )
        Text(
            text = value,
            style = TabularMetricStyle.copy(fontSize = 18.sp),
            color = palette.textPrimary,
            maxLines = 1
        )
    }
}

@Composable
private fun PermissionCard(onGrantClick: () -> Unit) {
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = palette.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = strings.permissionTitle,
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = strings.permissionBody,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
            OutlinedButton(
                onClick = onGrantClick,
                shape = RoundedCornerShape(4.dp),
                border = BorderStroke(1.dp, palette.accent),
                modifier = Modifier.height(48.dp)
            ) {
                Text(strings.grantLocationCta, color = palette.accent)
            }
        }
    }
}

@Composable
private fun BackgroundLocationBanner(onOpenSettings: () -> Unit) {
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = palette.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = strings.backgroundBannerText,
                style = MaterialTheme.typography.labelMedium,
                color = palette.textPrimary,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            TextButton(onClick = onOpenSettings) {
                Text(strings.settingsAction, color = palette.accent)
            }
        }
    }
}

private fun hasFinePermission(context: Context): Boolean {
    return ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED
}

private fun hasBackgroundPermission(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return true
    return ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_BACKGROUND_LOCATION
    ) == PackageManager.PERMISSION_GRANTED
}

private fun openAppLocationSettings(context: Context) {
    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", context.packageName, null)
    ).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
}
