package com.evspeed.app.tracking

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sqrt

class InclinometerTracker(context: Context) : SensorEventListener {

    private val sensorManager = context.applicationContext.getSystemService(SensorManager::class.java)
    private val sensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
        ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private val _rawPitchDeg = MutableStateFlow(0f)
    val rawPitchDeg: StateFlow<Float> = _rawPitchDeg.asStateFlow()

    val isSupported: Boolean
        get() = sensor != null

    private var smoothedPitch = 0f
    private var lastEmittedPitch = 0f
    private var hasSample = false

    fun start() {
        val target = sensor ?: return
        sensorManager?.registerListener(this, target, SensorManager.SENSOR_DELAY_UI)
    }

    fun stop() {
        sensorManager?.unregisterListener(this)
        hasSample = false
    }

    override fun onSensorChanged(event: SensorEvent) {
        val x = event.values.getOrNull(0) ?: return
        val y = event.values.getOrNull(1) ?: return
        val z = event.values.getOrNull(2) ?: return
        val horiz = sqrt((x * x + z * z).toDouble())
        val pitchRad = atan2(y.toDouble(), horiz)
        val pitchDeg = Math.toDegrees(pitchRad).toFloat()
        if (!hasSample) {
            hasSample = true
            smoothedPitch = pitchDeg
            lastEmittedPitch = pitchDeg
            _rawPitchDeg.value = pitchDeg
            return
        }
        smoothedPitch = 0.2f * pitchDeg + 0.8f * smoothedPitch
        if (abs(smoothedPitch - lastEmittedPitch) >= EMIT_DEADBAND_DEG) {
            lastEmittedPitch = smoothedPitch
            _rawPitchDeg.value = smoothedPitch
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    companion object {
        private const val EMIT_DEADBAND_DEG = 0.3f
    }
}
