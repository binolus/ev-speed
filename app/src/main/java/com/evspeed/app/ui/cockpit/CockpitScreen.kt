package com.evspeed.app.ui.cockpit

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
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
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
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
import com.evspeed.app.navigation.ManeuverDirection
import com.evspeed.app.navigation.NavigationHudRepository
import com.evspeed.app.navigation.NavigationHudState
import com.evspeed.app.navigation.NavigationNotificationListener
import com.evspeed.app.tracking.EvRangeMath
import com.evspeed.app.tracking.GpsSignalState
import com.evspeed.app.tracking.LocationTrackingService
import com.evspeed.app.tracking.RideAlertController
import com.evspeed.app.tracking.TrackingRepository
import com.evspeed.app.ui.Formatters
import com.evspeed.app.ui.i18n.LocalAppStrings
import com.evspeed.app.ui.theme.EvTheme
import com.evspeed.app.ui.theme.TabularHeroStyle
import com.evspeed.app.ui.theme.TabularMetricStyle
import com.evspeed.app.widget.EvSpeedWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun CockpitScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    val state by TrackingRepository.uiState.collectAsStateWithLifecycle()
    val settings by AppPreferences.settings.collectAsStateWithLifecycle()
    val navHud by NavigationHudRepository.state.collectAsStateWithLifecycle()

    val bikeDao = remember(context) { AppDatabase.getInstance(context).bikeDao() }
    val bikes by bikeDao.observeAllBikes().collectAsStateWithLifecycle(initialValue = emptyList())
    val activeBike = remember(bikes, settings.activeBikeId) {
        bikes.firstOrNull { it.id == settings.activeBikeId } ?: bikes.firstOrNull()
    }

    val alertController = remember(context) { RideAlertController(context) }

    val palette = EvTheme.colors
    val strings = LocalAppStrings.current

    var hasFineLocation by remember { mutableStateOf(hasFinePermission(context)) }
    var hasBackgroundLocation by remember { mutableStateOf(hasBackgroundPermission(context)) }
    var showStartSocDialog by remember { mutableStateOf(false) }
    var showQuickBatteryDialog by remember { mutableStateOf(false) }
    var isRainLocked by rememberSaveable { mutableStateOf(false) }
    var showBikePicker by remember { mutableStateOf(false) }
    var lastInteractionMillis by remember { mutableLongStateOf(0L) }
    var isTouchWakeActive by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasFineLocation = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            hasFinePermission(context)
        hasBackgroundLocation = hasBackgroundPermission(context)
        if (hasFineLocation) {
            runCatching {
                LocationTrackingService.sendAction(
                    context = context,
                    action = LocationTrackingService.ACTION_START_PASSIVE,
                    caller = LocationTrackingService.CALLER_PHONE
                )
            }
        }
    }

    // Smart Keep-Screen-On & Auto-Dim while paused at red lights
    DisposableEffect(context) {
        val window = (context as? Activity)?.window
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            if (window != null) {
                val attrs = window.attributes
                attrs.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                window.attributes = attrs
            }
        }
    }

    LaunchedEffect(lastInteractionMillis, state.isAutoPaused) {
        if (state.isAutoPaused && lastInteractionMillis > 0L) {
            isTouchWakeActive = true
            delay(12_000L)
            isTouchWakeActive = false
        } else {
            isTouchWakeActive = false
        }
    }

    LaunchedEffect(context, settings.smartKeepScreenOn, state.isRecording, state.isAutoPaused, isTouchWakeActive) {
        val window = (context as? Activity)?.window ?: return@LaunchedEffect
        val shouldKeepAwake = !settings.smartKeepScreenOn || state.isRecording
        if (shouldKeepAwake) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        val attrs = window.attributes
        attrs.screenBrightness = if (settings.smartKeepScreenOn && state.isRecording && state.isAutoPaused && !isTouchWakeActive) {
            0.08f
        } else {
            WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        }
        window.attributes = attrs
    }

    LaunchedEffect(Unit) {
        NavigationNotificationListener.syncActive(context)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    hasFineLocation = hasFinePermission(context)
                    hasBackgroundLocation = hasBackgroundPermission(context)
                    NavigationNotificationListener.syncActive(context)
                    if (hasFineLocation) {
                        runCatching {
                            LocationTrackingService.sendAction(
                                context = context,
                                action = LocationTrackingService.ACTION_START_PASSIVE,
                                caller = LocationTrackingService.CALLER_PHONE
                            )
                        }
                    }
                }
                Lifecycle.Event.ON_STOP -> {
                    LocationTrackingService.stopPassiveIfRunning(
                        context = context,
                        caller = LocationTrackingService.CALLER_PHONE
                    )
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            LocationTrackingService.stopPassiveIfRunning(
                context = context,
                caller = LocationTrackingService.CALLER_PHONE
            )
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
            runCatching {
                LocationTrackingService.sendAction(
                    context = context,
                    action = LocationTrackingService.ACTION_START_PASSIVE,
                    caller = LocationTrackingService.CALLER_PHONE
                )
            }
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
    val panelEstimateKmh = EvRangeMath.estimatePanelSpeedKmh(
        gpsKmh = state.currentSpeedKmh,
        panelRefKmh = bikePanelRef,
        gpsRefKmh = bikeGpsRef
    )
    val deviationPct = EvRangeMath.calculateSpeedoDeviationPct(
        panelKmh = bikePanelRef,
        gpsKmh = bikeGpsRef
    )
    val effectivePanelEstimate = if (settings.showPanelSpeedoEstimate) panelEstimateKmh else null
    val effectiveDeviationPct = if (settings.showPanelSpeedoEstimate) deviationPct else null

    val isOverSpeed = settings.speedLimitKmh > 0 && state.currentSpeedKmh >= settings.speedLimitKmh
    val isLowBattery = settings.lowBatteryAlertPct > 0 && displayedSocPct <= settings.lowBatteryAlertPct

    LaunchedEffect(
        state.isRecording,
        state.currentSpeedKmh,
        settings.speedLimitKmh,
        displayedSocPct,
        settings.lowBatteryAlertPct
    ) {
        alertController.evaluate(
            isRecording = state.isRecording,
            speedKmh = state.currentSpeedKmh,
            speedLimitKmh = settings.speedLimitKmh,
            estimatedSocPct = displayedSocPct,
            lowBatteryAlertPct = settings.lowBatteryAlertPct
        )
    }

    val showGmapsHud = settings.gmapsHudEnabled && navHud.isActive

    val onCtaClick: () -> Unit = {
        if (!hasFineLocation) {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        } else if (state.isRecording) {
            LocationTrackingService.sendAction(
                context,
                LocationTrackingService.ACTION_STOP_RECORDING
            )
        } else {
            showStartSocDialog = true
        }
    }

    val headerBlock: @Composable () -> Unit = {
        CockpitHeader(
            activeBike = activeBike,
            canSwitchBike = !state.isRecording && bikes.size > 1,
            onSwitchBike = { showBikePicker = true },
            isRecording = state.isRecording,
            isAutoPaused = state.isAutoPaused,
            isOverSpeed = isOverSpeed,
            speedLimitKmh = settings.speedLimitKmh,
            hasPermission = hasFineLocation,
            gpsSignal = state.gpsSignal,
            accuracyMeters = state.accuracyMeters,
            isDarkTheme = settings.isDarkTheme,
            onToggleTheme = { AppPreferences.setDarkTheme(!settings.isDarkTheme) },
            onEnableRainLock = { isRainLocked = true }
        )
    }

    val batteryClickHandler: (() -> Unit)? = if (!state.isRecording) {
        { showQuickBatteryDialog = true }
    } else {
        null
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (state.isAutoPaused) {
                    Modifier.pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                if (event.changes.any { it.pressed }) {
                                    val now = System.currentTimeMillis()
                                    if (now - lastInteractionMillis >= 1000L) {
                                        lastInteractionMillis = now
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Modifier
                }
            )
    ) {
    if (!hasFineLocation) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.background)
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            headerBlock()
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
            TripRecordCtaButton(
                hasFineLocation = false,
                isRecording = false,
                isSaving = false,
                height = 52.dp,
                onClick = onCtaClick
            )
        }
    } else if (isLandscape) {
        if (showGmapsHud) {
            // Landscape with Live Google Maps HUD: 58% Left (Speedo + Trip + Battery) | 42% Right (Nav + CTA)
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.background)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(0.58f)
                        .fillMaxHeight()
                        .padding(end = 14.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    headerBlock()

                    if (state.errorMessage != null) {
                        ErrorBanner(message = state.errorMessage.orEmpty())
                    }

                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        val hasCalib = effectivePanelEstimate != null && effectiveDeviationPct != null
                        val responsiveSpeedSize = ((maxHeight.value - if (hasCalib) 56f else 32f) * 0.85f)
                            .coerceIn(64f, 116f)
                            .sp
                        HeroSpeedReadout(
                            speedKmh = state.currentSpeedKmh,
                            fontSize = responsiveSpeedSize,
                            isOverSpeed = isOverSpeed,
                            panelEstimateKmh = effectivePanelEstimate,
                            deviationPct = effectiveDeviationPct
                        )
                    }

                    TripAndBatteryFooter(
                        distanceMeters = state.distanceMeters,
                        elapsedMillis = state.elapsedMillis,
                        displayedSocPct = displayedSocPct,
                        remainingRangeKm = remainingRangeKm,
                        avgWhPerKm = bikeWhPerKm,
                        isLowBattery = isLowBattery,
                        showTrip = settings.showCockpitTrip,
                        showDuration = settings.showCockpitDuration,
                        showBattery = settings.showCockpitBattery,
                        showRange = settings.showCockpitRange,
                        showAvgEfficiency = settings.showCockpitAvgEfficiency,
                        onBatteryClick = batteryClickHandler
                    )
                }

                VerticalDivider(
                    color = palette.border,
                    thickness = 1.dp,
                    modifier = Modifier.fillMaxHeight()
                )

                Column(
                    modifier = Modifier
                        .weight(0.42f)
                        .fillMaxHeight()
                        .padding(start = 14.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        GoogleMapsHudBlock(navHud = navHud, arrowSize = 68.dp, distSize = 32.sp)
                    }

                    TripRecordCtaButton(
                        hasFineLocation = true,
                        isRecording = state.isRecording,
                        isSaving = state.isSaving,
                        height = 46.dp,
                        onClick = onCtaClick
                    )
                }
            }
        } else {
            // Landscape without GMaps HUD: Giant centered speedo, Trip + Battery + CTA anchored cleanly at bottom
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.background)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                headerBlock()

                if (state.errorMessage != null) {
                    ErrorBanner(message = state.errorMessage.orEmpty())
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    val hasCalib = effectivePanelEstimate != null && effectiveDeviationPct != null
                    val responsiveSpeedSize = ((maxHeight.value - if (hasCalib) 58f else 34f) * 0.85f)
                        .coerceIn(68f, 128f)
                        .sp
                    HeroSpeedReadout(
                        speedKmh = state.currentSpeedKmh,
                        fontSize = responsiveSpeedSize,
                        isOverSpeed = isOverSpeed,
                        panelEstimateKmh = effectivePanelEstimate,
                        deviationPct = effectiveDeviationPct
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    TripAndBatteryFooter(
                        distanceMeters = state.distanceMeters,
                        elapsedMillis = state.elapsedMillis,
                        displayedSocPct = displayedSocPct,
                        remainingRangeKm = remainingRangeKm,
                        avgWhPerKm = bikeWhPerKm,
                        isLowBattery = isLowBattery,
                        showTrip = settings.showCockpitTrip,
                        showDuration = settings.showCockpitDuration,
                        showBattery = settings.showCockpitBattery,
                        showRange = settings.showCockpitRange,
                        showAvgEfficiency = settings.showCockpitAvgEfficiency,
                        onBatteryClick = batteryClickHandler,
                        modifier = Modifier.weight(1f)
                    )
                    TripRecordCtaButton(
                        hasFineLocation = true,
                        isRecording = state.isRecording,
                        isSaving = state.isSaving,
                        height = 50.dp,
                        onClick = onCtaClick,
                        modifier = Modifier.width(220.dp)
                    )
                }
            }
        }
    } else {
        // Portrait Mode
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.background)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            headerBlock()

            if (state.errorMessage != null) {
                ErrorBanner(message = state.errorMessage.orEmpty())
            }
            if (hasFineLocation && !hasBackgroundLocation) {
                BackgroundLocationBanner(
                    onOpenSettings = { openAppLocationSettings(context) }
                )
            }

            if (showGmapsHud) {
                // Portrait 40:60 Vertical Split when GMaps HUD active
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .weight(0.40f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        GoogleMapsHudBlock(navHud = navHud, arrowSize = 72.dp, distSize = 36.sp)
                    }

                    HorizontalDivider(color = palette.border, thickness = 1.dp)

                    Column(
                        modifier = Modifier
                            .weight(0.60f)
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        BoxWithConstraints(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            val hasCalib = effectivePanelEstimate != null && effectiveDeviationPct != null
                            val responsiveSpeedSize = ((maxHeight.value - if (hasCalib) 56f else 32f) * 0.85f)
                                .coerceIn(72f, 116f)
                                .sp
                            HeroSpeedReadout(
                                speedKmh = state.currentSpeedKmh,
                                fontSize = responsiveSpeedSize,
                                isOverSpeed = isOverSpeed,
                                panelEstimateKmh = effectivePanelEstimate,
                                deviationPct = effectiveDeviationPct
                            )
                        }

                        TripAndBatteryFooter(
                            distanceMeters = state.distanceMeters,
                            elapsedMillis = state.elapsedMillis,
                            displayedSocPct = displayedSocPct,
                            remainingRangeKm = remainingRangeKm,
                            avgWhPerKm = bikeWhPerKm,
                            isLowBattery = isLowBattery,
                            showTrip = settings.showCockpitTrip,
                            showDuration = settings.showCockpitDuration,
                            showBattery = settings.showCockpitBattery,
                            showRange = settings.showCockpitRange,
                            showAvgEfficiency = settings.showCockpitAvgEfficiency,
                            onBatteryClick = batteryClickHandler
                        )
                    }
                }
            } else {
                // Portrait without GMaps HUD: Speedo dead center, ONLY Trip + Battery + CTA at bottom
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    val hasCalib = effectivePanelEstimate != null && effectiveDeviationPct != null
                    val responsiveSpeedSize = ((maxHeight.value - if (hasCalib) 62f else 36f) * 0.85f)
                        .coerceIn(84f, 140f)
                        .sp
                    HeroSpeedReadout(
                        speedKmh = state.currentSpeedKmh,
                        fontSize = responsiveSpeedSize,
                        isOverSpeed = isOverSpeed,
                        panelEstimateKmh = effectivePanelEstimate,
                        deviationPct = effectiveDeviationPct
                    )
                }

                TripAndBatteryFooter(
                    distanceMeters = state.distanceMeters,
                    elapsedMillis = state.elapsedMillis,
                    displayedSocPct = displayedSocPct,
                    remainingRangeKm = remainingRangeKm,
                    avgWhPerKm = bikeWhPerKm,
                    isLowBattery = isLowBattery,
                    showTrip = settings.showCockpitTrip,
                    showDuration = settings.showCockpitDuration,
                    showBattery = settings.showCockpitBattery,
                    showRange = settings.showCockpitRange,
                    showAvgEfficiency = settings.showCockpitAvgEfficiency,
                    onBatteryClick = batteryClickHandler
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            TripRecordCtaButton(
                hasFineLocation = true,
                isRecording = state.isRecording,
                isSaving = state.isSaving,
                height = 54.dp,
                onClick = onCtaClick
            )
        }
    }

    if (isRainLocked && hasFineLocation) {
        RainLockOverlay(onUnlocked = { isRainLocked = false })
    }
    }

    if (showQuickBatteryDialog) {
        QuickBatterySyncDialog(
            initialSocPct = bikeLastSoc,
            avgWhPerKm = bikeWhPerKm,
            batteryCapacityWh = bikeCapacityWh,
            onDismiss = { showQuickBatteryDialog = false },
            onSave = { newSoc ->
                showQuickBatteryDialog = false
                if (activeBike?.id == settings.activeBikeId || activeBike == null) {
                    AppPreferences.setLastSocPct(newSoc)
                }
                scope.launch(Dispatchers.IO) {
                    val targetBike = activeBike
                        ?: bikeDao.getBikeByIdOnce(settings.activeBikeId)
                        ?: bikeDao.getAllBikesOnce().firstOrNull()
                    targetBike?.let { bike ->
                        bikeDao.updateBike(bike.copy(lastSocPct = newSoc))
                    }
                    EvSpeedWidgetProvider.requestUpdate(context)
                }
            }
        )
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
private fun CockpitHeader(
    activeBike: BikeEntity?,
    canSwitchBike: Boolean,
    onSwitchBike: () -> Unit,
    isRecording: Boolean,
    isAutoPaused: Boolean,
    isOverSpeed: Boolean,
    speedLimitKmh: Int,
    hasPermission: Boolean,
    gpsSignal: GpsSignalState,
    accuracyMeters: Float?,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onEnableRainLock: () -> Unit
) {
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .clickable(enabled = canSwitchBike) { onSwitchBike() }
        ) {
            Text(
                text = "EV SPEED",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 2.4.sp
                ),
                color = palette.textPrimary
            )
            if (activeBike != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = activeBike.name,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.accentText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (canSwitchBike) {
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
            if (isOverSpeed && speedLimitKmh > 0) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(palette.danger)
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "${strings.speedAlertPrefix} >= $speedLimitKmh",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.onDanger
                    )
                }
            } else if (isRecording) {
                RecordingStatusBadge(isAutoPaused = isAutoPaused)
            }
            GpsStatusChip(
                hasPermission = hasPermission,
                gpsSignal = gpsSignal,
                accuracyMeters = accuracyMeters
            )
            if (hasPermission) {
                IconButton(
                    onClick = onEnableRainLock,
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.LockOpen,
                        contentDescription = strings.rainLockAction,
                        tint = palette.textSecondary
                    )
                }
            }
            IconButton(
                onClick = onToggleTheme,
                modifier = Modifier.size(38.dp)
            ) {
                Icon(
                    imageVector = if (isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                    contentDescription = if (isDarkTheme) strings.switchToLight else strings.switchToDark,
                    tint = palette.textSecondary
                )
            }
        }
    }
}

