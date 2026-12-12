package com.sanobld.laststats.core

/** Battery and power saver of the device. Read by the eco mode controller. */
expect object PowerStatus {
    /** True where the system battery saver can be read (Android, iOS). */
    val systemSaverSupported: Boolean

    /** Battery level from 0 to 100, or -1 when the device has no battery or the level is unknown. */
    fun batteryLevel(): Int

    /** True when the battery saver (Android) or low power mode (iOS) is on. */
    fun isSystemSaverOn(): Boolean

    /** Android only: caps the screen to about 60 Hz when [low] is true, else lets it use its highest rate. */
    fun applyRefreshCap(low: Boolean)
}
