package com.sanobld.laststats.ui.screens.charts

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material.icons.rounded.Weekend
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.core.M3Haptic
import com.sanobld.laststats.core.rememberHaptics
import com.sanobld.laststats.core.tx

/** One chart of the page, by its section number (see chartSections), for the filters. */
internal class ChartInfo(val index: Int, val title: String, val icon: ImageVector)

/**
 * Filters of the Charts page: a tab, charts hidden by the person and charts pinned on top.
 * Plain logic, kept apart from the screen so it can be tested.
 */
internal object ChartFilters {
    /** Every chart, in the order of the page. Titles are string keys. */
    val charts = listOf(
        ChartInfo(17, "ch_overview", Icons.Rounded.Insights),
        ChartInfo(0, "ui_scrobble_progression", Icons.Rounded.ShowChart),
        ChartInfo(1, "ui_listening_habits", Icons.Rounded.AccessTime),
        ChartInfo(5, "cx_daypart", Icons.Rounded.WbTwilight),
        ChartInfo(10, "cx_weekend", Icons.Rounded.Weekend),
        ChartInfo(11, "ins_heat_title", Icons.Rounded.GridView),
        ChartInfo(2, "cx_artist_distribution", Icons.Rounded.Mic),
        ChartInfo(3, "ui_album_distribution", Icons.Rounded.Album),
        ChartInfo(4, "ui_your_musical_genres", Icons.Rounded.Equalizer),
        ChartInfo(14, "rc_tags", Icons.Rounded.Sell),
        ChartInfo(13, "ins_genres_title", Icons.Rounded.Timeline),
        ChartInfo(15, "ins_origins_title", Icons.Rounded.Public),
        ChartInfo(16, "ins_decades_title", Icons.Rounded.History),
        ChartInfo(12, "ins_disc_title", Icons.Rounded.Explore),
        ChartInfo(6, "ui_listening_calendar", Icons.Rounded.GridOn),
        ChartInfo(7, "ui_listening_streaks", Icons.Rounded.LocalFireDepartment),
        ChartInfo(8, "cx_intensity", Icons.Rounded.BarChart),
        ChartInfo(9, "cx_busiest", Icons.Rounded.EmojiEvents),
    )

    /** "3,12" -> {3, 12}. Anything else is ignored. */
    fun parse(raw: String): Set<Int> = raw.split(',').mapNotNull { it.trim().toIntOrNull() }.toSet()

    fun format(set: Set<Int>): String = set.sorted().joinToString(",")

    /**
     * The sections to show in [tab]: hidden ones left out; on "All" the pinned ones come first (in their
     * page order), "Pinned" shows only them, any other tab shows its own charts.
     */
    fun <T> apply(all: List<T>, index: (T) -> Int, tab: ChartTab, hidden: Set<Int>, pinned: Set<Int>): List<T> {
        val visible = all.filter { index(it) !in hidden }
        return when (tab) {
            ChartTab.All -> visible.filter { index(it) in pinned } + visible.filter { index(it) !in pinned }
            ChartTab.Pinned -> visible.filter { index(it) in pinned }
            else -> visible.filter { ChartTab.of(index(it)) == tab }
        }
    }

    /**
     * True when the data of chart [index] should load now. A hidden chart never loads. In battery saver or
     * lite mode ([light]) the charts that need many online requests (genres, roots) only load in their
     * own tab, or in "Pinned" when they are pinned.
     */
    fun loads(index: Int, tab: ChartTab, hidden: Set<Int>, pinned: Set<Int>, light: Boolean): Boolean {
        if (index in hidden) return false
        if (!light) return true
        return ChartTab.of(index) == tab || (tab == ChartTab.Pinned && index in pinned)
    }
}

/** What is filtered right now, with a way back: hidden charts, and the battery saver note. */
@Composable
internal fun FilterSummary(hiddenCount: Int, light: Boolean, onShowAll: () -> Unit, onEdit: () -> Unit) {
    val s = MaterialTheme.colorScheme
    if (hiddenCount > 0) {
        Row(
            Modifier.fillMaxWidth().padding(bottom = 12.dp).clip(RoundedCornerShape(20.dp)).background(s.secondaryContainer)
                .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.VisibilityOff, null, Modifier.size(18.dp), tint = s.onSecondaryContainer)
            Spacer(Modifier.width(10.dp))
            Text(
                tx("ch_hidden_n", mapOf("n" to "$hiddenCount")), Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = s.onSecondaryContainer,
            )
            com.sanobld.laststats.ui.components.M3PressRow(fill = false, spacing = 0.dp) {
                androidx.compose.material3.TextButton(onClick = onEdit, modifier = Modifier.ownWidth()) { Text(tx("ch_edit"), fontWeight = FontWeight.Bold) }
                androidx.compose.material3.TextButton(onClick = onShowAll, modifier = Modifier.ownWidth()) { Text(tx("ch_show_all"), fontWeight = FontWeight.Bold) }
            }
        }
    }
    if (light) {
        Row(
            Modifier.fillMaxWidth().padding(bottom = 12.dp).clip(RoundedCornerShape(20.dp)).background(s.surfaceContainerHigh)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.BatterySaver, null, Modifier.size(18.dp), tint = s.primary)
            Spacer(Modifier.width(10.dp))
            Text(tx("ch_eco_note"), style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant)
        }
    }
}

