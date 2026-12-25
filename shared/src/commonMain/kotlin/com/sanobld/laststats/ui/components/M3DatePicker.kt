package com.sanobld.laststats.ui.components

import androidx.compose.animation.AnimatedContent
import com.sanobld.laststats.ui.theme.m3Clickable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.M3Haptic
import com.sanobld.laststats.core.rememberHaptics
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.ui.theme.CookieShape
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn

/** Calendar dialog for one date. [onPick] gets the chosen day. */
@Composable
fun M3DatePickerDialog(
    initial: LocalDate,
    first: LocalDate,
    last: LocalDate,
    onDismiss: () -> Unit,
    onPick: (LocalDate) -> Unit,
    title: String? = null,
    /** Days of a month (1 to 12) that hold data: a dot is drawn under them. */
    marks: (suspend (year: Int, month: Int) -> Set<Int>)? = null,
    /** Years that hold data, marked the same way in the list of years. */
    markedYears: Set<Int> = emptySet(),
) {
    M3CalendarDialog(
        marks = marks,
        markedYears = markedYears,
        range = false,
        initialStart = initial,
        initialEnd = initial,
        first = first,
        last = last,
        title = title,
        onDismiss = onDismiss,
        onPick = { s, _ -> onPick(s) },
    )
}

/** Calendar dialog for a range of days. Tap a first day, then a second day. */
@Composable
fun M3DateRangePickerDialog(
    first: LocalDate,
    last: LocalDate,
    onDismiss: () -> Unit,
    onPick: (LocalDate, LocalDate) -> Unit,
    initial: Pair<LocalDate, LocalDate>? = null,
    title: String? = null,
) {
    M3CalendarDialog(
        range = true,
        initialStart = initial?.first,
        initialEnd = initial?.second,
        first = first,
        last = last,
        title = title,
        onDismiss = onDismiss,
        onPick = onPick,
    )
}

private fun daysInMonth(year: Int, month: Int): Int {
    val start = LocalDate(year, month, 1)
    return start.plus(DatePeriod(months = 1)).minus(1, DateTimeUnit.DAY).dayOfMonth
}

/** Month index: year * 12 + (month - 1). Easy to move forward and back. */
private fun monthIndex(d: LocalDate): Int = d.year * 12 + (d.monthNumber - 1)

