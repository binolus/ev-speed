package com.evspeed.app.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.evspeed.app.MainActivity
import com.evspeed.app.R
import com.evspeed.app.data.AppDatabase
import com.evspeed.app.data.AppPreferences

object ServiceReminderNotifier {

    private const val CHANNEL_ID = "ev_speed_service_reminders"
    private const val NOTIFICATION_ID = 202

    suspend fun checkAndNotify(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        AppPreferences.init(context)
        val db = AppDatabase.getInstance(context)
        val items = db.serviceDao().getAllItemsOnce()
        if (items.isEmpty()) return

        val gpsMeters = db.tripDao().getTotalDistanceMetersOnce() ?: 0.0
        val currentOdoKm = AppPreferences.settings.value.baseOdometerKm + (gpsMeters / 1000.0)
        val now = System.currentTimeMillis()

        val dueItems = items.map { it to ServiceStatusCalculator.evaluate(it, currentOdoKm, now) }
            .filter { (_, status) -> status.urgency != ServiceUrgency.OK }

        if (dueItems.isEmpty()) return

        ensureChannel(context)
        val overdueCount = dueItems.count { it.second.urgency == ServiceUrgency.OVERDUE }
        val firstName = dueItems.first().first.name
        val title = if (overdueCount > 0) {
            "$overdueCount komponen EV lewat jadwal servis"
        } else {
            "${dueItems.size} komponen EV mendekati jadwal servis"
        }
        val body = if (dueItems.size == 1) {
            "Periksa $firstName di tab Servis EV Speed."
        } else {
            "$firstName dan ${dueItems.size - 1} komponen lainnya perlu dicek."
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            202,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.notify(NOTIFICATION_ID, notification)
    }

    private fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Pengingat Servis EV",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Pemberitahuan saat komponen motor listrik mendekati atau melewati jadwal servis."
            }
            manager.createNotificationChannel(channel)
        }
    }
}
