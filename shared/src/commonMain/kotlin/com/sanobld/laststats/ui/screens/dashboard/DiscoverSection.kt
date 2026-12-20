package com.sanobld.laststats.ui.screens.dashboard

import com.sanobld.laststats.ui.theme.m3Clickable
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.M3Haptic
import com.sanobld.laststats.core.fmtCompact
import com.sanobld.laststats.core.rememberHaptics
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.model.TasteRec
import com.sanobld.laststats.data.remote.ImageService
import com.sanobld.laststats.data.remote.LastFmService
import com.sanobld.laststats.data.remote.ListenBrainzService
import com.sanobld.laststats.domain.DiscoverRanking
import com.sanobld.laststats.domain.GlobalTrends
import com.sanobld.laststats.domain.TrendRow
import com.sanobld.laststats.domain.TasteEngine
import com.sanobld.laststats.ui.components.CarouselCaption
import com.sanobld.laststats.ui.components.CarouselCover
import com.sanobld.laststats.ui.components.M3BrowseCarousel
import com.sanobld.laststats.ui.components.M3Chip
import com.sanobld.laststats.ui.components.M3LoadingIndicator
import com.sanobld.laststats.ui.components.M3NetImage
import com.sanobld.laststats.ui.components.M3ShapedBox
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

private const val FETCH_LIMIT = 24
private const val CACHE_MINUTES = 30
private const val CACHE_MAX = 60

/** One card of a discover row. */
data class DiscoverItem(
    val name: String,
    val sub: String,
    val imageUrl: String,
    /** "tracks", "albums" or "artists". */
    val type: String,
    val artist: String = "",
    val playCount: Long = 0,
)

/** Icon of a source shown alone in its own row. */
private fun soloIcon(s: String): ImageVector = when (s) {
    "foryou" -> Icons.Rounded.AutoAwesome
    "onthisday" -> Icons.Rounded.History
    "fresh" -> Icons.Rounded.CalendarMonth
    "genre" -> Icons.Rounded.Category
    "deeper" -> Icons.Rounded.TravelExplore
    "forgotten" -> Icons.Rounded.Replay
    "albums" -> Icons.Rounded.Album
    "country" -> Icons.Rounded.Flag
    else -> Icons.Rounded.Public
}

/** Chip text of a source id. */
fun discoverSourceLabel(s: String): String {
    if (s.startsWith("g") && s.contains('_')) {
        val kind = when (s.substring(0, 2)) {
            "gt" -> L.discoverTracks
            "ga" -> L.discoverArtists
            else -> L.discoverSrcAlbums
        }
        val range = when (s.substring(3)) {
            "week" -> L.discoverWeek
            "month" -> L.discoverMonth
            else -> L.discoverYear
        }
        return "$kind · $range"
    }
    return when (s) {
        "foryou" -> L.discoverSrcForyou
        "onthisday" -> L.discoverSrcOnthisday
        "fresh" -> L.discoverSrcFresh
        "genre" -> L.discoverSrcGenre
        "deeper" -> L.discoverSrcDeeper
        "forgotten" -> L.discoverSrcForgotten
        "albums" -> L.discoverSrcAlbums
        else -> L.discoverSrcCountry
    }
}

/**
 * Reads the saved sources. On the first run after the upgrade, the new personal sources are turned on
 * once, as the Flutter app did.
 */
fun loadDiscoverSources(): List<String> {
    val settings = AppContainer.instance.settings
    val saved = settings.get(Prefs.discoverSources)
    var list = if (saved.isEmpty() && !settings.get(Prefs.discoverV2)) DiscoverRanking.defaults else DiscoverRanking.migrate(saved)
    if (!settings.get(Prefs.discoverV2)) {
        list = list + DiscoverRanking.personal.filter { it !in list }
        settings.put(Prefs.discoverSources, list)
        settings.put(Prefs.discoverV2, true)
    }
    return list
}

private object DiscoverCache {
    private val map = LinkedHashMap<String, Pair<Long, List<DiscoverItem>>>()
    val empty = HashSet<String>()

    fun get(key: String): List<DiscoverItem>? {
        val hit = map[key] ?: return null
        val ageMin = (Clock.System.now().toEpochMilliseconds() - hit.first) / 60_000L
        return if (ageMin < CACHE_MINUTES) hit.second else null
    }

