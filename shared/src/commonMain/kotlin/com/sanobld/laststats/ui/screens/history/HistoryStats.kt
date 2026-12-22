package com.sanobld.laststats.ui.screens.history

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingFlat
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.fmtDayMonth
import com.sanobld.laststats.core.fmtDayMonthYear
import com.sanobld.laststats.core.fmtFull
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.domain.HistoryEngine
import com.sanobld.laststats.domain.PeriodStats
import com.sanobld.laststats.domain.PeriodStatsEngine
import com.sanobld.laststats.domain.StatScope
import com.sanobld.laststats.domain.TallyRow
import com.sanobld.laststats.ui.components.ScrollbarBox
import com.sanobld.laststats.ui.navigation.DetailLauncher
import com.sanobld.laststats.ui.navigation.LocalBottomBarSpace
import com.sanobld.laststats.ui.screens.charts.ChartHead
import com.sanobld.laststats.ui.screens.charts.ChartReadout
import com.sanobld.laststats.ui.screens.charts.HourlyBars
import com.sanobld.laststats.ui.screens.charts.MetroBarChart
import com.sanobld.laststats.ui.screens.charts.MonthBars
import com.sanobld.laststats.ui.screens.charts.WeekBars
import com.sanobld.laststats.ui.screens.charts.chartCard
import com.sanobld.laststats.ui.screens.detail.Fact
import com.sanobld.laststats.ui.screens.detail.FactsCard
import com.sanobld.laststats.ui.screens.detail.ItemTile
import com.sanobld.laststats.ui.screens.detail.TopList
import com.sanobld.laststats.ui.theme.m3Clickable
import kotlinx.datetime.LocalDate
import kotlin.math.roundToInt

internal fun scopeLabel(s: StatScope): String = when (s) {
    StatScope.Day -> tx("hs_day")
    StatScope.Week -> tx("hs_week")
    StatScope.Month -> tx("hs_month")
    StatScope.Year -> tx("hs_year")
}

/** "45 min", "3 h", "3 h 20". */
internal fun minutesText(min: Int): String = when {
    min < 60 -> "$min min"
    min % 60 == 0 || min >= 600 -> "${fmtFull((min / 60f).roundToInt())} h"
    else -> "${min / 60} h ${(min % 60).toString().padStart(2, '0')}"
}

private fun weekdayOf(d: LocalDate): String = L.weekdaysFull.getOrElse(d.dayOfWeek.ordinal) { "" }

/** Statistics of a day, a week, a month or a year of the history. */
@Composable
internal fun HistoryStatsView(p: PeriodStats, onPick: (LocalDate) -> Unit) {
    val list = rememberLazyListState()
    val bar = LocalBottomBarSpace.current
    ScrollbarBox(list, Modifier.fillMaxSize(), PaddingValues(bottom = bar)) {
        LazyColumn(Modifier.fillMaxSize(), list, contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp + bar)) {
            item("sum") { SummaryCard(p) }
            item("facts") { FactsCard(factsOf(p, onPick)) }
            charts(p)
            p.newArtists?.takeIf { it.isNotEmpty() }?.let { tops("new", tx("hs_new_artists"), Icons.Rounded.AutoAwesome, "artists", it.take(10)) }
            tops("artists", L.historyTopArtists, Icons.Rounded.Mic, "artists", p.topArtists)
            tops("tracks", L.historyTopTracks, Icons.Rounded.MusicNote, "tracks", p.topTracks)
            tops("albums", L.historyTopAlbums, Icons.Rounded.Album, "albums", p.topAlbums)
            if (p.sameDays.isNotEmpty()) item("same") { SameDays(p, onPick) }
        }
    }
}

