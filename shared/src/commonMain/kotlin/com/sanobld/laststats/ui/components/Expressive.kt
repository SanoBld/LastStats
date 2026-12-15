/**
 * Parts of this file are copied from Metrolist (https://github.com/MetrolistGroup/Metrolist):
 * Metrolist Project (C) 2026, licensed under GPL-3.0 | See git history for contributors.
 * Sources: ui/components/ChipShelf.kt (ExpressiveFilterChip), ui/components/SegmentedToggle.kt,
 * ui/components/ExpressiveSwitch.kt, ui/components/RefreshIndicator.kt, ui/utils/ShapeUtils.kt
 * (segmentedGroupShape) and ui/settings/SettingsRowColors.kt (settingsRowContainerColor).
 * Changes: LastStats haptics and icons, optional leading icons, weighted segments.
 */

package com.sanobld.laststats.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import com.sanobld.laststats.ui.theme.m3Clickable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.core.M3Haptic
import com.sanobld.laststats.core.rememberHaptics

/** Settings row colour. Pure black collapses the container tokens: tonal elevation keeps the theme tint. */
fun ColorScheme.settingsRowContainerColor(pressed: Boolean = false): Color {
    val container = if (pressed) surfaceContainerHighest else surfaceContainerHigh
    return if (container == background) surfaceColorAtElevation(if (pressed) 12.dp else 6.dp) else container
}

/** Rows of a group: big corners outside, small between rows; a pressed row rounds all its corners. */
@Composable
fun segmentedGroupShape(
    isFirst: Boolean,
    isLast: Boolean,
    pressed: Boolean,
    outer: Dp = 20.dp,
    inner: Dp = 5.dp,
): Shape {
    // Nothing OS: grouped rows with fixed corners (no press morph)
    if (com.sanobld.laststats.ui.theme.LocalNothingUi.current) {
        val o = 16.dp
        val i = 4.dp
        return RoundedCornerShape(
            topStart = if (isFirst) o else i, topEnd = if (isFirst) o else i,
            bottomStart = if (isLast) o else i, bottomEnd = if (isLast) o else i,
        )
    }
    val spec = MaterialTheme.motionScheme.fastSpatialSpec<Dp>()
    val top by animateDpAsState(if (isFirst || pressed) outer else inner, spec, label = "segmentTop")
    val bottom by animateDpAsState(if (isLast || pressed) outer else inner, spec, label = "segmentBottom")
    return RoundedCornerShape(
        topStart = top.coerceAtLeast(0.dp), topEnd = top.coerceAtLeast(0.dp),
        bottomStart = bottom.coerceAtLeast(0.dp), bottomEnd = bottom.coerceAtLeast(0.dp),
    )
}

/**
 * Watches presses on a container without taking them from its children.
 * A drag (scroll) cancels the press.
 */
fun Modifier.observePress(onPress: (Boolean) -> Unit): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        onPress(true)
        try {
            waitForUpOrCancellation(PointerEventPass.Final)
        } finally {
            onPress(false)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    ToggleButton(
        checked = selected,
        onCheckedChange = { onClick() },
        enabled = enabled,
        shapes = ToggleButtonDefaults.shapesFor(ButtonDefaults.ExtraSmallContainerHeight),
        colors =
            ToggleButtonDefaults.colors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                contentColor = MaterialTheme.colorScheme.onSurface,
                checkedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                checkedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
        contentPadding = ButtonDefaults.ExtraSmallContentPadding,
        modifier =
            modifier
                .height(ButtonDefaults.ExtraSmallContainerHeight)
                .semantics { this.selected = selected },
    ) {
        label()
    }
}

/** Connected toggle buttons, one per label. From Metrolist's SegmentedToggle; segments share the width. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SegmentedToggle(
    selectedIndex: Int,
    labels: List<String?>,
    modifier: Modifier = Modifier,
    icons: List<ImageVector?>? = null,
    enabled: Boolean = true,
    onSelected: (Int) -> Unit,
) {
    val haptic = rememberHaptics()
    // Nothing OS 5.0: one pill track, the picked segment is a lighter pill that slides
    if (com.sanobld.laststats.ui.theme.LocalNothingUi.current) {
        NothingSegmented(selectedIndex, labels, modifier, icons, enabled) { haptic(M3Haptic.Selection); onSelected(it) }
        return
    }
    Row(
        modifier = modifier.fillMaxWidth().height(48.dp),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        labels.forEachIndexed { index, label ->
            val base =
                when {
                    labels.size == 1 -> ToggleButtonDefaults.shapesFor(48.dp)
                    index == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    index == labels.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                }
            // Nothing: the segments keep their shape when pressed or picked
            val shapes = if (com.sanobld.laststats.ui.theme.LocalNothingUi.current) {
                androidx.compose.material3.ToggleButtonShapes(base.shape, base.shape, base.shape)
            } else {
                base
            }
            val checked = selectedIndex == index
            // Icon-only segments stay small, the one with its label grows (animated)
            val mixed = labels.any { it == null } && labels.any { it != null }
            val w by androidx.compose.animation.core.animateFloatAsState(
                if (mixed && label != null) 2.6f else 1f,
                androidx.compose.animation.core.spring(dampingRatio = 0.8f, stiffness = 500f), label = "segW",
            )
            ToggleButton(
                checked = checked,
                onCheckedChange = {
                    if (!checked) haptic(M3Haptic.Selection)
                    onSelected(index)
                },
                enabled = enabled,
                modifier = Modifier.weight(w).fillMaxHeight().semantics { this.selected = checked },
                shapes = shapes,
                contentPadding = ButtonDefaults.contentPaddingFor(48.dp),
            ) {
                val icon = icons?.getOrNull(index)
                if (icon != null) {
                    Icon(icon, contentDescription = null, modifier = Modifier.size(ToggleButtonDefaults.IconSize))
                    if (label != null) Spacer(Modifier.width(ToggleButtonDefaults.IconSpacing))
                }
                if (label != null) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** Tabs as in Nothing X ("SEM. / L / A"): a pill track, the picked option an ink pill that slides. */
