package com.sanobld.laststats.ui.screens.charts

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.fmtFull
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.domain.ChartsEngine
import com.sanobld.laststats.ui.theme.m3Clickable
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn
import kotlin.math.sqrt
import kotlinx.datetime.Clock

@Composable
private fun StreakTile(icon: String, label: String, value: String, unit: String, color: Color, modifier: Modifier) {
    val s = MaterialTheme.colorScheme
    Column(modifier.clip(RoundedCornerShape(24.dp)).background(color.copy(alpha = 0.12f)).padding(14.dp)) {
        Text(icon, fontSize = 20.sp)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, fontSize = 32.sp, lineHeight = 32.sp, fontWeight = FontWeight.ExtraBold, color = color)
            Spacer(Modifier.width(3.dp))
            Text(unit, Modifier.padding(bottom = 3.dp), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = color.copy(alpha = 0.75f))
        }
        Spacer(Modifier.height(3.dp))
        Text(label, fontSize = 10.sp, style = MaterialTheme.typography.labelSmall, color = s.onSurfaceVariant)
    }
}

/** Current and best daily streak, from the calendar map. */
@Composable
fun StreakCard(data: Map<String, Int>) {
    val s = MaterialTheme.colorScheme
    val today = remember { Clock.System.todayIn(TimeZone.currentSystemDefault()) }
    val str = remember(data) { ChartsEngine.streaks(data, today) }
    val ratio = if (str.best > 0) (str.current.toFloat() / str.best).coerceIn(0f, 1f) else 0f
    val dim = s.onSurfaceVariant.copy(alpha = 0.5f)
    Column(Modifier.fillMaxWidth().chartCard(s, null).padding(18.dp)) {
        Row(Modifier.fillMaxWidth()) {
            StreakTile("🔥", tx("ui_current_streak"), "${str.current}", tx("ui_d"), s.primary, Modifier.weight(1f))
            Spacer(Modifier.width(12.dp))
            StreakTile("🏆", tx("ui_best_streak"), "${str.best}", tx("ui_d"), s.tertiary, Modifier.weight(1f))
        }
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("0", fontSize = 9.sp, color = dim)
            Box(Modifier.weight(1f).padding(horizontal = 10.dp).height(7.dp).clip(RoundedCornerShape(4.dp)).background(s.surfaceContainerHigh)) {
                Box(
                    Modifier.fillMaxWidth(ratio).height(7.dp).clip(RoundedCornerShape(4.dp))
                        .background(com.sanobld.laststats.ui.theme.decoBrush(s.primary) { androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(s.primary.copy(alpha = 0.55f), s.primary)) }),
                )
            }
            Text("${str.best}${tx("ui_d")}", fontSize = 9.sp, color = dim)
        }
        if (str.bestStart.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(tx("ui_best_streak_started_on", mapOf("bestStart" to str.bestStart)), fontSize = 9.sp, color = s.onSurfaceVariant.copy(alpha = 0.55f))
        }
    }
}

