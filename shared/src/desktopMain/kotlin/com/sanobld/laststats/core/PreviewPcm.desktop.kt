package com.sanobld.laststats.core

import java.io.ByteArrayInputStream
import javazoom.jl.decoder.Bitstream
import javazoom.jl.decoder.Decoder
import javazoom.jl.decoder.SampleBuffer

actual fun decodePreview(bytes: ByteArray): MonoPcm? = try {
    val bits = Bitstream(ByteArrayInputStream(bytes))
    val decoder = Decoder()
    val mixer = MonoMixer()
    while (true) {
        val header = bits.readFrame() ?: break
        val out = decoder.decodeFrame(header, bits) as SampleBuffer
        val b = out.buffer
        mixer.add(out.bufferLength, decoder.outputChannels) { b[it].toInt() }
        bits.closeFrame()
    }
    mixer.result(decoder.outputFrequency)
} catch (_: Exception) {
    null
}
