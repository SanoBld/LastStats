package com.sanobld.laststats.ui.screens.charts

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.fmtCompact
import com.sanobld.laststats.core.fmtPercent
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.DataCache
import com.sanobld.laststats.data.local.ScrobblesStore
import com.sanobld.laststats.data.model.Scrobble
import com.sanobld.laststats.data.remote.LastFmService
import com.sanobld.laststats.domain.ArtistIndex
import com.sanobld.laststats.domain.Discovery
import com.sanobld.laststats.domain.GenreEvolution
import com.sanobld.laststats.domain.InsightsEngine
import com.sanobld.laststats.domain.Loyalty
import com.sanobld.laststats.ui.theme.isDarkColor
import com.sanobld.laststats.ui.theme.m3Clickable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

/** The personal insights of one period of the charts. [year] null is all time. */
internal class ChartInsights(
    val year: Int?,
    val grid: IntArray,
    val discovery: Discovery,
    val loyalty: Loyalty,
)

/**
 * Builds the insights from the local history. The artist index is built once per change of the history
 * ([ScrobblesStore.revision]) and shared by the charts and "you against you".
 */
internal object InsightsLoader {
    private val lock = Mutex()
    private var builtFor = -1L
    private var index: ArtistIndex? = null

    suspend fun index(): ArtistIndex = lock.withLock {
        val rev = ScrobblesStore.revision.value
        index?.takeIf { builtFor == rev }?.let { return@withLock it }
        val byYear = LinkedHashMap<Int, List<Scrobble>>()
        for (y in ScrobblesStore.getCachedYears()) byYear[y] = ScrobblesStore.getRecords(y).orEmpty()
        val built = withContext(Dispatchers.Default) { InsightsEngine.buildIndex(byYear) }
        index = built
        builtFor = rev
        built
    }

    /** Null when the device has no history yet. [year] 0 is all time. */
    suspend fun load(year: Int): ChartInsights? {
        val idx = index()
        if (idx.total == 0) return null
        val y = if (year == 0) null else year
        val lists = if (y == null) ScrobblesStore.getCachedYears().map { ScrobblesStore.getRecords(it).orEmpty() }
        else listOf(ScrobblesStore.getRecords(y).orEmpty())
        return withContext(Dispatchers.Default) {
            val tz = TimeZone.currentSystemDefault()
            ChartInsights(
                year = y,
                grid = InsightsEngine.hourWeekGrid(lists.asSequence().flatten().asIterable(), tz),
                discovery = InsightsEngine.discovery(idx, y, tz),
                loyalty = InsightsEngine.loyalty(idx, y),
            )
        }
    }

    /**
     * Genres year by year, from the tags of the top artists of each year (last 10 years at most).
     * Null with less than two years. Tags are asked to Last.fm once per artist and kept 7 days.
     */
    suspend fun genres(service: LastFmService): GenreEvolution? {
        val idx = index()
        val years = idx.years.takeLast(10)
        if (years.size < 2) return null
        val tops = years.associateWith { idx.top(it, 12) }
        val names = tops.values.flatten().map { it.first.name }.distinctBy { it.lowercase() }
        val tags = GenreTags.get(names, service)
        val input = tops.mapValues { (_, top) -> top.map { (a, plays) -> plays.toLong() to (tags[a.name.lowercase()] ?: emptyList()) } }
        val evo = withContext(Dispatchers.Default) { InsightsEngine.genreEvolution(input) }
        return evo.takeIf { it.years.size >= 2 && it.tags.isNotEmpty() }
    }
}

/** Top tags of artists, kept on the device in one cache entry (see the "genre_tags" lifetime in DataCache). */
private object GenreTags {
    private const val KEY = "genre_tags_v1"
    private val lock = Mutex()

