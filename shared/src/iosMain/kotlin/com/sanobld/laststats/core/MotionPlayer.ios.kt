package com.sanobld.laststats.core

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Video playback needs a native player that is not bundled on iPhone: the static cover stays. */
private object NoVideoPlayerIos : MotionPlayer {
    override val supported: Boolean = false
    override suspend fun prepare(source: String, headers: Map<String, String>, looping: Boolean): Boolean = false
    override fun play() {}
    override fun pause() {}
    override fun seekTo(ms: Long) {}
    override val positionMs: Long = 0L
    override val durationMs: Long = 0L
    override val isPlaying: Boolean = false
    override val hasError: Boolean = false
    override val videoWidth: Int = 0
    override val videoHeight: Int = 0

    @Composable
    override fun Surface(modifier: Modifier) {
    }

    override fun release() {}
}

actual fun createMotionPlayer(): MotionPlayer = NoVideoPlayerIos