@Composable
private fun NothingSegmented(
    selectedIndex: Int,
    labels: List<String?>,
    modifier: Modifier,
    icons: List<ImageVector?>?,
    enabled: Boolean,
    onSelected: (Int) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = com.sanobld.laststats.ui.theme.LocalIsDarkTheme.current
    // As Nothing X: a #1C1C1C (dark) or white (light) track, the picked option an ink pill
    val track = if (dark) Color(0xFF1C1C1C) else Color.White
    val pill = scheme.primary
    val n = labels.size.coerceAtLeast(1)
    val pos by androidx.compose.animation.core.animateFloatAsState(
        selectedIndex.coerceAtLeast(0).toFloat(),
        androidx.compose.animation.core.tween(250, easing = com.sanobld.laststats.ui.theme.NothingUi.Ease),
        label = "nothingTab",
    )
    androidx.compose.foundation.layout.BoxWithConstraints(
        modifier.fillMaxWidth().height(48.dp).clip(androidx.compose.foundation.shape.CircleShape).background(track).padding(4.dp),
    ) {
        val w = maxWidth / n
        // the sliding pill
        if (selectedIndex >= 0) {
            Box(
                Modifier.offset(x = w * pos).width(w).fillMaxHeight()
                    .clip(androidx.compose.foundation.shape.CircleShape).background(pill),
            )
        }
        Row(Modifier.fillMaxSize()) {
            labels.forEachIndexed { index, label ->
                val on = index == selectedIndex
                val ink by androidx.compose.animation.animateColorAsState(
                    if (on) scheme.onPrimary else scheme.onSurfaceVariant, label = "tabInk",
                )
                Row(
                    Modifier.weight(1f).fillMaxHeight()
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .semantics { this.selected = on }
                        .then(if (enabled) Modifier.m3Clickable(onClick = { if (!on) onSelected(index) }) else Modifier),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val icon = icons?.getOrNull(index)
                    if (icon != null) {
                        Icon(icon, contentDescription = label, tint = ink, modifier = Modifier.size(18.dp))
                        if (label != null) Spacer(Modifier.width(6.dp))
                    }
                    if (label != null) {
                        Text(label, style = MaterialTheme.typography.titleSmall, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
fun ExpressiveSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val haptic = rememberHaptics()
    Switch(
        checked = checked,
        onCheckedChange =
            onCheckedChange?.let { onChange ->
                { value ->
                    // On: a firm click; off: a lighter tick (as the Pixel settings do)
                    haptic(if (value) M3Haptic.Light else M3Haptic.Selection)
                    onChange(value)
                }
            },
        modifier = modifier,
        enabled = enabled,
        colors = if (com.sanobld.laststats.ui.theme.LocalNothingUi.current) {
            val dark = com.sanobld.laststats.ui.theme.LocalIsDarkTheme.current
            SwitchDefaults.colors(
                uncheckedTrackColor = if (dark) Color(0xFF3A3A3A) else Color(0xFFD8D9D9),
                uncheckedThumbColor = if (dark) Color(0xFF9B9D9D) else Color.White,
                uncheckedBorderColor = Color.Transparent,
            )
        } else {
            SwitchDefaults.colors()
        },
        // Nothing OS switches: a plain thumb, no icon
        thumbContent = if (com.sanobld.laststats.ui.theme.LocalNothingUi.current) null else {
            {
                Icon(
                    imageVector = if (checked) Icons.Rounded.Check else Icons.Rounded.Close,
                    contentDescription = null,
                    modifier = Modifier.size(SwitchDefaults.IconSize),
                )
            }
        },
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RefreshIndicator(
    state: PullToRefreshState,
    isRefreshing: Boolean,
    modifier: Modifier = Modifier,
) {
    val m = modifier.then(
        if (!isRefreshing && state.distanceFraction == 0f) Modifier.clearAndSetSemantics {} else Modifier,
    )
    // Nothing: the plain ring, not the morphing Material shape
    if (com.sanobld.laststats.ui.theme.LocalNothingUi.current) {
        PullToRefreshDefaults.Indicator(state = state, isRefreshing = isRefreshing, modifier = m)
    } else {
        PullToRefreshDefaults.LoadingIndicator(state = state, isRefreshing = isRefreshing, modifier = m)
    }
}
