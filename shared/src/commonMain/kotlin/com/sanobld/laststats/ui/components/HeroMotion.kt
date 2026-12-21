package com.sanobld.laststats.ui.components

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import com.sanobld.laststats.ui.theme.LocalReducedMotion

/**
 * The big picture of a poster page as the page scrolls: parallax. It slides up at half the speed of the
 * cards, so its centre stays in view longer, and fades as the cards cover it. The picture is never scaled
 * or stretched.
 */
@Composable
fun Modifier.heroScrollMotion(scroll: ScrollState, heroHeight: Dp): Modifier {
    if (LocalReducedMotion.current) return this
    return this.graphicsLayer {
        val y = scroll.value.toFloat()
        val k = (y / heroHeight.toPx()).coerceIn(0f, 1f)
        translationY = -y * 0.5f
        alpha = 1f - 0.6f * k
    }
}
