package com.sanobld.laststats.core

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** One silent video player of the platform. Used for the animated artwork. */
interface MotionPlayer {
    /** False on platforms that cannot play video: the static cover is shown instead. */
    val supported: Boolean

    /**
     * Prepares [source] (a web address or a local file path), muted.
     * Returns true when the first frame is ready, false when it cannot be played (refused, bad stream, timeout).
     */
    suspend fun prepare(source: String, headers: Map<String, String>, looping: Boolean): Boolean

    fun play()
    fun pause()
    fun seekTo(ms: Long)

    val positionMs: Long
    val durationMs: Long
    val isPlaying: Boolean

    /** The stream failed after it had started. */
    val hasError: Boolean
    val videoWidth: Int
    val videoHeight: Int

    /** Draws the picture. It fills [modifier] and stretches the video, so give it the video ratio. */
    @Composable
    fun Surface(modifier: Modifier)

    /** Frees the decoder. The player cannot be used after this. */
    fun release()
}

expect fun createMotionPlayer(): MotionPlayer