/** The number of plays, how it compares with the period before, and the time it stands for. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SummaryCard(p: PeriodStats) {
    val s = MaterialTheme.colorScheme
    Column(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 32.dp, topEnd = 14.dp, bottomEnd = 32.dp, bottomStart = 14.dp))
            .background(s.primaryContainer).padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            val shown = remember { Animatable(0f) }
            LaunchedEffect(p.plays) { shown.animateTo(p.plays.toFloat(), tween(900, easing = FastOutSlowInEasing)) }
            Text(
                fmtFull(shown.value.roundToInt()), Modifier.padding(end = 8.dp).alignByBaseline(), style = MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.Black, color = s.onPrimaryContainer, maxLines = 1,
            )
            Text(L.commonPlays, Modifier.alignByBaseline(), style = MaterialTheme.typography.titleMedium, color = s.onPrimaryContainer.copy(alpha = 0.75f))
        }
        Spacer(Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            TrendPill(p)
            Text(
                tx("hs_music_time", mapOf("t" to minutesText((p.plays * PeriodStatsEngine.AVG_TRACK_SECONDS / 60).toInt()))),
                style = MaterialTheme.typography.labelLarge, color = s.onPrimaryContainer.copy(alpha = 0.85f),
            )
        }
        p.usual?.let {
            Text(
                tx("hs_usual", mapOf("n" to fmtFull(it), "d" to weekdayOf(p.from))), Modifier.padding(top = 8.dp),
                style = MaterialTheme.typography.bodyMedium, color = s.onPrimaryContainer.copy(alpha = 0.75f),
            )
        }
    }
}

@Composable
private fun TrendPill(p: PeriodStats) {
    if (p.before == 0) return
    val s = MaterialTheme.colorScheme
    val pct = ((p.plays - p.before) * 100.0 / p.before).roundToInt()
    val icon = when {
        pct > 0 -> Icons.AutoMirrored.Rounded.TrendingUp
        pct < 0 -> Icons.AutoMirrored.Rounded.TrendingDown
        else -> Icons.AutoMirrored.Rounded.TrendingFlat
    }
    val vs = when (p.scope) {
        StatScope.Day -> tx("hs_vs_day")
        StatScope.Week -> tx("hs_vs_week")
        StatScope.Month -> tx("hs_vs_month")
        StatScope.Year -> tx("hs_vs_year")
    }
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(s.primary).padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(16.dp), tint = s.onPrimary)
        Spacer(Modifier.width(4.dp))
        Text(if (pct > 0) "+$pct %" else if (pct < 0) "$pct %" else "=", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = s.onPrimary, maxLines = 1)
        Spacer(Modifier.width(4.dp))
        Text(vs, fontSize = 12.sp, color = s.onPrimary.copy(alpha = 0.8f), maxLines = 1)
    }
}

/** What stands out of the period, each on its tile. */
private fun factsOf(p: PeriodStats, onPick: (LocalDate) -> Unit): List<Fact> {
    val out = ArrayList<Fact>()
    if (p.plays == 0) return out
    if (p.scope == StatScope.Day) {
        out += Fact(Icons.Rounded.WbSunny, tx("hs_first"), HistoryEngine.timeString(p.firstTs))
        out += Fact(Icons.Rounded.Bedtime, tx("hs_last"), HistoryEngine.timeString(p.lastTs))
    } else {
        val best = p.bestDay
        if (best != null) out += Fact(Icons.Rounded.EmojiEvents, tx("cx_best_day"), "${fmtDayMonth(best.first)} · ${fmtFull(best.second)}") { onPick(best.first) }
        out += Fact(Icons.Rounded.CalendarMonth, tx("rc_active_days"), "${p.activeDays} / ${p.elapsedDays}")
        val avg = (p.plays * 10.0 / p.elapsedDays.coerceAtLeast(1)).roundToInt()
        out += Fact(Icons.Rounded.Speed, L.cap(L.dashScrobblesPerDay), if (avg >= 100) fmtFull((avg / 10f).roundToInt()) else "${avg / 10}.${avg % 10}")
    }
    p.peakHour?.let { h -> out += Fact(Icons.Rounded.Schedule, tx("cx_peak_hour"), "${two(h)}:00 – ${two((h + 1) % 24)}:00") }
    p.session?.let { out += Fact(Icons.Rounded.Headphones, tx("hs_session"), "${minutesText(it.minutes)} · ${fmtFull(it.plays)} ${L.commonPlays}") }
    out += Fact(Icons.Rounded.Mic, L.commonArtists, fmtFull(p.artists))
    if (p.albums > 0) out += Fact(Icons.Rounded.Album, L.commonAlbums, fmtFull(p.albums))
    out += Fact(Icons.Rounded.Shuffle, tx("hs_variety"), fmtFull(p.tracks))
    p.newTracks?.takeIf { it > 0 }?.let { out += Fact(Icons.Rounded.AutoAwesome, tx("hs_new_tracks"), fmtFull(it)) }
    p.loop?.let { l -> out += Fact(Icons.Rounded.Repeat, tx("hs_loop"), "${l.name} · ${l.plays}×") { DetailLauncher.open("tracks", l.name, l.artist) } }
    return out
}

private fun two(n: Int): String = n.toString().padStart(2, '0')

