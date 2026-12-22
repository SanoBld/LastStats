@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.sanobld.laststats.core

import com.sanobld.laststats.data.local.StorageIo
import kotlinx.cinterop.get
import platform.AVFAudio.AVAudioFile
import platform.AVFAudio.AVAudioPCMBuffer
import platform.Foundation.NSURL
import platform.Foundation.NSUUID

/** AVAudioFile only reads files, so the preview goes through a short-lived one. */
actual fun decodePreview(bytes: ByteArray): MonoPcm? {
    val path = StorageIo.path(appDataDirectory(), "pv_tmp", NSUUID().UUIDString + ".mp3")
    return try {
        if (!StorageIo.writeAtomic(path, bytes)) return null
        val file = AVAudioFile(forReading = NSURL.fileURLWithPath(path.toString()), error = null)
        val format = file.processingFormat
        val buffer = AVAudioPCMBuffer(pCMFormat = format, frameCapacity = file.length.toUInt()) ?: return null
        if (!file.readIntoBuffer(buffer, null)) return null
        val data = buffer.floatChannelData ?: return null
        val channels = format.channelCount.toInt()
        val mixer = MonoMixer()
        mixer.add(buffer.frameLength.toInt() * channels, channels) { i ->
            ((data[i % channels]?.get(i / channels) ?: 0f) * 32767f).toInt().coerceIn(-32768, 32767)
        }
        mixer.result(format.sampleRate.toInt())
    } catch (_: Exception) {
        null
    } finally {
        StorageIo.delete(path)
    }
}
