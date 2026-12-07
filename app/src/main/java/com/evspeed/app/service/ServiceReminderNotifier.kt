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
import com.evspeed.app.data.AppLanguage
import com.evspeed.app.data.AppPreferences
import com.evspeed.app.ui.i18n.DefaultServiceLocalization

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
        val settings = AppPreferences.settings.value
        val language = settings.language
        val db = AppDatabase.getInstance(context)
        val items = db.serviceDao().getAllItemsOnce()
        if (items.isEmpty()) return

        val gpsMeters = db.tripDao().getTotalDistanceMetersOnce() ?: 0.0
        val currentOdoKm = settings.baseOdometerKm + (gpsMeters / 1000.0)
        val now = System.currentTimeMillis()

        val dueItems = items.map { it to ServiceStatusCalculator.evaluate(it, currentOdoKm, now) }
            .filter { (_, status) -> status.urgency != ServiceUrgency.OK }

        if (dueItems.isEmpty()) return

        ensureChannel(context, language)
        val overdueCount = dueItems.count { it.second.urgency == ServiceUrgency.OVERDUE }
        val firstName = DefaultServiceLocalization.localizeName(dueItems.first().first.name, language)
        val isEnglish = language == AppLanguage.EN

        val title = if (overdueCount > 0) {
            if (isEnglish) "$overdueCount EV components overdue for service"
            else "$overdueCount komponen EV lewat jadwal servis"
        } else {
            if (isEnglish) "${dueItems.size} EV components due soon"
            else "${dueItems.size} komponen EV mendekati jadwal servis"
        }

        val body = if (dueItems.size == 1) {
            if (isEnglish) "Check $firstName in the EV Speed Service tab."
            else "Periksa $firstName di tab Servis EV Speed."
        } else {
            if (isEnglish) "$firstName and ${dueItems.size - 1} other items need attention."
            else "$firstName dan ${dueItems.size - 1} komponen lainnya perlu dicek."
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

    private fun ensureChannel(context: Context, language: AppLanguage) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val isEnglish = language == AppLanguage.EN
            val channel = NotificationChannel(
                CHANNEL_ID,
                if (isEnglish) "EV Service Reminders" else "Pengingat Servis EV",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = if (isEnglish) {
                    "Notifies when electric motorcycle components are due or overdue for service."
                } else {
                    "Pemberitahuan saat komponen motor listrik mendekati atau melewati jadwal servis."
                }
            }
            manager.createNotificationChannel(channel)
        }
    }
}
