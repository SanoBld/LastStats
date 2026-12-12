package com.sanobld.laststats.core

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.PowerManager
import android.view.Display
import com.sanobld.laststats.AndroidPlatform

actual object PowerStatus {
    actual val systemSaverSupported: Boolean = true

    actual fun batteryLevel(): Int = try {
        val i: Intent? = AndroidPlatform.app.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = i?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        if (level < 0 || scale <= 0) -1 else (level * 100 / scale).coerceIn(0, 100)
    } catch (_: Exception) {
        -1
    }

    actual fun isSystemSaverOn(): Boolean = try {
        val pm = AndroidPlatform.app.getSystemService(Context.POWER_SERVICE) as PowerManager
        pm.isPowerSaveMode
    } catch (_: Exception) {
        false
    }

    actual fun applyRefreshCap(low: Boolean) {
        val activity = AndroidPlatform.activity ?: return
        activity.runOnUiThread {
            try {
                @Suppress("DEPRECATION")
                val display: Display = activity.windowManager.defaultDisplay
                val current = display.mode
                val same = display.supportedModes.filter {
                    it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight
                }
                if (same.isEmpty()) return@runOnUiThread
                val target = if (low) {
                    val smooth = same.filter { it.refreshRate >= 55f }
                    (if (smooth.isNotEmpty()) smooth else same).minByOrNull { it.refreshRate }
                } else {
                    same.maxByOrNull { it.refreshRate }
                } ?: return@runOnUiThread
                val attrs = activity.window.attributes
                attrs.preferredDisplayModeId = target.modeId
                activity.window.attributes = attrs
            } catch (_: Exception) {
                // The screen keeps its current rate.
            }
        }
    }
}
