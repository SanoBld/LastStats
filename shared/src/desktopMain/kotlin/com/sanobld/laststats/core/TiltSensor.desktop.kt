package com.sanobld.laststats.core

/** A computer has no accelerometer: the mouse hover drives the tilt instead. */
actual object TiltSensor {
    actual fun start(onReading: (x: Float, y: Float) -> Unit): () -> Unit = {}
}
