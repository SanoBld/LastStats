@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.sanobld.laststats.core

import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryPlayback
import platform.AVFoundation.AVPlayer
import platform.AVFoundation.AVPlayerItem
import platform.AVFoundation.AVPlayerItemStatusFailed
import platform.AVFoundation.AVPlayerTimeControlStatusPlaying
import platform.AVFoundation.currentItem
import platform.AVFoundation.currentTime
import platform.AVFoundation.duration
import platform.AVFoundation.pause
import platform.AVFoundation.play
import platform.AVFoundation.replaceCurrentItemWithPlayerItem
import platform.AVFoundation.status
import platform.AVFoundation.timeControlStatus
import platform.AVFoundation.volume
import platform.CoreMedia.CMTimeGetSeconds
import platform.Foundation.NSURL

private class AvPreviewPlayer : PreviewPlayer {
    private var player: AVPlayer? = null
    private var hasFailedToStart = false

    override fun load(url: String) {
        release()
        hasFailedToStart = false
        val address = NSURL.URLWithString(url)
        if (address == null) {
            hasFailedToStart = true
            return
        }
        val session = AVAudioSession.sharedInstance()
        session.setCategory(AVAudioSessionCategoryPlayback, null)
        // No explicit setActive: the call is gone from the current iOS SDK binding,
        // and the session becomes active by itself when AVPlayer starts playing.
        val p = AVPlayer.playerWithPlayerItem(AVPlayerItem.playerItemWithURL(address))
        player = p
        p.play()
    }

    override fun pause() {
        player?.pause()
    }

    override fun resume() {
        player?.play()
    }

    private fun seconds(t: kotlinx.cinterop.CValue<platform.CoreMedia.CMTime>): Double {
        val v = CMTimeGetSeconds(t)
        return if (v.isNaN() || v.isInfinite()) 0.0 else v
    }

    override val positionMs: Long get() = player?.let { (seconds(it.currentTime()) * 1000).toLong() } ?: 0L
    override val durationMs: Long
        get() = player?.currentItem?.let { (seconds(it.duration) * 1000).toLong() } ?: 0L
    override fun setVolume(v: Float) {
        player?.volume = v.coerceIn(0f, 1f)
    }

    override val isPlaying: Boolean get() = player?.timeControlStatus == AVPlayerTimeControlStatusPlaying
    override val ended: Boolean
        get() {
            val d = durationMs
            return d > 0 && positionMs >= d - 250 && !isPlaying
        }
    override val failed: Boolean
        get() = hasFailedToStart || player?.currentItem?.status == AVPlayerItemStatusFailed

    override fun release() {
        player?.pause()
        player?.replaceCurrentItemWithPlayerItem(null)
        player = null
    }
}

actual fun createPreviewPlayer(): PreviewPlayer = AvPreviewPlayer()