    fun put(key: String, source: String, items: List<DiscoverItem>) {
        if (items.isNotEmpty()) {
            if (map.size >= CACHE_MAX) map.remove(map.keys.first())
            map[key] = Clock.System.now().toEpochMilliseconds() to items
            empty.remove(source)
        } else {
            empty.add(source)
        }
    }
}

private fun dedupe(items: List<DiscoverItem>): List<DiscoverItem> {
    val seen = HashSet<String>()
    return items.filter { seen.add(it.name.lowercase().trim() + "|" + it.sub.lowercase().trim()) }
}

private fun fromRec(r: TasteRec): DiscoverItem {
    val sub = when {
        r.type == "artists" -> if (r.reasons.isEmpty()) "" else L.discoverLike(r.reasons.joinToString(", "))
        r.tag.isNotEmpty() -> "${r.artist} · ${r.tag}"
        else -> r.artist
    }
    return DiscoverItem(r.name, sub, r.image.real, r.type, r.artist, r.playCount.toLong())
}

/** Keeps the first entry of each artist, so one artist cannot fill a whole list. */
private fun onePerArtist(list: List<DiscoverItem>): List<DiscoverItem> {
    val seen = HashSet<String>()
    return list.filter { seen.add(it.artist.lowercase().ifEmpty { it.name.lowercase() }) }
}

/**
 * Remembers what the "for you" rows showed lately and puts it behind what they did not show yet,
 * so each visit brings something new instead of the same first cards.
 */
private object DiscoverShown {
    private const val MAX = 240
    private const val RECORD = 12

    private fun id(source: String, i: DiscoverItem) = source + "|" + i.name.lowercase().trim() + "|" + i.artist.lowercase().trim()

    fun rotate(source: String, items: List<DiscoverItem>): List<DiscoverItem> {
        if (items.size < 6) return items
        val settings = AppContainer.instance.settings
        val shown = settings.get(Prefs.discoverShown).split('\n').filter { it.isNotEmpty() }
        val seen = shown.toHashSet()
        val fresh = items.filter { id(source, it) !in seen }
        val old = items.filter { id(source, it) in seen }
        // Not enough new picks: keep the old ones that were shown the longest ago first
        val order = shown.withIndex().associate { it.value to it.index }
        val out = (fresh + old.sortedBy { order[id(source, it)] ?: 0 }).take(FETCH_LIMIT)
        val added = out.take(RECORD).map { id(source, it) }
        val next = (shown.filter { it !in added } + added).takeLast(MAX)
        settings.put(Prefs.discoverShown, next.joinToString("\n"))
        return out
    }
}

/**
 * World charts, fused from several sources so that no single one (and no fan group) fills the list:
 *  - the Last.fm charts (world and country), only when Last.fm is really reached;
 *  - Deezer's "Top Worldwide" and Apple Music's chart of the profile's country: public, no key, updated daily;
 *  - the ListenBrainz sitewide stats, the only ones with a month and a year range, but led by a few heavy
 *    listeners: one voice among the others, and rows no other chart knows are held back.
 */
