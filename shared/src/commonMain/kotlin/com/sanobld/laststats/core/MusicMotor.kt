package com.sanobld.laststats.core

import androidx.compose.runtime.Composable

/** The vibration motor as used to follow music: hits of any strength. */
interface MusicMotor {
    // No stop: each hit lasts a few milliseconds, and cancelling would also cut the vibration of a button
    fun hit(kind: HitKind, strength: Float)
}

/** False where there is nothing to vibrate (computers), so the sound is not analysed for nothing. */
expect fun deviceCanVibrate(): Boolean

@Composable
expect fun rememberMusicMotor(): MusicMotor
