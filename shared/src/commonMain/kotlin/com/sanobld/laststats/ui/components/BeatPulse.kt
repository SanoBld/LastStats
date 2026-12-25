package com.sanobld.laststats.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import com.sanobld.laststats.data.local.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import com.sanobld.laststats.core.M3Haptic
import com.sanobld.laststats.core.rememberHaptics
import com.sanobld.laststats.ui.screens.recap.PulseTrack
import com.sanobld.laststats.ui.screens.recap.pulseAt
import kotlinx.coroutines.launch
import kotlin.math.exp

/**
 * The beat of a song that plays (0..1: a kick on each beat that fades), for a play button that "booms" with
 * the music, and [tap] (0..1), a short boom when the button is pressed. Read [beat] and [tap] in draw or
 * layer blocks only, so they never recompose the screen.
 */
@Stable
class BeatPulse internal constructor() {
    var beat by mutableFloatStateOf(0f)
        internal set
    internal val press = Animatable(0f)
    val tap: Float get() = press.value

    /** Scale of a play button: a boom on each beat and on a press. */
    val scale: Float get() = 1f + 0.16f * beat + 0.22f * tap
}

/**
 * Follows the beats of [pulse] at the play position given by [position] (seconds, -1 when it does not play).
 * When [haptics] is on, the phone vibrates with the sound (see [MusicHaptics]). That also needs the "haptic feedback" setting
 * and "Vibrations on the beat" (Settings › Appearance), and stops in battery saver.
 * Nothing runs while there is no [pulse], and the button stays still when motion is reduced.
 * Returns the [BeatPulse] and a function to call on a press of the button: a boom, and a vibration
 * unless the button already vibrates by itself (pass false then).
 */
@Composable
internal fun rememberBeatPulse(pulse: PulseTrack?, position: () -> Double, haptics: Boolean = true): Pair<BeatPulse, (Boolean) -> Unit> {
    val state = remember { BeatPulse() }
    val haptic = rememberHaptics()
    val pos by rememberUpdatedState(position)
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val container = com.sanobld.laststats.AppContainer.instance
    val beatHaptics by container.settings.collectAsState(com.sanobld.laststats.data.local.Prefs.previewHaptics)
    val eco by container.state.ecoModeActive.collectAsState()
    val still = com.sanobld.laststats.ui.theme.LocalReducedMotion.current
    val buzzOn = haptics && beatHaptics && !eco
    // The vibrations have their own clock, made from the sound itself (see MusicHaptics)
    MusicHaptics(pulse?.haptics, position, buzzOn)
    LaunchedEffect(pulse, still) {
        // Nothing to follow: no frame loop at all (it used to run on every frame while the page was open)
        if (pulse == null || still) {
            state.beat = 0f
            return@LaunchedEffect
        }
        var last = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                val dt = ((now - last) / 1_000_000_000f).coerceIn(0f, 0.1f)
                last = now
                val p = pos()
                val target = if (p >= 0.0) pulseAt(pulse, p).first else 0f
                state.beat = if (target > state.beat) target else state.beat + (target - state.beat) * (1f - exp(-dt / 0.1f))
            }
        }
    }
    val onPress: (Boolean) -> Unit = { buzz ->
        if (buzz) haptic(M3Haptic.Medium)
        scope.launch {
            state.press.snapTo(1f)
            state.press.animateTo(0f, spring(dampingRatio = 0.35f, stiffness = 380f))
        }
    }
    return state to onPress
}
