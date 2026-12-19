/**
 * Adapted from Metrolist (https://github.com/MetrolistGroup/Metrolist):
 * Metrolist Project (C) 2026, licensed under GPL-3.0 | See git history for contributors.
 * Source: ui/components/TrackMarquee.kt (singleLineMarquee).
 * Changes: built on Compose's basicMarquee for every platform, turned off when motion is reduced.
 */

package com.sanobld.laststats.ui.components

import androidx.compose.foundation.basicMarquee
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.ui.theme.LocalPageActive
import com.sanobld.laststats.ui.theme.LocalReducedMotion

/**
 * A title too long for its line scrolls once, three seconds after it appears, then rests on its start
 * (Metrolist's singleLineMarquee). A single pass reads the whole name without a loop that keeps the screen busy.
 * Use it with maxLines = 1; a title that fits does not move.
 */
@Composable
fun Modifier.singleLineMarquee(): Modifier {
    if (LocalReducedMotion.current || !LocalPageActive.current) return this
    return basicMarquee(iterations = 1, initialDelayMillis = 3000, velocity = 30.dp)
}
