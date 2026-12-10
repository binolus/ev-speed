package com.evspeed.app.car

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Rect
import androidx.car.app.AppManager
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarColor
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.core.content.ContextCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class EvSpeedCarCockpitScreen(carContext: CarContext) : Screen(carContext), SurfaceCallback, DefaultLifecycleObserver {

    private val screenScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var surfaceContainer: SurfaceContainer? = null
    private var visibleArea: Rect = Rect()

    private var latestTracking: TrackingUiState = TrackingRepository.uiState.value
    private var latestHud: NavigationHudState = NavigationHudRepository.state.value
    private var latestBike: BikeEntity? = null
    private var lastTemplateRecording: Boolean = false
    private var lastTemplateDark: Boolean = true
    private var lastTemplateLang: AppLanguage = AppLanguage.ID

    init {
        lifecycle.addObserver(this)
    }

    override fun onCreate(owner: LifecycleOwner) {
        AppPreferences.init(carContext)
        NavigationNotificationListener.syncActive(carContext)

        runCatching {
            carContext.getCarService(AppManager::class.java).setSurfaceCallback(this)
        }

        if (hasLocationPermission()) {
            LocationTrackingService.sendAction(carContext, LocationTrackingService.ACTION_START_PASSIVE)
        }

        val bikeDao = AppDatabase.getInstance(carContext).bikeDao()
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
                renderSurface()

                val templateChanged = snap.tracking.isRecording != lastTemplateRecording ||
                    snap.settings.isDarkTheme != lastTemplateDark ||
                    snap.settings.language != lastTemplateLang
                if (templateChanged) {
                    lastTemplateRecording = snap.tracking.isRecording
                    lastTemplateDark = snap.settings.isDarkTheme
                    lastTemplateLang = snap.settings.language
                    invalidate()
                }
            }
        }
    }

    override fun onDestroy(owner: LifecycleOwner) {
        screenScope.cancel()
        runCatching {
            carContext.getCarService(AppManager::class.java).setSurfaceCallback(null)
        }
        surfaceContainer = null
        if (!TrackingRepository.uiState.value.isRecording) {
            LocationTrackingService.sendAction(carContext, LocationTrackingService.ACTION_STOP_PASSIVE)
        }
    }

    override fun onGetTemplate(): Template {
        val settings = AppPreferences.settings.value
        val isEnglish = settings.language == AppLanguage.EN
        val isRecording = TrackingRepository.uiState.value.isRecording

        val recordTitle = when {
            isRecording && isEnglish -> "Stop"
            isRecording -> "Stop"
            isEnglish -> "Start"
            else -> "Mulai"
        }
        val themeTitle = when {
            settings.isDarkTheme && isEnglish -> "Day"
            settings.isDarkTheme -> "Siang"
            isEnglish -> "Night"
            else -> "Malam"
        }

        val recordAction = Action.Builder()
            .setTitle(recordTitle)
            .setBackgroundColor(if (isRecording) CarColor.RED else CarColor.BLUE)
            .setOnClickListener { toggleRecording() }
            .build()

        val themeAction = Action.Builder()
            .setTitle(themeTitle)
            .setOnClickListener {
                AppPreferences.setDarkTheme(!AppPreferences.settings.value.isDarkTheme)
            }
            .build()

        val actionStrip = ActionStrip.Builder()
            .addAction(recordAction)
            .addAction(themeAction)
            .build()

        return NavigationTemplate.Builder()
            .setActionStrip(actionStrip)
            .build()
    }

    private fun toggleRecording() {
        val isRecording = TrackingRepository.uiState.value.isRecording
        if (isRecording) {
            LocationTrackingService.sendAction(
                context = carContext,
                action = LocationTrackingService.ACTION_STOP_RECORDING,
                foreground = false
            )
            return
        }
        if (!hasLocationPermission()) return

        val settings = AppPreferences.settings.value
        val bike = latestBike
        val targetBikeId = bike?.id ?: settings.activeBikeId
        val startSoc = bike?.lastSocPct ?: settings.lastSocPct

        runCatching {
            LocationTrackingService.sendAction(
                context = carContext,
                action = LocationTrackingService.ACTION_START_RECORDING,
                foreground = true,
                startSocPct = startSoc,
                bikeId = targetBikeId
            )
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
                    navHud = latestHud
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
}
