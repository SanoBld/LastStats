package com.sanobld.laststats.domain

import com.sanobld.laststats.core.AppState
import com.sanobld.laststats.core.PowerStatus
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.SettingsStore
import kotlin.concurrent.Volatile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Keeps [AppState.ecoModeActive] in sync with the three triggers:
 * 1. the manual switch, 2. the battery saver of the phone, 3. a battery level at or under a chosen percent.
 * Everything in the app reads the one flag in [AppState].
 */
object EcoModeController {
    const val REASON_MANUAL = "manual"
    const val REASON_SYSTEM = "system"
    const val REASON_BATTERY = "battery"

    /** Poll time while the app is visible and follows the phone's battery saver. */
    const val FAST_POLL_MS = 20_000L

    /** Poll time otherwise: the level only drifts slowly. */
    const val SLOW_POLL_MS = 180_000L

    private var job: Job? = null
    private val foreground = MutableStateFlow(true)

    @Volatile
    private var lastLevel = -1

    @Volatile
    private var saverOn = false

    /** The phone's battery saver can only be read on Android and iOS. */
    val systemSaverSupported: Boolean get() = PowerStatus.systemSaverSupported

    /**
     * Why eco mode is on, or an empty text when it is off. The manual switch wins, then the phone's saver,
     * then the battery level. A negative [level] means unknown and never triggers.
     */
    fun decide(
        manual: Boolean,
        followSystem: Boolean,
        systemSaverOn: Boolean,
        auto: Boolean,
        level: Int,
        threshold: Int,
    ): String = when {
        manual -> REASON_MANUAL
        followSystem && systemSaverOn -> REASON_SYSTEM
        auto && level in 0..threshold -> REASON_BATTERY
        else -> ""
    }

    /** Polling interval for the current switches. */
    fun pollInterval(followSystem: Boolean, supported: Boolean): Long =
        if (followSystem && supported) FAST_POLL_MS else SLOW_POLL_MS

    /** Tell the controller when the app goes to the background or comes back. Polling stops in the background. */
    fun setForeground(value: Boolean) {
        foreground.value = value
    }

    fun start(scope: CoroutineScope, settings: SettingsStore, state: AppState) {
        if (job?.isActive == true) return
        job = scope.launch {
            // Any switch or threshold change, and coming back to the app, rechecks at once.
            launch {
                combine(
                    settings.flow(Prefs.ecoModeManual),
                    settings.flow(Prefs.ecoModeAuto),
                    settings.flow(Prefs.ecoModeThreshold),
                    settings.flow(Prefs.ecoModeSystem),
                    foreground,
                ) { _, _, _, _, fg -> fg }.collect { fg ->
                    if (fg) refresh(settings, state) else recompute(settings, state)
                }
            }
            // Slow or fast poll, only while the app is visible.
            launch {
                while (true) {
                    // Asleep in the background (no wake-ups at all), the poll resumes on return
                    foreground.first { it }
                    delay(pollInterval(settings.get(Prefs.ecoModeSystem), systemSaverSupported))
                    if (foreground.value) refresh(settings, state)
                }
            }
            // Cap the screen rate whenever eco mode flips.
            launch {
                state.ecoModeActive.collect { PowerStatus.applyRefreshCap(it) }
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
    }

    private fun refresh(settings: SettingsStore, state: AppState) {
        try {
            lastLevel = PowerStatus.batteryLevel()
            saverOn = systemSaverSupported && PowerStatus.isSystemSaverOn()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            lastLevel = -1
            saverOn = false
        }
        state.setBattery(lastLevel, saverOn)
        recompute(settings, state)
    }

    private fun recompute(settings: SettingsStore, state: AppState) {
        val reason = decide(
            manual = settings.get(Prefs.ecoModeManual),
            followSystem = settings.get(Prefs.ecoModeSystem),
            systemSaverOn = saverOn,
            auto = settings.get(Prefs.ecoModeAuto),
            level = lastLevel,
            threshold = settings.get(Prefs.ecoModeThreshold),
        )
        state.setEco(reason.isNotEmpty(), reason)
    }
}
