package com.sanobld.laststats.core

import android.content.Context
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * Vibrations that follow music. Good motors (Android 11+) get the haptic primitives with their
 * strength scaled by the sound; others get short pulses of the right strength, or length when the
 * motor cannot change its strength.
 */
private class AndroidMusicMotor(private val vibrator: Vibrator?) : MusicMotor {
    private val primitives = supports(30, VibrationEffect.Composition.PRIMITIVE_TICK, VibrationEffect.Composition.PRIMITIVE_CLICK)
    private val lowTick = primitives && supports(31, VibrationEffect.Composition.PRIMITIVE_LOW_TICK)
    private val amplitude = Build.VERSION.SDK_INT >= 26 && vibrator?.hasAmplitudeControl() == true

    override val canWave: Boolean get() = amplitude

    private fun supports(api: Int, vararg ids: Int): Boolean {
        val v = vibrator ?: return false
        if (Build.VERSION.SDK_INT < api || Build.VERSION.SDK_INT < 30) return false
        return runCatching { v.areAllPrimitivesSupported(*ids) }.getOrDefault(false)
    }

    private fun play(effect: VibrationEffect) {
        val v = vibrator ?: return
        if (Build.VERSION.SDK_INT >= 33) {
            v.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH))
        } else {
            v.vibrate(effect)
        }
    }

    override fun hit(kind: HitKind, strength: Float) {
        val s = strength.coerceIn(0.05f, 1f)
        runCatching {
            when {
                primitives && Build.VERSION.SDK_INT >= 30 -> {
                    // A strong kick is a full click, a soft one a deep tick; treble stays light
                    val deep = kind == HitKind.Bass && s < 0.6f && lowTick && Build.VERSION.SDK_INT >= 31
                    val id = when {
                        deep && Build.VERSION.SDK_INT >= 31 -> VibrationEffect.Composition.PRIMITIVE_LOW_TICK
                        kind == HitKind.Sharp -> VibrationEffect.Composition.PRIMITIVE_TICK
                        else -> VibrationEffect.Composition.PRIMITIVE_CLICK
                    }
                    // Three levels only, far enough apart to be told apart (Android's haptics guide)
                    val scale = when {
                        deep || s >= 0.8f -> 1f
                        s >= 0.55f -> 0.7f
                        else -> 0.5f
                    }
                    play(VibrationEffect.startComposition().addPrimitive(id, scale.coerceIn(0f, 1f)).compose())
                }
                Build.VERSION.SDK_INT >= 26 -> {
                    val ms = when (kind) {
                        HitKind.Bass -> 26L
                        HitKind.Body -> 16L
                        HitKind.Sharp -> 8L
                    }
                    if (amplitude) play(VibrationEffect.createOneShot(ms, (35 + 220 * s).toInt()))
                    else play(VibrationEffect.createOneShot((ms * (0.3f + 0.7f * s)).toLong().coerceAtLeast(5L), VibrationEffect.DEFAULT_AMPLITUDE))
                }
            }
        }
    }

    override fun wave(levels: FloatArray, stepMs: Int) {
        if (!amplitude || Build.VERSION.SDK_INT < 26 || levels.isEmpty()) return
        val amps = IntArray(levels.size) { (levels[it] * 255).toInt().coerceIn(0, 255) }
        if (amps.all { it == 0 }) return stop()
        // Ends at zero, so the motor brakes cleanly when no other piece follows
        val timings = LongArray(amps.size + 1) { stepMs.toLong() }
        runCatching { play(VibrationEffect.createWaveform(timings, amps.copyOf(amps.size + 1), -1)) }
    }

    override fun stop() {
        runCatching { vibrator?.cancel() }
    }
}

@Composable
actual fun rememberMusicMotor(): MusicMotor {
    val context = LocalContext.current
    return remember(context) {
        val vibrator: Vibrator? = runCatching {
            if (Build.VERSION.SDK_INT >= 31) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        }.getOrNull()?.takeIf { it.hasVibrator() }
        AndroidMusicMotor(vibrator)
    }
}
