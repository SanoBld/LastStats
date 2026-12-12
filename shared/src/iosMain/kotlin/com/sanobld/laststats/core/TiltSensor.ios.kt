@file:OptIn(ExperimentalForeignApi::class)

package com.sanobld.laststats.core

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import platform.CoreMotion.CMMotionManager
import platform.Foundation.NSOperationQueue

actual object TiltSensor {
    actual fun start(onReading: (x: Float, y: Float) -> Unit): () -> Unit {
        val none: () -> Unit = {}
        val manager = CMMotionManager()
        if (!manager.accelerometerAvailable) return none
        manager.accelerometerUpdateInterval = 1.0 / 60.0
        manager.startAccelerometerUpdatesToQueue(NSOperationQueue.mainQueue) { data, _ ->
            if (data != null) {
                // iOS reports in g and with the opposite sign of Android: convert to m/s² and flip
                data.acceleration.useContents {
                    onReading((-x * 9.81).toFloat(), (-y * 9.81).toFloat())
                }
            }
        }
        val stop: () -> Unit = { manager.stopAccelerometerUpdates() }
        return stop
    }
}
