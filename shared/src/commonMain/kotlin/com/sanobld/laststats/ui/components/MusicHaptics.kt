package com.sanobld.laststats.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.AppVisibility
import com.sanobld.laststats.core.HapticScore
import com.sanobld.laststats.core.HitCursor
import com.sanobld.laststats.core.deviceCanVibrate
import com.sanobld.laststats.core.rememberMusicMotor
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.collectAsState
import kotlinx.coroutines.delay

/** Whether the sound of a preview is worth analysing: someone can feel the result. */
internal fun musicHapticsWanted(): Boolean {
    val container = AppContainer.instanceOrNull ?: return false
    val settings = container.settings
    return deviceCanVibrate() && settings.get(Prefs.hapticFeedback) && !container.state.ecoModeActive.value &&
        (settings.get(Prefs.previewHaptics) || settings.get(Prefs.yearHaptics))
}

/**
 * Plays the vibrations of [score] in step with the play position given by [position] (seconds, -1 when
 * nothing plays). The "haptic feedback" setting comes first.
 */
@Composable
internal fun MusicHaptics(score: HapticScore?, position: () -> Double, enabled: Boolean) {
    val settings = AppContainer.instance.settings
    val master by settings.collectAsState(Prefs.hapticFeedback)
    val motor = rememberMusicMotor()
    val pos by rememberUpdatedState(position)
    val on = enabled && master && score != null

    LaunchedEffect(score, on) {
        if (!on) return@LaunchedEffect
        val cursor = HitCursor(score.hits)
        while (true) {
            // Nothing at all while the app is hidden
            AppVisibility.awaitVisible()
            val p = pos()
            if (p < 0.0) {
                cursor.reset()
                delay(150)
                continue
            }
            cursor.due(p)?.let { motor.hit(it.kind, it.strength) }
            delay(cursor.waitMs(p))
        }
    }
}
