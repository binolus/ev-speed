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
import java.util.Locale

class LocationTrackingService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var fusedClient: FusedLocationProviderClient
    private val speedFilter = SpeedFilter()

    private var isLocationUpdatesActive = false
    private var isRecording = false
    private var recordingStartMillis = 0L
    private var activeStartSocPct: Int? = null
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

            TrackingRepository.updateState { current ->
                current.copy(
                    isRecording = isRecording,
                    currentSpeedKmh = telemetry.speedKmh,
                    distanceMeters = if (isRecording) telemetry.distanceMeters else 0.0,
                    topSpeedKmh = if (isRecording) telemetry.topSpeedKmh else 0f,
                    avgSpeedKmh = if (isRecording) telemetry.avgSpeedKmh else 0f,
                    accuracyMeters = accuracy,
                    altitudeMeters = altitude ?: current.altitudeMeters,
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
                    distanceMeters = telemetry.distanceMeters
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
                startRecording(rawSoc.takeIf { it in 0..100 })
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
        if (!isRecording) {
            stopLocationUpdates()
            stopSelf()
        }
    }

    private fun startRecording(startSocPct: Int? = null) {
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

        val now = System.currentTimeMillis()
        recordingStartMillis = now
        activeStartSocPct = startSocPct
        if (startSocPct != null) {
            AppPreferences.setLastSocPct(startSocPct)
        }
        isRecording = true
        speedFilter.reset(startTimeMillis = now)

        val notification = buildNotification(speedKmh = 0f, distanceMeters = 0.0)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        requestLocationUpdates()
        TrackingRepository.updateState {
            it.copy(
                isRecording = true,
                isSaving = false,
                distanceMeters = 0.0,
                elapsedMillis = 0L,
                topSpeedKmh = 0f,
                avgSpeedKmh = 0f,
                activeStartSocPct = startSocPct,
                activePoints = emptyList(),
                errorMessage = null
            )
        }
        startTicker()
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
        val durationMillis = (endMillis - recordingStartMillis).coerceAtLeast(1000L)
        val points = speedFilter.getRecordedPoints()
        val distanceMeters = speedFilter.getDistanceMeters()
        val topSpeedKmh = speedFilter.getTopSpeedKmh()
        val avgSpeedKmh = if (distanceMeters > 0.0) {
            (distanceMeters / 1000.0 / (durationMillis / 3_600_000.0)).toFloat()
        } else {
            0f
        }

        if (points.isEmpty() && lastKnownLat == null) {
            val isEnglish = AppPreferences.settings.value.language == AppLanguage.EN
            activeStartSocPct = null
            TrackingRepository.updateState {
                it.copy(
                    isRecording = false,
                    isSaving = false,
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
            stopForeground(STOP_FOREGROUND_REMOVE)
            return
        }

        val recordedStartSoc = activeStartSocPct
        val settings = AppPreferences.settings.value
        val computedEndSoc = recordedStartSoc?.let { startSoc ->
            EvRangeMath.estimateRemainingSocPct(
                startSocPct = startSoc,
                distanceKm = distanceMeters / 1000.0,
                whPerKm = settings.rideMode.whPerKm,
                capacityWh = settings.batteryCapacityWh
            )
        }
        if (computedEndSoc != null) {
            AppPreferences.setLastSocPct(computedEndSoc)
        }
        activeStartSocPct = null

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
                distanceMeters = 0.0,
                elapsedMillis = 0L,
                topSpeedKmh = 0f,
                avgSpeedKmh = 0f,
                activeStartSocPct = null,
                activePoints = emptyList()
            )
        }

        stopForeground(STOP_FOREGROUND_REMOVE)

        val dao = AppDatabase.getInstance(applicationContext).tripDao()
        val appContext = applicationContext
        val isEnglish = AppPreferences.settings.value.language == AppLanguage.EN

        serviceScope.launch(Dispatchers.IO) {
            val placeholderStart = if (isEnglish) "Resolving origin..." else "Mencari lokasi awal..."
            val placeholderEnd = if (isEnglish) "Resolving destination..." else "Mencari lokasi tujuan..."
            val entity = TripEntity(
                startedAtMillis = recordingStartMillis,
                endedAtMillis = endMillis,
                distanceMeters = distanceMeters,
                durationMillis = durationMillis,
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
                endSocPct = computedEndSoc
            )
            val insertedId = dao.insertTrip(entity)

            TrackingRepository.updateState { it.copy(isSaving = false) }
            TrackingRepository.emitSavedTrip(insertedId)

            val startName = ReverseGeocoderHelper.resolvePlaceName(appContext, startLat, startLng)
            val endName = ReverseGeocoderHelper.resolvePlaceName(appContext, endLat, endLng)
            dao.updateAddresses(insertedId, startName, endName)
            ServiceReminderNotifier.checkAndNotify(appContext)
        }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = serviceScope.launch {
            while (isActive && isRecording) {
                val elapsed = System.currentTimeMillis() - recordingStartMillis
                TrackingRepository.updateState {
                    it.copy(
                        elapsedMillis = elapsed,
                        avgSpeedKmh = speedFilter.computeAvgSpeed(System.currentTimeMillis())
                    )
                }
                delay(1000L)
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

    private fun updateNotification(speedKmh: Float, distanceMeters: Double) {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        manager.notify(NOTIFICATION_ID, buildNotification(speedKmh, distanceMeters))
    }

    private fun buildNotification(speedKmh: Float, distanceMeters: Double): Notification {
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

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(if (isEnglish) "EV Speed recording route" else "EV Speed merekam rute")
            .setContentText("$speedText  •  $distText")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(contentPendingIntent)
            .addAction(0, if (isEnglish) "Stop & Save" else "Stop & Simpan", stopPendingIntent)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "ev_speed_tracking"
        private const val NOTIFICATION_ID = 101

        const val ACTION_START_PASSIVE = "com.evspeed.app.action.START_PASSIVE"
        const val ACTION_STOP_PASSIVE = "com.evspeed.app.action.STOP_PASSIVE"
        const val ACTION_START_RECORDING = "com.evspeed.app.action.START_RECORDING"
        const val ACTION_STOP_RECORDING = "com.evspeed.app.action.STOP_RECORDING"
        const val EXTRA_START_SOC_PCT = "com.evspeed.app.extra.START_SOC_PCT"

        fun sendAction(
            context: Context,
            action: String,
            foreground: Boolean = false,
            startSocPct: Int? = null
        ) {
            val intent = Intent(context, LocationTrackingService::class.java).apply {
                this.action = action
                if (startSocPct != null) {
                    putExtra(EXTRA_START_SOC_PCT, startSocPct)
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