@Composable
private fun YearPill(label: String, selected: Boolean, onClick: () -> Unit) {
    val s = MaterialTheme.colorScheme
    val bg by animateColorAsState(if (selected) s.primary else s.surfaceContainerHigh, tween(220))
    Box(
        Modifier.width(72.dp).height(36.dp).clip(RoundedCornerShape(24.dp)).background(bg)
            .m3Clickable(onClick = onClick, shape = RoundedCornerShape(24.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = if (selected) s.onPrimary else s.onSurfaceVariant)
    }
}

private fun dayKey(d: LocalDate): String = "${d.year}-${d.monthNumber.toString().padStart(2, '0')}-${d.dayOfMonth.toString().padStart(2, '0')}"

private fun levelColor(s: ColorScheme, level: Int): Color =
    if (level == 0) s.surfaceContainerHigh else lerp(s.primaryContainer, s.primary, 0.2f + 0.8f * (level - 1) / 3f)

/** Day-by-day heatmap like a code contribution graph. Several years get a year picker. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GhCalendar(data: Map<String, Int>, start: LocalDate, end: LocalDate) {
    val s = MaterialTheme.colorScheme
    // Shared picture: a long strip of weeks only shows a few months in a portrait card.
    // Twelve small months in a grid fill it, and show the whole year at once.
    if (com.sanobld.laststats.ui.theme.LocalCapture.current) {
        ShareCalendar(data, start, end)
        return
    }
    var year by remember { mutableStateOf<Int?>(null) }
    val years = remember(start, end) { (end.year downTo minOf(start.year, end.year)).toList() }
    val selected = year ?: years.first()
    val (rs, re) = remember(year, start, end) {
        if (years.size == 1) start to end
        else if (selected == years.first()) {
            var a = end.minus(364, DateTimeUnit.DAY)
            if (a < start) a = start
            a to end
        } else {
            var a = LocalDate(selected, 1, 1)
            var b = LocalDate(selected, 12, 31)
            if (a < start) a = start
            if (b > end) b = end
            a to b
        }
    }
    var total = 0
    var maxVal = 0
    var d = rs
    while (d <= re) {
        val v = data[dayKey(d)] ?: 0
        total += v
        if (v > maxVal) maxVal = v
        d = d.plus(1, DateTimeUnit.DAY)
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val showYears = years.size > 1
        val wide = maxWidth >= 720.dp && showYears
        val selectorW = if (wide) 96.dp else 0.dp
        val inner = maxWidth - selectorW - (if (wide) 12.dp else 0.dp) - 28.dp
        val chips: @Composable () -> Unit = {
            for (y in years) YearPill("$y", y == selected) { year = if (y == years.first()) null else y }
        }
        Column(Modifier.fillMaxWidth()) {
            Text("${fmtFull(total)} ${L.dashScrobbles}", Modifier.padding(start = 2.dp, bottom = 10.dp), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            if (showYears && !wide) {
                Row(Modifier.padding(bottom = 10.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { chips() }
            }
            val card: @Composable (Modifier) -> Unit = { mod ->
                Column(mod.chartCard(s, null).padding(start = 14.dp, top = 14.dp, end = 14.dp, bottom = 12.dp)) {
                    HeatGrid(data, rs, re, maxVal, inner)
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.End) {
                        Text(tx("ui_less"), fontSize = 10.sp, color = s.onSurfaceVariant)
                        Spacer(Modifier.width(5.dp))
                        for (i in 0 until 5) {
                            Box(Modifier.padding(end = 3.dp).size(11.dp).clip(RoundedCornerShape(3.dp)).background(levelColor(s, i)))
                        }
                        Spacer(Modifier.width(2.dp))
                        Text(tx("ui_more"), fontSize = 10.sp, color = s.onSurfaceVariant)
                    }
                }
            }
            if (wide) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                    card(Modifier.weight(1f))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.width(selectorW), verticalArrangement = Arrangement.spacedBy(6.dp)) { chips() }
                }
            } else {
                card(Modifier.fillMaxWidth())
            }
        }
    }
}

private val GAP = 3.dp
private val MIN_CELL = 10.dp
private val MAX_CELL = 18.dp
private val LABEL_W = 32.dp

@Composable
private fun HeatGrid(data: Map<String, Int>, rs: LocalDate, re: LocalDate, maxVal: Int, inner: Dp) {
    val s = MaterialTheme.colorScheme
    val sunday = rs.dayOfWeek.ordinal.let { (it + 1) % 7 }
    val gridStart = rs.minus(sunday, DateTimeUnit.DAY)
    val days = (re.toEpochDays() - gridStart.toEpochDays()).toInt() + 1
    val weeks = (days + 6) / 7
    val avail = inner - LABEL_W - 2.dp
    // Whole pixels for the cell and the gap: rounding each of the ~53 columns used to add a few
    // pixels each, so the last column was cut in half at the right edge
    val dens = androidx.compose.ui.platform.LocalDensity.current
    val gapPx = with(dens) { GAP.toPx() }.let { kotlin.math.ceil(it) }
    val cellPx = with(dens) {
        val raw = (avail.toPx() - gapPx * (weeks - 1)) / weeks
        kotlin.math.floor(raw.coerceIn(MIN_CELL.toPx(), MAX_CELL.toPx()))
    }
    val cell = with(dens) { cellPx.toDp() }
    val step = with(dens) { (cellPx + gapPx).toDp() }
    val gap = with(dens) { gapPx.toDp() }
    val months = HashMap<Int, String>()
    for (col in 0 until weeks) {
        for (row in 0 until 7) {
            val d = gridStart.plus(col * 7 + row, DateTimeUnit.DAY)
            if (d.dayOfMonth == 1 && d >= rs && d <= re) months[col] = L.months.getOrElse(d.monthNumber) { "" }
        }
    }
    if (!months.containsKey(0) && !months.containsKey(1) && !months.containsKey(2)) months[0] = L.months.getOrElse(rs.monthNumber) { "" }
    val wd = L.weekdaysShort
    val scroll = rememberScrollState()
    LaunchedEffect(weeks) { scroll.scrollTo(scroll.maxValue) }
    LaunchedEffect(scroll.maxValue) { if (scroll.value == 0) scroll.scrollTo(scroll.maxValue) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Column(Modifier.width(LABEL_W)) {
            Spacer(Modifier.height(20.dp))
            for (row in 0 until 7) {
                val text = when (row) { 1 -> wd.getOrElse(0) { "" }; 3 -> wd.getOrElse(2) { "" }; 5 -> wd.getOrElse(4) { "" }; else -> "" }
                // The slot is one cell tall, often less than a line of text: the label may spill over it
                // instead of being cut ("Lun", "Mer", "Ven" were cut in half)
                Box(Modifier.height(step).fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                    Text(
                        text,
                        maxLines = 1,
                        softWrap = false,
                        fontSize = 10.sp,
                        lineHeight = 10.sp,
                        color = s.onSurfaceVariant,
                        modifier = Modifier.wrapContentHeight(unbounded = true).wrapContentWidth(Alignment.Start, unbounded = true),
                    )
                }
            }
        }
        Box(Modifier.weight(1f).horizontalScroll(scroll)) {
            Column(Modifier.width(step * weeks - gap)) {
                Box(Modifier.height(20.dp).fillMaxWidth()) {
                    for ((col, name) in months) {
                        Text(name, Modifier.offset(x = step * col), maxLines = 1, softWrap = false, fontSize = 11.sp, color = s.onSurfaceVariant)
                    }
                }
                Row {
                    for (col in 0 until weeks) {
                        Column(Modifier.padding(end = if (col == weeks - 1) 0.dp else gap)) {
                            for (row in 0 until 7) {
                                val d = gridStart.plus(col * 7 + row, DateTimeUnit.DAY)
                                if (d < rs || d > re) {
                                    Spacer(Modifier.size(width = cell, height = cell + gap))
                                } else {
                                    val count = data[dayKey(d)] ?: 0
                                    var level = 0
                                    if (count > 0 && maxVal > 0) {
                                        val r = sqrt(count.toDouble() / maxVal)
                                        level = if (r > 0.75) 4 else if (r > 0.5) 3 else if (r > 0.25) 2 else 1
                                    }
                                    Box(Modifier.padding(bottom = gap).size(cell).clip(RoundedCornerShape(3.dp)).background(levelColor(s, level)))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * The calendar of a share picture: the twelve last months (or the twelve months of the year) as small
 * month grids, three per row, each day coloured by its plays. Fills a portrait card from side to side.
 */
@Composable
private fun ShareCalendar(data: Map<String, Int>, start: LocalDate, end: LocalDate) {
    val s = MaterialTheme.colorScheme
    val single = start.year == end.year && start.monthNumber == 1
    val firstMonth = if (single) LocalDate(end.year, 1, 1) else LocalDate(end.year, end.monthNumber, 1).minus(11, DateTimeUnit.MONTH)
    val months = List(12) { firstMonth.plus(it, DateTimeUnit.MONTH) }
    var total = 0
    var maxVal = 1
    var activeDays = 0
    var best = 0
    for (m in months) {
        var d = m
        while (d.monthNumber == m.monthNumber && d <= end) {
            val v = data[dayKey(d)] ?: 0
            total += v
            if (v > 0) activeDays++
            if (v > maxVal) maxVal = v
            if (v > best) best = v
            d = d.plus(1, DateTimeUnit.DAY)
        }
    }
    fun level(v: Int): Int = if (v <= 0) 0 else (1 + (v.toFloat() / maxVal * 3.999f).toInt()).coerceIn(1, 4)
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            com.sanobld.laststats.ui.components.ShareStat(L.dashScrobbles, fmtFull(total), Modifier.weight(1f))
            com.sanobld.laststats.ui.components.ShareStat(tx("yr_card_days"), fmtFull(activeDays), Modifier.weight(1f))
            com.sanobld.laststats.ui.components.ShareStat(tx("cx_best_day"), fmtFull(best), Modifier.weight(1f))
        }
        Spacer(Modifier.height(14.dp))
        for (row in 0 until 4) {
            Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (col in 0 until 3) {
                    val m = months[row * 3 + col]
                    Column(Modifier.weight(1f)) {
                        Text(
                            L.months.getOrElse(m.monthNumber) { "" } + if (single) "" else " ${m.year % 100}",
                            fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = s.primary, maxLines = 1,
                            modifier = Modifier.padding(start = 1.dp, bottom = 4.dp),
                        )
                        // Monday first, as in most of the world
                        val offset = m.dayOfWeek.ordinal
                        val last = m.plus(1, DateTimeUnit.MONTH).minus(1, DateTimeUnit.DAY).dayOfMonth
                        for (week in 0 until 6) {
                            Row(Modifier.fillMaxWidth().padding(bottom = 2.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                for (wd in 0 until 7) {
                                    val day = week * 7 + wd - offset + 1
                                    val inMonth = day in 1..last
                                    val date = if (inMonth) LocalDate(m.year, m.monthNumber, day) else null
                                    val future = date != null && date > end
                                    Box(
                                        Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(3.dp)).background(
                                            when {
                                                date == null -> Color.Transparent
                                                future -> s.surfaceContainerHigh.copy(alpha = 0.35f)
                                                else -> levelColor(s, level(data[dayKey(date)] ?: 0))
                                            },
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Text(tx("ui_less"), fontSize = 10.sp, color = s.onSurfaceVariant)
            Spacer(Modifier.width(5.dp))
            for (i in 0 until 5) {
                Box(Modifier.padding(end = 3.dp).size(11.dp).clip(RoundedCornerShape(3.dp)).background(levelColor(s, i)))
            }
            Spacer(Modifier.width(2.dp))
            Text(tx("ui_more"), fontSize = 10.sp, color = s.onSurfaceVariant)
        }
    }
}