@Composable
private fun HeroSpeedReadout(
    speedKmh: Float,
    fontSize: TextUnit,
    isOverSpeed: Boolean,
    panelEstimateKmh: Float?,
    deviationPct: Float?
) {
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = Formatters.formatSpeedInt(speedKmh),
            style = TabularHeroStyle.copy(
                fontSize = fontSize,
                lineHeight = fontSize,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            color = if (isOverSpeed) palette.danger else palette.textPrimary,
            maxLines = 1
        )
        Text(
            text = strings.speedUnit,
            style = MaterialTheme.typography.titleMedium,
            color = palette.textSecondary,
            maxLines = 1
        )
        if (panelEstimateKmh != null && deviationPct != null) {
            val sign = if (deviationPct >= 0f) "+" else ""
            Text(
                text = "${strings.panelSpeedApproxPrefix} ${Formatters.formatSpeedInt(panelEstimateKmh)} ${strings.speedUnit} ($sign${deviationPct.roundToInt()}%)",
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = palette.textSecondary,
                maxLines = 1,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

@Composable
private fun GoogleMapsHudBlock(
    navHud: NavigationHudState,
    arrowSize: Dp,
    distSize: TextUnit
) {
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
    ) {
        ManeuverArrowCanvas(
            direction = navHud.direction,
            tint = palette.textPrimary,
            modifier = Modifier.size(arrowSize)
        )

        if (navHud.distanceText.isNotEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = navHud.distanceText,
                style = TabularMetricStyle.copy(
                    fontSize = distSize,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = distSize
                ),
                color = palette.textPrimary,
                maxLines = 1
            )
        }

        if (navHud.instruction.isNotEmpty()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = navHud.instruction,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                color = palette.textPrimary,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        val footerBits = buildList {
            if (navHud.remainingText.isNotEmpty()) add(navHud.remainingText)
            if (navHud.etaText.isNotEmpty()) add("${strings.etaShortLabel} ${navHud.etaText}")
        }
        if (footerBits.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(
                color = palette.border,
                thickness = 1.dp,
                modifier = Modifier.fillMaxWidth(0.7f)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = footerBits.joinToString("  ·  "),
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ManeuverArrowCanvas(
    direction: ManeuverDirection,
    tint: Color,
    modifier: Modifier = Modifier
) {
    val path = remember { Path() }
    val head = remember { Path() }
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.11f, cap = StrokeCap.Square, join = StrokeJoin.Miter)
        path.reset()
        head.reset()

        when (direction) {
            ManeuverDirection.RIGHT, ManeuverDirection.SHARP_RIGHT -> {
                path.moveTo(w * 0.30f, h * 0.84f)
                path.lineTo(w * 0.30f, h * 0.36f)
                path.lineTo(w * 0.78f, h * 0.36f)
                drawPath(path, tint, style = stroke)
                head.moveTo(w * 0.60f, h * 0.18f)
                head.lineTo(w * 0.80f, h * 0.36f)
                head.lineTo(w * 0.60f, h * 0.54f)
                drawPath(head, tint, style = stroke)
            }

            ManeuverDirection.LEFT, ManeuverDirection.SHARP_LEFT -> {
                path.moveTo(w * 0.70f, h * 0.84f)
                path.lineTo(w * 0.70f, h * 0.36f)
                path.lineTo(w * 0.22f, h * 0.36f)
                drawPath(path, tint, style = stroke)
                head.moveTo(w * 0.40f, h * 0.18f)
                head.lineTo(w * 0.20f, h * 0.36f)
                head.lineTo(w * 0.40f, h * 0.54f)
                drawPath(head, tint, style = stroke)
            }

            ManeuverDirection.SLIGHT_RIGHT -> {
                path.moveTo(w * 0.32f, h * 0.84f)
                path.lineTo(w * 0.32f, h * 0.52f)
                path.lineTo(w * 0.72f, h * 0.22f)
                drawPath(path, tint, style = stroke)
                head.moveTo(w * 0.52f, h * 0.18f)
                head.lineTo(w * 0.74f, h * 0.20f)
                head.lineTo(w * 0.72f, h * 0.42f)
                drawPath(head, tint, style = stroke)
            }

            ManeuverDirection.SLIGHT_LEFT -> {
                path.moveTo(w * 0.68f, h * 0.84f)
                path.lineTo(w * 0.68f, h * 0.52f)
                path.lineTo(w * 0.28f, h * 0.22f)
                drawPath(path, tint, style = stroke)
                head.moveTo(w * 0.48f, h * 0.18f)
                head.lineTo(w * 0.26f, h * 0.20f)
                head.lineTo(w * 0.28f, h * 0.42f)
                drawPath(head, tint, style = stroke)
            }

            ManeuverDirection.UTURN -> {
                path.moveTo(w * 0.68f, h * 0.84f)
                path.lineTo(w * 0.68f, h * 0.32f)
                path.lineTo(w * 0.32f, h * 0.32f)
                path.lineTo(w * 0.32f, h * 0.68f)
                drawPath(path, tint, style = stroke)
                head.moveTo(w * 0.18f, h * 0.54f)
                head.lineTo(w * 0.32f, h * 0.70f)
                head.lineTo(w * 0.46f, h * 0.54f)
                drawPath(head, tint, style = stroke)
            }

            ManeuverDirection.ROUNDABOUT -> {
                drawCircle(
                    color = tint,
                    radius = w * 0.20f,
                    center = Offset(w * 0.50f, h * 0.48f),
                    style = stroke
                )
                drawLine(tint, Offset(w * 0.50f, h * 0.68f), Offset(w * 0.50f, h * 0.86f), strokeWidth = w * 0.11f)
                drawLine(tint, Offset(w * 0.64f, h * 0.34f), Offset(w * 0.80f, h * 0.18f), strokeWidth = w * 0.11f)
            }

            ManeuverDirection.ARRIVE -> {
                drawCircle(
                    color = tint,
                    radius = w * 0.24f,
                    center = Offset(w * 0.50f, h * 0.44f),
                    style = stroke
                )
                drawCircle(
                    color = tint,
                    radius = w * 0.08f,
                    center = Offset(w * 0.50f, h * 0.44f)
                )
                drawLine(tint, Offset(w * 0.50f, h * 0.68f), Offset(w * 0.50f, h * 0.86f), strokeWidth = w * 0.11f)
            }

            else -> {
                path.moveTo(w * 0.50f, h * 0.84f)
                path.lineTo(w * 0.50f, h * 0.20f)
                drawPath(path, tint, style = stroke)
                head.moveTo(w * 0.28f, h * 0.40f)
                head.lineTo(w * 0.50f, h * 0.18f)
                head.lineTo(w * 0.72f, h * 0.40f)
                drawPath(head, tint, style = stroke)
            }
        }
    }
}

@Composable
private fun TripAndBatteryFooter(
    distanceMeters: Double,
    elapsedMillis: Long,
    displayedSocPct: Int,
    remainingRangeKm: Double,
    avgWhPerKm: Double,
    isLowBattery: Boolean,
    showTrip: Boolean,
    showDuration: Boolean,
    showBattery: Boolean,
    showRange: Boolean,
    showAvgEfficiency: Boolean,
    modifier: Modifier = Modifier,
    onBatteryClick: (() -> Unit)? = null
) {
    if (!showTrip && !showDuration && !showBattery && !showRange && !showAvgEfficiency) {
        return
    }
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    val filledSegments = (displayedSocPct / 10f).roundToInt().coerceIn(0, 10)
    val segmentColor = if (isLowBattery) palette.danger else palette.textPrimary

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (showTrip || showDuration) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                if (showTrip) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = strings.tripLabel.uppercase(),
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textSecondary,
                            modifier = Modifier.padding(bottom = 2.dp)
                        )
                        Text(
                            text = Formatters.formatDistanceKm(distanceMeters),
                            style = TabularMetricStyle.copy(fontSize = 24.sp, fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                        Text(
                            text = "km",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textSecondary,
                            modifier = Modifier.padding(bottom = 2.dp)
                        )
                    }
                }
                if (showDuration) {
                    Text(
                        text = Formatters.formatDuration(elapsedMillis),
                        style = TabularMetricStyle.copy(fontSize = 18.sp, fontWeight = FontWeight.Medium),
                        color = if (elapsedMillis > 0L) palette.textPrimary else palette.textSecondary,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                }
            }
        }

        if (showRange || showAvgEfficiency) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showRange) {
                    Text(
                        text = "${strings.rangeEstLabel} ~${remainingRangeKm.roundToInt()} km",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = palette.accentText,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                if (showAvgEfficiency) {
                    Text(
                        text = "${avgWhPerKm.roundToInt()} Wh/km",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = palette.textSecondary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        if (showBattery) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(4.dp))
                    .then(
                        if (onBatteryClick != null) Modifier.clickable(onClick = onBatteryClick)
                        else Modifier
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .border(1.dp, palette.border, RoundedCornerShape(4.dp))
                        .background(palette.background, RoundedCornerShape(4.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    for (index in 0 until 10) {
                        val filled = index < filledSegments
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(14.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(if (filled) segmentColor else palette.surface)
                        )
                    }
                }

                Text(
                    text = "$displayedSocPct%",
                    style = TabularMetricStyle.copy(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
                    color = if (isLowBattery) palette.danger else palette.textPrimary
                )
            }
        }
    }
}

@Composable
private fun TripRecordCtaButton(
    hasFineLocation: Boolean,
    isRecording: Boolean,
    isSaving: Boolean,
    height: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    Button(
        onClick = onClick,
        enabled = !isSaving,
        shape = RoundedCornerShape(4.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (isRecording) palette.danger else palette.accent,
            contentColor = if (isRecording) palette.onDanger else palette.onAccent,
            disabledContainerColor = palette.surface,
            disabledContentColor = palette.textSecondary
        ),
        modifier = modifier
            .fillMaxWidth()
            .height(height)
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

@Composable
private fun ErrorBanner(message: String) {
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = palette.surface,
        border = BorderStroke(1.dp, palette.danger),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textPrimary,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = { TrackingRepository.clearError() }) {
                Text(strings.closeAction, color = palette.accent)
            }
        }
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
    BatterySocSliderDialog(
        title = strings.startSocDialogTitle,
        body = strings.startSocDialogBody,
        initialSocPct = initialSocPct,
        avgWhPerKm = avgWhPerKm,
        batteryCapacityWh = batteryCapacityWh,
        showPresets = false,
        confirmLabel = strings.startNowAction,
        dismissLabel = strings.skipSocAction,
        dismissColor = palette.textSecondary,
        onDismissRequest = onDismiss,
        onDismissClick = onSkip,
        onConfirm = onStartWithSoc
    )
}

@Composable
private fun QuickBatterySyncDialog(
    initialSocPct: Int,
    avgWhPerKm: Double,
    batteryCapacityWh: Double,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit
) {
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    BatterySocSliderDialog(
        title = strings.quickBatterySyncTitle,
        body = strings.quickBatterySyncBody,
        initialSocPct = initialSocPct,
        avgWhPerKm = avgWhPerKm,
        batteryCapacityWh = batteryCapacityWh,
        showPresets = true,
        confirmLabel = strings.saveAction,
        dismissLabel = strings.cancelAction,
        dismissColor = palette.textPrimary,
        onDismissRequest = onDismiss,
        onDismissClick = onDismiss,
        onConfirm = onSave
    )
}

@Composable
private fun BatterySocSliderDialog(
    title: String,
    body: String,
    initialSocPct: Int,
    avgWhPerKm: Double,
    batteryCapacityWh: Double,
    showPresets: Boolean,
    confirmLabel: String,
    dismissLabel: String,
    dismissColor: Color,
    onDismissRequest: () -> Unit,
    onDismissClick: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    var socFloat by remember(initialSocPct) { mutableFloatStateOf(initialSocPct.coerceIn(0, 100).toFloat()) }
    val socInt = socFloat.roundToInt().coerceIn(0, 100)
    val estRange = EvRangeMath.estimateRemainingRangeKm(
        currentSocPct = socInt,
        whPerKm = avgWhPerKm,
        capacityWh = batteryCapacityWh
    )

    AlertDialog(
        onDismissRequest = onDismissRequest,
        shape = RoundedCornerShape(4.dp),
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = body,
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
                        color = palette.accentText
                    )
                    Text(
                        text = "${strings.rangeEstLabel}: ${estRange.roundToInt()} km (${avgWhPerKm.roundToInt()} Wh/km)",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = palette.textPrimary
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { socFloat = (socInt - 1).coerceIn(0, 100).toFloat() },
                        enabled = socInt > 0,
                        shape = RoundedCornerShape(4.dp),
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Text("-", color = palette.textPrimary)
                    }
                    Slider(
                        value = socFloat,
                        onValueChange = { socFloat = it },
                        valueRange = 0f..100f,
                        colors = SliderDefaults.colors(
                            thumbColor = palette.accent,
                            activeTrackColor = palette.accent,
                            inactiveTrackColor = palette.background
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = { socFloat = (socInt + 1).coerceIn(0, 100).toFloat() },
                        enabled = socInt < 100,
                        shape = RoundedCornerShape(4.dp),
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Text("+", color = palette.textPrimary)
                    }
                }

                if (showPresets) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(50, 80, 100).forEach { preset ->
                            OutlinedButton(
                                onClick = { socFloat = preset.toFloat() },
                                shape = RoundedCornerShape(4.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (socInt == preset) palette.accent else palette.border
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                            ) {
                                Text(
                                    text = "$preset%",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    color = if (socInt == preset) palette.accentText else palette.textPrimary
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(socInt) }) {
                Text(confirmLabel, color = palette.accentText)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissClick) {
                Text(dismissLabel, color = dismissColor)
            }
        }
    )
}

@Composable
private fun RainLockOverlay(
    onUnlocked: () -> Unit
) {
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    val haptic = LocalHapticFeedback.current
    var isHolding by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isHolding) {
        if (!isHolding) {
            progress = 0f
            return@LaunchedEffect
        }
        val startMs = System.currentTimeMillis()
        val targetMs = 2000L
        while (isActive && isHolding) {
            val elapsed = System.currentTimeMillis() - startMs
            val p = (elapsed.toFloat() / targetMs.toFloat()).coerceIn(0f, 1f)
            progress = p
            if (p >= 1f) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onUnlocked()
                break
            }
            delay(16L)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        event.changes.forEach { it.consume() }
                    }
                }
            }
    ) {
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = palette.surface.copy(alpha = 0.94f),
            border = BorderStroke(1.dp, palette.accent),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 24.dp, vertical = 24.dp)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            isHolding = true
                            try {
                                awaitRelease()
                            } finally {
                                isHolding = false
                            }
                        }
                    )
                }
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = strings.rainLockHint,
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textPrimary
                    )
                }
                LinearProgressIndicator(
                    progress = { progress },
                    color = palette.accent,
                    trackColor = palette.background,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                )
            }
        }
    }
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
        shape = RoundedCornerShape(4.dp),
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        title = { Text(strings.switchBikeTitle) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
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
            .padding(horizontal = 8.dp, vertical = 5.dp),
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
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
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
private fun PermissionCard(onGrantClick: () -> Unit) {
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    Surface(
        shape = RoundedCornerShape(4.dp),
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
                Text(strings.grantLocationCta, color = palette.accentText)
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
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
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
                Text(strings.settingsAction, color = palette.accentText)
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
