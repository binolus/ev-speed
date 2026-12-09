package com.evspeed.app.tracking

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.evspeed.app.MainActivity
import com.evspeed.app.R
import com.evspeed.app.data.AppDatabase
import com.evspeed.app.data.AppLanguage
import com.evspeed.app.data.AppPreferences
import com.evspeed.app.data.ReverseGeocoderHelper
import com.evspeed.app.data.RoutePointCodec
import com.evspeed.app.data.TripEntity
import com.evspeed.app.service.ServiceReminderNotifier
import com.evspeed.app.widget.EvSpeedWidgetProvider
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

class LocationTrackingService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var fusedClient: FusedLocationProviderClient
    private val speedFilter = SpeedFilter()
    private val autoPauseTracker = AutoPauseTracker()

    private var isLocationUpdatesActive = false
    private var isPassiveRequested = false
    private var isSavingTrip = false
    private var isRecording = false
    private var recordingStartMillis = 0L
    private var activeElapsedMillis = 0L
    private var lastTickMillis = 0L
    private var lastLocationFixMillis = 0L
    private var lastReportedSpeedKmh = 0f
    private var activeStartSocPct: Int? = null
    private var activeBikeId: Long = 1L
    private var lastKnownLat: Double? = null
    private var lastKnownLng: Double? = null
    private var tickerJob: Job? = null

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            val location = result.lastLocation ?: return
            lastKnownLat = location.latitude
            lastKnownLng = location.longitude

            val accuracy = if (location.hasAccuracy()) location.accuracy else null
            val rawSpeed = if (location.hasSpeed()) location.speed else null
            val altitude = if (location.hasAltitude()) location.altitude else null
            val now = System.currentTimeMillis()
            lastLocationFixMillis = now

            val signalState = when {
                accuracy == null -> GpsSignalState.SEARCHING
                accuracy > 35f -> GpsSignalState.WEAK
                else -> GpsSignalState.READY
            }

            val telemetry = speedFilter.processSample(
                lat = location.latitude,
                lng = location.longitude,
                rawSpeedMps = rawSpeed,
                accuracyMeters = accuracy,
                timestampMillis = now,
                recordRoute = isRecording
            )

            lastReportedSpeedKmh = telemetry.speedKmh
            val settings = AppPreferences.settings.value
            val isPaused = if (isRecording) {
                autoPauseTracker.update(
                    enabled = settings.autoPauseEnabled,
                    pauseDelaySec = settings.autoPauseThresholdSec,
                    speedKmh = telemetry.speedKmh,
                    nowMillis = now
                )
            } else {
                false
            }

            val computedAvg = if (isRecording && activeElapsedMillis >= 1000L && telemetry.distanceMeters > 0.0) {
                (telemetry.distanceMeters / 1000.0 / (activeElapsedMillis / 3_600_000.0)).toFloat()
            } else if (isRecording) {
                telemetry.avgSpeedKmh
            } else {
                0f
            }

            TrackingRepository.updateState { current ->
                current.copy(
                    isRecording = isRecording,
                    isAutoPaused = isPaused,
                    currentSpeedKmh = telemetry.speedKmh,
                    distanceMeters = if (isRecording) telemetry.distanceMeters else 0.0,
                    topSpeedKmh = if (isRecording) telemetry.topSpeedKmh else 0f,
                    avgSpeedKmh = computedAvg,
                    accuracyMeters = accuracy,
                    altitudeMeters = altitude ?: current.altitudeMeters,
                    lastLat = location.latitude,
                    lastLng = location.longitude,
                    gpsSignal = signalState,
                    activePoints = if (isRecording && telemetry.pointAdded) {
                        speedFilter.getRecordedPoints()
                    } else {
                        current.activePoints
                    },
                    errorMessage = null
                )
            }

            if (isRecording) {
                updateNotification(
                    speedKmh = telemetry.speedKmh,
                    distanceMeters = telemetry.distanceMeters,
                    isAutoPaused = isPaused
                )
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        fusedClient = LocationServices.getFusedLocationProviderClient(this)
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        AppPreferences.init(applicationContext)
        when (intent?.action) {
            ACTION_START_PASSIVE -> startPassiveListening()
            ACTION_STOP_PASSIVE -> stopPassiveIfIdle()
            ACTION_START_RECORDING -> {
                val rawSoc = intent.getIntExtra(EXTRA_START_SOC_PCT, -1)
                val bikeIdExtra = intent.getLongExtra(
                    EXTRA_BIKE_ID,
                    AppPreferences.settings.value.activeBikeId
                )
                startRecording(
                    startSocPct = rawSoc.takeIf { it in 0..100 },
                    bikeId = bikeIdExtra.coerceAtLeast(1L)
                )
            }
            ACTION_STOP_RECORDING -> stopRecordingAndSave()
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        stopLocationUpdates()
        tickerJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun hasLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun startPassiveListening() {
        isPassiveRequested = true
        if (!hasLocationPermission()) {
            TrackingRepository.updateState {
                it.copy(gpsSignal = GpsSignalState.PERMISSION_REQUIRED)
            }
            return
        }
        if (!isLocationUpdatesActive) {
            requestLocationUpdates()
        }
    }

    private fun stopPassiveIfIdle() {
        isPassiveRequested = false
        if (!isRecording && !isSavingTrip) {
            stopLocationUpdates()
            stopSelf()
        }
    }

    private fun startRecording(startSocPct: Int? = null, bikeId: Long = 1L) {
        val isEnglish = AppPreferences.settings.value.language == AppLanguage.EN
        if (!hasLocationPermission()) {
            TrackingRepository.updateState {
                it.copy(
                    gpsSignal = GpsSignalState.PERMISSION_REQUIRED,
                    errorMessage = if (isEnglish) {
                        "Precise location permission is required to record routes."
                    } else {
                        "Izin lokasi presisi dibutuhkan untuk merekam rute."
                    }
                )
            }
            stopSelf()
            return
        }

        if (isRecording) return

        val notification = buildNotification(speedKmh = 0f, distanceMeters = 0.0, isAutoPaused = false)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (_: Exception) {
            TrackingRepository.updateState {
                it.copy(
                    isRecording = false,
                    gpsSignal = GpsSignalState.PERMISSION_REQUIRED,
                    errorMessage = if (isEnglish) {
                        "Unable to start background tracking. Open EV Speed and grant location permission."
                    } else {
                        "Gagal memulai perekaman latar belakang. Buka EV Speed dan aktifkan izin lokasi."
                    }
                )
            }
            EvSpeedWidgetProvider.requestUpdate(this)
            stopSelf()
            return
        }

        val now = System.currentTimeMillis()
        recordingStartMillis = now
        activeElapsedMillis = 0L
        lastTickMillis = now
        lastLocationFixMillis = 0L
        lastReportedSpeedKmh = 0f
        activeStartSocPct = startSocPct
        activeBikeId = bikeId
        autoPauseTracker.reset()
        isRecording = true
        speedFilter.reset(startTimeMillis = now)

        if (startSocPct != null) {
            AppPreferences.setLastSocPct(startSocPct)
            serviceScope.launch(Dispatchers.IO) {
                val bikeDao = AppDatabase.getInstance(applicationContext).bikeDao()
                bikeDao.getBikeByIdOnce(bikeId)?.let { bike ->
                    bikeDao.updateBike(bike.copy(lastSocPct = startSocPct))
                }
            }
        }

        requestLocationUpdates()
        TrackingRepository.updateState {
            it.copy(
                isRecording = true,
                isSaving = false,
                isAutoPaused = false,
                distanceMeters = 0.0,
                elapsedMillis = 0L,
                topSpeedKmh = 0f,
                avgSpeedKmh = 0f,
                activeStartSocPct = startSocPct,
                activeBikeId = bikeId,
                activePoints = emptyList(),
                errorMessage = null
            )
        }
        startTicker()
        EvSpeedWidgetProvider.requestUpdate(this)
    }

    private fun stopRecordingAndSave() {
        if (!isRecording) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }

        isRecording = false
        tickerJob?.cancel()
        val endMillis = System.currentTimeMillis()
        val totalWallMillis = (endMillis - recordingStartMillis).coerceAtLeast(1000L)
        val effectiveDurationMillis = if (activeElapsedMillis >= 1000L) activeElapsedMillis else totalWallMillis
        val points = speedFilter.getRecordedPoints()
        val distanceMeters = speedFilter.getDistanceMeters()
        val topSpeedKmh = speedFilter.getTopSpeedKmh()
        val avgSpeedKmh = if (distanceMeters > 0.0) {
            (distanceMeters / 1000.0 / (effectiveDurationMillis / 3_600_000.0)).toFloat()
        } else {
            0f
        }

        if (points.isEmpty() && lastKnownLat == null) {
            val isEnglish = AppPreferences.settings.value.language == AppLanguage.EN
            activeStartSocPct = null
            autoPauseTracker.reset()
            TrackingRepository.updateState {
                it.copy(
                    isRecording = false,
                    isSaving = false,
                    isAutoPaused = false,
                    distanceMeters = 0.0,
                    elapsedMillis = 0L,
                    topSpeedKmh = 0f,
                    avgSpeedKmh = 0f,
                    activeStartSocPct = null,
                    activePoints = emptyList(),
                    errorMessage = if (isEnglish) {
                        "No GPS coordinates recorded yet. Ensure GPS signal is active outdoors."
                    } else {
                        "Belum ada koordinat GPS yang terekam. Pastikan sinyal GPS aktif di area terbuka."
                    }
                )
            }
            EvSpeedWidgetProvider.requestUpdate(this)
            stopForeground(STOP_FOREGROUND_REMOVE)
            if (!isPassiveRequested) {
                stopLocationUpdates()
                stopSelf()
            }
            return
        }

        val recordedStartSoc = activeStartSocPct
        val tripBikeId = activeBikeId
        val tripStartMillis = recordingStartMillis
        activeStartSocPct = null
        autoPauseTracker.reset()

        val startLat = points.firstOrNull()?.lat ?: lastKnownLat ?: 0.0
        val startLng = points.firstOrNull()?.lng ?: lastKnownLng ?: 0.0
        val endLat = points.lastOrNull()?.lat ?: startLat
        val endLng = points.lastOrNull()?.lng ?: startLng
        val effectivePoints = if (points.isNotEmpty()) {
            points
        } else {
            listOf(
                com.evspeed.app.data.RoutePoint(
                    lat = startLat,
                    lng = startLng,
                    speedKmh = 0f,
                    timestampMillis = endMillis
                )
            )
        }

        TrackingRepository.updateState {
            it.copy(
                isRecording = false,
                isSaving = true,
                isAutoPaused = false,
                distanceMeters = 0.0,
                elapsedMillis = 0L,
                topSpeedKmh = 0f,
                avgSpeedKmh = 0f,
                activeStartSocPct = null,
                activePoints = emptyList()
            )
        }

        if (!isPassiveRequested) {
            stopLocationUpdates()
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        isSavingTrip = true

        val db = AppDatabase.getInstance(applicationContext)
        val dao = db.tripDao()
        val bikeDao = db.bikeDao()
        val appContext = applicationContext
        val isEnglish = AppPreferences.settings.value.language == AppLanguage.EN

        serviceScope.launch(Dispatchers.IO) {
            try {
                val activeBike = bikeDao.getBikeByIdOnce(tripBikeId)
                val fallbackSettings = AppPreferences.settings.value
                val whPerKm = activeBike?.avgWhPerKm ?: fallbackSettings.avgWhPerKm
                val capWh = activeBike?.batteryCapacityWh ?: fallbackSettings.batteryCapacityWh

                val computedEndSoc = recordedStartSoc?.let { startSoc ->
                    EvRangeMath.estimateRemainingSocPct(
                        startSocPct = startSoc,
                        distanceKm = distanceMeters / 1000.0,
                        whPerKm = whPerKm,
                        capacityWh = capWh
                    )
                }
                if (computedEndSoc != null) {
                    AppPreferences.setLastSocPct(computedEndSoc)
                    if (activeBike != null) {
                        bikeDao.updateBike(activeBike.copy(lastSocPct = computedEndSoc))
                    }
                }

                val placeholderStart = if (isEnglish) "Resolving origin..." else "Mencari lokasi awal..."
                val placeholderEnd = if (isEnglish) "Resolving destination..." else "Mencari lokasi tujuan..."
                val entity = TripEntity(
                    startedAtMillis = tripStartMillis,
                    endedAtMillis = endMillis,
                    distanceMeters = distanceMeters,
                    durationMillis = effectiveDurationMillis,
                    avgSpeedKmh = avgSpeedKmh,
                    topSpeedKmh = topSpeedKmh,
                    startLat = startLat,
                    startLng = startLng,
                    endLat = endLat,
                    endLng = endLng,
                    startAddress = placeholderStart,
                    endAddress = placeholderEnd,
                    routeJson = RoutePointCodec.encode(effectivePoints),
                    startSocPct = recordedStartSoc,
                    endSocPct = computedEndSoc,
                    bikeId = tripBikeId
                )
                val insertedId = dao.insertTrip(entity)

                TrackingRepository.updateState { it.copy(isSaving = false) }
                TrackingRepository.emitSavedTrip(insertedId)
                EvSpeedWidgetProvider.requestUpdate(appContext)

                val startName = ReverseGeocoderHelper.resolvePlaceName(appContext, startLat, startLng)
                val endName = ReverseGeocoderHelper.resolvePlaceName(appContext, endLat, endLng)
                dao.updateAddresses(insertedId, startName, endName)
                ServiceReminderNotifier.checkAndNotify(appContext)
            } finally {
                withContext(Dispatchers.Main.immediate) {
                    isSavingTrip = false
                    if (!isRecording && !isPassiveRequested) {
                        stopLocationUpdates()
                        stopSelf()
                    }
                }
            }
        }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = serviceScope.launch {
            while (isActive && isRecording) {
                delay(1000L)
                if (!isRecording) break
                val now = System.currentTimeMillis()
                val delta = (now - lastTickMillis).coerceIn(0L, 5000L)
                lastTickMillis = now

                val settings = AppPreferences.settings.value
                val isStaleGps = lastLocationFixMillis == 0L || (now - lastLocationFixMillis) >= STALE_GPS_TIMEOUT_MS
                if (isStaleGps) {
                    lastReportedSpeedKmh = 0f
                }
                val isPaused = autoPauseTracker.update(
                    enabled = settings.autoPauseEnabled,
                    pauseDelaySec = settings.autoPauseThresholdSec,
                    speedKmh = lastReportedSpeedKmh,
                    nowMillis = now
                )
                if (!isPaused) {
                    activeElapsedMillis += delta
                }

                val dist = speedFilter.getDistanceMeters()
                val avg = if (activeElapsedMillis >= 1000L && dist > 0.0) {
                    (dist / 1000.0 / (activeElapsedMillis / 3_600_000.0)).toFloat()
                } else {
                    0f
                }

                TrackingRepository.updateState {
                    it.copy(
                        elapsedMillis = activeElapsedMillis,
                        isAutoPaused = isPaused,
                        avgSpeedKmh = avg,
                        currentSpeedKmh = if (isStaleGps) 0f else it.currentSpeedKmh
                    )
                }
            }
        }
    }

    private fun requestLocationUpdates() {
        if (isLocationUpdatesActive) return
        if (!hasLocationPermission()) return

        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1000L)
            .setMinUpdateIntervalMillis(500L)
            .setWaitForAccurateLocation(false)
            .build()

        try {
            fusedClient.requestLocationUpdates(request, locationCallback, Looper.getMainLooper())
            isLocationUpdatesActive = true
        } catch (_: SecurityException) {
            TrackingRepository.updateState {
                it.copy(gpsSignal = GpsSignalState.PERMISSION_REQUIRED)
            }
        }
    }

    private fun stopLocationUpdates() {
        if (!isLocationUpdatesActive) return
        fusedClient.removeLocationUpdates(locationCallback)
        isLocationUpdatesActive = false
    }

    private fun ensureNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val existing = manager.getNotificationChannel(CHANNEL_ID)
        if (existing == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Perekaman Rute GPS",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Menampilkan status perekaman kecepatan dan rute EV Speed di latar belakang."
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun updateNotification(speedKmh: Float, distanceMeters: Double, isAutoPaused: Boolean) {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        manager.notify(NOTIFICATION_ID, buildNotification(speedKmh, distanceMeters, isAutoPaused))
    }

    private fun buildNotification(
        speedKmh: Float,
        distanceMeters: Double,
        isAutoPaused: Boolean
    ): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, LocationTrackingService::class.java).apply {
            action = ACTION_STOP_RECORDING
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val isEnglish = AppPreferences.settings.value.language == AppLanguage.EN
        val unit = if (isEnglish) "km/h" else "km/j"
        val speedText = String.format(Locale.US, "%.0f %s", speedKmh, unit)
        val distText = String.format(Locale.US, "%.2f km", distanceMeters / 1000.0)
        val pauseLabel = if (isAutoPaused) {
            if (isEnglish) " • Paused" else " • Jeda"
        } else {
            ""
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(if (isEnglish) "EV Speed recording route" else "EV Speed merekam rute")
            .setContentText("$speedText  •  $distText$pauseLabel")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(contentPendingIntent)
            .addAction(0, if (isEnglish) "Stop & Save" else "Stop & Simpan", stopPendingIntent)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "ev_speed_tracking"
        private const val NOTIFICATION_ID = 101
        private const val STALE_GPS_TIMEOUT_MS = 5_000L

        const val ACTION_START_PASSIVE = "com.evspeed.app.action.START_PASSIVE"
        const val ACTION_STOP_PASSIVE = "com.evspeed.app.action.STOP_PASSIVE"
        const val ACTION_START_RECORDING = "com.evspeed.app.action.START_RECORDING"
        const val ACTION_STOP_RECORDING = "com.evspeed.app.action.STOP_RECORDING"
        const val EXTRA_START_SOC_PCT = "com.evspeed.app.extra.START_SOC_PCT"
        const val EXTRA_BIKE_ID = "com.evspeed.app.extra.BIKE_ID"

        fun sendAction(
            context: Context,
            action: String,
            foreground: Boolean = false,
            startSocPct: Int? = null,
            bikeId: Long? = null
        ) {
            val intent = Intent(context, LocationTrackingService::class.java).apply {
                this.action = action
                if (startSocPct != null) {
                    putExtra(EXTRA_START_SOC_PCT, startSocPct)
                }
                if (bikeId != null) {
                    putExtra(EXTRA_BIKE_ID, bikeId)
                }
            }
            if (foreground) {
                ContextCompat.startForegroundService(context, intent)
            } else {
                context.startService(intent)
            }
        }
    }
}
