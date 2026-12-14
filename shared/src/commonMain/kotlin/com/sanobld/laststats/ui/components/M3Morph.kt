package com.sanobld.laststats.ui.components

import androidx.compose.animation.animateColorAsState
import com.sanobld.laststats.ui.theme.m3Clickable
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.Icons
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.core.M3Haptic
import com.sanobld.laststats.core.rememberHaptics
import com.sanobld.laststats.ui.theme.LocalReducedMotion
import com.sanobld.laststats.ui.theme.M3Motion
import com.sanobld.laststats.ui.theme.rememberPressIndication

/** Four corner sizes that can animate from one shape to another. */
data class M3Corners(val topStart: Dp, val topEnd: Dp, val bottomEnd: Dp, val bottomStart: Dp) {
    companion object {
        fun all(r: Dp) = M3Corners(r, r, r, r)
        fun vertical(top: Dp, bottom: Dp) = M3Corners(top, top, bottom, bottom)
        fun horizontal(start: Dp, end: Dp) = M3Corners(start, end, end, start)
    }
}

/** Corners of item [i] in a group of [n]: big outside, small between neighbours. */
fun m3SegmentCorners(i: Int, n: Int, outer: Dp = 20.dp, inner: Dp = 5.dp): M3Corners =
    M3Corners.vertical(if (i == 0) outer else inner, if (i == n - 1) outer else inner)

@Composable
private fun <T> motionSpatial() = if (LocalReducedMotion.current) snap<T>() else M3Motion.spatialFast<T>()

@Composable
private fun <T> motionEffects(ms: Int? = null) = when {
    LocalReducedMotion.current -> snap<T>()
    ms != null -> androidx.compose.animation.core.tween<T>(ms, easing = M3Motion.EffectsFast)
    else -> M3Motion.effectsFast<T>()
}

/** The animated rounded shape for [corners]. The spring may overshoot, so sizes never go below zero. */
@Composable
fun animateM3Shape(corners: M3Corners): Shape {
    // Nothing: fixed corners (no Material Expressive shape morph)
    if (com.sanobld.laststats.ui.theme.LocalNothingUi.current) {
        return RoundedCornerShape(corners.topStart, corners.topEnd, corners.bottomEnd, corners.bottomStart)
    }
    val spec = motionSpatial<Dp>()
    val a by animateDpAsState(corners.topStart, spec, label = "c1")
    val b by animateDpAsState(corners.topEnd, spec, label = "c2")
    val c by animateDpAsState(corners.bottomEnd, spec, label = "c3")
    val d by animateDpAsState(corners.bottomStart, spec, label = "c4")
    return RoundedCornerShape(
        topStart = a.coerceAtLeast(0.dp), topEnd = b.coerceAtLeast(0.dp),
        bottomEnd = c.coerceAtLeast(0.dp), bottomStart = d.coerceAtLeast(0.dp),
    )
}

/** A box whose corners move with a spatial spring and whose colour changes with an effects spring. */
@Composable
fun M3ShapeMorph(
    radius: M3Corners,
    color: Color,
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(),
    height: Dp? = null,
    colorMs: Int? = null,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = animateM3Shape(radius)
    val bg by animateColorAsState(color, motionEffects<Color>(colorMs), label = "bg")
    Box(
        modifier
            .then(if (height != null) Modifier.height(height) else Modifier)
            .clip(shape)
            .background(bg, shape)
            .padding(padding),
        contentAlignment = contentAlignment,
        content = content,
    )
}

@OptIn(ExperimentalFoundationApi::class)
private fun Modifier.m3Tap(
    source: MutableInteractionSource,
    shape: Shape,
    enabled: Boolean,
    onLongClick: (() -> Unit)?,
    onClick: () -> Unit,
): Modifier = composed {
    this
        .clip(shape)
        .combinedClickable(
            interactionSource = source,
            indication = rememberPressIndication(),
            enabled = enabled,
            role = androidx.compose.ui.semantics.Role.Button,
            onLongClick = onLongClick,
            onClick = onClick,
        )
}

/**
 * The base of every pressable block: soft shape at rest, a smaller squarer shape and a small scale
 * while the finger is down. [onClick] null makes it a plain block.
 */