@Composable
private fun M3CalendarDialog(
    range: Boolean,
    initialStart: LocalDate?,
    initialEnd: LocalDate?,
    first: LocalDate,
    last: LocalDate,
    title: String?,
    onDismiss: () -> Unit,
    onPick: (LocalDate, LocalDate) -> Unit,
    marks: (suspend (year: Int, month: Int) -> Set<Int>)? = null,
    markedYears: Set<Int> = emptySet(),
) {
    val scheme = MaterialTheme.colorScheme
    val buzz = rememberHaptics()
    val months = remember { tx("yr_months_full").split(",") }
    // A first date after the last one (clock or account date off) must not crash the dialog.
    val lastM = monthIndex(last)
    val firstM = minOf(monthIndex(first), lastM)
    var start by remember { mutableStateOf(initialStart) }
    var end by remember { mutableStateOf(initialEnd) }
    var month by remember { mutableStateOf(monthIndex(initialStart ?: last).coerceIn(firstM, lastM)) }
    var yearsOpen by remember { mutableStateOf(false) }

    fun monthName(idx: Int) = months.getOrElse(idx % 12) { "" }
    fun fmt(d: LocalDate) = "${d.dayOfMonth} ${monthName(monthIndex(d))}"
    fun fmtY(d: LocalDate) = "${fmt(d)} ${d.year}"

    fun tap(day: LocalDate) {
        buzz(M3Haptic.Selection)
        val s = start
        val e = end
        if (!range) {
            start = day; end = day
        } else if (s == null || e != s) {
            start = day; end = day // start a new range
        } else if (day < s) {
            start = day; end = day
        } else {
            end = day // complete the range
        }
    }

    val headline: String = run {
        val s = start ?: return@run "—"
        val e = end
        if (!range || e == null || e == s) {
            "${L.weekdaysShort.getOrElse(s.dayOfWeek.isoDayNumber - 1) { "" }} ${fmt(s)}"
        } else {
            "${fmt(s)} – ${fmtY(e)}"
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 24.dp).widthIn(max = 380.dp).fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = scheme.surfaceContainerHigh,
        ) {
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 14.dp),
            ) {
                // Headline: what is selected now.
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(scheme.primaryContainer, RoundedCornerShape(28.dp))
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                ) {
                    if (title != null) {
                        Text(
                            title.uppercase(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onPrimaryContainer.copy(alpha = 0.75f),
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.sp,
                        )
                        Spacer(Modifier.height(4.dp))
                    }
                    Text(
                        headline,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.headlineSmall,
                        color = scheme.onPrimaryContainer,
                        fontWeight = FontWeight.Black,
                    )
                }
                Spacer(Modifier.height(14.dp))
                // Month navigation: arrows and a tappable month/year label.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    M3TonalButton(
                        onClick = if (month > firstM && !yearsOpen) ({ month -= 1 }) else null,
                        width = 44.dp,
                        height = 44.dp,
                        padding = PaddingValues(0.dp),
                        radius = M3Corners.all(22.dp),
                        color = scheme.secondaryContainer,
                    ) {
                        Icon(Icons.Rounded.ChevronLeft, null, tint = scheme.onSecondaryContainer)
                    }
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        M3Chip(
                            label = "${monthName(month)} ${month / 12}",
                            selected = yearsOpen,
                            onSelected = { yearsOpen = !yearsOpen },
                            icon = if (yearsOpen) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        )
                    }
                    M3TonalButton(
                        onClick = if (month < lastM && !yearsOpen) ({ month += 1 }) else null,
                        width = 44.dp,
                        height = 44.dp,
                        padding = PaddingValues(0.dp),
                        radius = M3Corners.all(22.dp),
                        color = scheme.secondaryContainer,
                    ) {
                        Icon(Icons.Rounded.ChevronRight, null, tint = scheme.onSecondaryContainer)
                    }
                }
                Spacer(Modifier.height(12.dp))
                // Fixed height (6 week rows and the weekday header): the dialog never changes size.
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val bodyH = 26.dp + (maxWidth / 7) * 6
                    Box(Modifier.fillMaxWidth().height(bodyH)) {
                        AnimatedContent(
                            targetState = if (yearsOpen) -1 else month,
                            transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(200)) },
                            label = "calendar",
                        ) { shown ->
                            if (shown == -1) {
                                YearsGrid(
                                    firstYear = first.year,
                                    lastYear = last.year,
                                    selectedYear = month / 12,
                                    marked = markedYears,
                                    onYear = { y ->
                                        month = (y * 12 + month % 12).coerceIn(firstM, lastM)
                                        yearsOpen = false
                                    },
                                )
                            } else {
                                DaysGrid(
                                    monthIdx = shown,
                                    first = first,
                                    last = last,
                                    start = start,
                                    end = end,
                                    range = range,
                                    onTap = ::tap,
                                    marks = marks,
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    M3LabelButton(label = L.commonCancel, onClick = onDismiss, kind = M3ButtonKind.Text, height = 44.dp)
                    Spacer(Modifier.width(8.dp))
                    M3LabelButton(
                        label = "OK",
                        onClick = {
                            val s = start
                            if (s != null) onPick(s, end ?: s)
                        },
                        kind = M3ButtonKind.Filled,
                        height = 44.dp,
                        enabled = start != null,
                    )
                }
            }
        }
    }
}

