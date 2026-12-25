package com.sanobld.laststats.core

import androidx.compose.runtime.Composable

/** The vibration motor as used to follow music: hits of any strength. */
interface MusicMotor {
    fun hit(kind: HitKind, strength: Float)

    fun stop()
}

@Composable
expect fun rememberMusicMotor(): MusicMotor