    suspend fun get(names: List<String>, service: LastFmService): Map<String, List<String>> = lock.withLock {
        val known = HashMap<String, List<String>>()
        (DataCache.get(KEY) as? JsonObject)?.forEach { (k, v) ->
            known[k] = (v as? JsonArray)?.mapNotNull { it.jsonPrimitive.contentOrNull } ?: emptyList()
        }
        val missing = names.filter { !known.containsKey(it.lowercase()) }
        if (missing.isNotEmpty()) {
            val gate = Semaphore(4)
            val fetched = coroutineScope {
                missing.map { n ->
                    async { gate.withPermit { n to runCatching { service.getArtistTopTags(n).map { it.name } }.getOrDefault(emptyList()) } }
                }.awaitAll()
            }
            // An empty answer (no network) is not kept, so it is asked again next time
            var changed = false
            for ((n, t) in fetched) if (t.isNotEmpty()) {
                known[n.lowercase()] = t.take(8)
                changed = true
            }
            if (changed) {
                DataCache.set(KEY, buildJsonObject { for ((k, v) in known) put(k, JsonArray(v.map { JsonPrimitive(it) })) })
            }
        }
        known
    }
}

// ── Hour × weekday ──────────────────────────────────────────────────────────

/**
 * Plays by weekday and hour: one rounded cell per hour, the deeper the colour the more you listen then.
 * Tap a cell to read it. [share] is the picture for the share sheet: no tap, the busiest hour is shown.
 */
@Composable
internal fun HourWeekHeatmap(grid: IntArray, share: Boolean = false) {
    val s = MaterialTheme.colorScheme
    val days = L.weekdaysShort
    val max = grid.maxOrNull() ?: 0
    if (max == 0) return
    val peak = grid.indices.maxByOrNull { grid[it] } ?: 0
    var sel by remember { mutableStateOf<Int?>(null) }
    val p = rememberReveal(900)
    val cur = sel ?: peak
    Column(Modifier.fillMaxWidth().chartCard(s, s.primaryContainer).padding(16.dp)) {
        val labelW = 34.dp
        Row(Modifier.fillMaxWidth()) {
            Spacer(Modifier.width(labelW))
            for (h in listOf(0, 6, 12, 18)) {
                Text("${h}h", Modifier.weight(1f), fontSize = 10.sp, color = s.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(6.dp))
        for (d in 0 until 7) {
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    days.getOrElse(d) { "" }, Modifier.width(labelW), style = MaterialTheme.typography.labelSmall,
                    color = if (cur / 24 == d) s.primary else s.onSurfaceVariant, fontWeight = FontWeight.Bold, maxLines = 1,
                )
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    for (h in 0 until 24) {
                        val i = d * 24 + h
                        val v = grid[i]
                        val a = v.toFloat() / max
                        val target = when {
                            i == cur && (sel != null || share) -> s.tertiary
                            v == 0 -> s.surfaceContainerHighest
                            else -> s.primary.copy(alpha = (0.14f + 0.86f * a) * p)
                        }
                        val bg by animateColorAsState(target, tween(200), label = "cell")
                        val cell = Modifier.weight(1f).aspectRatio(0.8f).clip(RoundedCornerShape(5.dp)).background(bg)
                        Box(if (share) cell else cell.m3Clickable(onClick = { sel = if (sel == i) null else i }, shape = RoundedCornerShape(5.dp), bounce = false))
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        // Scale, from quiet to busy
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            Text(tx("ins_heat_less"), fontSize = 10.sp, color = s.onSurfaceVariant)
            Spacer(Modifier.width(6.dp))
            for (k in 0 until 5) {
                Box(Modifier.padding(horizontal = 1.5.dp).size(12.dp).clip(RoundedCornerShape(3.dp)).background(if (k == 0) s.surfaceContainerHighest else s.primary.copy(alpha = 0.14f + 0.86f * k / 4f)))
            }
            Spacer(Modifier.width(6.dp))
            Text(tx("ins_heat_more"), fontSize = 10.sp, color = s.onSurfaceVariant)
        }
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            InfoPill(
                tx("ins_heat_cell", mapOf("d" to days.getOrElse(cur / 24) { "" }, "h" to "${cur % 24}", "n" to fmtCompact(grid[cur]))),
                icon = true,
            )
        }
    }
}

// ── Discovery ───────────────────────────────────────────────────────────────

/** One figure of a chart, in a rounded tile with a round coloured icon (as the parts of the day). */
@Composable
private fun FigureTile(icon: ImageVector, label: String, value: String, caption: String?, color: Color, strong: Boolean, modifier: Modifier) {
    val s = MaterialTheme.colorScheme
    Column(
        modifier.clip(RoundedCornerShape(24.dp)).background(if (strong) s.primaryContainer else s.surfaceContainerHighest).padding(12.dp),
    ) {
        Box(Modifier.size(32.dp).background(color, CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(17.dp), tint = onColor(color))
        }
        Spacer(Modifier.height(8.dp))
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, color = if (strong) s.onPrimaryContainer else s.onSurface, maxLines = 1)
        Text(
            label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis,
            color = if (strong) s.onPrimaryContainer else s.onSurfaceVariant,
        )
        if (caption != null) Text(caption, fontSize = 10.sp, color = (if (strong) s.onPrimaryContainer else s.onSurfaceVariant).copy(alpha = 0.75f), maxLines = 1)
    }
}