private fun LazyListScope.charts(p: PeriodStats) {
    if (p.plays == 0) return
    when (p.scope) {
        StatScope.Day -> Unit
        StatScope.Week -> chart("week", { tx("hs_by_day") }, Icons.Rounded.BarChart) { WeekBars(p.days.associate { it.first.dayOfWeek.ordinal + 1 to it.second }) }
        StatScope.Month -> chart("days", { tx("hs_by_day") }, Icons.Rounded.BarChart) { DayBars(p) }
        StatScope.Year -> chart("months", { tx("cx_by_month") }, Icons.Rounded.BarChart) {
            val months = remember(p) { p.days.groupBy { it.first.monthNumber }.toList().sortedBy { it.first }.map { (m, d) -> "${p.from.year}-${two(m)}" to d.sumOf { it.second } } }
            MonthBars(months.map { it.first }, months.map { it.second })
        }
    }
    chart("hours", { tx("hs_by_hour") }, Icons.Rounded.Schedule) { HourlyBars(p.hours) }
    if (p.scope == StatScope.Month || p.scope == StatScope.Year) {
        chart("weekdays", { tx("ui_activity_by_day_of_wee") }, Icons.Rounded.CalendarMonth) {
            WeekBars(remember(p) { p.days.groupBy { it.first.dayOfWeek.ordinal + 1 }.mapValues { e -> e.value.sumOf { it.second } } })
        }
    }
}

private fun LazyListScope.chart(key: String, title: @Composable () -> String, icon: ImageVector, content: @Composable () -> Unit) = item(key) {
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 24.dp)) {
        ChartHead(title(), icon)
        Spacer(Modifier.height(12.dp))
        Column(Modifier.fillMaxWidth().chartCard(MaterialTheme.colorScheme).padding(14.dp)) { content() }
    }
}

/** One bar per day of a month. */
@Composable
private fun DayBars(p: PeriodStats) {
    val days = p.days
    val counts = remember(p) { days.map { it.second } }
    var sel by remember(p.from, p.scope) { mutableStateOf(counts.indices.maxBy { counts[it] }) }
    fun name(i: Int) = "${L.cap(weekdayOf(days[i].first))} ${fmtDayMonth(days[i].first)}"
    ChartReadout(name(sel), fmtFull(counts[sel]), L.commonPlays)
    Spacer(Modifier.height(14.dp))
    MetroBarChart(
        counts, sel, { sel = it },
        describe = { "${name(it)}, ${counts[it]} ${L.commonPlays}" },
        axis = { i, _ -> if (i == 0 || (i + 1) % 5 == 0) "${i + 1}" else null },
        pickedAxis = { "${it + 1}" },
        minSlot = 20.dp,
    )
}

private fun LazyListScope.tops(key: String, title: String, icon: ImageVector, type: String, rows: List<TallyRow>) {
    if (rows.isEmpty()) return
    item(key) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 24.dp)) {
            ChartHead(title, icon)
            Spacer(Modifier.height(12.dp))
            val max = rows.maxOf { it.plays }
            TopList(rows) { i, r ->
                ItemTile(i, r.name, r.artist, "${fmtFull(r.plays)}×", "", if (max > 1) r.plays.toFloat() / max else null, type = type) {
                    DetailLauncher.open(type, r.name, r.artist)
                }
            }
        }
    }
}

/** The same date in the years before: a tap goes to that day. */
@Composable
private fun SameDays(p: PeriodStats, onPick: (LocalDate) -> Unit) {
    val s = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 24.dp)) {
        ChartHead(tx("hs_same_day"), Icons.Rounded.History)
        Spacer(Modifier.height(12.dp))
        TopList(p.sameDays) { _, d ->
            val shape = RoundedCornerShape(24.dp)
            Row(
                Modifier.padding(bottom = 8.dp).fillMaxWidth().m3Clickable({ onPick(d.date) }, shape = shape)
                    .clip(shape).background(s.surfaceContainer).padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "${d.date.year}", Modifier.clip(RoundedCornerShape(topStart = 18.dp, topEnd = 8.dp, bottomEnd = 18.dp, bottomStart = 8.dp))
                        .background(s.primary).padding(horizontal = 12.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = s.onPrimary,
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(d.topTrack?.name.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                    Text(d.topTrack?.artist.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant)
                }
                Spacer(Modifier.width(10.dp))
                Text("${fmtFull(d.plays)} ${L.commonPlays}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold, color = s.primary, maxLines = 1)
            }
        }
    }
}

/** The period on the date button: "22/12/2026", "21 – 27 Dec 2026", "December 2026", "2026". */
internal fun periodLabel(scope: StatScope, date: LocalDate, day: String): String {
    val (a, b) = PeriodStatsEngine.range(scope, date)
    return when (scope) {
        StatScope.Day -> day
        StatScope.Week -> when {
            a.year != b.year -> "${fmtDayMonthYear(a)} – ${fmtDayMonthYear(b)}"
            a.monthNumber != b.monthNumber -> "${fmtDayMonth(a)} – ${fmtDayMonthYear(b)}"
            else -> "${a.dayOfMonth} – ${fmtDayMonthYear(b)}"
        }
        StatScope.Month -> "${L.cap(L.monthsFull.getOrElse(a.monthNumber) { "" })} ${a.year}"
        StatScope.Year -> "${a.year}"
    }
}