@Composable
private fun YearsGrid(firstYear: Int, lastYear: Int, selectedYear: Int, marked: Set<Int>, onYear: (Int) -> Unit) {
    val years = remember(firstYear, lastYear) { (lastYear downTo firstYear).toList() }
    LazyVerticalGrid(
        columns = GridCells.Fixed(4),
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(years) { y ->
            Box(Modifier.height(40.dp), contentAlignment = Alignment.Center) {
                M3Chip(label = "$y", selected = y == selectedYear, onSelected = { onYear(y) })
                if (y in marked) DataDot(MaterialTheme.colorScheme.tertiary, Modifier.align(Alignment.TopEnd))
            }
        }
    }
}

@Composable
private fun DaysGrid(
    monthIdx: Int,
    first: LocalDate,
    last: LocalDate,
    start: LocalDate?,
    end: LocalDate?,
    range: Boolean,
    onTap: (LocalDate) -> Unit,
    marks: (suspend (year: Int, month: Int) -> Set<Int>)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val year = monthIdx / 12
    val monthNumber = monthIdx % 12 + 1
    val firstDay = LocalDate(year, monthNumber, 1)
    val lead = firstDay.dayOfWeek.isoDayNumber - 1 // Monday first
    val daysIn = daysInMonth(year, monthNumber)
    val today = remember { Clock.System.todayIn(TimeZone.currentSystemDefault()) }
    val hasRange = range && start != null && end != null && end != start
    val marked by produceState(emptySet<Int>(), monthIdx) { value = marks?.invoke(year, monthNumber).orEmpty() }

    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth()) {
            for (w in L.weekdaysShort) {
                Box(Modifier.weight(1f).height(20.dp), contentAlignment = Alignment.Center) {
                    Text(
                        w,
                        maxLines = 1,
                        overflow = TextOverflow.Clip,
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        for (r in 0 until 6) { // always 6 rows: same height for every month
            Row(Modifier.fillMaxWidth()) {
                for (c in 0 until 7) {
                    val n = r * 7 + c - lead + 1
                    if (n < 1 || n > daysIn) {
                        Box(Modifier.weight(1f).aspectRatio(1f))
                        continue
                    }
                    val day = LocalDate(year, monthNumber, n)
                    val enabled = day >= first && day <= last
                    val isStart = start != null && day == start
                    val isEnd = end != null && day == end
                    val selected = isStart || isEnd
                    val inRange = hasRange && day > start!! && day < end!!
                    val isToday = day == today
                    val fg = when {
                        selected -> scheme.onPrimary
                        !enabled -> scheme.onSurface.copy(alpha = 0.3f)
                        else -> scheme.onSurface
                    }
                    Box(
                        Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .m3Clickable(onClick = { onTap(day) }, enabled = enabled),
                    ) {
                        if (inRange || (hasRange && (isStart || isEnd))) {
                            // Continuous band behind the range, cut in half under the end days.
                            Row(Modifier.fillMaxSize()) {
                                Box(
                                    Modifier.weight(1f).fillMaxHeight()
                                        .background(if (inRange || isEnd) scheme.primaryContainer else Color.Transparent),
                                )
                                Box(
                                    Modifier.weight(1f).fillMaxHeight()
                                        .background(if (inRange || isStart) scheme.primaryContainer else Color.Transparent),
                                )
                            }
                        }
                        Box(
                            Modifier
                                .fillMaxSize()
                                .padding(3.dp)
                                .then(
                                    when {
                                        selected -> Modifier.background(scheme.primary, CookieShape(8, 0.06f))
                                        isToday -> Modifier.border(1.5.dp, scheme.primary, CircleShape)
                                        else -> Modifier
                                    },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                "$n",
                                style = MaterialTheme.typography.bodyMedium,
                                color = fg,
                                fontWeight = if (selected || isToday) FontWeight.ExtraBold else FontWeight.Medium,
                            )
                            if (n in marked) {
                                DataDot(
                                    if (selected) scheme.onPrimary else scheme.tertiary,
                                    Modifier.align(Alignment.BottomCenter).padding(bottom = 3.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** The mark of a day (or a year) that has listening data. */
@Composable
private fun DataDot(color: Color, modifier: Modifier = Modifier) {
    Box(modifier.size(6.dp).background(color, CircleShape))
}
