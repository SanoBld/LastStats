package com.sanobld.laststats.core

import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.net.URL
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioInputStream
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.SourceDataLine
import javazoom.jl.decoder.Bitstream
import javazoom.jl.decoder.Decoder
import javazoom.jl.decoder.SampleBuffer

/**
 * Plays a preview on the desktop: MP3 with the JLayer decoder, WAV with the Java sound API,
 * from a web address or a local file ("file://C:\x.mp3" is accepted, the Windows form too).
 * Volume is applied on the samples, so fades work everywhere (no mixer control needed).
 *
 * Each [load] starts its own [Run] with its own sound line and flags: a song that is still
 * stopping (stuck on the network, for example) can never play over the next one or take its line.
 */
private class JLayerPreviewPlayer : PreviewPlayer {
    /** One song being played: everything the decoding thread and the player share about it. */
    private class Run(val src: String) {
        @Volatile var stop = false

        @Volatile var paused = false

        @Volatile var line: SourceDataLine? = null

        @Volatile var ended = false

        @Volatile var failed = false

        @Volatile var playing = false

        @Volatile var lengthMs = 0L

        // A paused copy (loaded in advance) must not start its sound before resume()
        val gate = Object()
        var thread: Thread? = null
    }

    @Volatile private var cur: Run? = null

    @Volatile private var volume = 1f

    override fun load(url: String) {
        release()
        // A new song always starts playing; pause() called right after load() is kept
        // (the decoder then waits for resume() before any sound comes out)
        val r = Run(url)
        cur = r
        val t = Thread({ run(r) }, "preview-player")
        t.isDaemon = true
        r.thread = t
        t.start()
    }

    /** web address or local path / file URL -> stream */
    private fun open(src: String): InputStream {
        val s = src.trim()
        if (s.startsWith("http://", true) || s.startsWith("https://", true)) {
            val c = URL(s).openConnection()
            c.connectTimeout = 10_000
            c.readTimeout = 15_000
            return c.getInputStream()
        }
        var p = s
        if (p.startsWith("file:", true)) {
            p = p.substring(5).trimStart('/').let { rest ->
                // file:///C:/x -> C:/x on Windows, file:///home/x -> /home/x elsewhere
                if (rest.length > 1 && rest[1] == ':') rest else "/$rest"
            }
            // Only a real file URL is decoded ("%20" -> " "); a plain path is kept as it is
            if (!File(p).exists()) {
                p = try {
                    java.net.URLDecoder.decode(p.replace("+", "%2B"), "UTF-8")
                } catch (_: Exception) {
                    p
                }
            }
        }
        return FileInputStream(File(p))
    }

    private fun waitIfPaused(r: Run) {
        synchronized(r.gate) {
            while (r.paused && !r.stop) {
                try {
                    r.gate.wait(100)
                } catch (_: InterruptedException) {
                    return
                }
            }
        }
    }

    private fun openLine(r: Run, format: AudioFormat): SourceDataLine {
        val l = AudioSystem.getSourceDataLine(format)
        // About a quarter of a second of buffer: fades and pauses are heard at once
        val quarter = (format.frameRate / 4).toInt().coerceAtLeast(1) * format.frameSize
        try {
            l.open(format, quarter)
        } catch (_: Exception) {
            l.open(format)
        }
        if (r.stop) {
            l.close()
            throw IllegalStateException("stopped")
        }
        r.line = l
        if (!r.paused) l.start()
        return l
    }

    /** Applies the volume to 16-bit little endian samples. */
    private fun scale(b: ByteArray, len: Int) {
        val v = volume
        if (v >= 0.999f) return
        var i = 0
        while (i + 1 < len) {
            val s = ((b[i + 1].toInt() shl 8) or (b[i].toInt() and 0xFF)).toShort().toInt()
            val o = (s * v).toInt().coerceIn(-32768, 32767)
            b[i] = (o and 0xFF).toByte()
            b[i + 1] = (o shr 8).toByte()
            i += 2
        }
    }

