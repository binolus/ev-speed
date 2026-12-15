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
import com.evspeed.app.data.AppPreferences

class NavigationNotificationListener : NotificationListenerService() {

    @Volatile
    private var activeSourcePackage: String? = null

    @Volatile
    private var activeNotificationKey: String? = null

    override fun onListenerConnected() {
        super.onListenerConnected()
        activeInstance = this
        scanActiveNotifications()
    }

    override fun onListenerDisconnected() {
        if (activeInstance === this) {
            activeInstance = null
        }
        activeSourcePackage = null
        activeNotificationKey = null
        NavigationHudRepository.clear()
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        if (activeInstance === this) {
            activeInstance = null
        }
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val notification = sbn ?: return
        if (!isSupportedNavNotification(notification)) return
        handleNavNotification(notification)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        val notification = sbn ?: return
        if (notification.packageName !in SUPPORTED_NAV_PACKAGES) return
        if (activeNotificationKey != null && activeNotificationKey != notification.key) return

        val remainingNav = runCatching {
            activeNotifications?.firstOrNull {
                it.key != notification.key && isSupportedNavNotification(it)
            }
        }.getOrNull()

        if (remainingNav != null) {
            handleNavNotification(remainingNav)
        } else {
            activeSourcePackage = null
            activeNotificationKey = null
            NavigationHudRepository.clear()
        }
    }

    private fun scanActiveNotifications() {
        runCatching {
            val navSbn = activeNotifications?.firstOrNull { isSupportedNavNotification(it) }
            if (navSbn != null) {
                handleNavNotification(navSbn)
            } else {
                activeSourcePackage = null
                activeNotificationKey = null
                NavigationHudRepository.clear()
            }
        }
    }

    private fun isSupportedNavNotification(sbn: StatusBarNotification): Boolean {
        if (sbn.packageName !in SUPPORTED_NAV_PACKAGES) return false
        val flags = sbn.notification.flags
        val isOngoing = (flags and Notification.FLAG_ONGOING_EVENT) != 0
        val category = sbn.notification.category
        return isOngoing || category == Notification.CATEGORY_NAVIGATION
    }

    private fun handleNavNotification(sbn: StatusBarNotification) {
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

        val isNavCategory = sbn.notification.category == Notification.CATEGORY_NAVIGATION
        val hasNavSignals = parsed.distanceText.isNotEmpty() ||
            parsed.etaText.isNotEmpty() ||
            parsed.direction != ManeuverDirection.STRAIGHT
        if (!isNavCategory && !hasNavSignals) return

        AppPreferences.init(applicationContext)
        val bitmap = if (AppPreferences.settings.value.gmapsHudEnabled) {
            extractBitmap(sbn.notification)
        } else {
            null
        }
        activeSourcePackage = sbn.packageName
        activeNotificationKey = sbn.key

        val prev = NavigationHudRepository.state.value
        val unchanged = prev.isActive &&
            prev.direction == parsed.direction &&
            prev.distanceText == parsed.distanceText &&
            prev.instruction == parsed.instruction &&
            prev.etaText == parsed.etaText &&
            prev.remainingText == parsed.remainingText &&
            prev.iconBitmap === bitmap
        val updatedAt = if (unchanged) prev.updatedAtMillis else System.currentTimeMillis()

        NavigationHudRepository.update(
            NavigationHudState(
                isActive = true,
                direction = parsed.direction,
                distanceText = parsed.distanceText,
                instruction = parsed.instruction,
                etaText = parsed.etaText,
                remainingText = parsed.remainingText,
                iconBitmap = bitmap,
                updatedAtMillis = updatedAt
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
        const val VELA_PACKAGE = "app.vela"
        val SUPPORTED_NAV_PACKAGES = setOf(
            GMAPS_PACKAGE,
            VELA_PACKAGE,
            "app.vela.debug"
        )

        @Volatile
        private var activeInstance: NavigationNotificationListener? = null

        fun syncActive(context: Context) {
            val instance = activeInstance
            if (instance != null) {
                instance.scanActiveNotifications()
            } else if (isEnabled(context)) {
                runCatching {
                    requestRebind(
                        ComponentName(context, NavigationNotificationListener::class.java)
                    )
                }
            }
        }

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
