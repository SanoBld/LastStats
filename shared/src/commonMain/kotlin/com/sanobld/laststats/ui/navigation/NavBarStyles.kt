package com.sanobld.laststats.ui.navigation

import androidx.compose.ui.unit.TextUnit
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.ui.theme.AppTooltip
import com.sanobld.laststats.ui.theme.m3Clickable

/**
 * Tab bar styles (Appearance settings).
 *
 * - classic: Material 3 Expressive short navigation bar.
 * - floating: vibrant floating toolbar, the selected tab opens into a pill with its name.
 * - docked: flat docked bar (the M3 Expressive replacement of the bottom app bar); a pill
 *   indicator slides from tab to tab.
 * - pill: small floating capsule in the surface colours, icons only, a round indicator slides.
 * - glued: the connected buttons of the website, rounded at both ends; the chosen one rounds, widens
 *   and takes the accent.
 * - minimal: no container, a thin bar slides on top of the selected tab, which takes the accent.
 */
object NavStyle {
    const val CLASSIC = "classic"
    const val FLOATING = "floating"
    const val DOCKED = "docked"
    const val PILL = "pill"
    const val MINIMAL = "minimal"
    const val GLUED = "glued"
    val all = listOf(CLASSIC, FLOATING, GLUED, DOCKED, PILL, MINIMAL)

    /** The bar floats over the page: the page goes on under it. */
    fun floats(style: String) = style == FLOATING || style == PILL || style == GLUED

    /** Saved style; before the setting existed, the "floating bar" switch chose between two. */
    fun resolve(saved: String, legacyFloating: Boolean) =
        saved.takeIf { it in all } ?: if (legacyFloating) FLOATING else CLASSIC
}