private suspend fun globalTrends(service: LastFmService, entity: String, type: String, range: String, country: String): List<DiscoverItem> {
    val hasCountry = country.isNotEmpty() && country != "None"
    val week = range == "week"
    val lastfm = service.lastfmChartsReal()
    suspend fun <T> safe(block: suspend () -> List<T>): List<T> = try {
        withTimeout(12_000) { block() }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Throwable) {
        emptyList()
    }
    val rows = kotlinx.coroutines.coroutineScope {
        val c = async {
            safe {
                if (!lastfm) emptyList() else when (type) {
                    "tracks" -> service.getChartTopTracks(60).map { TrendRow(it.name, it.artist, it.image.real, it.playCount.toLong()) }
                    "artists" -> service.getChartTopArtists(60).map { TrendRow(it.name, "", it.image.real, it.playCount.toLong()) }
                    else -> emptyList()
                }
            }
        }
        val g = async {
            safe {
                if (!lastfm || !hasCountry) emptyList() else when (type) {
                    "tracks" -> service.getGeoTopTracks(country, 60).map { TrendRow(it.name, it.artist, it.image.real, it.playCount.toLong()) }
                    "artists" -> service.getGeoTopArtists(country, 60).map { TrendRow(it.name, "", it.image.real, it.playCount.toLong()) }
                    else -> emptyList()
                }
            }
        }
        val dz = async { safe { com.sanobld.laststats.data.remote.PublicCharts.deezerWorld(type) } }
        val ap = async { safe { if (hasCountry) com.sanobld.laststats.data.remote.PublicCharts.appleCountry(country, type) else emptyList() } }
        val l = async {
            safe { ListenBrainzService.sitewide(entity, range, 100).map { TrendRow(it.name, it.artist, it.imageUrl, it.listens) } }
        }
        listOf(c.await(), g.await(), dz.await(), ap.await(), l.await())
    }
    val (chart, geo, deezer, apple, lb) = rows
    // The daily charts (Last.fm, Deezer, Apple) speak for the week; ListenBrainz carries more weight on a month or a year
    val fused = GlobalTrends.fuse(
        listOf(
            GlobalTrends.Source(chart, if (week) 1.0 else 0.8, lastfm = true),
            GlobalTrends.Source(geo, if (week) 0.8 else 0.7, lastfm = true),
            GlobalTrends.Source(deezer, if (week) 0.9 else 0.7, lastfm = true),
            GlobalTrends.Source(apple, if (week) 0.8 else 0.6, lastfm = true),
            GlobalTrends.Source(lb, if (week) 0.5 else 1.0, lastfm = false),
        ),
        FETCH_LIMIT,
        perArtist = 1,
    )
    return fused.map { DiscoverItem(it.name, if (type == "artists") "" else it.artist, it.image, type, it.artist.ifEmpty { it.name }, it.count) }
}

private suspend fun fetchSource(service: LastFmService, source: String, country: String): List<DiscoverItem> {
    if (source.startsWith("g") && source.contains('_')) {
        val (entity, type) = when (source.substring(0, 2)) {
            "gt" -> "tracks" to "tracks"
            "ga" -> "artists" to "artists"
            else -> "albums" to "albums"
        }
        return globalTrends(service, entity, type, source.substring(3), country)
    }
    val engine = TasteEngine(service)
    return when (source) {
        "foryou" -> DiscoverShown.rotate(source, engine.forYou(FETCH_LIMIT * 2).map(::fromRec))
        "fresh" -> DiscoverShown.rotate(source, engine.fresh(FETCH_LIMIT * 2).map(::fromRec))
        "genre" -> DiscoverShown.rotate(source, engine.genre(FETCH_LIMIT * 2).map(::fromRec))
        "deeper" -> DiscoverShown.rotate(source, engine.deeperCuts(FETCH_LIMIT * 2).map(::fromRec))
        "forgotten" -> engine.forgotten(FETCH_LIMIT).map(::fromRec)
        "onthisday" -> engine.onThisDay(FETCH_LIMIT).map(::fromRec)
        "albums" -> engine.albums(FETCH_LIMIT).map(::fromRec)
        // The chart of the country: Last.fm when it is really reached, else Apple Music's (public, no key)
        else -> if (service.lastfmChartsReal()) {
            service.getGeoTopTracks(country, FETCH_LIMIT).map {
                DiscoverItem(it.name, it.artist, it.image.real, "tracks", it.artist, it.playCount.toLong())
            }
        } else {
            com.sanobld.laststats.data.remote.PublicCharts.appleCountry(country, "tracks").take(FETCH_LIMIT).map {
                DiscoverItem(it.name, it.artist, it.image, "tracks", it.artist, it.count)
            }
        }
    }
}

private val json = Json { ignoreUnknownKeys = true }
private val tapsSerializer = MapSerializer(String.serializer(), ListSerializer(Double.serializer()))

private fun readTaps(): Map<String, DiscoverRanking.Tap> = try {
    json.decodeFromString(tapsSerializer, AppContainer.instance.settings.get(Prefs.discoverTaps).ifEmpty { "{}" })
        .mapNotNull { (k, v) -> if (v.size >= 2) k to DiscoverRanking.Tap(v[0], v[1].toLong()) else null }.toMap()
} catch (_: Exception) {
    emptyMap()
}

