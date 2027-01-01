package com.evspeed.app.car

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Rect
import androidx.car.app.AppManager
import androidx.car.app.CarContext
import androidx.car.app.CarToast
import androidx.car.app.Screen
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarColor
import androidx.car.app.model.CarIcon
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.evspeed.app.R
import com.evspeed.app.data.AppDatabase
import com.evspeed.app.data.AppLanguage
import com.evspeed.app.data.AppPreferences
import com.evspeed.app.data.BikeEntity
import com.evspeed.app.navigation.NavigationHudRepository
import com.evspeed.app.navigation.NavigationHudState
import com.evspeed.app.navigation.NavigationNotificationListener
import com.evspeed.app.tracking.LocationTrackingService
import com.evspeed.app.tracking.TrackingRepository
import com.evspeed.app.tracking.TrackingUiState
import com.evspeed.app.widget.EvSpeedWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class EvSpeedCarCockpitScreen(carContext: CarContext) : Screen(carContext), SurfaceCallback, DefaultLifecycleObserver {

    private val screenScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val lightModeIcon: CarIcon by lazy {
        CarIcon.Builder(IconCompat.createWithResource(carContext, R.drawable.ic_car_light_mode))
            .setTint(CarColor.DEFAULT)
            .build()
    }
    private val darkModeIcon: CarIcon by lazy {
        CarIcon.Builder(IconCompat.createWithResource(carContext, R.drawable.ic_car_dark_mode))
            .setTint(CarColor.DEFAULT)
            .build()
    }
    private val stopIcon: CarIcon by lazy {
        CarIcon.Builder(IconCompat.createWithResource(carContext, R.drawable.ic_car_stop))
            .setTint(CarColor.DEFAULT)
            .build()
    }

    private var surfaceContainer: SurfaceContainer? = null
    private var visibleArea: Rect = Rect()
    private var isScreenStarted: Boolean = false

    private var latestTracking: TrackingUiState = TrackingRepository.uiState.value
    private var latestHud: NavigationHudState = NavigationHudRepository.state.value
    private var latestBike: BikeEntity? = null
    private val themeController = CarDayNightController(initialHostDark = carContext.isDarkMode)
    private var lastTemplateRecording: Boolean = false
    private var lastTemplateDark: Boolean = themeController.isDark
    private var lastTemplateLang: AppLanguage = AppLanguage.ID
    private var awaitingAareStopSync: Boolean = false

    fun onHostDarkModeChanged(isHostDark: Boolean) {
        val changed = themeController.onHostDarkModeChanged(isHostDark)
        if (isScreenStarted) {
            renderSurface()
        }
        val effectiveDark = themeController.isDark
        if (changed || effectiveDark != lastTemplateDark) {
            lastTemplateDark = effectiveDark
            invalidate()
        }
    }

    init {
        lifecycle.addObserver(this)
    }

    override fun onCreate(owner: LifecycleOwner) {
        AppPreferences.init(carContext)
        NavigationNotificationListener.syncActive(carContext)

        runCatching {
            carContext.getCarService(AppManager::class.java).setSurfaceCallback(this)
        }

        val db = AppDatabase.getInstance(carContext)
        val bikeDao = db.bikeDao()
        val tripDao = db.tripDao()

        screenScope.launch {
            TrackingRepository.savedTripEvents.collect { savedTripId ->
                if (!awaitingAareStopSync) return@collect
                awaitingAareStopSync = false

                val syncPayload = withContext(Dispatchers.IO) {
                    val trip = tripDao.observeTripById(savedTripId).first() ?: return@withContext null
                    val bike = bikeDao.getBikeByIdOnce(trip.bikeId)
                        ?: bikeDao.getAllBikesOnce().firstOrNull()
                        ?: return@withContext null
                    val gpsKm = (tripDao.getTotalDistanceMetersByBikeOnce(bike.id) ?: 0.0) / 1000.0
                    Triple(trip, bike, bike.baseOdometerKm + gpsKm)
                } ?: return@collect

                val (trip, bike, totalOdoKm) = syncPayload
                val settingsNow = AppPreferences.settings.value
                screenManager.push(
                    EvSpeedCarPostTripSyncScreen(
                        carContext = carContext,
                        startSocPct = trip.startSocPct,
                        initialEndSocPct = trip.endSocPct ?: bike.lastSocPct,
                        tripDistanceKm = trip.distanceMeters / 1000.0,
                        totalOdometerKm = totalOdoKm,
                        capacityWh = bike.batteryCapacityWh,
                        currentBaselineWhKm = bike.avgWhPerKm,
                        autoCalibrateEnabled = settingsNow.autoCalibrateWhKm,
                        onSave = { newEndSoc, newWhKm ->
                            if (bike.id == AppPreferences.settings.value.activeBikeId) {
                                AppPreferences.setLastSocPct(newEndSoc)
                                if (newWhKm != null) AppPreferences.setAvgWhPerKm(newWhKm)
                            }
                            val appCtx = carContext.applicationContext
                            detachedIoScope.launch {
                                tripDao.updateEndSocAndCalibration(
                                    trip.id,
                                    newEndSoc,
                                    calibrated = newWhKm != null
                                )
                                val freshBike = bikeDao.getBikeByIdOnce(bike.id) ?: bike
                                val updatedWh = newWhKm ?: freshBike.avgWhPerKm
                                bikeDao.updateBike(
                                    freshBike.copy(
                                        lastSocPct = newEndSoc,
                                        avgWhPerKm = updatedWh
                                    )
                                )
                                EvSpeedWidgetProvider.requestUpdate(appCtx)
                            }
                        }
                    )
                )
            }
        }

        screenScope.launch {
            combine(
                TrackingRepository.uiState,
                AppPreferences.settings,
                NavigationHudRepository.state,
                bikeDao.observeAllBikes()
            ) { tracking, settings, hud, bikes ->
                val activeBike = bikes.firstOrNull { it.id == settings.activeBikeId } ?: bikes.firstOrNull()
                CarRenderSnapshot(tracking, settings, hud, activeBike)
            }.collect { snap ->
                latestTracking = snap.tracking
                latestHud = snap.hud
                latestBike = snap.activeBike
                if (awaitingAareStopSync && !snap.tracking.isRecording && !snap.tracking.isSaving && snap.tracking.errorMessage != null) {
                    awaitingAareStopSync = false
                }
                if (isScreenStarted) {
                    renderSurface()
                }

                val effectiveDark = themeController.isDark
                val templateChanged = snap.tracking.isRecording != lastTemplateRecording ||
                    effectiveDark != lastTemplateDark ||
                    snap.settings.language != lastTemplateLang
                if (templateChanged) {
                    lastTemplateRecording = snap.tracking.isRecording
                    lastTemplateDark = effectiveDark
                    lastTemplateLang = snap.settings.language
                    invalidate()
                }
            }
        }
    }

    override fun onStart(owner: LifecycleOwner) {
        isScreenStarted = true
        val hostChanged = themeController.onHostDarkModeChanged(carContext.isDarkMode)
        if (hostChanged || themeController.isDark != lastTemplateDark) {
            lastTemplateDark = themeController.isDark
            invalidate()
        }
        if (hasLocationPermission()) {
            runCatching {
                LocationTrackingService.sendAction(
                    context = carContext,
                    action = LocationTrackingService.ACTION_START_PASSIVE,
                    caller = LocationTrackingService.CALLER_CAR
                )
            }
        }
        renderSurface()
    }

    override fun onStop(owner: LifecycleOwner) {
        isScreenStarted = false
        LocationTrackingService.stopPassiveIfRunning(
            context = carContext,
            caller = LocationTrackingService.CALLER_CAR
        )
    }

    override fun onDestroy(owner: LifecycleOwner) {
        isScreenStarted = false
        screenScope.cancel()
        runCatching {
            carContext.getCarService(AppManager::class.java).setSurfaceCallback(null)
        }
        surfaceContainer = null
        LocationTrackingService.stopPassiveIfRunning(
            context = carContext,
            caller = LocationTrackingService.CALLER_CAR
        )
    }

    override fun onGetTemplate(): Template {
        val settings = AppPreferences.settings.value
        val isEnglish = settings.language == AppLanguage.EN
        val isRecording = TrackingRepository.uiState.value.isRecording

        val effectiveDark = themeController.isDark
        val themeIcon = if (effectiveDark) lightModeIcon else darkModeIcon

        return buildNavigationTemplate(
            isRecording = isRecording,
            isEnglish = isEnglish,
            themeIcon = themeIcon,
            stopIcon = stopIcon,
            onStartClick = { openStartSocScreen() },
            onStopClick = { stopRecording() },
            onToggleTheme = {
                themeController.toggleManual()
                lastTemplateDark = themeController.isDark
                if (isScreenStarted) renderSurface()
                invalidate()
            }
        )
    }

    private fun openStartSocScreen() {
        if (!hasLocationPermission()) {
            val isEnglish = AppPreferences.settings.value.language == AppLanguage.EN
            CarToast.makeText(
                carContext,
                if (isEnglish) "Grant location permission in EV Speed on your phone" else "Aktifkan izin lokasi di EV Speed pada HP",
                CarToast.LENGTH_LONG
            ).show()
            return
        }
        val settings = AppPreferences.settings.value
        val bike = latestBike
        val initialSoc = bike?.lastSocPct ?: settings.lastSocPct
        val whPerKm = bike?.avgWhPerKm ?: settings.avgWhPerKm
        val capacityWh = bike?.batteryCapacityWh ?: settings.batteryCapacityWh
        val targetBikeId = bike?.id ?: settings.activeBikeId

        screenManager.push(
            EvSpeedCarStartSocScreen(
                carContext = carContext,
                initialSocPct = initialSoc,
                avgWhPerKm = whPerKm,
                batteryCapacityWh = capacityWh,
                onStartWithSoc = { chosenSoc ->
                    runCatching {
                        LocationTrackingService.sendAction(
                            context = carContext,
                            action = LocationTrackingService.ACTION_START_RECORDING,
                            foreground = true,
                            startSocPct = chosenSoc,
                            bikeId = targetBikeId
                        )
                    }.onFailure {
                        val isEnglish = AppPreferences.settings.value.language == AppLanguage.EN
                        CarToast.makeText(
                            carContext,
                            if (isEnglish) "Unable to start recording on phone" else "Gagal mulai rekam di HP",
                            CarToast.LENGTH_LONG
                        ).show()
                    }
                }
            )
        )
    }

    private fun stopRecording() {
        awaitingAareStopSync = true
        runCatching {
            LocationTrackingService.sendAction(
                context = carContext,
                action = LocationTrackingService.ACTION_STOP_RECORDING,
                foreground = false
            )
        }.onFailure {
            awaitingAareStopSync = false
            val isEnglish = AppPreferences.settings.value.language == AppLanguage.EN
            CarToast.makeText(
                carContext,
                if (isEnglish) "Unable to stop recording" else "Gagal menghentikan rekaman",
                CarToast.LENGTH_SHORT
            ).show()
        }
    }

    private fun hasLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            carContext,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    override fun onSurfaceAvailable(surfaceContainer: SurfaceContainer) {
        this.surfaceContainer = surfaceContainer
        renderSurface()
    }

    override fun onVisibleAreaChanged(visibleArea: Rect) {
        this.visibleArea = Rect(visibleArea)
        renderSurface()
    }

    override fun onStableAreaChanged(stableArea: Rect) {
        if (visibleArea.isEmpty && !stableArea.isEmpty) {
            visibleArea = Rect(stableArea)
            renderSurface()
        }
    }

    override fun onSurfaceDestroyed(surfaceContainer: SurfaceContainer) {
        if (this.surfaceContainer === surfaceContainer) {
            this.surfaceContainer = null
        }
    }

    private fun renderSurface() {
        val container = surfaceContainer ?: return
        val surface = container.surface ?: return
        if (!surface.isValid) return

        val settings = AppPreferences.settings.value
        runCatching {
            val canvas = surface.lockCanvas(null) ?: return
            try {
                EvSpeedCarSurfaceRenderer.draw(
                    canvas = canvas,
                    visibleArea = visibleArea,
                    tracking = latestTracking,
                    settings = settings,
                    activeBike = latestBike,
                    navHud = latestHud,
                    isDarkOverride = themeController.isDark
                )
            } finally {
                surface.unlockCanvasAndPost(canvas)
            }
        }
    }

    private data class CarRenderSnapshot(
        val tracking: TrackingUiState,
        val settings: com.evspeed.app.data.AppSettings,
        val hud: NavigationHudState,
        val activeBike: BikeEntity?
    )

    companion object {
        private val detachedIoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        internal fun buildNavigationTemplate(
            isRecording: Boolean,
            isEnglish: Boolean,
            themeIcon: CarIcon,
            stopIcon: CarIcon,
            onStartClick: () -> Unit,
            onStopClick: () -> Unit,
            onToggleTheme: () -> Unit
        ): NavigationTemplate {
            val stripBuilder = ActionStrip.Builder()
            if (!isRecording) {
                val startTitle = if (isEnglish) "Start" else "Mulai"
                stripBuilder.addAction(
                    Action.Builder()
                        .setTitle(startTitle)
                        .setOnClickListener(onStartClick)
                        .build()
                )
            } else {
                stripBuilder.addAction(
                    Action.Builder()
                        .setIcon(stopIcon)
                        .setOnClickListener(onStopClick)
                        .build()
                )
            }

            stripBuilder.addAction(
                Action.Builder()
                    .setIcon(themeIcon)
                    .setOnClickListener(onToggleTheme)
                    .build()
            )

            return NavigationTemplate.Builder()
                .setActionStrip(stripBuilder.build())
                .build()
        }
    }
}

internal class CarDayNightController(initialHostDark: Boolean) {
    var hostDarkMode: Boolean = initialHostDark
        private set

    var manualOverride: Boolean? = null
        private set

    val isDark: Boolean
        get() = manualOverride ?: hostDarkMode

    fun onHostDarkModeChanged(isHostDark: Boolean): Boolean {
        if (isHostDark == hostDarkMode) return false
        hostDarkMode = isHostDark
        manualOverride = null
        return true
    }

    fun toggleManual(): Boolean {
        val next = !isDark
        manualOverride = if (next == hostDarkMode) null else next
        return next
    }
}
