package com.sanobld.laststats.core

/** A small audio player for the 30 second preview of a track. Use it from the main thread. */
interface PreviewPlayer {
    /** Starts playing [url] from the beginning. */
    fun load(url: String)

    fun pause()

    /** Continues after [pause]. */
    fun resume()

    val positionMs: Long

    /** 0 while the length is not known yet. */
    val durationMs: Long
    val isPlaying: Boolean

    /** The preview played to its end. */
    val ended: Boolean

    /** The stream could not be played. */
    val failed: Boolean

    /** Sound level 0..1 (fade in / fade out). Platforms without it ignore it. */
    fun setVolume(v: Float) {}

    /** Frees the decoder. The player cannot be used after this. */
    fun release()
}

expect fun createPreviewPlayer(): PreviewPlayer
