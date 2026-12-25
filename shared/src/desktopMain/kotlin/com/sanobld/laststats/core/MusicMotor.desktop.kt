package com.sanobld.laststats.core

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

private object NoMotor : MusicMotor {
    override fun hit(kind: HitKind, strength: Float) {}
}

actual fun deviceCanVibrate(): Boolean = false

@Composable
actual fun rememberMusicMotor(): MusicMotor = remember { NoMotor }
