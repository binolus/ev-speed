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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.evspeed.app.data.AppDatabase
import com.evspeed.app.data.AppPreferences
import com.evspeed.app.data.BikeEntity
import com.evspeed.app.tracking.EvRangeMath
import com.evspeed.app.tracking.GpsSignalState
import com.evspeed.app.tracking.InclinometerTracker
import com.evspeed.app.tracking.LocationTrackingService
import com.evspeed.app.tracking.TrackingRepository
import com.evspeed.app.ui.Formatters
import com.evspeed.app.ui.i18n.LocalAppStrings
import com.evspeed.app.ui.theme.EvTheme
import com.evspeed.app.ui.theme.TabularHeroStyle
import com.evspeed.app.ui.theme.TabularMetricStyle
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun CockpitScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val state by TrackingRepository.uiState.collectAsStateWithLifecycle()
    val settings by AppPreferences.settings.collectAsStateWithLifecycle()
    val bikeDao = remember(context) { AppDatabase.getInstance(context).bikeDao() }
    val bikes by bikeDao.observeAllBikes().collectAsStateWithLifecycle(initialValue = emptyList())
    val activeBike = remember(bikes, settings.activeBikeId) {
        bikes.firstOrNull { it.id == settings.activeBikeId } ?: bikes.firstOrNull()
    }

    val palette = EvTheme.colors
    val strings = LocalAppStrings.current

    var hasFineLocation by remember { mutableStateOf(hasFinePermission(context)) }
    var hasBackgroundLocation by remember { mutableStateOf(hasBackgroundPermission(context)) }
    var showStartSocDialog by remember { mutableStateOf(false) }
    var showBikePicker by remember { mutableStateOf(false) }
    var zeroCalibratedBanner by remember { mutableStateOf(false) }

    val inclinometer = remember(context) { InclinometerTracker(context) }
    val rawPitchDeg by inclinometer.rawPitchDeg.collectAsStateWithLifecycle()

    DisposableEffect(inclinometer) {
        inclinometer.start()
        onDispose { inclinometer.stop() }
    }

    LaunchedEffect(zeroCalibratedBanner) {
        if (zeroCalibratedBanner) {
            delay(2000L)
            zeroCalibratedBanner = false
        }
    }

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

    val bikeCapacityWh = activeBike?.batteryCapacityWh ?: settings.batteryCapacityWh
    val bikeWhPerKm = activeBike?.avgWhPerKm ?: settings.avgWhPerKm
    val bikeLastSoc = activeBike?.lastSocPct ?: settings.lastSocPct
    val bikePanelRef = activeBike?.speedoRefPanelKmh ?: settings.speedoRefPanelKmh
    val bikeGpsRef = activeBike?.speedoRefGpsKmh ?: settings.speedoRefGpsKmh

    val displayedSocPct = if (state.isRecording && state.activeStartSocPct != null) {
        EvRangeMath.estimateRemainingSocPct(
            startSocPct = state.activeStartSocPct!!,
            distanceKm = state.distanceMeters / 1000.0,
            whPerKm = bikeWhPerKm,
            capacityWh = bikeCapacityWh
        )
    } else {
        bikeLastSoc
    }
    val remainingRangeKm = EvRangeMath.estimateRemainingRangeKm(
        currentSocPct = displayedSocPct,
        whPerKm = bikeWhPerKm,
        capacityWh = bikeCapacityWh
    )
    val slopeDeg = rawPitchDeg - settings.inclinometerZeroDeg
    val panelEstimateKmh = EvRangeMath.estimatePanelSpeedKmh(
        gpsKmh = state.currentSpeedKmh,
        panelRefKmh = bikePanelRef,
        gpsRefKmh = bikeGpsRef
    )
    val deviationPct = EvRangeMath.calculateSpeedoDeviationPct(
        panelKmh = bikePanelRef,
        gpsKmh = bikeGpsRef
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(enabled = !state.isRecording && bikes.isNotEmpty()) {
                        showBikePicker = true
                    }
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
                if (activeBike != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = activeBike.name,
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!state.isRecording && bikes.size > 1) {
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = strings.switchBikeTitle,
                                tint = palette.accent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (state.isRecording) {
                    RecordingStatusBadge(isAutoPaused = state.isAutoPaused)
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

        // Hero speed telemetry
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
                if (panelEstimateKmh != null && deviationPct != null) {
                    val sign = if (deviationPct >= 0f) "+" else ""
                    Text(
                        text = "${strings.panelSpeedApproxPrefix} ${Formatters.formatSpeedInt(panelEstimateKmh)} ${strings.speedUnit} ($sign${deviationPct.roundToInt()}%)",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = palette.textSecondary,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                SpeedProgressBar(speedKmh = state.currentSpeedKmh, maxSpeedKmh = 120f)
            }
        }

        // Bottom EV telemetry & Start/Stop CTA
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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

            if (zeroCalibratedBanner) {
                Text(
                    text = strings.zeroCalibratedHint,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.accent
                )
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
                        .padding(vertical = 12.dp, horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    TelemetryCell(
                        label = strings.batteryEstLabel,
                        value = "$displayedSocPct%",
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryCell(
                        label = strings.rangeEstLabel,
                        value = "${remainingRangeKm.roundToInt()} km",
                        modifier = Modifier.weight(1f)
                    )
                    val slopeRounded = slopeDeg.roundToInt()
                    val slopeStr = if (inclinometer.isSupported) {
                        val prefix = if (slopeRounded > 0) "+" else ""
                        "$prefix$slopeRounded°"
                    } else {
                        "--"
                    }
                    TelemetryCell(
                        label = strings.slopeLabel,
                        value = slopeStr,
                        modifier = Modifier
                            .weight(1f)
                            .clickable(enabled = inclinometer.isSupported) {
                                AppPreferences.setInclinometerZeroDeg(rawPitchDeg)
                                zeroCalibratedBanner = true
                            }
                    )
                    val elevStr = state.altitudeMeters?.let { "${it.roundToInt()} m" } ?: "--"
                    TelemetryCell(
                        label = strings.elevLabel,
                        value = elevStr,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(4.dp),
                color = palette.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 14.dp, horizontal = 12.dp),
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
                        showStartSocDialog = true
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

    if (showStartSocDialog) {
        StartTripSocDialog(
            initialSocPct = bikeLastSoc,
            avgWhPerKm = bikeWhPerKm,
            batteryCapacityWh = bikeCapacityWh,
            onDismiss = { showStartSocDialog = false },
            onSkip = {
                showStartSocDialog = false
                LocationTrackingService.sendAction(
                    context = context,
                    action = LocationTrackingService.ACTION_START_RECORDING,
                    foreground = true,
                    startSocPct = null,
                    bikeId = activeBike?.id ?: settings.activeBikeId
                )
            },
            onStartWithSoc = { socPct ->
                showStartSocDialog = false
                LocationTrackingService.sendAction(
                    context = context,
                    action = LocationTrackingService.ACTION_START_RECORDING,
                    foreground = true,
                    startSocPct = socPct,
                    bikeId = activeBike?.id ?: settings.activeBikeId
                )
            }
        )
    }

    if (showBikePicker && bikes.isNotEmpty()) {
        BikePickerDialog(
            bikes = bikes,
            activeBikeId = activeBike?.id ?: settings.activeBikeId,
            onDismiss = { showBikePicker = false },
            onSelectBike = { selected ->
                AppPreferences.setActiveBikeId(selected.id)
                showBikePicker = false
            }
        )
    }
}

@Composable
private fun StartTripSocDialog(
    initialSocPct: Int,
    avgWhPerKm: Double,
    batteryCapacityWh: Double,
    onDismiss: () -> Unit,
    onSkip: () -> Unit,
    onStartWithSoc: (socPct: Int) -> Unit
) {
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    var socFloat by remember { mutableFloatStateOf(initialSocPct.toFloat()) }

    val socInt = socFloat.roundToInt().coerceIn(0, 100)
    val estRange = EvRangeMath.estimateRemainingRangeKm(
        currentSocPct = socInt,
        whPerKm = avgWhPerKm,
        capacityWh = batteryCapacityWh
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        title = { Text(strings.startSocDialogTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = strings.startSocDialogBody,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "$socInt%",
                        style = TabularMetricStyle.copy(fontSize = 26.sp),
                        color = palette.accent
                    )
                    Text(
                        text = "${strings.rangeEstLabel}: ${estRange.roundToInt()} km (${avgWhPerKm.roundToInt()} Wh/km)",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = palette.textPrimary
                    )
                }

                Slider(
                    value = socFloat,
                    onValueChange = { socFloat = it },
                    valueRange = 0f..100f,
                    colors = SliderDefaults.colors(
                        thumbColor = palette.accent,
                        activeTrackColor = palette.accent,
                        inactiveTrackColor = palette.background
                    )
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onStartWithSoc(socInt) }) {
                Text(strings.startNowAction, color = palette.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onSkip) {
                Text(strings.skipSocAction, color = palette.textSecondary)
            }
        }
    )
}

@Composable
private fun BikePickerDialog(
    bikes: List<BikeEntity>,
    activeBikeId: Long,
    onDismiss: () -> Unit,
    onSelectBike: (BikeEntity) -> Unit
) {
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        title = { Text(strings.switchBikeTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                bikes.forEach { bike ->
                    val selected = bike.id == activeBikeId
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = palette.background,
                        border = if (selected) BorderStroke(1.dp, palette.accent) else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectBike(bike) }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = bike.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.textPrimary
                                )
                                val subtitle = buildList {
                                    if (bike.plateNumber.isNotBlank()) add(bike.plateNumber)
                                    add("${bike.batteryVoltage.roundToInt()}V ${bike.batteryAh.roundToInt()}Ah")
                                }.joinToString(" · ")
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.textSecondary
                                )
                            }
                            if (selected) {
                                Text(
                                    text = strings.activeBadge,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.accent
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.closeAction, color = palette.textPrimary)
            }
        }
    )
}

@Composable
private fun RecordingStatusBadge(isAutoPaused: Boolean) {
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
                .background(if (isAutoPaused) palette.warning else palette.danger)
        )
        Text(
            text = if (isAutoPaused) strings.autoPausedBadge else strings.recordingBadge,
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
            color = palette.textSecondary,
            maxLines = 1
        )
        Text(
            text = value,
            style = TabularMetricStyle.copy(fontSize = 17.sp),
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
