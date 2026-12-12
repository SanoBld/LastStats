package com.sanobld.laststats.core

import androidx.compose.ui.graphics.ImageBitmap

/**
 * Decodes picture bytes (jpg, png, webp). [maxPx] above 0 lets the platform load a smaller copy when it can.
 * Returns null when the bytes are not a picture.
 */
expect fun decodeImageBitmap(bytes: ByteArray, maxPx: Int = 0): ImageBitmap?
