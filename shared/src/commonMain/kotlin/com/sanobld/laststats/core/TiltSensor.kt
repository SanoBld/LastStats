package com.sanobld.laststats.core

/** Reads the phone tilt. Used by the 3D artwork card. */
expect object TiltSensor {
    /**
     * Starts listening to the accelerometer. [onReading] gets x and y in m/s², with the Android axes.
     * Returns a function that stops the listening. Does nothing on devices without the sensor.
     */
    fun start(onReading: (x: Float, y: Float) -> Unit): () -> Unit
}
