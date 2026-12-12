package com.sanobld.laststats.core

import androidx.compose.ui.graphics.ImageBitmap

/** Encodes an image as PNG bytes (used by the share images). Returns an empty array when it fails. */
expect fun encodePng(image: ImageBitmap): ByteArray