    private fun run(r: Run) {
        var raw: InputStream? = null
        try {
            raw = BufferedInputStream(open(r.src), 64 * 1024)
            raw.mark(16)
            val head = ByteArray(4)
            val n = raw.read(head)
            raw.reset()
            val isWav = n == 4 && head[0] == 'R'.code.toByte() && head[1] == 'I'.code.toByte() &&
                head[2] == 'F'.code.toByte() && head[3] == 'F'.code.toByte()
            if (isWav) playWav(r, raw) else playMp3(r, raw)
            if (!r.stop) {
                waitIfPaused(r)
                r.line?.drain()
                if (!r.stop) r.ended = true
            }
        } catch (_: Exception) {
            if (!r.stop) r.failed = true
        } finally {
            r.playing = false
            try {
                raw?.close()
            } catch (_: Exception) {
            }
            // The line of a song that was stopped is closed here too, in case it opened late
            if (r.stop) {
                try {
                    r.line?.close()
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun playMp3(r: Run, input: InputStream) {
        val bits = Bitstream(input)
        val decoder = Decoder()
        var elapsedMs = 0f
        var frames = 0
        try {
            while (!r.stop) {
                val header = bits.readFrame() ?: break
                val out = decoder.decodeFrame(header, bits) as SampleBuffer
                frames++
                // Waits here (before the line starts) while a preloaded copy is paused
                waitIfPaused(r)
                if (r.stop) break
                val l = r.line ?: openLine(
                    r,
                    AudioFormat(decoder.outputFrequency.toFloat(), 16, decoder.outputChannels, true, false),
                )
                val shorts = out.buffer
                val count = out.bufferLength
                val bytes = ByteArray(count * 2)
                for (i in 0 until count) {
                    bytes[i * 2] = (shorts[i].toInt() and 0xFF).toByte()
                    bytes[i * 2 + 1] = (shorts[i].toInt() shr 8).toByte()
                }
                scale(bytes, bytes.size)
                r.playing = !r.paused
                l.write(bytes, 0, bytes.size)
                elapsedMs += header.ms_per_frame()
                r.lengthMs = elapsedMs.toLong()
                bits.closeFrame()
            }
        } finally {
            try {
                bits.close()
            } catch (_: Exception) {
            }
        }
        // Not a single MP3 frame (an HTML error page, an empty file...): the song cannot be played
        if (frames == 0 && !r.stop) throw IllegalStateException("no audio")
    }

    private fun playWav(r: Run, input: InputStream) {
        var ais: AudioInputStream = AudioSystem.getAudioInputStream(input)
        val base = ais.format
        if (base.encoding != AudioFormat.Encoding.PCM_SIGNED || base.sampleSizeInBits != 16 || base.isBigEndian) {
            val target = AudioFormat(
                AudioFormat.Encoding.PCM_SIGNED, base.sampleRate, 16, base.channels,
                base.channels * 2, base.sampleRate, false,
            )
            ais = AudioSystem.getAudioInputStream(target, ais)
        }
        val format = ais.format
        r.lengthMs = if (ais.frameLength > 0) (ais.frameLength * 1000f / format.frameRate).toLong() else 0L
        val buf = ByteArray(4096 - 4096 % format.frameSize.coerceAtLeast(1))
        try {
            while (!r.stop) {
                val read = ais.read(buf, 0, buf.size)
                if (read <= 0) break
                waitIfPaused(r)
                if (r.stop) break
                val l = r.line ?: openLine(r, format)
                scale(buf, read)
                r.playing = !r.paused
                l.write(buf, 0, read)
            }
        } finally {
            try {
                ais.close()
            } catch (_: Exception) {
            }
        }
    }

    override fun pause() {
        val r = cur ?: return
        r.paused = true
        r.playing = false
        r.line?.stop()
    }

    override fun resume() {
        val r = cur ?: return
        synchronized(r.gate) {
            r.paused = false
            r.gate.notifyAll()
        }
        val l = r.line
        l?.start()
        r.playing = l != null
    }

    override fun setVolume(v: Float) {
        volume = v.coerceIn(0f, 1f)
    }

    override val positionMs: Long get() = (cur?.line?.microsecondPosition ?: 0L) / 1000L

    /** Previews last about 30 seconds. The real length is only known once the stream has been read. */
    override val durationMs: Long
        get() {
            val r = cur ?: return 0L
            return if (r.lengthMs > 0 && r.ended) r.lengthMs else maxOf(r.lengthMs, 30_000L)
        }
    override val isPlaying: Boolean get() = cur?.let { it.playing && !it.paused && !it.ended } ?: false
    override val ended: Boolean get() = cur?.ended ?: false
    override val failed: Boolean get() = cur?.failed ?: false

    override fun release() {
        val r = cur ?: return
        cur = null
        r.stop = true
        synchronized(r.gate) { r.gate.notifyAll() }
        val l = r.line
        try {
            l?.stop()
            l?.flush()
            l?.close()
        } catch (_: Exception) {
        }
        r.thread?.interrupt()
        r.playing = false
    }
}

actual fun createPreviewPlayer(): PreviewPlayer = JLayerPreviewPlayer()
