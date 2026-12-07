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
    private const val SERVICE_NOTIFICATION_ID = 202
    private const val DOCUMENT_NOTIFICATION_ID = 203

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
        val isEnglish = language == AppLanguage.EN
        val activeBikeId = settings.activeBikeId

        val db = AppDatabase.getInstance(context)
        val activeBike = db.bikeDao().getBikeByIdOnce(activeBikeId)
        val items = db.serviceDao().getItemsByBikeOnce(activeBikeId)
        val now = System.currentTimeMillis()

        if (items.isNotEmpty()) {
            val gpsMeters = db.tripDao().getTotalDistanceMetersByBikeOnce(activeBikeId) ?: 0.0
            val baseKm = activeBike?.baseOdometerKm ?: settings.baseOdometerKm
            val currentOdoKm = baseKm + (gpsMeters / 1000.0)

            val dueItems = items.map { it to ServiceStatusCalculator.evaluate(it, currentOdoKm, now) }
                .filter { (_, status) -> status.urgency != ServiceUrgency.OK }

            if (dueItems.isNotEmpty()) {
                ensureChannel(context, language)
                val overdueCount = dueItems.count { it.second.urgency == ServiceUrgency.OVERDUE }
                val firstName = DefaultServiceLocalization.localizeName(dueItems.first().first.name, language)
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
                postNotification(context, SERVICE_NOTIFICATION_ID, title, body)
            }
        }

        if (activeBike != null) {
            val dueDocs = DocumentReminderEvaluator.evaluateBikeDocuments(activeBike, now)
                .filter { it.urgency != DocUrgency.OK }
            if (dueDocs.isNotEmpty()) {
                ensureChannel(context, language)
                val firstDoc = dueDocs.first()
                val docName = when (firstDoc.type) {
                    DocumentType.STNK_ANNUAL -> if (isEnglish) "Annual STNK Tax" else "Pajak STNK"
                    DocumentType.PLATE_5YEAR -> if (isEnglish) "5-Year Plate" else "Plat 5 Tahunan"
                    DocumentType.SIM_LICENSE -> if (isEnglish) "Driver's License (SIM)" else "SIM"
                }
                val title = if (firstDoc.urgency == DocUrgency.EXPIRED) {
                    if (isEnglish) "$docName expired (${activeBike.name})"
                    else "$docName melewati jatuh tempo (${activeBike.name})"
                } else {
                    if (isEnglish) "$docName due in ${firstDoc.remainingDays} days"
                    else "$docName jatuh tempo ${firstDoc.remainingDays} hari lagi"
                }
                val body = if (isEnglish) {
                    "Open Settings -> Documents & Tax to review."
                } else {
                    "Buka menu Atur -> Dokumen & Pajak untuk cek detail."
                }
                postNotification(context, DOCUMENT_NOTIFICATION_ID, title, body)
            }
        }
    }

    private fun postNotification(context: Context, id: Int, title: String, body: String) {
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            id,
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
        manager.notify(id, notification)
    }

    private fun ensureChannel(context: Context, language: AppLanguage) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val isEnglish = language == AppLanguage.EN
            val channel = NotificationChannel(
                CHANNEL_ID,
                if (isEnglish) "EV Service & Document Reminders" else "Pengingat Servis & Dokumen",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = if (isEnglish) {
                    "Notifies when EV components or vehicle documents are due."
                } else {
                    "Pemberitahuan saat servis EV atau pajak dokumen mendekati jatuh tempo."
                }
            }
            manager.createNotificationChannel(channel)
        }
    }
}
