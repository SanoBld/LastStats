package com.sanobld.laststats.core

actual object PowerStatus {
    actual val systemSaverSupported: Boolean = false

    actual fun batteryLevel(): Int = -1

    actual fun isSystemSaverOn(): Boolean = false

    actual fun applyRefreshCap(low: Boolean) {
    }
}
