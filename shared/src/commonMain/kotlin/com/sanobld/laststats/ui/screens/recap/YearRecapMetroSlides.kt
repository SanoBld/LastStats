/*
 * Slides of the year story laid out as Metrolist's Wrapped chapters (WrappedScreen.kt: WrappedCover, WrappedTime,
 * WrappedHours, WrappedStreak, WrappedBiggestDay, WrappedMix, WrappedListeningAge): a stage with an animated
 * pattern and the art, a tilted sticker, a huge headline and pills. Metrolist Project (C) 2026, GPL-3.0.
 * Adapted to LastStats data (scrobbles, months, calendar) and to the extra LastStats slides.
 */
@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.sanobld.laststats.ui.screens.recap

import androidx.compose.animation.core.Spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.model.RankedEntry
import com.sanobld.laststats.data.model.YearRecapData
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.plus
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

private val G get() = androidx.compose.material3.MaterialShapes

/** A Metrolist chapter: start-aligned blocks 20 dp apart, centred on the screen when short. */
@Composable
internal fun YrMetroSlide(content: @Composable ColumnScope.() -> Unit) {
    YrSlide(top = true) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(20.dp), content = content)
    }
}

/** Opening: the top three songs in turning shapes over rays, the year huge, then the counts. */
@Composable
internal fun YrMetroCover(d: YearRecapData, year: Int) {
    val items = d.tracks.take(3)
    YrStage(YrPattern.RAYS) { side ->
        items.getOrNull(1)?.let {
            YrShapedArtwork("tracks", it.name, it.artist, G.Clover4Leaf, Modifier.size(side * 0.32f).align(Alignment.TopStart), delayMillis = 140, turnMillis = 18_000, tilt = -10f)
        }
        items.getOrNull(2)?.let {
            YrShapedArtwork("tracks", it.name, it.artist, G.Cookie6Sided, Modifier.size(side * 0.28f).align(Alignment.BottomEnd), delayMillis = 220, turnMillis = 22_000, tilt = 8f)
        }
        items.firstOrNull()?.let {
            YrShapedArtwork("tracks", it.name, it.artist, G.Sunny, Modifier.size(side * 0.6f), turnMillis = 30_000)
        }
    }
    YrSticker(ytx("yr_intro_h"))
    YrHeadline("$year", Modifier.fillMaxWidth().yrEntrance(1), maxFontSize = 168.sp, maxLines = 1)
    YrPills(
        listOf(
            tx("yrm_scrobbles", mapOf("n" to yrFmt(d.total))),
            tx("yrm_artists", mapOf("n" to yrFmt(d.uniqueArtists))),
            tx("yrm_tracks", mapOf("n" to yrFmt(d.uniqueTracks))),
        ),
    )
}

/** The total: a figure in the middle of a turning dial (Metrolist's time chapter). */
@Composable
internal fun YrMetroTotal(d: YearRecapData, tierText: String, hoursText: String) {
    YrStage(YrPattern.DIAL, bottomBleed = 0.dp) { side ->
        YrFigure(d.total.toLong(), { yrFmt(it.toInt()) }, Modifier.width(side * 0.6f), maxFontSize = 88.sp, textAlign = TextAlign.Center)
    }
    Text(tx("yr_scrobbles"), Modifier.fillMaxWidth(), style = yrLabelStyle(), textAlign = TextAlign.Center, color = yrPoster().ink)
    YrSticker(tierText)
    Text(hoursText, Modifier.fillMaxWidth().yrEntrance(3), style = MaterialTheme.typography.bodyLarge, color = yrPoster().ink)
}

