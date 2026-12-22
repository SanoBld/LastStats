package com.sanobld.laststats.core

import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaDataSource
import android.media.MediaExtractor
import android.media.MediaFormat
import java.nio.ByteOrder

private class BytesSource(private val bytes: ByteArray) : MediaDataSource() {
    override fun getSize(): Long = bytes.size.toLong()

    override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int {
        if (position >= bytes.size) return -1
        val n = minOf(size, bytes.size - position.toInt())
        bytes.copyInto(buffer, offset, position.toInt(), position.toInt() + n)
        return n
    }

    override fun close() {}
}

private const val WAIT_US = 10_000L

/** Rounds of [WAIT_US] without any sound before a stuck decoder is given up (about 3 seconds). */
private const val MAX_IDLE = 300

actual fun decodePreview(bytes: ByteArray): MonoPcm? {
    val extractor = MediaExtractor()
    var codec: MediaCodec? = null
    return try {
        extractor.setDataSource(BytesSource(bytes))
        val track = (0 until extractor.trackCount).firstOrNull {
            extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME).orEmpty().startsWith("audio/")
        } ?: return null
        extractor.selectTrack(track)
        val format = extractor.getTrackFormat(track)
        var rate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        var channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
        var float = false
        val dec = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME)!!)
        codec = dec
        dec.configure(format, null, null, 0)
        dec.start()
        val mixer = MonoMixer()
        val info = MediaCodec.BufferInfo()
        var inputDone = false
        var idle = 0
        while (idle < MAX_IDLE) {
            if (!inputDone) {
                val i = dec.dequeueInputBuffer(WAIT_US)
                if (i >= 0) {
                    val n = extractor.readSampleData(dec.getInputBuffer(i)!!, 0)
                    if (n < 0) {
                        dec.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        inputDone = true
                    } else {
                        dec.queueInputBuffer(i, 0, n, extractor.sampleTime, 0)
                        extractor.advance()
                    }
                }
            }
            val o = dec.dequeueOutputBuffer(info, WAIT_US)
            if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                val f = dec.outputFormat
                rate = f.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                channels = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                float = f.containsKey(MediaFormat.KEY_PCM_ENCODING) &&
                    f.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT
            }
            if (o < 0) {
                idle++
                continue
            }
            idle = 0
            val out = dec.getOutputBuffer(o)!!
            out.position(info.offset)
            out.limit(info.offset + info.size)
            out.order(ByteOrder.nativeOrder())
            if (float) {
                val b = out.asFloatBuffer()
                mixer.add(b.remaining(), channels) { (b.get(it) * 32767f).toInt().coerceIn(-32768, 32767) }
            } else {
                val b = out.asShortBuffer()
                mixer.add(b.remaining(), channels) { b.get(it).toInt() }
            }
            dec.releaseOutputBuffer(o, false)
            if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return mixer.result(rate)
        }
        null
    } catch (_: Exception) {
        null
    } finally {
        runCatching { codec?.stop() }
        runCatching { codec?.release() }
        runCatching { extractor.release() }
    }
}
