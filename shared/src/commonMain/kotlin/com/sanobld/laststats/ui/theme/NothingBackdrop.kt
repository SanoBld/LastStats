package com.sanobld.laststats.ui.theme

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap

/**
 * The Nothing OS 5.0 background (as Nothing's "release roadmap" visual): a soft gradient
 * (dark: night blue, steel blue, grey; light: the Lucent pastels, lilac, green and peach), with a fine "+" every 96 dp
 * and small dots every 24 dp. It is fully opaque, so pages drawn on it never show what is below.
 * Everything is built once per size, then only drawn.
 */
fun Modifier.nothingBackdrop(dark: Boolean): Modifier = drawWithCache {
    val w = size.width
    val h = size.height
    val big = maxOf(w, h)
    val base = if (dark) Color(0xFF060A16) else Color(0xFFECECEE)
    // Radial glows: (colour, centre x, centre y, radius) in parts of the screen
    val glows = if (dark) {
        listOf(
            Brush.radialGradient(listOf(Color(0xFF03050C), Color.Transparent), Offset(0f, 0f), big * 0.7f),
            Brush.radialGradient(listOf(Color(0xE62B6C99), Color.Transparent), Offset(w * 0.72f, h * 0.6f), big * 0.75f),
            // grey corner kept soft, so white text on it stays readable
            Brush.radialGradient(listOf(Color(0x998C8F8F), Color.Transparent), Offset(w, h), big * 0.55f),
        )
    } else {
        listOf(
            // Lucent pastels of the Nothing OS 5.0 visuals: lilac, green, peach
            Brush.radialGradient(listOf(Color(0xE6D6CDEE), Color.Transparent), Offset(w, 0f), big * 0.7f),
            Brush.radialGradient(listOf(Color(0xE6CDE8C0), Color.Transparent), Offset(w * 0.88f, h * 0.7f), big * 0.7f),
            Brush.radialGradient(listOf(Color(0xD9F1DCCB), Color.Transparent), Offset(0f, h), big * 0.75f),
            Brush.radialGradient(listOf(Color.White, Color.Transparent), Offset(w * 0.1f, h * 0.1f), big * 0.6f),
        )
    }
    val step = 24f * density
    val arm = 4f * density
    val ink = if (dark) Color.White else Color.Black
    val dots = ArrayList<Offset>()
    val crosses = ArrayList<Offset>()
    var y = step / 2f
    var row = 0
    while (y < h) {
        var x = step / 2f
        var col = 0
        while (x < w) {
            // every 4th point of every 4th row is a "+", the others are dots
            if (row % 4 == 1 && col % 4 == 1) {
                crosses += Offset(x - arm, y); crosses += Offset(x + arm, y)
                crosses += Offset(x, y - arm); crosses += Offset(x, y + arm)
            } else {
                dots += Offset(x, y)
            }
            x += step
            col++
        }
        y += step
        row++
    }
    val dotSize = 1.8f * density
    val line = 1f * density
    onDrawBehind {
        drawRect(base)
        glows.forEach { drawRect(it) }
        drawPoints(dots, PointMode.Points, ink.copy(alpha = 0.12f), strokeWidth = dotSize, cap = StrokeCap.Round)
        drawPoints(crosses, PointMode.Lines, ink.copy(alpha = if (dark) 0.3f else 0.22f), strokeWidth = line)
    }
}
