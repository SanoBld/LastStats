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
 */
private class JLayerPreviewPlayer : PreviewPlayer {
    @Volatile private var stop = false

    @Volatile private var paused = false

    @Volatile private var line: SourceDataLine? = null

    @Volatile private var hasEnded = false

    @Volatile private var hasFailed = false

    @Volatile private var playing = false

    @Volatile private var thread: Thread? = null

    @Volatile private var lengthMs = 0L

    @Volatile private var volume = 1f

    // Each load() starts a new run: an older run that is still stopping must not flag a failure
    @Volatile private var gen = 0

    // A paused copy (loaded in advance) must not start its sound before resume()
    private val gate = Object()

    override fun load(url: String) {
        release()
        stop = false
        // pause() called right after load() is kept: the decoder waits for resume()
        hasEnded = false
        hasFailed = false
        lengthMs = 0L
        val my = ++gen
        val t = Thread({ run(url, my) }, "preview-player")
        t.isDaemon = true
        thread = t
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
            p = try {
                java.net.URLDecoder.decode(p.replace("+", "%2B"), "UTF-8")
            } catch (_: Exception) {
                p
            }
        }
        return FileInputStream(File(p))
    }

    private fun waitIfPaused() {
        synchronized(gate) {
            while (paused && !stop) {
                try {
                    gate.wait(100)
                } catch (_: InterruptedException) {
                    return
                }
            }
        }
    }

    private fun openLine(format: AudioFormat): SourceDataLine {
        val l = AudioSystem.getSourceDataLine(format)
        l.open(format)
        l.start()
        line = l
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

    private fun run(src: String, my: Int) {
        var raw: InputStream? = null
        try {
            raw = BufferedInputStream(open(src), 64 * 1024)
            raw.mark(16)
            val head = ByteArray(4)
            val n = raw.read(head)
            raw.reset()
            val isWav = n == 4 && head[0] == 'R'.code.toByte() && head[1] == 'I'.code.toByte() &&
                head[2] == 'F'.code.toByte() && head[3] == 'F'.code.toByte()
            if (isWav) playWav(raw) else playMp3(raw)
            if (!stop && my == gen) {
                waitIfPaused()
                line?.drain()
                hasEnded = true
            }
        } catch (_: Exception) {
            if (!stop && my == gen) hasFailed = true
        } finally {
            if (my == gen) playing = false
            try {
                raw?.close()
            } catch (_: Exception) {
            }
        }
    }

    private fun playMp3(input: InputStream) {
        val bits = Bitstream(input)
        val decoder = Decoder()
        var elapsedMs = 0f
        try {
            while (!stop) {
                val header = bits.readFrame() ?: break
                val out = decoder.decodeFrame(header, bits) as SampleBuffer
                // Waits here (before the line starts) while a preloaded copy is paused
                waitIfPaused()
                if (stop) break
                val l = line ?: openLine(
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
                playing = !paused
                l.write(bytes, 0, bytes.size)
                elapsedMs += header.ms_per_frame()
                lengthMs = elapsedMs.toLong()
                bits.closeFrame()
            }
        } finally {
            try {
                bits.close()
            } catch (_: Exception) {
            }
        }
    }

    private fun playWav(input: InputStream) {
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
        lengthMs = if (ais.frameLength > 0) (ais.frameLength * 1000f / format.frameRate).toLong() else 0L
        val buf = ByteArray(4096 - 4096 % format.frameSize.coerceAtLeast(1))
        try {
            while (!stop) {
                val read = ais.read(buf, 0, buf.size)
                if (read <= 0) break
                waitIfPaused()
                if (stop) break
                val l = line ?: openLine(format)
                scale(buf, read)
                playing = !paused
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
        paused = true
        playing = false
        line?.stop()
    }

    override fun resume() {
        synchronized(gate) {
            paused = false
            gate.notifyAll()
        }
        line?.start()
        playing = line != null
    }

    override fun setVolume(v: Float) {
        volume = v.coerceIn(0f, 1f)
    }

    override val positionMs: Long get() = (line?.microsecondPosition ?: 0L) / 1000L

    /** Previews last about 30 seconds. The real length is only known once the stream has been read. */
    override val durationMs: Long get() = if (lengthMs > 0 && ended) lengthMs else maxOf(lengthMs, 30_000L)
    override val isPlaying: Boolean get() = playing && !paused && !hasEnded
    override val ended: Boolean get() = hasEnded
    override val failed: Boolean get() = hasFailed

    override fun release() {
        stop = true
        synchronized(gate) { gate.notifyAll() }
        val l = line
        line = null
        try {
            l?.stop()
            l?.close()
        } catch (_: Exception) {
        }
        thread?.interrupt()
        thread = null
        playing = false
    }
}

actual fun createPreviewPlayer(): PreviewPlayer = JLayerPreviewPlayer()
