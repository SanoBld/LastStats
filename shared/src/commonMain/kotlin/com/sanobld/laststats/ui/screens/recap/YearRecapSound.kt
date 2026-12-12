package com.sanobld.laststats.ui.screens.recap

import com.sanobld.laststats.core.PreviewPlayer
import com.sanobld.laststats.core.appDataDirectory
import com.sanobld.laststats.core.createPreviewPlayer
import com.sanobld.laststats.data.local.StorageIo
import kotlin.math.exp
import kotlin.random.Random

/**
 * Paper tear played when a card pack is opened. Made in code (no sound file to ship):
 * crisp noise with random cracks, written once as a WAV file.
 */
internal object YrSound {
    private var player: PreviewPlayer? = null
    private var file: String? = null

    private fun wav(): ByteArray {
        val rate = 44100
        val n = (rate * 0.55).toInt()
        val pcm = ShortArray(n)
        val rnd = Random(7)
        // Paper tear: bright noise (high-pass) made of many small random cracks,
        // with a rough level that wanders, getting louder then fading out
        var lp = 0.0
        var lp2 = 0.0
        var rough = 0.5
        var crack = 0.0
        for (i in 0 until n) {
            val t = i.toDouble() / rate
            val env = (t / 0.035).coerceAtMost(1.0) * (if (t < 0.38) 1.0 else exp(-(t - 0.38) / 0.05))
            // Rough level: random walk, changes many times per second
            if (i % 220 == 0) rough = (rough + (rnd.nextDouble() - 0.5) * 0.7).coerceIn(0.15, 1.0)
            // Cracks: short loud bursts at random moments
            if (rnd.nextDouble() < 0.0045) crack = 0.6 + rnd.nextDouble() * 0.4
            crack *= 0.985
            val noise = rnd.nextDouble() * 2 - 1
            lp += (noise - lp) * 0.12
            val bright = noise - lp // high-pass: keeps the crisp part
            lp2 += (bright - lp2) * 0.55 // takes off the harshest hiss
            val v = (lp2 * (0.35 * rough + crack) * env * 1.6).coerceIn(-1.0, 1.0)
            pcm[i] = (v * 30000).toInt().toShort()
        }
        val data = n * 2
        val out = ByteArray(44 + data)
        fun w32(o: Int, v: Int) { for (k in 0..3) out[o + k] = (v shr (8 * k)).toByte() }
        fun w16(o: Int, v: Int) { for (k in 0..1) out[o + k] = (v shr (8 * k)).toByte() }
        "RIFF".encodeToByteArray().copyInto(out, 0)
        w32(4, 36 + data)
        "WAVEfmt ".encodeToByteArray().copyInto(out, 8)
        w32(16, 16); w16(20, 1); w16(22, 1); w32(24, rate); w32(28, rate * 2); w16(32, 2); w16(34, 16)
        "data".encodeToByteArray().copyInto(out, 36)
        w32(40, data)
        for (i in 0 until n) w16(44 + i * 2, pcm[i].toInt())
        return out
    }

    /** Plays the pack sound. Silent where the platform cannot play a WAV file. */
    fun packOpen() {
        try {
            val path = file ?: run {
                val p = StorageIo.path(appDataDirectory(), "sounds", "pack_tear.wav")
                if (!StorageIo.fs.exists(p)) StorageIo.writeAtomic(p, wav())
                p.toString().also { file = it }
            }
            val pl = player ?: createPreviewPlayer().also { player = it }
            pl.setVolume(0.8f)
            pl.load("file://$path")
        } catch (_: Exception) {
        }
    }
}
