package com.sanobld.laststats.core

import androidx.compose.runtime.Composable
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.collectAsState

/**
 * Mode for less powerful devices: reduced motion, no blur, no animated or living covers.
 * "auto" follows the hardware ([PlatformCaps.lowEnd]), "on" and "off" force it. It is applied
 * on the fly and changes no other setting, so turning it off brings everything back.
 */
object LiteMode {
    const val AUTO = "auto"
    const val ON = "on"
    const val OFF = "off"

    fun active(choice: String): Boolean = when (choice) {
        ON -> true
        OFF -> false
        else -> PlatformCaps.lowEnd
    }

    /** Current state, outside of composition. */
    fun isActive(): Boolean = active(AppContainer.instance.settings.get(Prefs.liteMode))
}

/** Current state of [LiteMode], following the setting. */
@Composable
fun rememberLiteMode(): Boolean {
    val choice = AppContainer.instance.settings.collectAsState(Prefs.liteMode)
    return LiteMode.active(choice.value)
}