private fun writeTaps(taps: Map<String, DiscoverRanking.Tap>) {
    val raw = json.encodeToString(tapsSerializer, taps.mapValues { listOf(it.value.weight, it.value.lastMs.toDouble()) })
    AppContainer.instance.settings.put(Prefs.discoverTaps, raw)
}

/**
 * The discover area of the dashboard. [onOpen] gets (type, name, artist) when a card is tapped.
 * [soloSources] are shown in their own row.
 */
@Composable
fun DiscoverSection(
    service: LastFmService,
    topArtist: String,
    country: String,
    sources: List<String>,
    infiniteScroll: Boolean,
    smartOrder: Boolean,
    soloSources: List<String>,
    onOpen: (type: String, name: String, artist: String) -> Unit,
) {
    val all = DiscoverRanking.available(DiscoverRanking.all, sources, topArtist, country)
    val solo = all.filter { it in soloSources }
    val personal = DiscoverRanking.available(DiscoverRanking.personal, sources, topArtist, country).filter { it !in solo }
    val global = DiscoverRanking.available(DiscoverRanking.global, sources, topArtist, country).filter { it !in solo }
    if (personal.isEmpty() && global.isEmpty() && solo.isEmpty()) return
    Column(Modifier.fillMaxWidth()) {
        for (s in solo) {
            DiscoverGroup(service, topArtist, country, listOf(s), soloIcon(s), discoverSourceLabel(s), infiniteScroll, false, onOpen)
            Spacer(Modifier.height(20.dp))
        }
        if (personal.isNotEmpty()) {
            DiscoverGroup(service, topArtist, country, personal, Icons.Rounded.AutoAwesome, L.discoverForYou, infiniteScroll, smartOrder, onOpen)
        }
        if (personal.isNotEmpty() && global.isNotEmpty()) Spacer(Modifier.height(20.dp))
        if (global.isNotEmpty()) {
            DiscoverGroup(service, topArtist, country, global, Icons.Rounded.Public, L.discoverGlobalTrends, infiniteScroll, smartOrder, onOpen)
        }
    }
}

