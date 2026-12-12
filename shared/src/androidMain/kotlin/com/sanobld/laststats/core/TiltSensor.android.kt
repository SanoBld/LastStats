package com.sanobld.laststats.core

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.sanobld.laststats.AndroidPlatform

actual object TiltSensor {
    actual fun start(onReading: (x: Float, y: Float) -> Unit): () -> Unit {
        val none: () -> Unit = {}
        return try {
            val manager = AndroidPlatform.app.getSystemService(Context.SENSOR_SERVICE) as SensorManager
            val sensor = manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return none
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    onReading(event.values[0], event.values[1])
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
            }
            manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
            val stop: () -> Unit = { manager.unregisterListener(listener) }
            stop
        } catch (_: Exception) {
            none
        }
    }
}
