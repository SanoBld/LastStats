package com.sanobld.laststats.core

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.FilterMipmap
import org.jetbrains.skia.FilterMode
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.MipmapMode

/**
 * Decodes a picture and, when [maxPx] is set, shrinks it so its longest side is at most [maxPx].
 * A 48 dp thumbnail then holds a small bitmap instead of a full 1000 px cover (about 4 MB each).
 */
actual fun decodeImageBitmap(bytes: ByteArray, maxPx: Int): ImageBitmap? = try {
    val image = Image.makeFromEncoded(bytes)
    val side = maxOf(image.width, image.height)
    if (maxPx <= 0 || side <= maxPx) {
        image.toComposeImageBitmap()
    } else {
        val k = maxPx.toFloat() / side
        val w = (image.width * k).toInt().coerceAtLeast(1)
        val h = (image.height * k).toInt().coerceAtLeast(1)
        val bitmap = Bitmap()
        bitmap.allocPixels(ImageInfo.makeN32Premul(w, h))
        val pixmap = bitmap.peekPixels()
        if (pixmap != null && image.scalePixels(pixmap, FilterMipmap(FilterMode.LINEAR, MipmapMode.LINEAR), false)) {
            image.close()
            bitmap.setImmutable()
            bitmap.asComposeImageBitmap()
        } else {
            image.toComposeImageBitmap()
        }
    }
} catch (_: Throwable) {
    null
}
