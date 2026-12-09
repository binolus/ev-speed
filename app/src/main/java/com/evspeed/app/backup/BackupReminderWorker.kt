package com.evspeed.app.backup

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
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.evspeed.app.MainActivity
import com.evspeed.app.R
import com.evspeed.app.data.AppLanguage
import com.evspeed.app.data.AppPreferences
import java.util.concurrent.TimeUnit

class BackupReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        AppPreferences.init(applicationContext)
        val settings = AppPreferences.settings.value
        if (!settings.backupReminderEnabled) {
            return Result.success()
        }

        val now = System.currentTimeMillis()
        val lastBackup = settings.lastBackupAtMillis
        val referenceTime = if (lastBackup > 0L) lastBackup else settings.firstInstallAtMillis
        val intervalMs = TimeUnit.DAYS.toMillis(REMINDER_INTERVAL_DAYS)
        if (referenceTime > 0L && (now - referenceTime) >= intervalMs) {
            postReminderNotification(applicationContext, settings.language)
        }
        return Result.success()
    }

    private fun postReminderNotification(context: Context, language: AppLanguage) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val isEnglish = language == AppLanguage.EN
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                if (isEnglish) "Backup Reminders" else "Pengingat Backup Data",
                NotificationManager.IMPORTANCE_LOW
            )
            manager.createNotificationChannel(channel)
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (isEnglish) "Back up your EV Speed data" else "Cadangkan data EV Speed Anda"
        val body = if (isEnglish) {
            "It has been over 30 days since your last backup. Export a .json file from Profile -> Backup."
        } else {
            "Sudah lebih dari 30 hari sejak backup terakhir. Ekspor file .json di menu Profil -> Backup."
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        manager.notify(NOTIFICATION_ID, notification)
    }

    companion object {
        private const val CHANNEL_ID = "ev_speed_backup_reminder"
        private const val NOTIFICATION_ID = 205
        private const val REMINDER_INTERVAL_DAYS = 30L
    }
}

object BackupReminderScheduler {

    private const val WORK_NAME = "ev_speed_backup_reminder_work"

    fun sync(context: Context, enabled: Boolean) {
        val wm = WorkManager.getInstance(context.applicationContext)
        if (!enabled) {
            wm.cancelUniqueWork(WORK_NAME)
            return
        }
        val request = PeriodicWorkRequestBuilder<BackupReminderWorker>(7, TimeUnit.DAYS)
            .build()
        wm.enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }
}
