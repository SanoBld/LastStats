package com.sanobld.laststats.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.HapticScore
import com.sanobld.laststats.core.HapticStyle
import com.sanobld.laststats.core.rememberMusicMotor
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.collectAsState
import kotlinx.coroutines.delay

/**
 * Sent a little before the sound: a motor needs a few milliseconds to start, and a vibration that is
 * late is noticed sooner than one that is early.
 */
private const val LEAD_S = 0.02

/**
 * Plays the vibrations of [score] in step with the play position given by [position] (seconds, -1 when
 * nothing plays), in the style and strength picked in the settings. The "haptic feedback" setting comes first.
 */
@Composable
internal fun MusicHaptics(score: HapticScore?, position: () -> Double, enabled: Boolean) {
    val settings = AppContainer.instance.settings
    val master by settings.collectAsState(Prefs.hapticFeedback)
    val styleId by settings.collectAsState(Prefs.musicHapticStyle)
    val power by settings.collectAsState(Prefs.musicHapticPower)
    val motor = rememberMusicMotor()
    val pos by rememberUpdatedState(position)
    val on = enabled && master && score != null

    DisposableEffect(motor) { onDispose { motor.stop() } }
    LaunchedEffect(score, styleId, power, on) {
        if (!on || score == null) return@LaunchedEffect
        val gain = when (power) {
            "soft" -> 0.6f
            "strong" -> 1.35f
            else -> 1f
        }
        val style = score.resolve(HapticStyle.of(styleId))
        val continuous = style == HapticStyle.Wave && motor.canWave && score.wave.isNotEmpty()
        val hits = score.hits(style)
        var next = 0
        var last = -10.0
        var playing = false
        var waveAt = -10.0
        try {
            while (true) {
                val p = pos()
                if (p < 0.0) {
                    if (playing) motor.stop()
                    playing = false
                    delay(60)
                    continue
                }
                // Start, loop or seek: find the next hit again
                if (!playing || p < last - 0.1 || p > last + 0.5) {
                    next = hits.indexOfFirst { it.time >= p - 0.02 }.let { if (it < 0) hits.size else it }
                    waveAt = -10.0
                    playing = true
                }
                last = p
                if (continuous) {
                    // Pieces of 160 ms, replaced every 80 ms: no gap, and never far from the sound
                    if (p - waveAt >= 0.08 || p < waveAt) {
                        waveAt = p
                        val from = ((p + LEAD_S) / HapticScore.WAVE_STEP).toInt()
                        val piece = FloatArray(8) { i -> (score.wave.getOrElse(from + i) { 0f } * gain).coerceAtMost(1f) }
                        motor.wave(piece, (HapticScore.WAVE_STEP * 1000).toInt())
                    }
                } else {
                    while (next < hits.size && hits[next].time <= p + LEAD_S) {
                        val h = hits[next++]
                        // A hit the app is late for (a stall) is skipped, not played out of time
                        if (p - h.time < 0.09) motor.hit(h.kind, (h.strength * gain).coerceAtMost(1f))
                    }
                }
                delay(8)
            }
        } finally {
            motor.stop()
        }
    }
}