/**
 * Bottom sheet to choose the charts: grouped by tab, a switch to show or hide each one and a pin to put it
 * on top of "All" and in the "Pinned" tab. Changes apply at once ([onChange] gets hidden and pinned).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ChartFiltersSheet(
    hidden: Set<Int>,
    pinned: Set<Int>,
    onDismiss: () -> Unit,
    onChange: (Set<Int>, Set<Int>) -> Unit,
) {
    val s = MaterialTheme.colorScheme
    val haptic = rememberHaptics()
    var h by remember { mutableStateOf(hidden) }
    var p by remember { mutableStateOf(pinned) }
    fun save(nh: Set<Int>, np: Set<Int>) {
        h = nh
        p = np
        onChange(nh, np)
    }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 32.dp + com.sanobld.laststats.ui.navigation.LocalBottomBarSpace.current),
        ) {
            Row(Modifier.padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Tune, null, tint = s.primary)
                Spacer(Modifier.width(10.dp))
                Text(tx("ch_filter_title"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
            }
            Text(
                tx("ch_filter_sub"), Modifier.padding(start = 4.dp, top = 4.dp, bottom = 8.dp),
                style = MaterialTheme.typography.bodyMedium, color = s.onSurfaceVariant,
            )
            com.sanobld.laststats.ui.components.M3PressRow(fill = false, spacing = 3.dp) {
                val n = if (p.isNotEmpty()) 2 else 1
                androidx.compose.material3.FilledTonalButton(onClick = { save(emptySet(), p) }, enabled = h.isNotEmpty(), modifier = Modifier.ownWidth(), shape = com.sanobld.laststats.ui.components.m3GroupShape(0, n)) {
                    Text(tx("ch_show_all"), fontWeight = FontWeight.Bold)
                }
                if (p.isNotEmpty()) {
                    androidx.compose.material3.FilledTonalButton(onClick = { save(h, emptySet()) }, modifier = Modifier.ownWidth(), shape = com.sanobld.laststats.ui.components.m3GroupShape(1, 2)) {
                        Text(tx("ch_unpin_all"), fontWeight = FontWeight.Bold)
                    }
                }
            }
            for (group in ChartTab.entries.filter { it != ChartTab.All && it != ChartTab.Pinned }) {
                val items = ChartFilters.charts.filter { ChartTab.of(it.index) == group }
                if (items.isEmpty()) continue
                Row(Modifier.padding(start = 4.dp, top = 16.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(group.icon, null, Modifier.size(16.dp), tint = s.primary)
                    Spacer(Modifier.width(8.dp))
                    Text(tx(group.label), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = s.primary)
                }
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    for (c in items) {
                        val shown = c.index !in h
                        val isPinned = c.index in p
                        Row(
                            Modifier.fillMaxWidth().background(s.surfaceContainerHigh).padding(start = 14.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(s.secondaryContainer), contentAlignment = Alignment.Center) {
                                Icon(c.icon, null, Modifier.size(18.dp), tint = s.onSecondaryContainer)
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(
                                tx(c.title), Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold,
                                color = if (shown) s.onSurface else s.onSurfaceVariant,
                                maxLines = 2, overflow = TextOverflow.Ellipsis,
                            )
                            IconToggleButton(
                                checked = isPinned,
                                enabled = shown,
                                onCheckedChange = { on ->
                                    haptic(M3Haptic.Selection)
                                    save(h, if (on) p + c.index else p - c.index)
                                },
                            ) {
                                Icon(
                                    if (isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                                    tx(if (isPinned) "ch_unpin" else "ch_pin"),
                                    tint = if (isPinned) s.primary else s.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = shown,
                                onCheckedChange = { on ->
                                    haptic(M3Haptic.Selection)
                                    // A hidden chart is no longer pinned
                                    if (on) save(h - c.index, p) else save(h + c.index, p - c.index)
                                },
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}
