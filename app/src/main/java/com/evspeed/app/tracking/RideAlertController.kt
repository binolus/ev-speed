package com.evspeed.app.tracking

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

class RideAlertController(context: Context) {

    private val appContext = context.applicationContext
    private var lastSpeedAlertAtMillis = -SPEED_ALERT_COOLDOWN_MS
    private var lowBatteryAlertedThisTrip = false
    private var wasRecording = false

    fun evaluate(
        isRecording: Boolean,
        speedKmh: Float,
        speedLimitKmh: Int,
        estimatedSocPct: Int?,
        lowBatteryAlertPct: Int,
        nowMillis: Long = SystemClock.elapsedRealtime()
    ) {
        if (isRecording && !wasRecording) {
            lowBatteryAlertedThisTrip = false
            lastSpeedAlertAtMillis = -SPEED_ALERT_COOLDOWN_MS
        }
        wasRecording = isRecording

        if (speedLimitKmh > 0 && speedKmh >= speedLimitKmh) {
            if (nowMillis - lastSpeedAlertAtMillis >= SPEED_ALERT_COOLDOWN_MS) {
                lastSpeedAlertAtMillis = nowMillis
                triggerFeedback(isLowBattery = false)
            }
        }

        if (isRecording && lowBatteryAlertPct > 0 && estimatedSocPct != null) {
            if (!lowBatteryAlertedThisTrip && estimatedSocPct <= lowBatteryAlertPct) {
                lowBatteryAlertedThisTrip = true
                triggerFeedback(isLowBattery = true)
            }
        }
    }

    fun reset() {
        lastSpeedAlertAtMillis = 0L
        lowBatteryAlertedThisTrip = false
    }

    private fun triggerFeedback(isLowBattery: Boolean) {
        runCatching {
            val toneType = if (isLowBattery) ToneGenerator.TONE_PROP_BEEP2 else ToneGenerator.TONE_PROP_BEEP
            val durationMs = if (isLowBattery) 240 else 140
            val toneGen = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 60)
            try {
                toneGen.startTone(toneType, durationMs)
                android.os.Handler(appContext.mainLooper).postDelayed({
                    runCatching { toneGen.release() }
                }, (durationMs + 100).toLong())
            } catch (e: Throwable) {
                runCatching { toneGen.release() }
                throw e
            }
        }

        runCatching {
            val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                appContext.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            val durationMs = if (isLowBattery) 280L else 160L
            vibrator?.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    companion object {
        private const val SPEED_ALERT_COOLDOWN_MS = 15_000L
    }
}
