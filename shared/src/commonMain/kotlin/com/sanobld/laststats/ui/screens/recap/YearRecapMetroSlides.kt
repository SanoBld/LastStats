/*
 * Slides of the year story laid out as Metrolist's Wrapped chapters (WrappedScreen.kt: WrappedCover, WrappedTime,
 * WrappedHours, WrappedStreak, WrappedBiggestDay, WrappedMix, WrappedListeningAge): a stage with an animated
 * pattern and the art, a tilted sticker, a huge headline and pills. Metrolist Project (C) 2026, GPL-3.0.
 * Adapted to LastStats data (scrobbles, months, calendar) and to the extra LastStats slides.
 */
@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.sanobld.laststats.ui.screens.recap

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.RoundedPolygon
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.model.RankedEntry
import com.sanobld.laststats.data.model.YearRecapData
import com.sanobld.laststats.ui.theme.m3Clickable
import com.sanobld.laststats.ui.theme.toShape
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
internal fun YrMetroSlide(maxWidth: Dp = 560.dp, content: @Composable ColumnScope.() -> Unit) {
    YrSlide(top = true, maxWidth = maxWidth) {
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
    YrHeadline(yrYearLabel(year), Modifier.fillMaxWidth().yrEntrance(1), maxFontSize = 168.sp, maxLines = 1)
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
    // Days with music out of the days of the year
    val ink = yrPoster().ink
    val fill = rememberYrReveal(yrMotion(), 500, Spring.StiffnessVeryLow, 0.9f)
    val days = (d.activeDays.toFloat() / d.daysInRange.coerceAtLeast(1)).coerceIn(0f, 1f)
    val stroke = Stroke(with(LocalDensity.current) { 8.dp.toPx() }, cap = StrokeCap.Round)
    LinearWavyProgressIndicator(
        progress = { days * fill.value.coerceIn(0f, 1f) },
        modifier = Modifier.fillMaxWidth().height(20.dp),
        color = ink,
        trackColor = ink.copy(alpha = 0.2f),
        stroke = stroke,
        trackStroke = stroke,
    )
    Text(ytx("yr_active", mapOf("n" to "${d.activeDays}", "t" to "${d.daysInRange}")), Modifier.yrEntrance(4), style = MaterialTheme.typography.bodyMedium, color = ink)
}

/** Twelve months as bars on an outlined card over waves; the busiest month as the headline. */
@Composable
internal fun YrMetroMonths(d: YearRecapData, monthLetters: List<String>, bestMonthName: String) {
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
    YrPills(listOf(tx("yrm_scrobbles", mapOf("n" to yrFmt(d.monthly.getOrElse(best) { 0 })))))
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
    // Over all years, the calendar is the year of the longest streak
    val shown = if (year == com.sanobld.laststats.domain.YEAR_ALL) run?.first?.year ?: 2000 else year
    YrStage(YrPattern.CHEVRONS) { side ->
        Canvas(Modifier.size(side * 0.86f).yrCard(palette, RoundedCornerShape(28.dp))) {
            val pad = size.width * 0.07f
            val monthWidth = (size.width - pad * 2) / 3
            val monthHeight = (size.height - pad * 2) / 4
            val cell = min(monthWidth / 8, monthHeight / 6)
            for (month in 1..12) {
                val start = LocalDate(shown, month, 1)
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
    YrHeadline(headline, Modifier.fillMaxWidth().yrEntrance(2), maxFontSize = 44.sp, minFontSize = 24.sp, maxLines = 6)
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

/**
 * The top five of the year as Metrolist's leader chapter: the #1 in a turning shape or a record sleeve with its rank
 * badge, its name as the headline, then the others under it. Touching one brings it on stage ([onPick]).
 */
@Composable
internal fun YrMetroLeaders(
    type: String,
    items: List<RankedEntry>,
    sticker: String,
    pills: (RankedEntry) -> List<String>,
    hint: String? = null,
    onPick: (RankedEntry) -> Unit = {},
) {
    var lead by rememberSaveable { mutableIntStateOf(0) }
    val index = lead.coerceIn(0, items.lastIndex)
    val item = items[index]
    val buzz = com.sanobld.laststats.core.rememberHaptics()
    val hapticsOn = LocalYrHaptics.current
    // Shared pictures and small screens keep room for the whole list
    val stageHeight = (LocalYrStage.current * 0.66f).coerceAtLeast(200.dp)
    val head = @Composable {
        // The artist chapter leads with its name; the others lead with their artwork
        if (type == "artists") {
            YrSticker(sticker, tilt = 3f, delayMillis = 80)
            key(index) { YrHeadline(item.name, Modifier.fillMaxWidth().yrEntrance(2)) }
        }
        CompositionLocalProvider(LocalYrStage provides stageHeight) {
            YrStage(
                when (type) {
                    "tracks" -> YrPattern.GROOVES
                    "artists" -> YrPattern.RINGS
                    else -> YrPattern.STRIPES
                },
                bottomBleed = if (type == "tracks") 0.dp else 56.dp,
            ) { side ->
                key(index) {
                    when (type) {
                        "tracks" -> YrShapedArtwork(type, item.name, item.artist, G.Cookie12Sided, Modifier.size(side * 0.46f), turnMillis = 9_000)
                        "artists" -> YrShapedArtwork(type, item.name, item.artist, G.Cookie9Sided, Modifier.size(side * 0.66f), turnMillis = 24_000)
                        else -> YrRecordSleeve(type, item.name, item.artist, side)
                    }
                    YrRankBadge("${index + 1}", Modifier.size(side * 0.22f).align(Alignment.TopEnd))
                }
            }
        }
        if (type != "artists") {
            YrSticker(sticker)
            key(index) { YrHeadline(item.name, Modifier.fillMaxWidth().yrEntrance(2)) }
        }
        key(index) { YrPills(pills(item)) }
    }
    val list = @Composable {
        YrMetroRankings(type, items, index) { picked ->
            if (hapticsOn) buzz(com.sanobld.laststats.core.M3Haptic.Medium)
            lead = picked
            onPick(items[picked])
        }
        if (hint != null && items.size > 1 && !LocalYrInstant.current) {
            Text(hint, Modifier.fillMaxWidth().yrEntrance(10), style = MaterialTheme.typography.bodyMedium, color = yrPoster().ink.copy(alpha = 0.72f))
        }
    }
    if (LocalYrWide.current && !LocalYrInstant.current && items.size > 1) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(48.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(20.dp)) { head() }
            // On its own card: the pattern of the stage runs behind it
            Column(
                Modifier.weight(1f).yrCard(yrPoster(), RoundedCornerShape(28.dp)).padding(horizontal = 24.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) { list() }
        }
    } else {
        head()
        list()
    }
}

/** Every rank but the one on stage, divided by thick lines (Metrolist's WrappedRankings). */
@Composable
private fun YrMetroRankings(type: String, items: List<RankedEntry>, onStage: Int, onPick: (Int) -> Unit) {
    val palette = yrPoster()
    val instant = LocalYrInstant.current
    val rows = items.indices.filter { it != onStage }
    Column {
        rows.forEachIndexed { place, index ->
            val item = items[index]
            // Each place keeps its row: only its content changes when another rank goes on stage
            Row(
                Modifier.fillMaxWidth().yrEntrance(place + 5)
                    .then(if (instant) Modifier else Modifier.m3Clickable(onClick = { onPick(index) }, shape = RoundedCornerShape(16.dp)))
                    .padding(vertical = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("${index + 1}", Modifier.width(28.dp), style = yrNumberStyle().copy(fontSize = 28.sp, lineHeight = 32.sp), color = palette.ink)
                val shape = remember(type, index) {
                    if (type == "artists") YrMixShapes[index % YrMixShapes.size].toShape() else RoundedCornerShape(10.dp)
                }
                Box(Modifier.size(52.dp).clip(shape)) {
                    key(index) { YrArtImage(type, item.name, item.artist, Modifier.fillMaxSize()) }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(item.name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), maxLines = 1, overflow = TextOverflow.Ellipsis, color = palette.ink)
                    val plays = tx("yr_plays", mapOf("n" to yrFmt(item.count)))
                    Text(
                        if (item.artist.isEmpty()) plays else "${item.artist} · $plays",
                        style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, color = palette.ink,
                    )
                }
            }
            if (place < rows.lastIndex) HorizontalDivider(thickness = 2.dp, color = palette.ink.copy(alpha = 0.18f))
        }
    }
}

/** One song or artist told as a poster: its art in a turning shape on a pattern, sticker, headline, then [body]. */
@Composable
internal fun YrMetroItem(
    type: String,
    name: String,
    artist: String,
    pattern: YrPattern,
    shape: RoundedPolygon,
    sticker: String,
    /** False when the sticker already says the name. */
    named: Boolean = true,
    /** Share of the stage kept for the art, less when the slide has much to say. */
    stage: Float = 1f,
    body: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalYrStage provides (LocalYrStage.current * stage).coerceAtLeast(190.dp)) {
        YrStage(pattern, bottomBleed = if (pattern == YrPattern.GROOVES) 0.dp else 56.dp) { side ->
            YrShapedArtwork(type, name, artist, shape, Modifier.size(side * if (pattern == YrPattern.GROOVES) 0.46f else 0.62f), turnMillis = 20_000)
        }
    }
    YrSticker(sticker)
    if (named) Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        YrHeadline(name, Modifier.fillMaxWidth().yrEntrance(1), maxFontSize = 72.sp)
        if (artist.isNotEmpty()) {
            Text(artist, Modifier.yrEntrance(2), style = yrLabelStyle(), color = yrPoster().ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
    body()
}

/** The day with the most plays as a tear-off calendar page that lands with a tilt (Metrolist's biggest day chapter). */
@Composable
internal fun YrMetroDay(dayNumber: Int, month: String, sticker: String, headline: String, pills: List<String>) {
    val palette = yrPoster()
    val drop = rememberYrReveal(yrMotion(), 80, Spring.StiffnessLow, 0.45f)
    YrStage(YrPattern.RAYS) { side ->
        val page = side * 0.58f
        Column(
            Modifier.size(page).graphicsLayer {
                rotationZ = -6f * drop.value
                scaleX = 0.6f + 0.4f * drop.value
                scaleY = scaleX
                alpha = (drop.value * 3f).coerceIn(0f, 1f)
            }.yrCard(palette, RoundedCornerShape(page * 0.14f)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(month, style = yrLabelStyle(), color = palette.ink, maxLines = 1)
            Text(
                "$dayNumber", color = palette.ink, maxLines = 1,
                style = yrNumberStyle().copy(fontWeight = FontWeight.Black, fontSize = with(LocalDensity.current) { (page * 0.48f).toSp() }, lineHeight = 1.0.em),
            )
        }
    }
    YrSticker(sticker)
    YrHeadline(headline, Modifier.fillMaxWidth().yrEntrance(1))
    YrPills(pills)
}

/** The last chapter: your #1 artist, song and album side by side, the total, and the share button (Metrolist's summary). */
@Composable
internal fun YrMetroSummary(d: YearRecapData, year: Int, hoursText: String, sharing: Boolean, onShare: () -> Unit) {
    val palette = yrPoster()
    val trio = listOfNotNull(
        d.artists.firstOrNull()?.let { Triple("artists", it, G.Cookie9Sided) },
        d.tracks.firstOrNull()?.let { Triple("tracks", it, G.Sunny) },
        d.albums.firstOrNull()?.let { Triple("albums", it, G.Cookie4Sided) },
    )
    YrStage(YrPattern.WAVES, bottomBleed = 0.dp) { side ->
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val art = minOf((maxWidth - 24.dp) / 3, side * 0.62f)
            Row(Modifier.align(Alignment.Center), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                trio.forEachIndexed { index, (type, item, shape) ->
                    YrShapedArtwork(type, item.name, item.artist, shape, Modifier.size(art), delayMillis = index * 90L, turnMillis = 20_000 + index * 4_000, tilt = (index - 1) * 8f)
                }
            }
        }
    }
    YrSticker(ytx("yr_intro_h"))
    YrHeadline(yrYearLabel(year), Modifier.fillMaxWidth().yrEntrance(1), maxFontSize = 72.sp, maxLines = 1)
    Column {
        YrFigure(d.total.toLong(), { yrFmt(it.toInt()) }, maxFontSize = 72.sp)
        Text(tx("yr_scrobbles"), style = yrLabelStyle(), color = palette.ink, maxLines = 1)
    }
    YrPills(listOf(hoursText) + trio.map { it.second.name })
    com.sanobld.laststats.ui.components.M3PressRow(Modifier.fillMaxWidth().yrEntrance(4)) {
        Button(
            onClick = onShare,
            enabled = !sharing,
            modifier = Modifier.weight(1f).heightIn(min = 64.dp),
            shapes = ButtonDefaults.shapes(),
            colors = ButtonDefaults.buttonColors(containerColor = palette.ink, contentColor = palette.background),
        ) {
            Icon(Icons.Rounded.IosShare, null)
            Spacer(Modifier.width(10.dp))
            Text(L.commonShare, style = yrLabelStyle(), maxLines = 1)
        }
    }
    // The look of the story comes from Metrolist
    Row(
        Modifier.fillMaxWidth().yrEntrance(6).m3Clickable(
            onClick = { com.sanobld.laststats.ui.components.M3Overlay.openUrl("https://github.com/MetrolistGroup/Metrolist") },
            shape = RoundedCornerShape(20.dp),
        ).padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Favorite, null, tint = palette.fill, modifier = Modifier.size(26.dp))
        Text("Metrolist", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), color = palette.ink, maxLines = 1)
        com.sanobld.laststats.ui.components.BrandIcon("metrolist", Icons.Rounded.LibraryMusic, size = 26.dp, color = palette.fill)
    }
}

/** Twelve lines, a month and the artist played most in it, on an outlined card. */
@Composable
internal fun YrMetroMonthArtists(artists: List<com.sanobld.laststats.data.model.RankedEntry?>, monthNames: List<String>) {
    val palette = yrPoster()
    YrSticker(ytx("yr_month_artists_h"))
    Column(
        Modifier.fillMaxWidth().yrCard(palette, RoundedCornerShape(28.dp)).padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        artists.forEachIndexed { i, a ->
            if (a == null) return@forEachIndexed
            Row(Modifier.fillMaxWidth().yrEntrance(1 + i / 3), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    monthNames.getOrElse(i) { "" }.replaceFirstChar { it.uppercase() }, Modifier.width(96.dp),
                    style = MaterialTheme.typography.labelLarge, color = palette.ink.copy(alpha = 0.75f), maxLines = 1,
                )
                Text(
                    a.name, Modifier.weight(1f).padding(horizontal = 8.dp), style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold, color = palette.ink, maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
                Text(yrFmt(a.count), style = MaterialTheme.typography.labelLarge, color = palette.ink, maxLines = 1)
            }
        }
    }
}

/** The year against the one before: the change in a disc, then what it means. */
@Composable
internal fun YrMetroVersus(d: YearRecapData, year: Int) {
    val percent = kotlin.math.round((d.total - d.prevTotal) * 100.0 / d.prevTotal).toInt()
    val before = "${year - 1}"
    YrStage(YrPattern.RINGS, bottomBleed = 24.dp) { side ->
        // Its own text size: a signed percentage is wider than the counts the other discs hold
        val disc = side * 0.6f
        val text = if (percent > 0) "+$percent %" else "$percent %"
        Box(Modifier.yrEntrance(1).size(disc).background(yrPoster().sticker, androidx.compose.foundation.shape.CircleShape), contentAlignment = Alignment.Center) {
            Text(
                text, color = yrPoster().onSticker, maxLines = 1, softWrap = false,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontWeight = FontWeight.Black, fontSize = (disc.value * 1.15f / text.length.coerceAtLeast(5)).sp,
                ),
            )
        }
    }
    YrSticker(tx("yr_vs_h", mapOf("year" to before)), tilt = -2.5f, delayMillis = 80)
    val line = when {
        percent >= 5 -> "yr_vs_more"
        percent <= -5 -> "yr_vs_less"
        else -> "yr_vs_same"
    }
    YrHeadline(ytx(line), Modifier.fillMaxWidth().yrEntrance(2), maxFontSize = 40.sp, minFontSize = 22.sp, maxLines = 4)
    YrPills(
        listOf(
            "$year · " + tx("yrm_scrobbles", mapOf("n" to yrFmt(d.total))),
            "$before · " + tx("yrm_scrobbles", mapOf("n" to yrFmt(d.prevTotal))),
            tx("yr_vs_artists", mapOf("n" to yrFmt(d.uniqueArtists), "m" to yrFmt(d.prevArtists))),
        ),
    )
}