/** Flat docked bar with a sliding pill indicator behind the icon and the label underneath. */
@Composable
internal fun DockedTabBar(selectedIndex: Int, showLabels: Boolean, onSelect: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val count = AppTab.NARROW_COUNT
    BoxWithConstraints(
        Modifier.fillMaxWidth()
            .background(scheme.surfaceContainer)
            .padding(top = 10.dp, bottom = bottomInset + 10.dp),
    ) {
        val slot = maxWidth / count
        val pillW = 60.dp
        val x by animateDpAsState(slot * selectedIndex + (slot - pillW) / 2, motion.fastSpatialSpec(), label = "dockX")
        // Indicator, behind the icons
        Box(
            Modifier.offset(x = x).width(pillW).height(34.dp)
                .clip(CircleShape).background(scheme.secondaryContainer),
        )
        Row(Modifier.fillMaxWidth()) {
            for (i in 0 until count) {
                val tab = AppTab.entries[i]
                val selected = i == selectedIndex
                val tint by animateColorAsState(
                    if (selected) scheme.onSecondaryContainer else scheme.onSurfaceVariant,
                    motion.fastEffectsSpec(), label = "dockTint",
                )
                Column(
                    Modifier.weight(1f)
                        .m3Clickable(onClick = { onSelect(i) }, shape = RoundedCornerShape(16.dp), role = Role.Tab),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.height(34.dp), contentAlignment = Alignment.Center) {
                        Icon(if (selected) tab.filled else tab.outlined, tab.label, tint = tint)
                    }
                    if (showLabels) {
                        Text(
                            tab.label,
                            autoSize = navLabelSize(12.sp),
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) scheme.onSurface else scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Connected buttons: pill ends, nearly square where they touch. The chosen tab (and the one under the
 * finger) turns fully round and widens, and the chosen one is filled with the accent colour.
 */
@Composable
internal fun GluedTabBar(selectedIndex: Int, showLabels: Boolean, onSelect: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val count = AppTab.NARROW_COUNT
    val height = 54.dp
    val outer = 27.dp
    val inner = 7.dp
    BoxWithConstraints(
        Modifier.fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    0f to scheme.surface.copy(alpha = 0f), 0.5f to scheme.surface.copy(alpha = 0.5f),
                    1f to scheme.surface.copy(alpha = 0.9f),
                ),
            )
            .padding(start = 10.dp, end = 10.dp, top = 18.dp, bottom = bottomInset + 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        // Narrow phones: icons only, so the name is never cut.
        val roomForLabel = showLabels && maxWidth >= 330.dp
        Row(Modifier.widthIn(max = 520.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            for (i in 0 until count) {
                val tab = AppTab.entries[i]
                val selected = i == selectedIndex
                val source = remember { MutableInteractionSource() }
                val pressed by source.collectIsPressedAsState()
                val grow by animateFloatAsState(
                    when {
                        selected -> if (roomForLabel) 2.4f else 1.35f
                        pressed -> 1.3f
                        else -> 1f
                    },
                    motion.fastSpatialSpec(), label = "gluedWeight",
                )
                val round = selected || pressed
                val start by animateDpAsState(if (round || i == 0) outer else inner, motion.fastEffectsSpec(), label = "gluedStart")
                val end by animateDpAsState(if (round || i == count - 1) outer else inner, motion.fastEffectsSpec(), label = "gluedEnd")
                val container by animateColorAsState(
                    if (selected) scheme.primary else scheme.secondaryContainer,
                    motion.fastEffectsSpec(), label = "gluedColor",
                )
                val content = if (selected) scheme.onPrimary else scheme.onSecondaryContainer
                Box(
                    Modifier.weight(grow.coerceAtLeast(0.5f)).height(height)
                        .clip(RoundedCornerShape(topStart = start, bottomStart = start, topEnd = end, bottomEnd = end))
                        .background(container)
                        .selectable(
                            selected = selected, interactionSource = source, indication = LocalIndication.current,
                            role = Role.Tab, onClick = { onSelect(i) },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (selected) tab.filled else tab.outlined, tab.label, tint = content)
                        if (selected && roomForLabel) {
                            Text(
                                tab.label,
                                color = content,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(start = 6.dp, end = 4.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Small floating capsule: icons only, a round primary indicator slides under the chosen one. */
@Composable
internal fun PillTabBar(selectedIndex: Int, onSelect: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val count = AppTab.NARROW_COUNT
    val cell = 56.dp
    Box(
        Modifier.fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    0f to scheme.surface.copy(alpha = 0f), 0.6f to scheme.surface.copy(alpha = 0.45f),
                    1f to scheme.surface.copy(alpha = 0.85f),
                ),
            )
            .padding(top = 18.dp, bottom = bottomInset + 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .shadow(10.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.3f), spotColor = Color.Black.copy(alpha = 0.3f))
                .clip(CircleShape)
                .background(scheme.surfaceContainerHigh)
                .border(1.dp, scheme.outlineVariant.copy(alpha = 0.4f), CircleShape)
                .padding(6.dp),
        ) {
            val x by animateDpAsState(cell * selectedIndex, motion.fastSpatialSpec(), label = "pillX")
            Box(Modifier.offset(x = x).size(cell).clip(CircleShape).background(scheme.primary))
            Row {
                for (i in 0 until count) {
                    val tab = AppTab.entries[i]
                    val selected = i == selectedIndex
                    val tint by animateColorAsState(
                        if (selected) scheme.onPrimary else scheme.onSurfaceVariant,
                        motion.fastEffectsSpec(), label = "pillTint",
                    )
                    val pop by animateFloatAsState(if (selected) 1f else 0f, motion.fastSpatialSpec(), label = "pillPop")
                    AppTooltip(tab.label) {
                        Box(
                            Modifier.size(cell)
                                .m3Clickable(onClick = { onSelect(i) }, shape = CircleShape, role = Role.Tab),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                if (selected) tab.filled else tab.outlined, tab.label, tint = tint,
                                modifier = Modifier.graphicsLayer {
                                    val k = 1f + 0.1f * pop
                                    scaleX = k; scaleY = k
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** No container: a short accent bar slides along the top edge to the chosen tab. */
@Composable
internal fun MinimalTabBar(selectedIndex: Int, showLabels: Boolean, onSelect: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val count = AppTab.NARROW_COUNT
    BoxWithConstraints(
        Modifier.fillMaxWidth()
            .background(scheme.surface)
            .padding(bottom = bottomInset),
    ) {
        val slot = maxWidth / count
        val lineW = 28.dp
        val x by animateDpAsState(slot * selectedIndex + (slot - lineW) / 2, motion.fastSpatialSpec(), label = "minX")
        Box(
            Modifier.fillMaxWidth().height(1.dp).background(scheme.outlineVariant.copy(alpha = 0.3f)),
        )
        Box(
            Modifier.offset(x = x).width(lineW).height(3.dp)
                .clip(RoundedCornerShape(bottomStart = 3.dp, bottomEnd = 3.dp)).background(scheme.primary),
        )
        Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 10.dp)) {
            for (i in 0 until count) {
                val tab = AppTab.entries[i]
                val selected = i == selectedIndex
                val tint by animateColorAsState(
                    if (selected) scheme.primary else scheme.onSurfaceVariant.copy(alpha = 0.8f),
                    motion.fastEffectsSpec(), label = "minTint",
                )
                Column(
                    Modifier.weight(1f)
                        .m3Clickable(onClick = { onSelect(i) }, shape = RoundedCornerShape(16.dp), role = Role.Tab),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(if (selected) tab.filled else tab.outlined, tab.label, tint = tint)
                    if (showLabels) {
                        Text(
                            tab.label,
                            autoSize = navLabelSize(11.sp),
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = tint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 3.dp),
                        )
                    }
                }
            }
        }
    }
}

/** Little drawing of a bar style, for the picker in the settings. */
@Composable
fun NavStylePreview(style: String, selected: Boolean, modifier: Modifier = Modifier) {
    val s = MaterialTheme.colorScheme
    val page = s.surface
    Box(
        modifier.clip(RoundedCornerShape(16.dp)).background(page)
            .border(if (selected) 2.dp else 1.dp, if (selected) s.primary else s.outlineVariant, RoundedCornerShape(16.dp)),
    ) {
        // Fake page content
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Box(Modifier.fillMaxWidth(0.7f).height(7.dp).clip(CircleShape).background(s.onSurface.copy(alpha = 0.18f)))
            Box(Modifier.fillMaxWidth().height(22.dp).clip(RoundedCornerShape(6.dp)).background(s.primaryContainer.copy(alpha = 0.7f)))
            Box(Modifier.fillMaxWidth(0.5f).height(7.dp).clip(CircleShape).background(s.onSurface.copy(alpha = 0.12f)))
        }
        val dot: @Composable (Boolean, Color, Color) -> Unit = { on, onColor, offColor ->
            Box(Modifier.size(7.dp).clip(CircleShape).background(if (on) onColor else offColor))
        }
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
            when (style) {
                NavStyle.GLUED -> Row(
                    Modifier.align(Alignment.Center).padding(start = 7.dp, end = 7.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    for (i in 0 until 4) {
                        val start = if (i <= 1) 9.dp else 3.dp
                        val end = if (i == 1 || i == 3) 9.dp else 3.dp
                        Box(
                            Modifier.weight(if (i == 1) 2f else 1f).height(18.dp)
                                .clip(RoundedCornerShape(topStart = start, bottomStart = start, topEnd = end, bottomEnd = end))
                                .background(if (i == 1) s.primary else s.secondaryContainer),
                        )
                    }
                }
                NavStyle.FLOATING, NavStyle.PILL -> {
                    val vibrant = style == NavStyle.FLOATING
                    Row(
                        Modifier.align(Alignment.Center).padding(bottom = 8.dp)
                            .clip(CircleShape)
                            .background(if (vibrant) s.primaryContainer else s.surfaceContainerHigh)
                            .padding(horizontal = 4.dp, vertical = 3.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        for (i in 0 until 4) {
                            Box(
                                Modifier.height(14.dp).widthIn(min = 14.dp)
                                    .width(if (i == 0 && vibrant) 26.dp else 14.dp)
                                    .clip(CircleShape).background(if (i == 0) s.primary else Color.Transparent),
                                contentAlignment = Alignment.Center,
                            ) { dot(true, if (i == 0) s.onPrimary else s.onSurfaceVariant.copy(alpha = 0.6f), Color.Transparent) }
                        }
                    }
                }
                else -> {
                    val bg = when (style) {
                        NavStyle.MINIMAL -> page
                        else -> s.surfaceContainer
                    }
                    Column(Modifier.fillMaxWidth().background(bg)) {
                        if (style == NavStyle.MINIMAL) {
                            Box(Modifier.fillMaxWidth().height(1.dp).background(s.outlineVariant.copy(alpha = 0.4f)))
                        }
                        Row(
                            Modifier.fillMaxWidth().height(26.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            for (i in 0 until 4) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (i == 0) when (style) {
                                        NavStyle.MINIMAL -> Box(
                                            Modifier.offset(y = (-11).dp).width(12.dp).height(2.dp).background(s.primary),
                                        )
                                        else -> Box(
                                            Modifier.width(if (style == NavStyle.DOCKED) 24.dp else 22.dp).height(13.dp)
                                                .clip(CircleShape).background(s.secondaryContainer),
                                        )
                                    }
                                    dot(
                                        true,
                                        if (i == 0) (if (style == NavStyle.MINIMAL) s.primary else s.onSecondaryContainer)
                                        else s.onSurfaceVariant.copy(alpha = 0.55f),
                                        Color.Transparent,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** A tab name too long for its share of the bar gets smaller instead of being cut ("Classements"). */
internal fun navLabelSize(max: TextUnit) = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = max, stepSize = 0.5.sp)
