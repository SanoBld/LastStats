package com.sanobld.laststats.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.ui.theme.LocalReducedMotion
import kotlin.math.PI
import kotlin.math.sin

/** Three small animated bars, shown next to the track that plays now. */
@Composable
fun M3EqualizerBars(color: Color, modifier: Modifier = Modifier, size: Dp = 14.dp) {
    val still = LocalReducedMotion.current
    val loop = com.sanobld.laststats.ui.theme.rememberLoop(1100, enabled = !still)
    Canvas(modifier.size(size)) {
        val phase = loop.value
        val w = this.size.width
        val h = this.size.height
        val bar = w / 5f
        val radius = CornerRadius(2.dp.toPx())
        for (i in 0 until 3) {
            val f = if (still) 0.6f else 0.25f + 0.75f * (0.5f + 0.5f * sin(phase * 2f * PI.toFloat() + i * 2.1f))
            val bh = h * f
            // Bars are spread: left, middle, right.
            val x = i * (w - bar) / 2f
            drawRoundRect(color, Offset(x, h - bh), Size(bar, bh), radius)
        }
    }
}
