package com.sanobld.laststats.core

/** Decoded sound, one channel, 16 bits. */
class MonoPcm(val rate: Int, val samples: ShortArray)

/** Decodes a whole MP3 preview held in memory, or null when it cannot be read. Call it off the main thread. */
expect fun decodePreview(bytes: ByteArray): MonoPcm?

/** Collects interleaved 16-bit samples and mixes the channels down to one. */
internal class MonoMixer {
    private var buf = ShortArray(1 shl 20)
    private var size = 0

    fun add(count: Int, channels: Int, sample: (Int) -> Int) {
        val frames = count / channels.coerceAtLeast(1)
        if (size + frames > buf.size) buf = buf.copyOf(maxOf(buf.size * 2, size + frames))
        for (f in 0 until frames) {
            var sum = 0
            for (c in 0 until channels) sum += sample(f * channels + c)
            buf[size++] = (sum / channels).toShort()
        }
    }

    fun result(rate: Int): MonoPcm? = if (size == 0 || rate <= 0) null else MonoPcm(rate, buf.copyOf(size))
}