/** Twelve months as bars on an outlined card over waves; the busiest month as the headline. */
@Composable
internal fun YrMetroMonths(d: YearRecapData, monthLetters: List<String>, bestMonthName: String, bestDayText: String?) {
    val palette = yrPoster()
    val most = d.monthly.maxOrNull()?.coerceAtLeast(1) ?: 1
    val best = d.monthly.indexOf(d.monthly.maxOrNull() ?: 0)
    val grow = rememberYrReveal(yrMotion(), 120, Spring.StiffnessLow, 0.6f)
    YrStage(YrPattern.WAVES) { side ->
        Column(
            Modifier.width(side * 0.86f).height(side * 0.62f).yrCard(palette, RoundedCornerShape(28.dp)).padding(horizontal = 18.dp, vertical = 20.dp),
        ) {
            Row(
                Modifier.fillMaxWidth().weight(1f).drawBehind {
                    drawLine(palette.ink, Offset(0f, size.height), Offset(size.width, size.height), 3.dp.toPx())
                },
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                for (i in 0 until 12) {
                    val c = d.monthly.getOrElse(i) { 0 }
                    Box(
                        Modifier.weight(1f)
                            .fillMaxHeight(if (c > 0) max(c.toFloat() / most, 0.04f) else 0f)
                            .graphicsLayer {
                                scaleY = grow.value.coerceAtLeast(0f)
                                transformOrigin = TransformOrigin(0.5f, 1f)
                            }
                            .drawBehind {
                                // Rounded bars: pill top, softer foot (Material 3 Expressive charts)
                                val r = (size.width / 2f).coerceAtMost(size.height / 2f)
                                drawRoundRect(
                                    palette.ink.copy(alpha = if (i == best) 1f else 0.4f),
                                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(r, r),
                                )
                            },
                    )
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                for (i in 0 until 12) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Text(monthLetters.getOrElse(i) { "" }.take(1), color = palette.ink, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                }
            }
        }
    }
    YrSticker(tx("yrm_best_month"))
    YrHeadline(bestMonthName, Modifier.fillMaxWidth().yrEntrance(1), maxLines = 1)
    YrPills(listOfNotNull(tx("yrm_scrobbles", mapOf("n" to yrFmt(d.monthly.getOrElse(best) { 0 }))), bestDayText))
}

/**
 * The hours to chart: the axis starts after the longest run of silent hours, so late-night listening stays in one
 * stretch, with a quiet hour or more on each side and at least nine hours shown (Metrolist's listeningWindow).
 */
private fun listeningWindow(counts: List<Int>): List<Int> {
    var gapStart = 0
    var gap = 0
    for (start in 0 until 24) {
        if (counts[start] > 0 || counts[(start + 23) % 24] == 0) continue
        var length = 0
        while (length < 24 && counts[(start + length) % 24] == 0) length++
        if (length > gap) {
            gapStart = start
            gap = length
        }
    }
    if (gap < 2 || gap >= 24) return (0 until 24).map { (gapStart + gap + it) % 24 }
    val margin = ((9 - (24 - gap) + 1) / 2).coerceIn(1, gap / 2)
    val first = gapStart + gap - margin
    return (0 until 24 - gap + margin * 2).map { (first + it) % 24 }
}

/** When you listen: hour bars on a card over waves, the peak hour as the headline (Metrolist's hours chapter). */
@Composable
internal fun YrMetroHours(d: YearRecapData, persona: String, weekday: String) {
    val palette = yrPoster()
    val counts = d.hourly.let { if (it.size == 24) it else List(24) { i -> it.getOrElse(i) { 0 } } }
    val peak = counts.indices.maxByOrNull { counts[it] } ?: 0
    val hours = remember(counts) { listeningWindow(counts) }
    val grow = rememberYrReveal(yrMotion(), 120, Spring.StiffnessLow, 0.6f)
    YrStage(YrPattern.WAVES) { side ->
        val edge = 22.dp
        val slot = max(1f, ((side * 0.86f - edge * 2 + 3.dp) / hours.size).value)
        val step = ceil((34f + 8f) / slot).toInt().coerceAtLeast(2)
        Column(
            Modifier.width(side * 0.86f).height(side * 0.62f).yrCard(palette, RoundedCornerShape(28.dp)).padding(horizontal = edge, vertical = 20.dp),
        ) {
            Row(
                Modifier.fillMaxWidth().weight(1f).drawBehind {
                    val dash = 6.dp.toPx()
                    drawLine(palette.ink.copy(alpha = 0.45f), Offset.Zero, Offset(size.width, 0f), 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash)))
                    drawLine(palette.ink, Offset(0f, size.height), Offset(size.width, size.height), 3.dp.toPx())
                },
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                val most = counts[peak].coerceAtLeast(1)
                hours.forEach { hour ->
                    val count = counts[hour]
                    Box(
                        Modifier.weight(1f)
                            .fillMaxHeight(if (count > 0) max(count.toFloat() / most, 0.04f) else 0f)
                            .graphicsLayer {
                                scaleY = grow.value.coerceAtLeast(0f)
                                transformOrigin = TransformOrigin(0.5f, 1f)
                            }
                            .drawBehind {
                                // Rounded bars: pill top, softer foot (Material 3 Expressive charts)
                                val r = (size.width / 2f).coerceAtMost(size.height / 2f)
                                drawRoundRect(
                                    palette.ink.copy(alpha = if (hour == peak) 1f else 0.4f),
                                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(r, r),
                                )
                            },
                    )
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                hours.forEachIndexed { index, hour ->
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        if (index % step == 0) {
                            Text("${hour}h", Modifier.wrapContentWidth(unbounded = true), color = palette.ink, style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
    }
    YrSticker(tx("yrm_peak_hour"))
    YrHeadline("${peak.toString().padStart(2, '0')}:00", Modifier.fillMaxWidth().yrEntrance(1), maxLines = 1)
    YrPills(listOf(tx("yrm_scrobbles", mapOf("n" to yrFmt(counts[peak]))), weekday))
    Text(persona, Modifier.fillMaxWidth().yrEntrance(3), style = MaterialTheme.typography.bodyLarge, color = palette.ink)
}

/** First and last day of the longest run of days with scrobbles in [calendar] (YYYY-MM-DD keys). */
private fun longestRun(calendar: Map<String, Int>): Pair<LocalDate, LocalDate>? {
    val days = calendar.filterValues { it > 0 }.keys.mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.sorted()
    var best: Pair<LocalDate, LocalDate>? = null
    var start = days.firstOrNull() ?: return null
    for (i in days.indices) {
        val day = days[i]
        if (i > 0 && days[i - 1].plus(1, DateTimeUnit.DAY) != day) start = day
        val cur = best
        if (cur == null || start.daysUntil(day) > cur.first.daysUntil(cur.second)) best = start to day
    }
    return best
}

/** The year as twelve small month grids of dots, the longest streak in full ink (Metrolist's streak chapter). */
@Composable
internal fun YrMetroStreak(d: YearRecapData, year: Int, dateLabel: (String) -> String) {
    val palette = yrPoster()
    val run = remember(d.calendar) { longestRun(d.calendar) }
    val most = (d.calendar.values.maxOrNull() ?: 1).coerceAtLeast(1)
    val pop = rememberYrReveal(yrMotion(), 120, Spring.StiffnessLow, 0.6f)
    YrStage(YrPattern.CHEVRONS) { side ->
        Canvas(Modifier.size(side * 0.86f).yrCard(palette, RoundedCornerShape(28.dp))) {
            val pad = size.width * 0.07f
            val monthWidth = (size.width - pad * 2) / 3
            val monthHeight = (size.height - pad * 2) / 4
            val cell = min(monthWidth / 8, monthHeight / 6)
            for (month in 1..12) {
                val start = LocalDate(year, month, 1)
                val left = pad + (month - 1) % 3 * monthWidth + (monthWidth - cell * 7) / 2
                val top = pad + (month - 1) / 3 * monthHeight + (monthHeight - cell * 5) / 2
                repeat(start.daysUntil(start.plus(1, DateTimeUnit.MONTH))) { index ->
                    val day = start.plus(index, DateTimeUnit.DAY)
                    val count = d.calendar[day.toString()] ?: 0
                    val streak = run != null && day >= run.first && day <= run.second
                    val x = left + (index % 7 + 0.5f) * cell
                    drawCircle(
                        palette.ink.copy(
                            alpha = when {
                                streak -> 1f
                                count > 0 -> 0.35f + 0.4f * count / most
                                else -> 0.16f
                            },
                        ),
                        cell * (if (streak) 0.46f else 0.34f) * pop.value.coerceAtLeast(0f),
                        Offset(if (layoutDirection == LayoutDirection.Rtl) size.width - x else x, top + (index / 7 + 0.5f) * cell),
                    )
                }
            }
        }
    }
    YrSticker(ytx("yr_streak_h"))
    YrHeadline(tx("yrm_days", mapOf("n" to "${d.longestStreak}")), Modifier.fillMaxWidth().yrEntrance(1), maxLines = 1)
    YrPills(
        listOfNotNull(
            run?.let { (a, b) -> if (a == b) dateLabel(a.toString()) else "${dateLabel(a.toString())} – ${dateLabel(b.toString())}" },
            tx("yrm_active", mapOf("n" to "${d.activeDays}", "t" to "${d.daysInRange}")),
        ),
    )
}

/** A big number in a disc over rings (Metrolist's listening age chapter), for the artists discovered. */
@Composable
internal fun YrMetroDisc(number: Int, sticker: String, headline: String, pills: List<String>) {
    YrStage(YrPattern.RINGS, bottomBleed = 24.dp) { side ->
        YrBigDisc(yrFmt(number), side * 0.44f, Modifier.yrEntrance(1))
    }
    YrSticker(sticker, tilt = -2.5f, delayMillis = 80)
    YrHeadline(headline, Modifier.fillMaxWidth().yrEntrance(2), maxFontSize = 44.sp, maxLines = 4)
    YrPills(pills)
}

/** How wide the year's listening was: a collage of top artists, each in its own shape (Metrolist's mix chapter). */
@Composable
internal fun YrMetroMix(artists: List<RankedEntry>, sticker: String, headline: String, pills: List<String>) {
    val list = artists.take(12)
    val columns = 4
    val rows = (list.size + columns - 1) / columns
    YrStage(YrPattern.CHEVRONS) { side ->
        BoxWithConstraints(Modifier.fillMaxSize()) {
            // Alternate columns drop by half a cell, and higher-ranked artists are larger.
            val drop = if (list.size > 1) 0.5f else 0f
            val cell: Dp = minOf(maxWidth / columns, side / (rows + drop))
            val left = (maxWidth - cell * columns) / 2
            val top = (side - cell * (rows + drop)) / 2
            list.forEachIndexed { index, a ->
                val column = index % columns
                val row = index / columns
                val scale = 1f - 0.22f * index / list.size
                val size = cell * scale
                YrShapedArtwork(
                    "artists", a.name, "",
                    YrMixShapes[index % YrMixShapes.size],
                    Modifier
                        .offset(x = left + cell * column + (cell - size) / 2, y = top + cell * (row + if (column % 2 == 1) drop else 0f) + (cell - size) / 2)
                        .size(size)
                        .padding(3.dp),
                    delayMillis = index * 55L,
                    turnMillis = 12_000 + (index % 5) * 3_000,
                    tilt = ((index % 3) - 1) * 9f,
                )
            }
        }
    }
    YrSticker(sticker)
    YrHeadline(headline, Modifier.fillMaxWidth().yrEntrance(1), maxLines = 1)
    YrPills(pills)
}

/** A chart on the outlined card over a pattern, then sticker, headline and pills (genres). */
@Composable
internal fun YrMetroChart(pattern: YrPattern, sticker: String, headline: String, pills: List<String>, chart: @Composable () -> Unit) {
    val palette = yrPoster()
    YrStage(pattern) { side ->
        Box(Modifier.width(side * 0.9f).yrCard(palette, RoundedCornerShape(28.dp)).padding(12.dp), contentAlignment = Alignment.Center) { chart() }
    }
    YrSticker(sticker)
    YrHeadline(headline, Modifier.fillMaxWidth().yrEntrance(1))
    YrPills(pills)
}

/** The #1 song, artist or album as Metrolist's leader chapter: turning artwork or record sleeve, rank badge. */
@Composable
internal fun YrMetroLeader(type: String, lead: RankedEntry, sticker: String, pills: List<String>, rest: List<RankedEntry> = emptyList()) {
    val headline = @Composable { YrHeadline(lead.name, Modifier.fillMaxWidth().yrEntrance(2)) }
    if (type == "artists") {
        YrSticker(sticker, tilt = 3f, delayMillis = 80)
        headline()
    }
    YrStage(
        when (type) {
            "tracks" -> YrPattern.GROOVES
            "artists" -> YrPattern.RINGS
            else -> YrPattern.STRIPES
        },
        bottomBleed = if (type == "tracks") 0.dp else 56.dp,
    ) { side ->
        when (type) {
            "tracks" -> YrShapedArtwork(type, lead.name, lead.artist, G.Cookie12Sided, Modifier.size(side * 0.46f), turnMillis = 9_000)
            "artists" -> YrShapedArtwork(type, lead.name, lead.artist, G.Cookie9Sided, Modifier.size(side * 0.66f), turnMillis = 24_000)
            else -> YrRecordSleeve(type, lead.name, lead.artist, side)
        }
        YrRankBadge("1", Modifier.size(side * 0.22f).align(Alignment.TopEnd))
    }
    if (type != "artists") {
        YrSticker(sticker)
        headline()
    }
    YrPills(pills)
    if (rest.isNotEmpty()) YrMetroRankings(type, rest, 2)
}

/** Ranks 2 to 5 under a leader, divided by thick lines (Metrolist's WrappedRankings). */
@Composable
internal fun YrMetroRankings(type: String, items: List<RankedEntry>, startRank: Int) {
    val palette = yrPoster()
    Column {
        items.forEachIndexed { index, item ->
            Row(
                Modifier.fillMaxWidth().yrEntrance(index + 5).padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("${startRank + index}", Modifier.width(32.dp), style = yrNumberStyle().copy(fontSize = 28.sp), color = palette.ink)
                Box(Modifier.size(52.dp).clip(if (type == "artists") androidx.compose.foundation.shape.CircleShape else RoundedCornerShape(10.dp))) {
                    YrArtImage(type, item.name, item.artist, Modifier.fillMaxSize())
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(item.name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, color = palette.ink)
                    Text(
                        if (type == "artists") tx("yrm_scrobbles", mapOf("n" to yrFmt(item.count))) else item.artist,
                        style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, color = palette.ink,
                    )
                }
            }
            if (index < items.lastIndex) androidx.compose.material3.HorizontalDivider(thickness = 2.dp, color = palette.ink.copy(alpha = 0.18f))
        }
    }
}

/** Spacer kept for slides that mix Metrolist parts with LastStats ones. */
@Composable
internal fun YrMetroGap(h: Dp = 4.dp) = Spacer(Modifier.height(h))