@Composable
private fun DiscoverGroup(
    service: LastFmService,
    topArtist: String,
    country: String,
    sources: List<String>,
    icon: ImageVector,
    title: String,
    infiniteScroll: Boolean,
    smartOrder: Boolean,
    onOpen: (String, String, String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val buzz = rememberHaptics()
    val scheme = MaterialTheme.colorScheme
    val gid = if ("foryou" in sources) "p" else "g"
    val ctx = topArtist + "|" + country
    var order by remember(sources, smartOrder) { mutableStateOf(sources) }
    var source by remember(sources, smartOrder) { mutableStateOf("") }
    var items by remember(sources, smartOrder) { mutableStateOf<List<DiscoverItem>>(emptyList()) }
    var loading by remember(sources, smartOrder) { mutableStateOf(true) }
    var taps by remember { mutableStateOf<Map<String, DiscoverRanking.Tap>>(emptyMap()) }

    fun record(s: String, weight: Double) {
        if (!smartOrder) return
        val t = taps[s]
        taps = taps + (s to DiscoverRanking.Tap((t?.weight ?: 0.0) + weight, Clock.System.now().toEpochMilliseconds()))
        writeTaps(taps)
    }

    suspend fun select(s: String) {
        if (s.isEmpty()) return
        val key = "$s|$ctx"
        val hit = DiscoverCache.get(key)
        if (hit != null) {
            source = s; items = hit; loading = false
            return
        }
        source = s; loading = true
        var found: List<DiscoverItem> = emptyList()
        try {
            found = dedupe(fetchSource(service, s, country))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
        }
        DiscoverCache.put(key, s, found)
        if (source != s) return
        items = found; loading = false
    }

    LaunchedEffect(sources, smartOrder, ctx) {
        val settings = AppContainer.instance.settings
        val lastKey = if (gid == "p") Prefs.discoverLastFirstP else Prefs.discoverLastFirstG
        var memory = DiscoverRanking.Memory(empty = DiscoverCache.empty)
        if (smartOrder && sources.size > 1) {
            taps = readTaps()
            val lf = settings.get(lastKey).split("|")
            var lastFirst = ""
            var lastMs = 0L
            if (lf.size == 2) {
                lastFirst = lf[0]
                lastMs = lf[1].toLongOrNull() ?: 0L
            }
            var today = -1
            if ("onthisday" in sources) {
                try {
                    val k = "onthisday|$ctx"
                    val cached = DiscoverCache.get(k)
                    today = if (cached != null) cached.size else {
                        val r = dedupe(withTimeout(5_000) { fetchSource(service, "onthisday", country) })
                        DiscoverCache.put(k, "onthisday", r)
                        r.size
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Throwable) {
                }
            }
            val zone = TimeZone.currentSystemDefault()
            memory = DiscoverRanking.Memory(
                taps = taps, lastFirst = lastFirst, lastFirstMs = lastMs,
                lastFirstDate = if (lastMs > 0) kotlinx.datetime.Instant.fromEpochMilliseconds(lastMs).toLocalDateTime(zone).date else null,
                todayCount = today, empty = DiscoverCache.empty,
            )
        }
        val nowMs = Clock.System.now().toEpochMilliseconds()
        val ordered = DiscoverRanking.order(sources, smartOrder, Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()), nowMs, memory)
        order = ordered
        if (ordered.isEmpty()) return@LaunchedEffect
        if (smartOrder && ordered.size > 1) settings.put(lastKey, "${ordered.first()}|$nowMs")
        select(ordered.first())
    }

    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = scheme.primary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(10.dp))
        if (order.size > 1) {
            LazyRow(Modifier.height(40.dp), contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(order, key = { _, s -> s }) { _, s ->
                    M3Chip(label = discoverSourceLabel(s), selected = s == source, onSelected = {
                        buzz(M3Haptic.Selection)
                        record(s, 1.0)
                        scope.launch { select(s) }
                    })
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val desktop = maxWidth >= 840.dp
            val limited = if (desktop) maxWidth else minOf(maxWidth, 640.dp)
            // Phones: the large item of the carousel is about half the width, the others shrink beside it
            val imgSize: Dp = if (desktop) 172.dp else (limited * 0.52f).coerceAtMost(240.dp)
            val h = imgSize + if (desktop) 76.dp else 62.dp
            Crossfade(
                targetState = if (loading) 0 else if (items.isEmpty()) 1 else 2,
                modifier = Modifier.fillMaxWidth().height(h),
                label = "discover",
            ) { phase ->
                when (phase) {
                    // Loading: one rounded card the size of a cover, the official indicator in the middle.
                    0 -> Box(Modifier.padding(start = 16.dp, top = 12.dp).m3Clickable(onClick = { scope.launch { select(source) } })) {
                        Box(
                            Modifier.size(imgSize).clip(RoundedCornerShape(28.dp)).background(scheme.surfaceContainerHigh),
                            contentAlignment = Alignment.Center,
                        ) {
                            M3LoadingIndicator(size = 56.dp)
                        }
                    }
                    1 -> Box(Modifier.fillMaxWidth().height(h), contentAlignment = Alignment.Center) {
                        Text(L.discoverNothing, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                    }
                    else -> if (desktop) {
                        DesktopStrip(items, imgSize, infiniteScroll, source) { it ->
                            record(source, 2.0); buzz(M3Haptic.Light); onOpen(it.type, it.name, it.artist)
                        }
                    } else {
                        CarouselRow(items, imgSize, infiniteScroll, source) { it ->
                            record(source, 2.0); buzz(M3Haptic.Light); onOpen(it.type, it.name, it.artist)
                        }
                    }
                }
            }
        }
    }
}

/** Phones: the Material 3 multi-browse carousel (large cover, smaller ones beside it, swipe to browse). */
@Composable
private fun CarouselRow(items: List<DiscoverItem>, itemWidth: Dp, infinite: Boolean, source: String, onTap: (DiscoverItem) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    // A new source starts a new carousel at its first item
    androidx.compose.runtime.key(source) {
        M3BrowseCarousel(items, itemWidth, Modifier.padding(top = 12.dp), infinite = infinite) { it, _ ->
            val url = rememberDiscoverUrl(it)
            androidx.compose.foundation.layout.Column(Modifier.fillMaxWidth().m3Clickable(onClick = { onTap(it) })) {
                CarouselCover(url) {
                    if (it.playCount > 0) {
                        Row(
                            Modifier.align(Alignment.TopEnd).padding(8.dp)
                                .clip(RoundedCornerShape(16.dp)).background(scheme.primaryContainer).padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.PlayArrow, null, tint = scheme.onPrimaryContainer, modifier = Modifier.size(12.dp))
                            Spacer(Modifier.width(2.dp))
                            Text(fmtCompact(it.playCount), color = scheme.onPrimaryContainer, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, softWrap = false)
                        }
                    }
                }
                CarouselCaption {
                    androidx.compose.foundation.layout.Column {
                        Text(it.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (it.sub.isNotEmpty()) {
                            Text(it.sub, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

/** Best picture of a discover item: Deezer / Spotify / MusicBrainz first, the Last.fm one as a fallback. */
@Composable
private fun rememberDiscoverUrl(it: DiscoverItem): String {
    val url by produceState(it.imageUrl, it.name, it.sub, it.type) {
        value = try {
            val hint = it.imageUrl.ifEmpty { null }
            when (it.type) {
                "tracks" -> ImageService.resolveTrack(it.name, it.artist, lastfmUrl = hint)
                "albums" -> ImageService.resolveAlbum(it.name, it.artist, lastfmUrl = hint)
                else -> ImageService.resolveArtist(it.name, lastfmUrl = hint)
            }.ifEmpty { it.imageUrl }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            it.imageUrl
        }
    }
    return url
}

@Composable
private fun DesktopStrip(items: List<DiscoverItem>, imgSize: Dp, infinite: Boolean, source: String, onTap: (DiscoverItem) -> Unit) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val density = androidx.compose.ui.platform.LocalDensity.current
    val step = with(density) { ((imgSize + 12.dp) * 3).toPx() }
    Box(Modifier.fillMaxWidth()) {
        // Inset window with rounded ends (as in Metrolist): the covers stop at the margin, never at the edge
        LazyRow(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(12.dp)),
            state = listState,
        ) {
            val n = if (infinite) Int.MAX_VALUE else items.size
            items(n, key = { "${source}_$it" }) { p ->
                Box(Modifier.width(imgSize + 12.dp)) { DiscoverCard(items[p % items.size], imgSize, onTap) }
            }
        }
        val canBack by remember { androidx.compose.runtime.derivedStateOf { listState.canScrollBackward } }
        val canFwd by remember { androidx.compose.runtime.derivedStateOf { listState.canScrollForward } }
        if (canBack) ArrowButton(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, Modifier.align(Alignment.CenterStart).padding(start = 4.dp).offset(y = -8.dp)) {
            scope.launch { listState.animateScrollBy(-step) }
        }
        if (canFwd) ArrowButton(Icons.AutoMirrored.Rounded.KeyboardArrowRight, Modifier.align(Alignment.CenterEnd).padding(end = 4.dp).offset(y = -8.dp)) {
            scope.launch { listState.animateScrollBy(step) }
        }
    }
}

@Composable
private fun ArrowButton(icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(modifier.size(36.dp).clip(CircleShape).background(scheme.surfaceContainerHighest.copy(alpha = 0.92f)).m3Clickable(onClick = onClick, shape = CircleShape), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = scheme.onSurface, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun DiscoverCard(it: DiscoverItem, imgSize: Dp, onTap: (DiscoverItem) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val url = rememberDiscoverUrl(it)
    Column(Modifier.padding(end = 12.dp, top = 12.dp).width(imgSize).m3Clickable(onClick = { onTap(it) })) {
        Box {
            M3NetImage(url = url, size = imgSize, seed = it.name + it.sub)
            if (it.playCount > 0) {
                Row(
                    Modifier.align(Alignment.TopEnd).offset(x = 8.dp, y = (-10).dp)
                        .clip(RoundedCornerShape(16.dp)).background(scheme.primaryContainer).padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.PlayArrow, null, tint = scheme.onPrimaryContainer, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(3.dp))
                    Text(fmtCompact(it.playCount), color = scheme.onPrimaryContainer, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, softWrap = false)
                }
            }
        }
        Text(it.name, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (it.sub.isNotEmpty()) {
            Text(it.sub, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
