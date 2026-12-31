package com.uppergrades.videoprodpro.gimbal

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Which way the phone (and so the gimbal it sits in) is pointing, from the game rotation vector
 * sensor: gyroscope plus accelerometer, no compass, so metal and speakers don't disturb it.
 *
 * Assumes the phone is upright in portrait, as in the gimbal. Pan keeps counting past 360° so a
 * pan never jumps. [panSign] and [tiltSign] come from the direction check on the test screen, so
 * that pan right and tilt up both read positive.
 */
class PhoneHeadingSensor(context: Context) : SensorEventListener {
    data class Heading(val panDeg: Double, val tiltDeg: Double, val timestampNs: Long)

    private val sensorManager = context.applicationContext.getSystemService(SensorManager::class.java)
    private val sensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)

    val isAvailable: Boolean get() = sensor != null

    private val _heading = MutableStateFlow<Heading?>(null)
    val heading: StateFlow<Heading?> = _heading.asStateFlow()

    @Volatile var panSign: Int = 1
    @Volatile var tiltSign: Int = 1

    private val rotation = FloatArray(9)
    private val remapped = FloatArray(9)
    private val orientation = FloatArray(3)
    private var lastRawAzimuth: Double? = null
    private var unwrappedAzimuth = 0.0
    private var zeroPan = 0.0
    private var zeroTilt = 0.0

    fun start() {
        sensor?.let { sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
    }

    fun stop() {
        sensorManager?.unregisterListener(this)
        lastRawAzimuth = null
    }

    /** Makes the current direction read 0° pan, 0° tilt. */
    fun zeroHere() {
        val h = _heading.value ?: return
        zeroPan = unwrappedAzimuth
        zeroTilt = rawPitch
        publish(h.timestampNs)
    }

    private var rawPitch = 0.0

    override fun onSensorChanged(event: SensorEvent) {
        SensorManager.getRotationMatrixFromVector(rotation, event.values)
        // Upright portrait: the back camera looks along the device's -Z axis.
        SensorManager.remapCoordinateSystem(rotation, SensorManager.AXIS_X, SensorManager.AXIS_Z, remapped)
        SensorManager.getOrientation(remapped, orientation)
        val azimuth = Math.toDegrees(orientation[0].toDouble())
        val last = lastRawAzimuth
        if (last == null) {
            unwrappedAzimuth = azimuth
        } else {
            var d = azimuth - last
            if (d > 180.0) d -= 360.0
            if (d < -180.0) d += 360.0
            unwrappedAzimuth += d
        }
        lastRawAzimuth = azimuth
        rawPitch = -Math.toDegrees(orientation[1].toDouble())
        publish(event.timestamp)
    }

    private fun publish(timestampNs: Long) {
        _heading.value = Heading(
            panDeg = (unwrappedAzimuth - zeroPan) * panSign,
            tiltDeg = (rawPitch - zeroTilt) * tiltSign,
            timestampNs = timestampNs,
        )
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
