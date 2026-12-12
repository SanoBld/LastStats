package com.sanobld.laststats.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import com.sanobld.laststats.core.QrEncoder

/** QR code of [data], drawn with square dots of [color] on a clear background. */
@Composable
fun QrCode(data: String, color: Color, modifier: Modifier = Modifier) {
    val m = remember(data) { QrEncoder.encode(data) } ?: return
    Canvas(modifier) {
        val n = m.size
        val cell = size.minDimension / n
        // Draw a bit bigger than one cell so no thin lines show between dots
        val dot = Size(cell + 0.6f, cell + 0.6f)
        for (y in 0 until n) for (x in 0 until n) {
            if (m[y][x]) drawRect(color, Offset(x * cell, y * cell), dot)
        }
    }
}
