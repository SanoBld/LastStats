package com.sanobld.laststats.ui.screens.charts

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.M3Haptic
import com.sanobld.laststats.core.fmtCompact
import com.sanobld.laststats.core.fmtDayMonthYear
import com.sanobld.laststats.core.fmtFull
import com.sanobld.laststats.core.rememberHaptics
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.ui.components.mouseDragScroll
import com.sanobld.laststats.ui.theme.LocalCapture
import com.sanobld.laststats.ui.theme.M3Motion
import kotlinx.datetime.LocalDate
import kotlin.math.roundToInt

/*
 * The charts of Metrolist's statistics page (StatisticsCharts.kt: listening habits bars, activity calendar,
 * reading line, scroll indicator; StatisticsScreen.kt: summary grid), Copyright (C) 2026 Metrolist Project,
 * GPL-3.0. Kept from LastStats: the tinted cards, the accent gradients and the third colour for what is picked.
 */

/** The line above a chart that reads what is picked: its name, a big figure and what the figure counts. */
@Composable
internal fun ChartReadout(label: String, value: String, unit: String) {
    val s = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(s.surfaceContainerHighest)
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            label, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
            color = s.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, color = s.tertiary, maxLines = 1)
        Text(unit, style = MaterialTheme.typography.labelMedium, color = s.onSurfaceVariant, maxLines = 1)
    }
}

/** Picks on a tap, on hover with a mouse and on keyboard focus. */
@Composable
private fun Modifier.chartSelection(description: String, isSelected: Boolean, onSelect: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    val select by rememberUpdatedState(onSelect)
    LaunchedEffect(source) {
        source.interactions.collect {
            if (it is HoverInteraction.Enter || it is PressInteraction.Press || it is FocusInteraction.Focus) select()
        }
    }
    return clickable(source, indication = null, role = Role.Button, onClick = onSelect).semantics {
        contentDescription = description
        selected = isSelected
    }
}

/** Thin bar under a chart wider than the screen: where the visible part is. */
@Composable
private fun ChartScrollIndicator(scroll: ScrollState) {
    if (scroll.maxValue == 0 || scroll.maxValue == Int.MAX_VALUE) return
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val thumb = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(Modifier.fillMaxWidth().padding(top = 8.dp).height(4.dp)) {
        val thumbWidth = size.width * scroll.viewportSize / (scroll.viewportSize + scroll.maxValue).toFloat()
        val progress = scroll.value.toFloat() / scroll.maxValue
        val x = (size.width - thumbWidth) * if (rtl) 1f - progress else progress
        drawRoundRect(track, cornerRadius = CornerRadius(size.height / 2))
        drawRoundRect(thumb, topLeft = Offset(x, 0f), size = Size(thumbWidth, size.height), cornerRadius = CornerRadius(size.height / 2))
    }
}

/**
 * Metrolist's listening habits chart for any series: round figures on the left, one bar per value, the picked
 * one wider and in the third colour, its name in a pill on the axis. Scrolls when a bar would get thinner than
 * [minSlot] (a share picture shows everything instead).
 *
 * [axis] gives the name under bar i for the room of one bar, or null to leave it out.
 */