@Composable
fun M3MorphSurface(
    rest: M3Corners,
    pressed: M3Corners,
    color: Color,
    modifier: Modifier = Modifier,
    restScale: Float = 1f,
    pressedScale: Float = 0.94f,
    height: Dp? = null,
    padding: PaddingValues = PaddingValues(),
    enabled: Boolean = true,
    colorMs: Int? = null,
    haptic: M3Haptic? = M3Haptic.Selection,
    contentAlignment: Alignment = Alignment.Center,
    onLongClick: (() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val reduced = LocalReducedMotion.current
    val source = remember { MutableInteractionSource() }
    val down by source.collectIsPressedAsState()
    val buzz = rememberHaptics()
    // Nothing: the block keeps its shape and size when pressed (only the ripple answers)
    val isDown = down && !reduced && enabled && onClick != null && !com.sanobld.laststats.ui.theme.LocalNothingUi.current
    val shape = animateM3Shape(if (isDown) pressed else rest)
    val scale by animateFloatAsState(if (isDown) pressedScale else restScale, motionSpatial(), label = "scale")
    val bg by animateColorAsState(color, motionEffects<Color>(colorMs), label = "bg")
    val tap = if (onClick != null) {
        Modifier.m3Tap(
            source, shape, enabled,
            onLongClick = onLongClick?.let { l -> { buzz(M3Haptic.Medium); l() } },
            onClick = {
                if (haptic != null) buzz(haptic)
                onClick()
            },
        )
    } else {
        Modifier.clip(shape)
    }
    Box(
        modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(if (height != null) Modifier.height(height) else Modifier)
            .then(tap)
            .background(bg, shape)
            .then(oledEdge(bg, shape))
            .padding(padding),
        contentAlignment = contentAlignment,
        content = content,
    )
}

/**
 * In the black (OLED) theme a dark card on a black page had no visible edge:
 * then it gets a thin outline, like an outlined Material card.
 */
@Composable
fun oledEdge(bg: Color, shape: androidx.compose.ui.graphics.Shape): Modifier {
    val scheme = MaterialTheme.colorScheme
    val oled = scheme.surface.luminance() < 0.004f
    return if (oled && bg.alpha > 0.2f && bg.luminance() < 0.06f) {
        Modifier.border(1.dp, scheme.outlineVariant.copy(alpha = 0.55f), shape)
    } else {
        Modifier
    }
}

// ── Button group ─────────────────────────────────────────────────────────────

/** Connected buttons in a scrolling row. The chosen one is a pill. */
@Composable
fun <T> M3ButtonGroup(
    items: List<Pair<T, String>>,
    selected: T,
    onSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(horizontal = 16.dp),
) {
    val scheme = MaterialTheme.colorScheme
    LazyRow(
        modifier.height(44.dp),
        contentPadding = padding,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        itemsIndexed(items) { _, item ->
            val sel = item.first == selected
            val fg by animateColorAsState(
                if (sel) scheme.onPrimary else scheme.onSurfaceVariant, motionEffects<Color>(), label = "fg",
            )
            M3MorphSurface(
                rest = M3Corners.all(if (sel) 22.dp else 12.dp),
                pressed = M3Corners.all(10.dp),
                color = if (sel) scheme.primary else scheme.primaryContainer.copy(alpha = 0.55f),
                padding = PaddingValues(horizontal = 18.dp),
                haptic = if (sel) null else M3Haptic.Selection,
                modifier = Modifier.height(44.dp),
                onClick = { onSelected(item.first) },
            ) {
                Text(
                    item.second,
                    color = fg,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }
    }
}

// ── List item in a group ─────────────────────────────────────────────────────

/** One row of a grouped list: big outer corners, small inner corners. */
@Composable
fun M3SegmentTile(
    index: Int,
    count: Int,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    // Metrolist settings rows: 20/5 dp group corners, a pressed row rounds all its corners.
    var pressed by remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    val color by animateColorAsState(
        if (selected) scheme.primaryContainer else scheme.settingsRowContainerColor(pressed),
        motionEffects<Color>(), label = "tile",
    )
    val shape = segmentedGroupShape(index == 0, index == count - 1, pressed)
    Box(
        modifier
            .padding(bottom = if (com.sanobld.laststats.ui.theme.LocalNothingUi.current) 2.dp else 4.dp)
            .clip(shape)
            .background(color)
            .observePress { pressed = it },
        content = content,
    )
}

// ── Chip ─────────────────────────────────────────────────────────────────────

/**
 * The app's one selection chip, the style of the search filters: a pill of a fixed height whose
 * colour, corner radius and width morph when it is picked, the icon (or a check) sliding in.
 * Every filter, year picker and option chip uses it, so the same role always looks and moves the same.
 */
@Composable
fun M3Chip(
    label: String,
    selected: Boolean,
    onSelected: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    compact: Boolean = false,
) {
    val haptic = rememberHaptics()
    M3FilterPill(
        label = label,
        selected = selected,
        onClick = onSelected?.let { cb -> { haptic(M3Haptic.Selection); cb(!selected) } },
        modifier = modifier,
        icon = icon,
        iconOnlyWhenSelected = false,
        compact = compact,
    )
}

/** The pill behind [M3Chip] and the search filters. [iconOnlyWhenSelected] hides [icon] until picked. */
@Composable
fun M3FilterPill(
    label: String,
    selected: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    iconOnlyWhenSelected: Boolean = true,
    compact: Boolean = false,
) {
    val s = MaterialTheme.colorScheme
    val bg by animateColorAsState(if (selected) s.primary else s.secondaryContainer, tween(240), label = "chipBg")
    val fg by animateColorAsState(if (selected) s.onPrimary else s.onSecondaryContainer, tween(240), label = "chipFg")
    val radius by animateDpAsState(
        if (selected) (if (compact) 16.dp else 20.dp) else (if (compact) 10.dp else 12.dp), tween(260), label = "chipR",
    )
    val shape = RoundedCornerShape(radius)
    val lead = icon ?: Icons.Rounded.Check
    val showAlways = icon != null && !iconOnlyWhenSelected
    Row(
        modifier
            .height(if (compact) 32.dp else 40.dp)
            .clip(shape)
            .background(bg)
            .then(if (onClick != null) Modifier.m3Clickable(onClick = onClick, shape = shape) else Modifier)
            .padding(horizontal = if (compact) 12.dp else 16.dp)
            .animateContentSize(tween(260)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showAlways) {
            Icon(lead, null, Modifier.size(if (compact) 16.dp else 18.dp), tint = fg)
            Spacer(Modifier.width(if (compact) 6.dp else 8.dp))
        } else {
            AnimatedVisibility(selected) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(lead, null, Modifier.size(if (compact) 16.dp else 18.dp), tint = fg)
                    Spacer(Modifier.width(if (compact) 6.dp else 8.dp))
                }
            }
        }
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// ── Segmented button ─────────────────────────────────────────────────────────

class M3Segment<T>(val value: T, val label: String? = null, val icon: ImageVector? = null)

/** Segments side by side: Metrolist's SegmentedToggle (connected Material 3 Expressive toggle buttons). */
@Composable
fun <T> M3SegmentedButton(
    segments: List<M3Segment<T>>,
    selected: Set<T>,
    onSelectionChanged: ((Set<T>) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    SegmentedToggle(
        selectedIndex = segments.indexOfFirst { it.value in selected },
        labels = segments.map { it.label },
        icons = segments.map { it.icon },
        enabled = onSelectionChanged != null,
        modifier = modifier,
        onSelected = { i -> onSelectionChanged?.invoke(setOf(segments[i].value)) },
    )
}

/** Tab switch built from the segmented button. Pages follow [selectedIndex]. */
@Composable
fun M3TabSwitch(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    icons: List<ImageVector>? = null,
    padding: PaddingValues = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 8.dp),
) {
    val sel = selectedIndex.coerceIn(0, (labels.size - 1).coerceAtLeast(0))
    BoxWithConstraints(modifier.padding(padding)) {
        // On narrow screens the labels were cut ("Chron…"): then only the selected segment keeps its
        // label and the others show their icon alone (M3 Expressive connected button group).
        // With icons: only the selected segment shows its label and grows, the others shrink to
        // their icon (Material 3 Expressive button group, as on the history page)
        val compact = icons != null && labels.size > 1 && maxWidth.value > 0f
        M3SegmentedButton(
            segments = labels.mapIndexed { i, l -> M3Segment(i, if (compact && i != sel) null else l, icons?.getOrNull(i)) },
            selected = setOf(sel),
            onSelectionChanged = { onSelect(it.first()) },
        )
    }
}

/** Centres content on wide screens. */
@Composable
fun M3MaxWidth(
    modifier: Modifier = Modifier,
    maxWidth: Dp = 1100.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.widthIn(max = maxWidth).fillMaxWidth(), content = content)
    }
}

// ── Tonal button ─────────────────────────────────────────────────────────────

/** A button that turns into a soft square while pressed. [onClick] null means disabled. */
@Composable
fun M3TonalButton(
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    color: Color? = null,
    radius: M3Corners = M3Corners.all(24.dp),
    pressedRadius: M3Corners = M3Corners.all(12.dp),
    width: Dp? = null,
    height: Dp = 48.dp,
    padding: PaddingValues = PaddingValues(horizontal = 14.dp),
    colorMs: Int? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val base = color ?: MaterialTheme.colorScheme.surfaceContainerHigh
    M3MorphSurface(
        rest = radius,
        pressed = pressedRadius,
        color = if (onClick == null) base.copy(alpha = base.alpha * 0.5f) else base,
        height = height,
        padding = padding,
        colorMs = colorMs,
        modifier = modifier.then(if (width != null) Modifier.width(width) else Modifier),
        enabled = onClick != null,
        onClick = onClick ?: {},
        content = content,
    )
}
