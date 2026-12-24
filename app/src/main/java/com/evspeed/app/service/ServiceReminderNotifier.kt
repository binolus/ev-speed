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
    private const val NOTIFY_COOLDOWN_MS = 24L * 60L * 60L * 1000L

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
        val now = System.currentTimeMillis()
        if (now - AppPreferences.getLastServiceNotifyMillis() < NOTIFY_COOLDOWN_MS) {
            return
        }

        val settings = AppPreferences.settings.value
        val language = settings.language
        val isEnglish = language == AppLanguage.EN

        val db = AppDatabase.getInstance(context)
        val bikes = db.bikeDao().getAllBikesOnce()
        if (bikes.isEmpty()) return

        var notifiedAny = false
        val allDueItems = mutableListOf<Pair<String, ServiceStatus>>()
        var firstDueDoc: Triple<String, String, DocUrgency>? = null
        var firstDueDocDays = 0L

        for (bike in bikes) {
            val items = db.serviceDao().getItemsByBikeOnce(bike.id)
            if (items.isNotEmpty()) {
                val gpsMeters = db.tripDao().getTotalDistanceMetersByBikeOnce(bike.id) ?: 0.0
                val currentOdoKm = bike.baseOdometerKm + (gpsMeters / 1000.0)
                items.forEach { item ->
                    val status = ServiceStatusCalculator.evaluate(item, currentOdoKm, now)
                    if (status.urgency == ServiceUrgency.OVERDUE || status.urgency == ServiceUrgency.DUE_SOON) {
                        val localized = DefaultServiceLocalization.localizeName(item.name, language)
                        val label = if (bikes.size > 1) "$localized (${bike.name})" else localized
                        allDueItems.add(label to status)
                    }
                }
            }

            val dueDocs = DocumentReminderEvaluator.evaluateBikeDocuments(bike, now, includeSim = false)
                .filter { it.urgency != DocUrgency.OK }
            for (doc in dueDocs) {
                val isBetter = firstDueDoc == null ||
                    doc.urgency.ordinal < firstDueDoc!!.third.ordinal ||
                    (doc.urgency == firstDueDoc!!.third && doc.remainingDays < firstDueDocDays)
                if (isBetter) {
                    val docName = when (doc.type) {
                        DocumentType.STNK_ANNUAL -> if (isEnglish) "Annual STNK Tax" else "Pajak STNK"
                        DocumentType.PLATE_5YEAR -> if (isEnglish) "5-Year Plate" else "Plat 5 Tahunan"
                        DocumentType.SIM_LICENSE -> if (isEnglish) "Driver's License (SIM)" else "SIM"
                    }
                    firstDueDoc = Triple(docName, bike.name, doc.urgency)
                    firstDueDocDays = doc.remainingDays
                }
            }
        }

        run {
            val effectiveSim = settings.riderSimExpiryMillis
                ?: bikes.firstNotNullOfOrNull { it.simExpiryMillis }
            val simStatus = DocumentReminderEvaluator.evaluateExpiry(DocumentType.SIM_LICENSE, effectiveSim, now)
            if (simStatus != null && simStatus.urgency != DocUrgency.OK) {
                val isBetter = firstDueDoc == null ||
                    simStatus.urgency.ordinal < firstDueDoc!!.third.ordinal ||
                    (simStatus.urgency == firstDueDoc!!.third && simStatus.remainingDays < firstDueDocDays)
                if (isBetter) {
                    val docName = if (isEnglish) "Driver's License (SIM)" else "SIM"
                    firstDueDoc = Triple(docName, settings.riderName, simStatus.urgency)
                    firstDueDocDays = simStatus.remainingDays
                }
            }
        }

        if (allDueItems.isNotEmpty()) {
            ensureChannel(context, language)
            val overdueCount = allDueItems.count { it.second.urgency == ServiceUrgency.OVERDUE }
            val firstName = allDueItems.first().first
            val title = if (overdueCount > 0) {
                if (isEnglish) "$overdueCount EV components overdue for service"
                else "$overdueCount komponen EV lewat jadwal servis"
            } else {
                if (isEnglish) "${allDueItems.size} EV components due soon"
                else "${allDueItems.size} komponen EV mendekati jadwal servis"
            }
            val body = if (allDueItems.size == 1) {
                if (isEnglish) "Check $firstName in the EV Speed Service tab."
                else "Periksa $firstName di tab Servis EV Speed."
            } else {
                if (isEnglish) "$firstName and ${allDueItems.size - 1} other items need attention."
                else "$firstName dan ${allDueItems.size - 1} komponen lainnya perlu dicek."
            }
            postNotification(context, SERVICE_NOTIFICATION_ID, title, body, MainActivity.ROUTE_SERVICE)
            notifiedAny = true
        }

        firstDueDoc?.let { (docName, bikeName, urgency) ->
            ensureChannel(context, language)
            val title = if (urgency == DocUrgency.EXPIRED) {
                if (isEnglish) "$docName expired ($bikeName)"
                else "$docName melewati jatuh tempo ($bikeName)"
            } else {
                if (isEnglish) "$docName due in $firstDueDocDays days ($bikeName)"
                else "$docName jatuh tempo $firstDueDocDays hari lagi ($bikeName)"
            }
            val body = if (isEnglish) {
                "Open Profile → Documents & Tax to review."
            } else {
                "Buka menu Profil → Dokumen & Pajak untuk cek detail."
            }
            postNotification(context, DOCUMENT_NOTIFICATION_ID, title, body, MainActivity.ROUTE_PROFILE)
            notifiedAny = true
        }

        if (notifiedAny) {
            AppPreferences.setLastServiceNotifyMillis(now)
        }
    }

    private fun postNotification(
        context: Context,
        id: Int,
        title: String,
        body: String,
        targetRoute: String
    ) {
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_NAV_ROUTE, targetRoute)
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
