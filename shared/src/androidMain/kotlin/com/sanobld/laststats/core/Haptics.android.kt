package com.sanobld.laststats.core

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView

/**
 * Crisp, short vibrations, the way Pixel phones do them.
 *
 * - Android 11+ with a good motor: haptic primitives (the short "tick" and "click" pulses the system
 *   keyboard and Pixel launcher use). They feel sharp instead of buzzy, and their strength is scaled
 *   per kind, so a selection is a light touch and a heavy action a firm, deep knock.
 * - Android 10: the system's predefined effects.
 * - Older or cheap motors: one very short pulse, tuned by length and amplitude.
 *
 * Ticks that come too close together (scrolling a wheel, dragging a slider) are thinned out, so the
 * phone never turns into a buzzing motor. The app's own setting is still checked before (Haptics.kt).
 */
@Composable
actual fun rememberPlatformHaptics(): (M3Haptic) -> Unit {
    val view = LocalView.current
    return remember(view) {
        val vibrator: Vibrator? = runCatching {
            val ctx = view.context
            if (Build.VERSION.SDK_INT >= 31) {
                (ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        }.getOrNull()?.takeIf { it.hasVibrator() }
        val engine = HapticEngine(vibrator)
        val fn: (M3Haptic) -> Unit = { type ->
            if (!engine.play(type)) {
                val constant = when (type) {
                    M3Haptic.Selection -> HapticFeedbackConstants.CLOCK_TICK
                    M3Haptic.Light -> HapticFeedbackConstants.VIRTUAL_KEY
                    M3Haptic.Medium -> HapticFeedbackConstants.KEYBOARD_TAP
                    M3Haptic.Heavy -> HapticFeedbackConstants.LONG_PRESS
                    M3Haptic.ToggleOn -> HapticFeedbackConstants.VIRTUAL_KEY
                    M3Haptic.ToggleOff -> HapticFeedbackConstants.CLOCK_TICK
                    M3Haptic.Success -> HapticFeedbackConstants.KEYBOARD_TAP
                    M3Haptic.Error -> HapticFeedbackConstants.LONG_PRESS
                }
                @Suppress("DEPRECATION")
                view.performHapticFeedback(constant, HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING)
            }
        }
        fn
    }
}

private class HapticEngine(private val vibrator: Vibrator?) {
    private var lastAt = 0L
    private var lastType: M3Haptic? = null

    /** Primitives the motor really plays well (checked once). */
    private val primitives: Boolean = supports(30, VibrationEffect.Composition.PRIMITIVE_TICK, VibrationEffect.Composition.PRIMITIVE_CLICK)
    private val thud: Boolean = primitives && supports(31, VibrationEffect.Composition.PRIMITIVE_THUD)
    private val lowTick: Boolean = primitives && supports(31, VibrationEffect.Composition.PRIMITIVE_LOW_TICK)

    private fun supports(api: Int, vararg ids: Int): Boolean {
        val v = vibrator ?: return false
        if (Build.VERSION.SDK_INT < api || Build.VERSION.SDK_INT < 30) return false
        return try {
            v.areAllPrimitivesSupported(*ids)
        } catch (_: Throwable) {
            false
        }
    }

    /** Touch usage: follows the "touch vibration" strength of the phone, and is not cut by "do not disturb". */
    private val attrs: VibrationAttributes? = if (Build.VERSION.SDK_INT >= 33) {
        try {
            VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH)
        } catch (_: Throwable) {
            null
        }
    } else {
        null
    }

    /** Returns false when nothing could be played (the view feedback is used then). */
    fun play(type: M3Haptic): Boolean {
        val v = vibrator ?: return false
        val now = SystemClock.uptimeMillis()
        // A stream of ticks (wheel, slider, chips while dragging): at most one every 28 ms
        if (type == M3Haptic.Selection && lastType == M3Haptic.Selection && now - lastAt < 28) return true
        // A stronger feedback right after a tick wins, a tick right after a stronger one is dropped
        if (type == M3Haptic.Selection && lastType != null && lastType != M3Haptic.Selection && now - lastAt < 60) return true
        // Two parts of the screen answering the same tap (a row and its switch): one vibration only
        val toggle = type == M3Haptic.ToggleOn || type == M3Haptic.ToggleOff
        if (type == M3Haptic.Light && now - lastAt < 40 && lastType != M3Haptic.Selection) return true
        if (toggle && lastType == type && now - lastAt < 80) return true
        lastAt = now
        lastType = type
        return try {
            val effect = effectFor(type)
            if (attrs != null && Build.VERSION.SDK_INT >= 33) v.vibrate(effect, attrs) else v.vibrate(effect)
            true
        } catch (_: Throwable) {
            false
        }
    }

    private fun effectFor(type: M3Haptic): VibrationEffect = when {
        primitives && Build.VERSION.SDK_INT >= 30 -> composed(type)
        Build.VERSION.SDK_INT >= 29 -> VibrationEffect.createPredefined(
            when (type) {
                M3Haptic.Selection -> VibrationEffect.EFFECT_TICK
                M3Haptic.Light -> VibrationEffect.EFFECT_TICK
                M3Haptic.Medium -> VibrationEffect.EFFECT_CLICK
                M3Haptic.Heavy -> VibrationEffect.EFFECT_HEAVY_CLICK
                M3Haptic.ToggleOn -> VibrationEffect.EFFECT_CLICK
                M3Haptic.ToggleOff -> VibrationEffect.EFFECT_TICK
                M3Haptic.Success -> VibrationEffect.EFFECT_DOUBLE_CLICK
                M3Haptic.Error -> VibrationEffect.EFFECT_DOUBLE_CLICK
            },
        )
        Build.VERSION.SDK_INT >= 26 -> {
            // Short and strong feels crisp; long and weak feels like a buzz
            val (ms, amp) = when (type) {
                M3Haptic.Selection -> 6L to 90
                M3Haptic.Light -> 9L to 140
                M3Haptic.Medium -> 14L to 200
                M3Haptic.Heavy -> 22L to 255
                M3Haptic.ToggleOn -> 12L to 180
                M3Haptic.ToggleOff -> 7L to 100
                M3Haptic.Success, M3Haptic.Error -> 0L to 0
            }
            when (type) {
                M3Haptic.Success -> VibrationEffect.createWaveform(longArrayOf(0, 10, 90, 18), intArrayOf(0, 140, 0, 255), -1)
                M3Haptic.Error -> VibrationEffect.createWaveform(longArrayOf(0, 16, 70, 16, 70, 16), intArrayOf(0, 220, 0, 220, 0, 220), -1)
                else -> VibrationEffect.createOneShot(ms, amp)
            }
        }
        else -> throw UnsupportedOperationException()
    }

    @androidx.annotation.RequiresApi(30)
    private fun composed(type: M3Haptic): VibrationEffect {
        val c = VibrationEffect.startComposition()
        when (type) {
            M3Haptic.Selection ->
                if (lowTick && Build.VERSION.SDK_INT >= 31) c.addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.9f)
                else c.addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.55f)
            M3Haptic.Light -> c.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.55f)
            M3Haptic.Medium -> c.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.9f)
            M3Haptic.Heavy -> {
                // A firm knock followed by a small echo: reads as "done", not as a buzz
                if (thud && Build.VERSION.SDK_INT >= 31) c.addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 1f)
                else c.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 1f)
                c.addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.45f, 70)
            }
            M3Haptic.ToggleOn -> c.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.75f)
            M3Haptic.ToggleOff -> c.addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.55f)
            // Rising pair: it worked
            M3Haptic.Success -> {
                c.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.5f)
                c.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 1f, 90)
            }
            // Three even knocks: something is wrong
            M3Haptic.Error -> repeat(3) { i ->
                c.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.8f, if (i == 0) 0 else 70)
            }
        }
        return c.compose()
    }
}
