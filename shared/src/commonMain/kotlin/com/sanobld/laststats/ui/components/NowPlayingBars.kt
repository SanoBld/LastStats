/**
 * Copied from Metrolist (https://github.com/MetrolistGroup/Metrolist):
 * Metrolist Project (C) 2026, licensed under GPL-3.0 | See git history for contributors.
 * Source: ui/components/NowPlayingBars.kt.
 * Changes: the phase comes from LastStats' rememberLoop (stops when the page is hidden, the app is in the
 * background or motion is reduced), a still equaliser is drawn instead of a pause icon, the size is a parameter.
 */

package com.sanobld.laststats.ui.components

import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.ui.theme.rememberLoop

/** One loop of the phase. The three bars run at 400, 500 and 350 ms inside it, so the pattern never looks repeated. */
private const val CYCLE_MS = 28_000

/**
 * Three bouncing bars that say "playing now" (Metrolist's NowPlayingBars).
 * The bars move only while [animated] is true and motion is allowed; otherwise they stand still at mid height.
 * The frame is read in the draw phase, so the animation never recomposes the caller.
 */
@Composable
fun NowPlayingBars(
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    animated: Boolean = true,
    description: String? = null,
) {
    val phase = rememberLoop(CYCLE_MS, animated)

    fun height(start: Float, end: Float, duration: Float, easing: Easing): Float {
        val cycle = (phase.value * CYCLE_MS / duration) % 2f
        val fraction = if (cycle <= 1f) cycle else 2f - cycle
        return start + (end - start) * easing.transform(fraction)
    }

    Canvas(
        modifier
            .size(size)
            .semantics { description?.let { contentDescription = it } },
    ) {
        val totalW = this.size.width
        val totalH = this.size.height
        val barW = totalW * 0.2f
        val gap = (totalW - barW * 3f) / 4f
        val radius = CornerRadius(barW / 2f, barW / 2f)

        val h1 = height(0.45f, 1f, 400f, FastOutSlowInEasing) * totalH
        val h2 = height(1f, 0.3f, 500f, FastOutSlowInEasing) * totalH
        val h3 = height(0.7f, 1f, 350f, LinearEasing) * totalH

        drawRoundRect(color, Offset(gap, totalH - h1), Size(barW, h1), radius)
        drawRoundRect(color, Offset(gap * 2f + barW, totalH - h2), Size(barW, h2), radius)
        drawRoundRect(color, Offset(gap * 3f + barW * 2f, totalH - h3), Size(barW, h3), radius)
    }
}
