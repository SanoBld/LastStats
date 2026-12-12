package com.sanobld.laststats.core

import platform.Foundation.NSNumber
import platform.Foundation.NSProcessInfo
import platform.Foundation.valueForKey
import platform.UIKit.UIDevice

actual object PowerStatus {
    actual val systemSaverSupported: Boolean = true

    actual fun batteryLevel(): Int {
        val device = UIDevice.currentDevice
        device.batteryMonitoringEnabled = true
        val level = device.batteryLevel
        return if (level < 0f) -1 else (level * 100f).toInt().coerceIn(0, 100)
    }

    actual fun isSystemSaverOn(): Boolean = (NSProcessInfo.processInfo.valueForKey("lowPowerModeEnabled") as? NSNumber)?.boolValue ?: false

    actual fun applyRefreshCap(low: Boolean) {
    }
}
