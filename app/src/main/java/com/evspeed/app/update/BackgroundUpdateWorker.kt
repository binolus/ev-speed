package com.evspeed.app.update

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
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.evspeed.app.BuildConfig
import com.evspeed.app.MainActivity
import com.evspeed.app.R
import com.evspeed.app.data.AppLanguage
import com.evspeed.app.data.AppPreferences
import java.util.concurrent.TimeUnit

class BackgroundUpdateWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        AppPreferences.init(applicationContext)
        val settings = AppPreferences.settings.value
        if (!settings.autoUpdateNotifyEnabled) {
            return Result.success()
        }

        val check = GitHubUpdateManager.checkLatestRelease(
            repo = settings.githubRepo,
            currentVersion = BuildConfig.VERSION_NAME
        )

        if (check is UpdateCheckResult.UpdateAvailable) {
            if (check.tagName != settings.lastNotifiedVersion) {
                val posted = postUpdateNotification(applicationContext, check.tagName, settings.language)
                if (posted) {
                    AppPreferences.setLastNotifiedVersion(check.tagName)
                }
            }
        }
        return Result.success()
    }

    private fun postUpdateNotification(
        context: Context,
        tagName: String,
        language: AppLanguage
    ): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }

        val isEnglish = language == AppLanguage.EN
        val manager = context.getSystemService(NotificationManager::class.java) ?: return false
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                if (isEnglish) "App Updates" else "Pembaruan Aplikasi",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = if (isEnglish) {
                    "Notifies when a new version of EV Speed is available on GitHub."
                } else {
                    "Notifikasi saat versi baru EV Speed tersedia di GitHub."
                }
            }
            manager.createNotificationChannel(channel)
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_NAV_ROUTE, "settings")
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            303,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (isEnglish) {
            "EV Speed $tagName available"
        } else {
            "Pembaruan EV Speed $tagName tersedia"
        }
        val body = if (isEnglish) {
            "Open Settings to view changelog and download the update."
        } else {
            "Buka menu Atur untuk melihat catatan rilis dan mengunduh pembaruan."
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        manager.notify(NOTIFICATION_ID, notification)
        return true
    }

    companion object {
        private const val CHANNEL_ID = "ev_speed_app_updates"
        private const val NOTIFICATION_ID = 303
    }
}

object UpdateScheduler {
    private const val WORK_NAME = "ev_speed_periodic_update_check"

    fun sync(context: Context, enabled: Boolean) {
        val wm = WorkManager.getInstance(context.applicationContext)
        if (!enabled) {
            wm.cancelUniqueWork(WORK_NAME)
            return
        }
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = PeriodicWorkRequestBuilder<BackgroundUpdateWorker>(12, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()

        wm.enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }
}
