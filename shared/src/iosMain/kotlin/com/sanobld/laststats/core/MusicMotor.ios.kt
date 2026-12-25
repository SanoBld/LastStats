@file:OptIn(ExperimentalForeignApi::class)

package com.sanobld.laststats.core

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.cinterop.ExperimentalForeignApi
import platform.UIKit.UIImpactFeedbackGenerator
import platform.UIKit.UIImpactFeedbackStyle

private class IosMusicMotor : MusicMotor {
    // Kept alive and prepared: a generator made for each hit answers late
    private val bass = UIImpactFeedbackGenerator(style = UIImpactFeedbackStyle.UIImpactFeedbackStyleHeavy)
    private val body = UIImpactFeedbackGenerator(style = UIImpactFeedbackStyle.UIImpactFeedbackStyleMedium)
    private val sharp = UIImpactFeedbackGenerator(style = UIImpactFeedbackStyle.UIImpactFeedbackStyleRigid)

    override val canWave = false

    override fun hit(kind: HitKind, strength: Float) {
        val g = when (kind) {
            HitKind.Bass -> bass
            HitKind.Body -> body
            HitKind.Sharp -> sharp
        }
        g.impactOccurredWithIntensity((if (kind == HitKind.Sharp) strength * 0.7f else strength).toDouble())
        g.prepare()
    }

    override fun wave(levels: FloatArray, stepMs: Int) {}

    override fun stop() {}
}

@Composable
actual fun rememberMusicMotor(): MusicMotor = remember { IosMusicMotor() }
