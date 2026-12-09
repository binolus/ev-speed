package com.evspeed.app.widget

import android.Manifest
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import com.evspeed.app.MainActivity
import com.evspeed.app.R
import com.evspeed.app.data.AppDatabase
import com.evspeed.app.data.AppLanguage
import com.evspeed.app.data.AppPreferences
import com.evspeed.app.tracking.EvRangeMath
import com.evspeed.app.tracking.LocationTrackingService
import com.evspeed.app.tracking.TrackingRepository
import com.evspeed.app.ui.Formatters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Home screen AppWidget showing active bike odometer, battery SOC/range,
 * and 1-tap toggle to start or stop route recording.
 */
class EvSpeedWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        if (appWidgetIds.isEmpty()) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                updateWidgets(context, appWidgetManager, appWidgetIds)
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action != ACTION_TOGGLE_RECORDING) return

        val hasFine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasFine) {
            val launch = Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(launch)
            return
        }

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                AppPreferences.init(context)
                val isRecording = TrackingRepository.uiState.value.isRecording
                if (isRecording) {
                    LocationTrackingService.sendAction(
                        context = context,
                        action = LocationTrackingService.ACTION_STOP_RECORDING,
                        foreground = false
                    )
                } else {
                    val settings = AppPreferences.settings.value
                    val db = AppDatabase.getInstance(context)
                    val bikeDao = db.bikeDao()
                    val activeBike = bikeDao.getBikeByIdOnce(settings.activeBikeId)
                        ?: bikeDao.getAllBikesOnce().firstOrNull()
                    val startSoc = activeBike?.lastSocPct ?: settings.lastSocPct
                    val targetBikeId = activeBike?.id ?: settings.activeBikeId

                    runCatching {
                        LocationTrackingService.sendAction(
                            context = context,
                            action = LocationTrackingService.ACTION_START_RECORDING,
                            foreground = true,
                            startSocPct = startSoc,
                            bikeId = targetBikeId
                        )
                    }.onFailure {
                        val launch = Intent(context, MainActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(launch)
                    }
                }
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(
                    ComponentName(context, EvSpeedWidgetProvider::class.java)
                )
                if (ids.isNotEmpty()) {
                    updateWidgets(context, manager, ids)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun updateWidgets(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        AppPreferences.init(context)
        val settings = AppPreferences.settings.value
        val db = AppDatabase.getInstance(context)
        val activeBike = db.bikeDao().getBikeByIdOnce(settings.activeBikeId)
            ?: db.bikeDao().getAllBikesOnce().firstOrNull()
        val bikeId = activeBike?.id ?: settings.activeBikeId
        val gpsMeters = db.tripDao().getTotalDistanceMetersByBikeOnce(bikeId) ?: 0.0
        val baseOdoKm = activeBike?.baseOdometerKm ?: settings.baseOdometerKm
        val totalOdoKm = baseOdoKm + (gpsMeters / 1000.0)

        val capWh = activeBike?.batteryCapacityWh ?: settings.batteryCapacityWh
        val whPerKm = activeBike?.avgWhPerKm ?: settings.avgWhPerKm
        val baseSoc = activeBike?.lastSocPct ?: settings.lastSocPct

        val tracking = TrackingRepository.uiState.value
        val isRecording = tracking.isRecording
        val socPct = if (isRecording && tracking.activeStartSocPct != null && tracking.activeBikeId == bikeId) {
            EvRangeMath.estimateRemainingSocPct(
                startSocPct = tracking.activeStartSocPct,
                distanceKm = tracking.distanceMeters / 1000.0,
                whPerKm = whPerKm,
                capacityWh = capWh
            )
        } else {
            baseSoc
        }
        val rangeKm = EvRangeMath.estimateRemainingRangeKm(socPct, whPerKm, capWh).roundToInt()
        val bikeName = activeBike?.name?.ifBlank { "EV Speed" } ?: "EV Speed"
        val isEnglish = settings.language == AppLanguage.EN

        val ctaLabel = when {
            isRecording && isEnglish -> "Stop Trip"
            isRecording -> "Stop Rekam"
            isEnglish -> "Start Trip"
            else -> "Mulai Rekam"
        }

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val openAppPendingIntent = PendingIntent.getActivity(
            context,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleIntent = Intent(context, EvSpeedWidgetProvider::class.java).apply {
            action = ACTION_TOGGLE_RECORDING
        }
        val togglePendingIntent = PendingIntent.getBroadcast(
            context,
            1,
            toggleIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        for (appWidgetId in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_ev_speed).apply {
                setTextViewText(R.id.widget_bike_name, bikeName)
                setTextViewText(R.id.widget_soc_pct, "$socPct%")
                setTextViewText(
                    R.id.widget_odo_text,
                    "Odo ${Formatters.formatOdometerKm(totalOdoKm)} km"
                )
                setTextViewText(R.id.widget_range_text, "~$rangeKm km")
                setTextViewText(R.id.widget_action_btn, ctaLabel)
                setInt(
                    R.id.widget_action_btn,
                    "setBackgroundResource",
                    if (isRecording) R.drawable.widget_btn_danger else R.drawable.widget_btn_accent
                )
                setOnClickPendingIntent(R.id.widget_root, openAppPendingIntent)
                setOnClickPendingIntent(R.id.widget_action_btn, togglePendingIntent)
            }
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }

    companion object {
        const val ACTION_TOGGLE_RECORDING = "com.evspeed.app.widget.ACTION_TOGGLE_RECORDING"

        fun requestUpdate(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, EvSpeedWidgetProvider::class.java)
            )
            if (ids.isEmpty()) return
            val updateIntent = Intent(context, EvSpeedWidgetProvider::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            }
            context.sendBroadcast(updateIntent)
        }
    }
}
