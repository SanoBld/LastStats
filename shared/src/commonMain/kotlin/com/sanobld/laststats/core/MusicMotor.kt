package com.sanobld.laststats.core

import androidx.compose.runtime.Composable

/** The vibration motor as used to follow music: hits of any strength, and a continuous wave where it can. */
interface MusicMotor {
    /** True when [wave] works (the motor can change its strength). */
    val canWave: Boolean

    fun hit(kind: HitKind, strength: Float)

    /** Plays the strengths [levels] (0..1), [stepMs] each, instead of what was playing. */
    fun wave(levels: FloatArray, stepMs: Int)

    fun stop()
}

@Composable
expect fun rememberMusicMotor(): MusicMotor
