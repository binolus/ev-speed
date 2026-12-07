package com.evspeed.app.navigation

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Icon
import android.os.Build
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat

class NavigationNotificationListener : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        runCatching {
            val gmapsSbn = activeNotifications?.firstOrNull { isGoogleMapsNav(it) }
            if (gmapsSbn != null) {
                handleMapsNotification(gmapsSbn)
            }
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val notification = sbn ?: return
        if (!isGoogleMapsNav(notification)) return
        handleMapsNotification(notification)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        val notification = sbn ?: return
        if (notification.packageName != GMAPS_PACKAGE) return
        NavigationHudRepository.clear()
    }

    private fun isGoogleMapsNav(sbn: StatusBarNotification): Boolean {
        if (sbn.packageName != GMAPS_PACKAGE) return false
        val flags = sbn.notification.flags
        val isOngoing = (flags and Notification.FLAG_ONGOING_EVENT) != 0
        val category = sbn.notification.category
        return isOngoing || category == Notification.CATEGORY_NAVIGATION
    }

    private fun handleMapsNotification(sbn: StatusBarNotification) {
        val extras = sbn.notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()

        val parsed = GoogleMapsNotificationParser.parse(
            title = title,
            text = text,
            subText = subText,
            bigText = bigText
        ) ?: return

        val bitmap = extractBitmap(sbn.notification)
        NavigationHudRepository.update(
            NavigationHudState(
                isActive = true,
                direction = parsed.direction,
                distanceText = parsed.distanceText,
                instruction = parsed.instruction,
                etaText = parsed.etaText,
                remainingText = parsed.remainingText,
                iconBitmap = bitmap,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }

    @Suppress("DEPRECATION")
    private fun extractBitmap(notification: Notification): Bitmap? {
        return runCatching {
            val largeIcon = notification.getLargeIcon()
            if (largeIcon != null) {
                val drawable = largeIcon.loadDrawable(this)
                if (drawable is BitmapDrawable) {
                    return@runCatching drawable.bitmap
                }
            }
            val legacy = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notification.extras?.getParcelable(Notification.EXTRA_LARGE_ICON, Bitmap::class.java)
            } else {
                notification.extras?.getParcelable(Notification.EXTRA_LARGE_ICON) as? Bitmap
            }
            if (legacy != null) return@runCatching legacy

            val iconObj = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notification.extras?.getParcelable(Notification.EXTRA_LARGE_ICON, Icon::class.java)
            } else {
                notification.extras?.getParcelable(Notification.EXTRA_LARGE_ICON) as? Icon
            }
            val drawable = iconObj?.loadDrawable(this)
            (drawable as? BitmapDrawable)?.bitmap
        }.getOrNull()
    }

    companion object {
        const val GMAPS_PACKAGE = "com.google.android.apps.maps"

        fun isEnabled(context: Context): Boolean {
            return runCatching {
                val enabledPackages = NotificationManagerCompat.getEnabledListenerPackages(context)
                if (enabledPackages.contains(context.packageName)) return@runCatching true
                val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners").orEmpty()
                val cn = ComponentName(context, NavigationNotificationListener::class.java).flattenToString()
                flat.contains(cn)
            }.getOrDefault(false)
        }

        fun openSettings(context: Context) {
            val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }
}
