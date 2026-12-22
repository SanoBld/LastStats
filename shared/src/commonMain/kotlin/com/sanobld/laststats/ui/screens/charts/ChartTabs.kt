package com.sanobld.laststats.ui.screens.charts

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.core.M3Haptic
import com.sanobld.laststats.core.rememberHaptics
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.ui.components.M3PressTiles
import com.sanobld.laststats.ui.theme.CookieShape
import com.sanobld.laststats.ui.theme.LocalReducedMotion
import com.sanobld.laststats.ui.theme.M3Motion

/**
 * The categories of the Charts page: an icon in a shape with its name below. The circle of the picked one turns
 * into a cookie of the accent colour, so categories never look like the period filters right under them.
 */
@Composable
internal fun ChartTabsRow(selected: ChartTab, tabs: List<ChartTab> = ChartTab.entries, onSelect: (ChartTab) -> Unit) {
    val haptic = rememberHaptics()
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // On a phone the tiles share the width; on a wide window they stay together at the start
        val room = (maxWidth - 24.dp).coerceAtMost(88.dp * tabs.size)
        M3PressTiles(
            selected = tabs.indexOf(selected),
            minWidth = room,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp),
        ) { press ->
            tabs.forEachIndexed { i, t ->
                ChartTabTile(t, t == selected, { press(i) }) {
                    if (t != selected) {
                        haptic(M3Haptic.Selection)
                        onSelect(t)
                    }
                }
            }
        }
    }
}

@Composable
private fun ChartTabTile(tab: ChartTab, on: Boolean, press: () -> Float, onClick: () -> Unit) {
    val s = MaterialTheme.colorScheme
    val source = remember { MutableInteractionSource() }
    val reduced = LocalReducedMotion.current
    val pick by animateFloatAsState(
        if (on) 1f else 0f,
        if (reduced) androidx.compose.animation.core.snap() else spring(dampingRatio = 0.55f, stiffness = 320f), label = "tabPick",
    )
    val bg by animateColorAsState(if (on) s.primary else s.secondaryContainer, M3Motion.effectsDefault(), label = "tabBg")
    val fg by animateColorAsState(if (on) s.onPrimary else s.onSecondaryContainer, M3Motion.effectsDefault(), label = "tabFg")
    val name by animateColorAsState(if (on) s.primary else s.onSurfaceVariant, M3Motion.effectsDefault(), label = "tabName")
    Column(
        Modifier.clip(RoundedCornerShape(20.dp))
            .selectable(selected = on, interactionSource = source, indication = null, role = Role.Tab, onClick = onClick)
            .widthIn(min = 56.dp)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(46.dp), contentAlignment = Alignment.Center) {
            // The shape turns while it changes; the icon stays upright
            Box(
                Modifier.size(46.dp)
                    .graphicsLayer {
                        val k = (0.9f + 0.1f * pick) * (1f + 0.14f * press())
                        scaleX = k
                        scaleY = k
                        rotationZ = 80f * pick
                    }
                    .clip(CookieShape(lobes = 9, amplitude = 0.07f * pick.coerceIn(0f, 1f)))
                    .background(bg)
                    .indication(source, ripple()),
            )
            Icon(tab.icon, null, Modifier.size(22.dp), tint = fg)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            tx(tab.label), Modifier.wrapContentWidth(unbounded = true).padding(horizontal = 4.dp),
            style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = name, maxLines = 1, softWrap = false,
        )
    }
}