/**
 * Artists heard for the first time, month by month (or year by year for all time), with three figures on top.
 * Tap a bar to read it. [share] is the picture for the share sheet.
 */
@Composable
internal fun DiscoveryCard(d: Discovery, l: Loyalty, share: Boolean = false) {
    val s = MaterialTheme.colorScheme
    val pal = themePalette(s, isDarkColor(s.surface))
    val p = rememberReveal(900)
    Column(Modifier.fillMaxWidth().chartCard(s, s.secondaryContainer).padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FigureTile(Icons.Rounded.Explore, tx("ins_new_artists"), fmtCompact(d.total), null, pal[0], true, Modifier.weight(1f))
            FigureTile(Icons.Rounded.Groups, tx("ins_artists"), fmtCompact(l.artists), null, pal.getOrElse(2) { s.secondary }, false, Modifier.weight(1f))
            FigureTile(Icons.Rounded.Star, tx("ins_top10"), "${fmtPercent(l.top10Share * 100)} %", tx("ins_of_plays"), pal.getOrElse(4) { s.tertiary }, false, Modifier.weight(1f))
        }
        val buckets = d.buckets
        if (buckets.isNotEmpty() && buckets.any { it.second > 0 }) {
            val months = buckets.size == 12 && buckets.first().first == 1
            fun name(k: Int) = if (months) L.months.getOrElse(k) { "" } else "$k"
            fun short(k: Int) = if (months) L.months.getOrElse(k) { "" }.take(3) else if (buckets.size > 6) "'${(k % 100).toString().padStart(2, '0')}" else "$k"
            var sel by remember(buckets) { mutableStateOf<Int?>(null) }
            val best = buckets.indices.maxByOrNull { buckets[it].second } ?: 0
            val cur = sel ?: best
            val maxV = buckets.maxOf { it.second }.coerceAtLeast(1)
            Spacer(Modifier.height(18.dp))
            Text(tx(if (months) "ins_new_by_month" else "ins_new_by_year"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth().height(140.dp), verticalAlignment = Alignment.Bottom) {
                for ((i, kv) in buckets.withIndex()) {
                    val (k, v) = kv
                    val ratio = v.toFloat() / maxV
                    val isCur = i == cur
                    val col = Modifier.weight(1f)
                    Column(
                        if (share) col else col.m3Clickable(onClick = { sel = if (sel == i) null else i }, bounce = false),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom,
                    ) {
                        if (isCur && v > 0) Text(fmtCompact(v), fontSize = 10.sp, color = s.tertiary, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                        Spacer(Modifier.height(4.dp))
                        val colors = if (isCur) listOf(s.tertiary, s.tertiary.copy(alpha = 0.6f))
                        else listOf(s.primary.copy(alpha = 0.4f + 0.6f * ratio), s.primaryContainer)
                        Box(
                            Modifier.padding(horizontal = 2.dp).fillMaxWidth().height((6f + 100f * ratio * p).dp)
                                .clip(RoundedCornerShape(20.dp)).background(Brush.verticalGradient(colors)),
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            short(k), fontSize = 9.sp, maxLines = 1, textAlign = TextAlign.Center,
                            color = if (isCur) s.tertiary else s.onSurfaceVariant, fontWeight = if (isCur) FontWeight.ExtraBold else FontWeight.SemiBold,
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                InfoPill(tx("ins_disc_cell", mapOf("k" to name(buckets[cur].first), "n" to fmtCompact(buckets[cur].second))))
            }
        }
        if (l.topArtist != null && l.plays > 0) {
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(s.tertiaryContainer).padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Star, null, Modifier.size(18.dp), tint = s.onTertiaryContainer)
                Spacer(Modifier.width(10.dp))
                Text(
                    tx("ins_top_artist_share", mapOf("a" to l.topArtist, "p" to fmtPercent(l.topArtistShare * 100))),
                    style = MaterialTheme.typography.bodySmall, color = s.onTertiaryContainer, fontWeight = FontWeight.SemiBold,
                )
            }
        }
        if (d.firstYear) {
            Spacer(Modifier.height(10.dp))
            Text(tx("ins_first_year_note"), style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant)
        }
    }
}

// ── Genres over time ────────────────────────────────────────────────────────

/**
 * One rounded bar per year, split between the main genres of the history. Tap a genre to follow it from year
 * to year. [share] is the picture for the share sheet.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun GenreYearsChart(evo: GenreEvolution, share: Boolean = false) {
    val s = MaterialTheme.colorScheme
    val pal = themePalette(s, isDarkColor(s.surface))
    val colors = evo.tags.indices.map { pal.getOrElse(it) { s.outline } }
    var sel by remember(evo) { mutableStateOf<Int?>(null) }
    val p = rememberReveal(900)
    Column(Modifier.fillMaxWidth().chartCard(s, s.tertiaryContainer).padding(16.dp)) {
        // Legend: also the way to pick a genre
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for ((i, tag) in evo.tags.withIndex()) {
                val on = sel == i
                val chip = Modifier.clip(RoundedCornerShape(20.dp)).background(if (on) s.primaryContainer else s.surfaceContainerHighest)
                Row(
                    (if (share) chip else chip.m3Clickable(onClick = { sel = if (on) null else i }, shape = RoundedCornerShape(20.dp)))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(10.dp).background(colors[i], CircleShape))
                    Spacer(Modifier.width(6.dp))
                    Text(tag, style = MaterialTheme.typography.labelMedium, fontWeight = if (on) FontWeight.ExtraBold else FontWeight.SemiBold, color = if (on) s.onPrimaryContainer else s.onSurface, maxLines = 1)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        for ((yi, year) in evo.years.withIndex()) {
            val row = evo.shares[yi]
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("$year", Modifier.width(42.dp), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = s.onSurfaceVariant)
                Box(Modifier.weight(1f).height(26.dp).clip(RoundedCornerShape(14.dp)).background(s.surfaceContainerHighest)) {
                    Row(Modifier.fillMaxWidth(p.coerceAtLeast(0.01f)).height(26.dp)) {
                        for ((i, v) in row.withIndex()) {
                            if (v <= 0.0) continue
                            val dim = sel != null && sel != i
                            Box(
                                Modifier.weight(v.toFloat().coerceAtLeast(0.001f)).height(26.dp).padding(end = 2.dp)
                                    .background(if (dim) colors[i].copy(alpha = 0.22f) else colors[i]),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (v >= 0.14 && !dim) Text("${(v * 100).toInt()}%", fontSize = 10.sp, fontWeight = FontWeight.Black, color = onColor(colors[i]), maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        val first = evo.years.first()
        val last = evo.years.last()
        val pick = sel
        val text = if (pick != null) {
            tx(
                "ins_genre_trend",
                mapOf(
                    "g" to evo.tags[pick], "y1" to "$first", "y2" to "$last",
                    "a" to "${(evo.shares.first()[pick] * 100).toInt()}", "b" to "${(evo.shares.last()[pick] * 100).toInt()}",
                ),
            )
        } else {
            val lastRow = evo.shares.last()
            val top = lastRow.indices.maxByOrNull { lastRow[it] } ?: 0
            tx("ins_genre_latest", mapOf("y" to "$last", "g" to evo.tags[top], "p" to "${(lastRow[top] * 100).toInt()}"))
        }
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { InfoPill(text) }
        Spacer(Modifier.height(8.dp))
        Text(tx("ins_genres_src"), style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}
