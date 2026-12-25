package com.sanobld.laststats.core

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

private object NoMotor : MusicMotor {
    override val canWave = false
    override fun hit(kind: HitKind, strength: Float) {}
    override fun wave(levels: FloatArray, stepMs: Int) {}
    override fun stop() {}
}

@Composable
actual fun rememberMusicMotor(): MusicMotor = remember { NoMotor }
