package com.sanobld.laststats.ui.components

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import com.sanobld.laststats.ui.theme.LocalReducedMotion

/**
 * The big picture of a poster page as the page scrolls: it slides up at half the speed of the text
 * (parallax), gets squashed a little from the top while it widens, and fades, as if pressed under the cards.
 */
@Composable
fun Modifier.heroScrollMotion(scroll: ScrollState, heroHeight: Dp): Modifier {
    if (LocalReducedMotion.current) return this
    return this.graphicsLayer {
        val y = scroll.value.toFloat()
        val k = (y / heroHeight.toPx()).coerceIn(0f, 1f)
        translationY = -y * 0.45f
        transformOrigin = TransformOrigin(0.5f, 0f)
        scaleY = 1f - 0.16f * k
        scaleX = 1f + 0.06f * k
        alpha = 1f - 0.55f * k
    }
}