@Composable
internal fun MetroBarChart(
    counts: List<Int>,
    selected: Int,
    onSelect: (Int) -> Unit,
    describe: (Int) -> String,
    axis: (Int, Dp) -> String?,
    pickedAxis: (Int) -> String,
    minSlot: Dp,
    chartHeight: Dp = 160.dp,
) {
    if (counts.isEmpty()) return
    val s = MaterialTheme.colorScheme
    val capture = LocalCapture.current
    val haptic = rememberHaptics()
    val ticks = remember(counts) { listeningCountTicks(counts.max()) }
    val grid = s.outlineVariant.copy(alpha = 0.6f)
    val labelStyle = MaterialTheme.typography.labelSmall
    val tickHeight = with(LocalDensity.current) { labelStyle.lineHeight.toDp() }
    val scroll = rememberScrollState()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.height(chartHeight + tickHeight), verticalArrangement = Arrangement.SpaceBetween, horizontalAlignment = Alignment.End) {
                for (tick in ticks.asReversed()) Text(fmtCompact(tick), style = labelStyle, color = s.onSurfaceVariant, maxLines = 1)
            }
            BoxWithConstraints(Modifier.weight(1f)) {
                val plotWidth = if (capture) maxWidth else maxWidth.coerceAtLeast(minSlot * counts.size)
                val slot = plotWidth / counts.size
                val slotPx = with(LocalDensity.current) { slot.toPx() }
                // Opens on the picked bar; later picks are already in view
                LaunchedEffect(counts, scroll.viewportSize, slotPx) {
                    scroll.scrollTo((slotPx * (selected + 0.5f) - scroll.viewportSize / 2f).toInt().coerceAtLeast(0))
                }
                Column((if (capture) Modifier else Modifier.mouseDragScroll(scroll, rtl).horizontalScroll(scroll)).width(plotWidth)) {
                    Box(Modifier.fillMaxWidth().padding(top = tickHeight / 2).height(chartHeight)) {
                        Canvas(Modifier.fillMaxSize()) {
                            for (tick in ticks) {
                                val y = size.height * (1f - tick.toFloat() / ticks.last())
                                drawLine(if (tick == 0L) s.outline else grid, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                            }
                        }
                        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.Bottom) {
                            counts.forEachIndexed { i, count ->
                                MetroBar(count, i == selected, ticks.last(), chartHeight, describe(i), Modifier.weight(1f).fillMaxHeight()) {
                                    if (i != selected) {
                                        haptic(M3Haptic.Selection)
                                        onSelect(i)
                                    }
                                }
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                        for (i in counts.indices) {
                            Box(Modifier.weight(1f).height(26.dp), contentAlignment = Alignment.Center) {
                                // The name of a narrow neighbour would run under the pill of the picked bar
                                val hidden = slot < 34.dp && kotlin.math.abs(i - selected) == 1
                                if (i == selected && !capture) {
                                    Text(
                                        pickedAxis(i),
                                        Modifier.wrapContentWidth(unbounded = true).clip(RoundedCornerShape(50)).background(s.tertiaryContainer)
                                            .padding(horizontal = 7.dp, vertical = 4.dp),
                                        style = labelStyle, fontWeight = FontWeight.ExtraBold, color = s.onTertiaryContainer, maxLines = 1, softWrap = false,
                                    )
                                } else if (!hidden || capture) {
                                    axis(i, slot)?.let {
                                        Text(it, Modifier.wrapContentWidth(unbounded = true), style = labelStyle, color = s.onSurfaceVariant, maxLines = 1, softWrap = false)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        ChartScrollIndicator(scroll)
    }
}

@Composable
private fun MetroBar(count: Int, picked: Boolean, ceiling: Long, chartHeight: Dp, description: String, modifier: Modifier, onSelect: () -> Unit) {
    val s = MaterialTheme.colorScheme
    val reveal = rememberReveal(700)
    val fraction by animateFloatAsState(listeningBarFraction(count, ceiling, 4.dp / chartHeight), M3Motion.spatialDefault(), label = "barHeight")
    val color by animateColorAsState(if (picked) s.tertiary else s.primary, M3Motion.effectsDefault(), label = "barColor")
    val width by animateFloatAsState(if (picked) 0.84f else 0.64f, M3Motion.spatialFast(), label = "barWidth")
    Canvas(modifier.chartSelection(description, picked, onSelect)) {
        val barWidth = (size.width * width.coerceIn(0f, 1f)).coerceAtMost(44.dp.toPx())
        val x = (size.width - barWidth) / 2f
        if (count > 0) {
            val barHeight = size.height * (fraction * reveal).coerceIn(0f, 1f)
            val y = size.height - barHeight
            val radius = CornerRadius(minOf(8.dp.toPx(), barWidth / 2f, barHeight))
            val bar = Path().apply { addRoundRect(RoundRect(x, y, x + barWidth, size.height, topLeftCornerRadius = radius, topRightCornerRadius = radius)) }
            drawPath(bar, Brush.verticalGradient(listOf(color, color.copy(alpha = if (picked) 0.75f else 0.45f)), startY = y, endY = size.height))
        } else {
            val w = minOf(10.dp.toPx(), barWidth)
            drawRoundRect(if (picked) color else s.outline, Offset((size.width - w) / 2f, size.height - 2.dp.toPx()), Size(w, 2.dp.toPx()), CornerRadius(1.dp.toPx()))
        }
    }
}

private fun two(n: Int): String = n.toString().padStart(2, '0')

private fun share(count: Int, total: Int): String = if (total <= 0) "0%" else "${(count * 1000.0 / total).roundToInt() / 10.0}%"

/** Plays by hour of the day, 0 to 23. */
@Composable
internal fun HourlyBars(data: Map<Int, Int>) {
    val counts = remember(data) { (0..23).map { data[it]?.coerceAtLeast(0) ?: 0 } }
    val total = counts.sum()
    var sel by remember(data) { mutableStateOf(counts.indices.maxBy { counts[it] }) }
    ChartReadout("${two(sel)}:00 – ${two((sel + 1) % 24)}:00  ·  ${share(counts[sel], total)}", fmtFull(counts[sel]), L.commonPlays)
    Spacer(Modifier.height(14.dp))
    MetroBarChart(
        counts, sel, { sel = it },
        describe = { "${two(it)}:00, ${counts[it]} ${L.commonPlays}" },
        axis = { h, _ -> if (h % 3 == 0) "$h" else null },
        pickedAxis = { "$it h" },
        minSlot = 24.dp,
    )
}

/** Plays by day of the week. Keys are 1 (Monday) to 7. */
@Composable
internal fun WeekBars(data: Map<Int, Int>) {
    val counts = remember(data) { (1..7).map { data[it]?.coerceAtLeast(0) ?: 0 } }
    val total = counts.sum()
    val full = L.weekdaysFull
    val short = L.weekdaysShort
    var sel by remember(data) { mutableStateOf(counts.indices.maxBy { counts[it] }) }
    fun name(i: Int) = L.cap(full.getOrElse(i) { "" })
    ChartReadout("${name(sel)}  ·  ${share(counts[sel], total)}", fmtFull(counts[sel]), L.commonPlays)
    Spacer(Modifier.height(14.dp))
    MetroBarChart(
        counts, sel, { sel = it },
        describe = { "${name(it)}, ${counts[it]} ${L.commonPlays}" },
        axis = { i, _ -> short.getOrElse(i) { "" } },
        pickedAxis = { short.getOrElse(it) { "" } },
        minSlot = 32.dp,
    )
}

/** Plays by month. [keys] are "2026-03", in order. */
@Composable
internal fun MonthBars(keys: List<String>, counts: List<Int>) {
    if (keys.isEmpty()) return
    val years = remember(keys) { keys.map { it.take(4) } }
    val months = remember(keys) { keys.map { it.drop(5).take(2).toIntOrNull() ?: 0 } }
    val several = years.first() != years.last()
    val names = L.months
    val fullNames = L.monthsFull
    // One year: its best month. The whole history: the present, where the row opens
    var sel by remember(keys, counts) { mutableStateOf(if (several) counts.lastIndex else counts.indices.maxBy { counts[it] }) }
    fun name(i: Int) = "${L.cap(fullNames.getOrElse(months[i]) { "" })} ${years[i]}"
    ChartReadout(name(sel), fmtFull(counts[sel]), L.commonPlays)
    Spacer(Modifier.height(14.dp))
    MetroBarChart(
        counts, sel, { sel = it },
        describe = { "${name(it)}, ${counts[it]} ${L.commonPlays}" },
        axis = { i, slot ->
            // January says the year; the other months only appear where there is room for them
            val every = kotlin.math.ceil(34.dp / (slot * 12)).toInt().coerceAtLeast(1)
            when {
                several && months[i] == 1 -> years[i].takeIf { ((it.toIntOrNull() ?: 0) - (years.last().toIntOrNull() ?: 0)) % every == 0 }
                slot >= 28.dp -> names.getOrElse(months[i]) { "" }
                !several && months[i] % 2 == 1 -> names.getOrElse(months[i]) { "" }
                several && slot >= 14.dp && months[i] % 3 == 1 -> names.getOrElse(months[i]) { "" }
                else -> null
            }
        },
        pickedAxis = { i -> names.getOrElse(months[i]) { "" } },
        minSlot = if (several) 28.dp else 20.dp,
        chartHeight = 180.dp,
    )
}

/** Colour of a day by its group, from the empty tile to the full accent. */
private fun activityColor(empty: Color, low: Color, high: Color, bucket: Int, last: Int): Color =
    if (bucket <= 0 || last <= 0) empty else lerp(low, high, bucket.toFloat() / last)

/**
 * Metrolist's activity calendar: one column per week, big tappable days, the picked one rounder with a ring.
 * [count] gives the plays of a day.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ActivityHeatmap(start: LocalDate, end: LocalDate, count: (LocalDate) -> Int, key: Any?) {
    val s = MaterialTheme.colorScheme
    val weeks = remember(start, end, key) { listeningActivityWeeks(start, end, count) }
    val days = remember(weeks) { weeks.flatten().filterNotNull() }
    if (days.isEmpty()) return
    val buckets = remember(days) { listeningCountBuckets(days.maxOf { it.count }) }
    var picked by remember(start, end) { mutableStateOf(end) }
    val day = days.firstOrNull { it.date == picked } ?: days.last()
    val scroll = rememberScrollState()
    val haptic = rememberHaptics()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val label = MaterialTheme.typography.labelSmall
    val weekdays = L.weekdaysShort
    val months = L.months
    val colors = buckets.indices.map { activityColor(s.surfaceContainerHighest, lerp(s.primaryContainer, s.primary, 0.1f), s.primary, it, buckets.lastIndex) }
    LaunchedEffect(weeks.size, scroll.maxValue) { if (scroll.maxValue != Int.MAX_VALUE) scroll.scrollTo(scroll.maxValue) }

    ChartReadout("${L.cap(L.weekdaysFull.getOrElse(day.date.dayOfWeek.ordinal) { "" })} ${fmtDayMonthYear(day.date)}", fmtFull(day.count), L.commonPlays)
    Spacer(Modifier.height(12.dp))
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val labelW = 34.dp
        // Whole pixels, so that dozens of columns add up without a cut at the edge
        val cell = with(LocalDensity.current) {
            val fit = (maxWidth - labelW).toPx() / weeks.size
            fit.coerceIn(26.dp.toPx(), 34.dp.toPx()).toInt().toDp()
        }
        Row(Modifier.fillMaxWidth()) {
            Column(Modifier.width(labelW)) {
                Spacer(Modifier.height(22.dp))
                for (d in 0..6) Box(Modifier.height(cell), contentAlignment = Alignment.CenterStart) {
                    Text(weekdays.getOrElse(d) { "" }, style = label, color = s.onSurfaceVariant, maxLines = 1, softWrap = false)
                }
            }
            Row(Modifier.weight(1f).mouseDragScroll(scroll, rtl).horizontalScroll(scroll)) {
                weeks.forEachIndexed { w, week ->
                    Column(Modifier.width(cell)) {
                        Box(Modifier.fillMaxWidth().height(22.dp).padding(start = 3.dp), contentAlignment = Alignment.TopStart) {
                            val first = week.firstOrNull { it?.date?.dayOfMonth == 1 }
                                // The first column names its month, unless the next one is about to name another
                                ?: week.firstOrNull { it != null }?.takeIf { w == 0 && weeks.getOrNull(1)?.none { d -> d?.date?.dayOfMonth == 1 } == true }
                            if (first != null) Text(
                                months.getOrElse(first.date.monthNumber) { "" }, Modifier.wrapContentWidth(Alignment.Start, unbounded = true),
                                style = label, fontWeight = FontWeight.Bold, color = s.onSurfaceVariant, maxLines = 1, softWrap = false,
                            )
                        }
                        for (d in week) {
                            if (d == null) Spacer(Modifier.size(cell))
                            else HeatmapCell(d, cell, d.date == day.date, colors[buckets.indexOfFirst { d.count in it }.coerceAtLeast(0)]) {
                                if (d.date != picked) {
                                    haptic(M3Haptic.Selection)
                                    picked = d.date
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    ChartScrollIndicator(scroll)
    Spacer(Modifier.height(12.dp))
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        buckets.forEachIndexed { i, range ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(Modifier.size(14.dp).clip(RoundedCornerShape(5.dp)).background(colors[i]))
                Text(if (range.first == range.last) "${range.first}" else "${range.first}–${range.last}", style = label, color = s.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun HeatmapCell(day: ActivityDay, cell: Dp, picked: Boolean, color: Color, onSelect: () -> Unit) {
    val corner by animateDpAsState(cell * if (picked) 0.42f else 0.2f, M3Motion.spatialFast(), label = "dayCorner")
    val inset by animateDpAsState(if (picked) 1.dp else 2.5.dp, M3Motion.spatialFast(), label = "dayInset")
    val ring = MaterialTheme.colorScheme.tertiary
    Canvas(Modifier.size(cell).chartSelection("${fmtDayMonthYear(day.date)}, ${day.count} ${L.commonPlays}", picked, onSelect)) {
        val pad = inset.toPx().coerceAtLeast(0f)
        val bounds = Size((size.width - pad * 2).coerceAtLeast(0f), (size.height - pad * 2).coerceAtLeast(0f))
        val radius = CornerRadius(corner.toPx().coerceAtLeast(0f))
        drawRoundRect(color, Offset(pad, pad), bounds, radius)
        if (picked) drawRoundRect(ring, Offset(pad, pad), bounds, radius, style = Stroke(2.5.dp.toPx()))
    }
}

/** Metrolist's summary: the four figures of the period ([days] long), counting up when it changes. */
@Composable
internal fun OverviewGrid(data: Map<String, Int>, days: Int) {
    val s = MaterialTheme.colorScheme
    val total = data.values.sum()
    val active = data.values.count { it > 0 }
    val best = data.values.maxOrNull() ?: 0
    val p = rememberReveal(850, data)
    fun n(v: Int) = fmtFull((v * p).roundToInt())
    Column(Modifier.fillMaxWidth().chartCard(s, s.primaryContainer).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OverviewTile(L.dashScrobblesLabel, n(total), s.primaryContainer, s.onPrimaryContainer, Modifier.weight(1f))
            OverviewTile(tx("cx_active_days"), n(active), s.surfaceContainerHighest, s.onSurface, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OverviewTile(L.cap(L.dashScrobblesPerDay), n(if (days > 0) (total.toFloat() / days).roundToInt() else 0), s.surfaceContainerHighest, s.onSurface, Modifier.weight(1f))
            OverviewTile(tx("cx_best_day"), n(best), s.tertiaryContainer, s.onTertiaryContainer, Modifier.weight(1f))
        }
    }
}

@Composable
private fun OverviewTile(label: String, value: String, bg: Color, fg: Color, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(bg).padding(14.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = fg.copy(alpha = 0.75f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(4.dp))
        Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black, color = fg, maxLines = 1, softWrap = false)
    }
}
