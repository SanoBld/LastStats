package com.sanobld.laststats.core

import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

actual fun decodeImageBitmap(bytes: ByteArray, maxPx: Int): ImageBitmap? = try {
    val options = BitmapFactory.Options()
    if (maxPx > 0) {
        options.inJustDecodeBounds = true
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        val side = maxOf(options.outWidth, options.outHeight)
        var sample = 1
        while (side / (sample * 2) >= maxPx) sample *= 2
        options.inJustDecodeBounds = false
        options.inSampleSize = sample
    }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)?.asImageBitmap()
} catch (_: Throwable) {
    null
}
