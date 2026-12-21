package com.sanobld.laststats.ui.screens.charts

import com.sanobld.laststats.core.launchSafely
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.Weekend
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState as collectFlowAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.draw
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.encodePng
import com.sanobld.laststats.core.fmtDateDmy
import com.sanobld.laststats.core.sanitizeName
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.collectAsState
import com.sanobld.laststats.data.remote.LastFmService
import com.sanobld.laststats.data.repository.ScrobblesRepository
import com.sanobld.laststats.domain.ChartsEngine
import com.sanobld.laststats.system.AppShare
import com.sanobld.laststats.ui.components.M3Chip
import com.sanobld.laststats.ui.components.M3EmptyState
import com.sanobld.laststats.ui.components.M3LabelButton
import com.sanobld.laststats.ui.components.M3Refresh
import com.sanobld.laststats.ui.components.ShareCardFrame
import com.sanobld.laststats.ui.components.SkeletonBlock
import com.sanobld.laststats.ui.components.SkeletonLayout
import com.sanobld.laststats.ui.components.SkeletonList
import com.sanobld.laststats.ui.theme.m3Clickable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.todayIn

@Composable
fun ChartsPage() {
    val container = AppContainer.instance
    val settings = container.settings
    val username by settings.collectAsState(Prefs.username)
    val apiKey by settings.collectAsState(Prefs.apiKey)
    val secret by settings.collectAsState(Prefs.secretKey)
    val sessionKey by settings.collectAsState(Prefs.sessionKey)
    val scope = rememberCoroutineScope()
    val vm = remember(username, apiKey, secret, sessionKey) {
        ChartsViewModel(LastFmService(apiKey, username, secret, sessionKey), scope)
    }
    DisposableEffect(vm) {
        vm.start()
        onDispose { vm.stop() }
    }
    val state by vm.state.collectFlowAsState()
    val service = remember(vm) { LastFmService(apiKey, username, secret, sessionKey) }
    AnimatedContent(
        targetState = when {
            state.loading -> 0
            state.error != null -> 1
            else -> 2
        },
        transitionSpec = {
            (fadeIn(tween(340, delayMillis = 85, easing = com.sanobld.laststats.ui.theme.M3Motion.EaseOut)) +
                androidx.compose.animation.slideInVertically(tween(340, delayMillis = 85, easing = com.sanobld.laststats.ui.theme.M3Motion.SpatialDefault)) { 36 } +
                androidx.compose.animation.scaleIn(tween(340, delayMillis = 85, easing = com.sanobld.laststats.ui.theme.M3Motion.SpatialDefault), initialScale = 0.92f)) togetherWith
                fadeOut(tween(170, easing = com.sanobld.laststats.ui.theme.M3Motion.EaseIn))
        },
        label = "charts",
    ) { phase ->
        when (phase) {
            0 -> SkeletonList(layout = SkeletonLayout.Charts, header = true)
            1 -> com.sanobld.laststats.ui.components.M3ErrorState(state.error.orEmpty(), onRetry = { vm.load() }, modifier = Modifier.statusBarsPadding())
            else -> ChartsContent(state, vm, service)
        }
    }
}

private class ExportKind(val id: String, val title: String, val icon: ImageVector)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChartsContent(state: ChartsState, vm: ChartsViewModel, service: LastFmService) {
    val s = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val today = remember { Clock.System.todayIn(TimeZone.currentSystemDefault()) }
    val years = remember(state.availableYears) { listOf(0) + state.availableYears.sortedDescending() }
    val calendar = state.calendar
    val hasCalendar = calendar != null && calendar.isNotEmpty()
    var pickExport by remember { mutableStateOf(false) }
    var exporting by remember { mutableStateOf<String?>(null) }
    val nav = com.sanobld.laststats.ui.navigation.currentNav()
    // Filters (tab, hidden and pinned charts), read first: a chart that is hidden, or out of its tab in
    // battery saver / lite mode, does not even load its data
    val settings = AppContainer.instance.settings
    val tabKey by settings.collectAsState(Prefs.chartsTab)
    val hiddenRaw by settings.collectAsState(Prefs.chartsHidden)
    val pinnedRaw by settings.collectAsState(Prefs.chartsPinned)
    val hidden = remember(hiddenRaw) { ChartFilters.parse(hiddenRaw) }
    val pinned = remember(pinnedRaw) { ChartFilters.parse(pinnedRaw) }
    val tab = ChartTab.from(tabKey).let { if (it == ChartTab.Pinned && pinned.isEmpty()) ChartTab.All else it }
    val eco by AppContainer.instance.state.ecoModeActive.collectFlowAsState()
    val light = eco || com.sanobld.laststats.core.rememberLiteMode()
    fun wants(vararg idx: Int): Boolean = idx.any { ChartFilters.loads(it, tab, hidden, pinned, light) }
    val needGenres = wants(13)
    val needStream = wants(14)
    val needRoots = wants(15, 16)
    val needPeriodTags = wants(4)
    var filtersOpen by remember { mutableStateOf(false) }
    // Personal insights, built from the local history: again when the period or the history changes
    val revision by com.sanobld.laststats.data.local.ScrobblesStore.revision.collectFlowAsState()
    val insights by androidx.compose.runtime.produceState<ChartInsights?>(null, state.selectedYear, revision, state.availableYears) {
        value = runCatching { InsightsLoader.load(state.selectedYear) }.getOrNull()
    }
    // Genres over the years need Last.fm tags: only asked again when the list of years changes
    var genresLoading by remember { mutableStateOf(true) }
    val genres by androidx.compose.runtime.produceState<com.sanobld.laststats.domain.GenreEvolution?>(null, state.availableYears, service.username, needGenres) {
        if (!needGenres) {
            genresLoading = false
            return@produceState
        }
        genresLoading = true
        value = runCatching { InsightsLoader.genres(service) }.getOrNull()
        genresLoading = false
    }
    // The genres as a stream for the period picked: month by month for a year, year by year for all time
    var streamLoading by remember { mutableStateOf(true) }
    val tagStream by androidx.compose.runtime.produceState<com.sanobld.laststats.ui.screens.recap.RecapTagStream?>(null, state.selectedYear, state.availableYears, service.username, needStream) {
        if (!needStream) {
            streamLoading = false
            return@produceState
        }
        streamLoading = true
        value = null
        value = try {
            chartTagStream(if (state.isAllTime) null else state.selectedYear, service)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
        streamLoading = false
    }
    // Where the top artists come from (MusicBrainz) and when the top albums came out (Deezer)
    var rootsLoading by remember { mutableStateOf(true) }
    val roots by androidx.compose.runtime.produceState<ChartRoots?>(null, state.selectedYear, revision, state.availableYears, needRoots) {
        if (!needRoots) {
            rootsLoading = false
            return@produceState
        }
        rootsLoading = true
        value = try {
            RootsLoader.load(state.selectedYear)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
        rootsLoading = false
    }

    // The genres of the period picked (top artists of that year, or of all time), from their Last.fm tags
    val periodArtists = artistItems(state)
    var periodTagsLoading by remember { mutableStateOf(true) }
    val periodTags by androidx.compose.runtime.produceState<List<com.sanobld.laststats.domain.TagWeight>?>(null, periodArtists, service.username, needPeriodTags) {
        if (!needPeriodTags) {
            periodTagsLoading = false
            return@produceState
        }
        periodTagsLoading = true
        value = try {
            genreWeights(periodArtists.take(15).map { it.name to it.plays.toLong() }, service).ifEmpty { null }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
        periodTagsLoading = false
    }
    val tagsShown = periodTags ?: state.tags

    val kinds = buildList {
        if (!state.monthly.isNullOrEmpty()) add(ExportKind("trend", tx("ui_scrobble_progression"), Icons.Rounded.ShowChart))
        if (state.hourly != null && state.weekday != null) add(ExportKind("habits", tx("ui_listening_habits"), Icons.Rounded.AccessTime))
        if (state.hourly?.values?.any { it > 0 } == true) add(ExportKind("daypart", tx("cx_daypart"), Icons.Rounded.WbTwilight))
        if (state.weekday?.values?.any { it > 0 } == true) add(ExportKind("weekend", tx("cx_weekend"), Icons.Rounded.Weekend))
        if (artistItems(state).isNotEmpty()) add(ExportKind("artists", tx("cx_artist_distribution"), Icons.Rounded.Mic))
        if (albumItems(state).isNotEmpty()) add(ExportKind("albums", tx("ui_album_distribution"), Icons.Rounded.Album))
        if (tagsShown.isNotEmpty()) add(ExportKind("genres", tx("ui_your_musical_genres"), Icons.Rounded.Equalizer))
        if (hasCalendar) {
            add(ExportKind("calendar", tx("ui_listening_calendar"), Icons.Rounded.GridOn))
            add(ExportKind("streaks", tx("ui_listening_streaks"), Icons.Rounded.LocalFireDepartment))
            add(ExportKind("intensity", tx("cx_intensity"), Icons.Rounded.BarChart))
            add(ExportKind("busiest", tx("cx_busiest"), Icons.Rounded.EmojiEvents))
        }
        val ins = insights?.takeIf { it.year == (if (state.isAllTime) null else state.selectedYear) }
        if (ins != null && ins.loyalty.plays > 0) add(ExportKind("discovery", tx("ins_disc_title"), Icons.Rounded.Explore))
        if (tagStream != null) add(ExportKind("tag_stream", tx("rc_tags"), Icons.Rounded.Sell))
        if (genres != null) add(ExportKind("genre_years", tx("ins_genres_title"), Icons.Rounded.Timeline))
        if (ins != null && ins.grid.any { it > 0 }) add(ExportKind("heatmap", tx("ins_heat_title"), Icons.Rounded.GridView))
        val rt = roots?.takeIf { it.year == (if (state.isAllTime) null else state.selectedYear) }
        if (rt?.origins != null) add(ExportKind("origins", tx("ins_origins_title"), Icons.Rounded.Public))
        if (rt?.decades != null) add(ExportKind("decades", tx("ins_decades_title"), Icons.Rounded.History))
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, top = 12.dp, end = 16.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(L.chartsTitle, Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = s.primary)
            // "You against you": two years of your own listening side by side
            // Glued in one Material 3 Expressive group: round outside, small corners between
            com.sanobld.laststats.ui.components.M3PressRow(fill = false, spacing = 3.dp, expandedRatio = 0.3f, minGrowth = 14.dp) {
            FilledTonalIconButton(onClick = { nav.push("self_compare") { com.sanobld.laststats.ui.screens.compare.SelfComparePage(it) } }, modifier = Modifier.ownWidth().size(52.dp, 44.dp), shape = com.sanobld.laststats.ui.components.m3GroupShape(0, 3)) {
                Icon(Icons.Rounded.CompareArrows, tx("vs_title"))
            }
            // Filters: hide charts, pin favourites on top; the badge counts the hidden ones
            FilledTonalIconButton(onClick = { filtersOpen = true }, modifier = Modifier.ownWidth().size(52.dp, 44.dp), shape = com.sanobld.laststats.ui.components.m3GroupShape(1, 3)) {
                androidx.compose.material3.BadgedBox(badge = {
                    if (hidden.isNotEmpty()) androidx.compose.material3.Badge { Text("${hidden.size}") }
                }) {
                    Icon(Icons.Rounded.Tune, tx("ch_filter_title"))
                }
            }
            FilledTonalIconButton(onClick = { pickExport = true }, enabled = kinds.isNotEmpty(), modifier = Modifier.ownWidth().size(52.dp, 44.dp), shape = com.sanobld.laststats.ui.components.m3GroupShape(2, 3)) {
                Icon(Icons.Rounded.IosShare, tx("ui_export_a_chart"))
            }
            }
        }
        Spacer(Modifier.height(4.dp))
        // Many charts: grouped in tabs (habits, tops, genres, roots, calendar), "All" keeps the long page,
        // "Pinned" (once a chart is pinned) gathers the favourites
        val tabs = ChartTab.entries.filter { it != ChartTab.Pinned || pinned.isNotEmpty() }
        ChartTabsRow(tab, tabs) { settings.put(Prefs.chartsTab, it.key) }
        Spacer(Modifier.height(10.dp))
        LazyRow(Modifier.fillMaxWidth().height(44.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(years) { y ->
                M3Chip(label = if (y == 0) tx("ui_all_time") else "$y", selected = y == state.selectedYear, onSelected = { vm.selectYear(y) })
            }
        }
        Spacer(Modifier.height(12.dp))
        val dim by animateFloatAsState(if (state.yearDataLoading) 0.6f else 1f, tween(200), label = "dim")
        M3Refresh(onRefresh = { vm.load(); delay(700) }, modifier = Modifier.weight(1f).alpha(dim)) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val wide = maxWidth >= 840.dp
                // Each tab has its own scroll position, and a new tab fades in from the top
                AnimatedContent(
                    targetState = tab,
                    transitionSpec = {
                        fadeIn(tween(220, delayMillis = 60, easing = com.sanobld.laststats.ui.theme.M3Motion.EaseOut)) togetherWith
                            fadeOut(tween(90, easing = com.sanobld.laststats.ui.theme.M3Motion.EaseIn))
                    },
                    label = "chartTab",
                ) { shownTab ->
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 48.dp + com.sanobld.laststats.ui.navigation.LocalBottomBarSpace.current)) {
                    HistoryBanner(state) { scope.launchSafely { ScrobblesRepository.loadAll(service) } }
                    val all = chartSections(state, wide, today, insights, genres, genresLoading, tagStream, streamLoading, roots, rootsLoading, periodTags, periodTagsLoading) { scope.launchSafely { ScrobblesRepository.loadAll(service) } }
                    val sections = ChartFilters.apply(all, { it.index }, shownTab, hidden, pinned)
                    // Active filters stay in view, each with a way back (hidden charts, battery saver)
                    FilterSummary(
                        hiddenCount = hidden.size,
                        light = light && (shownTab == ChartTab.All || shownTab == ChartTab.Pinned),
                        onShowAll = { settings.put(Prefs.chartsHidden, "") },
                        onEdit = { filtersOpen = true },
                    )
                    if (sections.isEmpty()) {
                        M3EmptyState(shownTab.icon, tx("ch_tab_empty"), Modifier.padding(top = 32.dp))
                    }
                    var held: Section? = null
                    for (sec in sections) {
                        if (wide && sec.pairable) {
                            val h = held
                            if (h == null) held = sec
                            else {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.Top) {
                                    Box(Modifier.weight(1f)) { h.content() }
                                    Box(Modifier.weight(1f)) { sec.content() }
                                }
                                held = null
                            }
                        } else {
                            held?.let { it.content(); held = null }
                            sec.content()
                        }
                    }
                    held?.content()
                }
                }
            }
        }
    }

    if (filtersOpen) {
        ChartFiltersSheet(hidden, pinned, onDismiss = { filtersOpen = false }) { h, p ->
            settings.put(Prefs.chartsHidden, ChartFilters.format(h))
            settings.put(Prefs.chartsPinned, ChartFilters.format(p))
        }
    }

    if (pickExport) {
        ModalBottomSheet(onDismissRequest = { pickExport = false }) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 32.dp + com.sanobld.laststats.ui.navigation.LocalBottomBarSpace.current)) {
                // Title, then the period the pictures will show
                Row(Modifier.fillMaxWidth().padding(start = 4.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(tx("ui_export_a_chart"), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                    Text(
                        if (state.isAllTime) tx("ui_all_time") else "${state.selectedYear}",
                        Modifier.clip(RoundedCornerShape(50)).background(s.primaryContainer).padding(horizontal = 12.dp, vertical = 5.dp),
                        style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = s.onPrimaryContainer,
                    )
                }
                // Two columns of tiles: an icon in a tonal shape and the name of the chart
                for (row in kinds.chunked(2)) {
                    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp).height(androidx.compose.foundation.layout.IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (k in row) {
                            Column(
                                Modifier.weight(1f).fillMaxHeight().m3Clickable(onClick = { pickExport = false; exporting = k.id }, shape = RoundedCornerShape(24.dp)).clip(RoundedCornerShape(24.dp)).background(s.surfaceContainerHigh)
                                    .padding(14.dp),
                            ) {
                                Box(Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(s.secondaryContainer), contentAlignment = Alignment.Center) {
                                    Icon(k.icon, null, Modifier.size(22.dp), tint = s.onSecondaryContainer)
                                }
                                Spacer(Modifier.height(10.dp))
                                Text(k.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
    val id = exporting
    if (id != null) {
        val kind = kinds.firstOrNull { it.id == id }
        if (kind == null) exporting = null
        else ChartExport(kind.title, state, id, today, insights, genres, tagStream, roots, tagsShown) { exporting = null }
    }
}

@Composable
private fun ChartExport(
    title: String,
    state: ChartsState,
    id: String,
    today: LocalDate,
    insights: ChartInsights?,
    genres: com.sanobld.laststats.domain.GenreEvolution?,
    tagStream: com.sanobld.laststats.ui.screens.recap.RecapTagStream?,
    roots: ChartRoots?,
    tags: List<com.sanobld.laststats.domain.TagWeight>,
    onDone: () -> Unit,
) {
    // Genres over the years cover the whole history, whatever the period picked
    val badge = when {
        id == "genre_years" && genres != null -> "${genres.years.first()}–${genres.years.last()}"
        state.isAllTime -> tx("ui_all_time")
        else -> "${state.selectedYear}"
    }
    val footer = "${L.chartsExportGeneratedOn} ${fmtDateDmy(today)}"
    val settings = com.sanobld.laststats.AppContainer.instance.settings
    val me = settings.get(com.sanobld.laststats.data.local.Prefs.displayName).trim()
        .ifEmpty { settings.get(com.sanobld.laststats.data.local.Prefs.username) }
    com.sanobld.laststats.ui.components.ShareCaptureDialog("laststats_${id}_${today}.png", onDone) {
        ShareCardFrame(title = title, kicker = me, footer = footer, badge = badge, flexible = true) {
            // Only the figures of the period shown on the page (never those of the period picked before)
            val ins = insights?.takeIf { it.year == (if (state.isAllTime) null else state.selectedYear) }
            val rt = roots?.takeIf { it.year == (if (state.isAllTime) null else state.selectedYear) }
            Box(Modifier.fillMaxWidth()) {
                when (id) {
                    "heatmap" -> ins?.let { HourWeekHeatmap(it.grid, share = true) }
                    "discovery" -> ins?.let { DiscoveryCard(it.discovery, it.loyalty, share = true) }
                    "tag_stream" -> tagStream?.let { com.sanobld.laststats.ui.screens.recap.TagStreamCard(it, header = false) }
                    "genre_years" -> genres?.let { GenreYearsChart(it, share = true, year = if (state.isAllTime) null else state.selectedYear) }
                    "origins" -> rt?.origins?.let { OriginsCard(it, share = true) }
                    "decades" -> rt?.decades?.let { DecadesCard(it, share = true) }
                    else -> ChartBody(id, state, today, tags)
                }
            }
        }
    }
}

private fun artistItems(state: ChartsState): List<ChartRow> =
    if (state.isAllTime) state.topArtists else state.topArtistsYear.ifEmpty { if (state.availableYears.contains(state.selectedYear)) state.topArtists else emptyList() }

private fun albumItems(state: ChartsState): List<ChartRow> =
    if (state.isAllTime) state.topAlbums else state.topAlbumsYear.ifEmpty { if (state.availableYears.contains(state.selectedYear)) state.topAlbums else emptyList() }

private fun heatRange(state: ChartsState, today: LocalDate): Pair<LocalDate, LocalDate> {
    val ys = if (state.isAllTime) state.availableYears.ifEmpty { listOf(today.year) } else listOf(state.selectedYear)
    val first = ys.min()
    val last = ys.max()
    val start = LocalDate(first, 1, 1)
    val end = if (last == today.year) today else LocalDate(last, 12, 31)
    return start to end
}

/** The chart for [id], used by the page and by the share image. */
@Composable
private fun ChartBody(id: String, state: ChartsState, today: LocalDate, tags: List<com.sanobld.laststats.domain.TagWeight> = state.tags) {
    val calendar = state.calendar.orEmpty()
    val (hs, he) = remember(state.selectedYear, state.availableYears) { heatRange(state, today) }
    when (id) {
        "trend" -> TrendChart(state.monthly.orEmpty())
        "habits" -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ClockChart(state.hourly.orEmpty())
            WeekChart(state.weekday.orEmpty())
        }
        "daypart" -> DaypartChart(state.hourly.orEmpty())
        "weekend" -> WeekendCard(state.weekday.orEmpty())
        "artists" -> ShareDonut(artistItems(state), { sanitizeName(it.name) }, { it.plays.toLong() })
        "albums" -> ShareDonut(albumItems(state), { sanitizeName(it.name) }, { it.plays.toLong() })
        "genres" -> GenreChart(tags)
        "calendar" -> GhCalendar(calendar, hs, he)
        "streaks" -> StreakCard(calendar)
        "intensity" -> IntensityChart(calendar)
        "busiest" -> BusiestDays(calendar)
    }
}

private class Section(val index: Int, val pairable: Boolean, val content: @Composable () -> Unit)

@Composable
private fun chartSections(
    state: ChartsState,
    wide: Boolean,
    today: LocalDate,
    insights: ChartInsights?,
    genres: com.sanobld.laststats.domain.GenreEvolution?,
    genresLoading: Boolean,
    tagStream: com.sanobld.laststats.ui.screens.recap.RecapTagStream?,
    streamLoading: Boolean,
    roots: ChartRoots?,
    rootsLoading: Boolean,
    periodTags: List<com.sanobld.laststats.domain.TagWeight>?,
    periodTagsLoading: Boolean,
    onLoadHistory: () -> Unit,
): List<Section> {
    val out = ArrayList<Section>()
    val calendar = state.calendar
    val periodLabel = if (state.isAllTime) tx("ui_all_time") else "${state.selectedYear}"
    val hasFull = state.hasFullYearData || (state.isAllTime && state.availableYears.isNotEmpty())
    val yearTxt = "${state.selectedYear}"
    val habitsSub = if (state.isAllTime) {
        if (state.hourlyCount > 0) tx("ui_based_on_scrobbles_all", mapOf("v_hourlyCou" to "${state.hourlyCount}")) else tx("ui_all_available_years")
    } else if (hasFull) {
        tx("ui_based_on_scrobbles_fro", mapOf("v_hourlyCou" to "${state.hourlyCount}", "v_selectedY" to yearTxt))
    } else if (state.hourlyCount > 0) {
        tx("ui_based_on_recent_scrobb", mapOf("v_hourlyCou" to "${state.hourlyCount}"))
    } else {
        tx("ui_analysing_your_last_20")
    }
    val artists = artistItems(state)
    val albums = albumItems(state)
    val usingFallback = !state.isAllTime && state.topArtistsYear.isEmpty() && state.availableYears.contains(state.selectedYear) && state.topArtists.isNotEmpty()
    val topLabel = if (usingFallback) tx("ui_all_time_loading", mapOf("v_selectedY" to yearTxt)) else if (state.isAllTime) tx("ui_all_time_2") else yearTxt

    out.add(Section(0, false) {
        ChartSec(0, tx("ui_scrobble_progression"), Icons.Rounded.ShowChart, periodLabel) {
            if (!state.monthly.isNullOrEmpty()) ChartBody("trend", state, today) else EmptyYearCard()
        }
    })
    out.add(Section(1, false) {
        ChartSec(1, tx("ui_listening_habits"), Icons.Rounded.AccessTime, habitsSub) {
            if (state.hourlyLoading && state.hourly == null) SkeletonBlock(height = 220.dp)
            else if (state.hourly != null && state.weekday != null) {
                if (wide) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.Top) {
                    Box(Modifier.weight(1f)) { ClockChart(state.hourly) }
                    Box(Modifier.weight(1f)) { WeekChart(state.weekday) }
                } else ChartBody("habits", state, today)
            }
        }
    })
    // Insights of the period: only when the history of that period is on the device
    val ins = insights?.takeIf { it.year == (if (state.isAllTime) null else state.selectedYear) }
    if (state.hourly?.values?.any { it > 0 } == true) out.add(Section(5, true) { ChartSec(5, tx("cx_daypart"), Icons.Rounded.WbTwilight) { ChartBody("daypart", state, today) } })
    if (state.weekday?.values?.any { it > 0 } == true) out.add(Section(10, true) { ChartSec(10, tx("cx_weekend"), Icons.Rounded.Weekend) { ChartBody("weekend", state, today) } })
    out.add(Section(2, true) {
        ChartSec(2, tx("cx_artist_distribution"), Icons.Rounded.Mic, topLabel) {
            if (state.yearDataLoading && artists.isEmpty()) SkeletonBlock(height = 180.dp)
            else if (artists.isNotEmpty()) ChartBody("artists", state, today) else EmptyYearCard()
        }
    })
    out.add(Section(3, true) {
        ChartSec(3, tx("ui_album_distribution"), Icons.Rounded.Album, topLabel) {
            if (state.yearDataLoading && albums.isEmpty()) SkeletonBlock(height = 180.dp)
            else if (albums.isNotEmpty()) ChartBody("albums", state, today) else EmptyYearCard()
        }
    })
    out.add(Section(4, true) {
        // The top artists of the period picked (no longer always those of all time)
        val tags = periodTags ?: state.tags
        ChartSec(4, tx("ui_your_musical_genres"), Icons.Rounded.Equalizer, tx("ch_genres_sub", mapOf("p" to topLabel))) {
            if (tags.isEmpty() && (state.tagsLoading || periodTagsLoading || state.yearDataLoading)) SkeletonBlock(height = 180.dp)
            else if (tags.isNotEmpty()) ChartBody("genres", state, today, tags)
            else EmptyYearCard()
        }
    })
    // The genres of the period picked, as a stream (the recap's "Your tags")
    val canStream = if (state.isAllTime) state.availableYears.size >= 2 else state.availableYears.contains(state.selectedYear)
    if (tagStream != null || (streamLoading && canStream)) {
        out.add(Section(14, false) {
            ChartSec(14, tx("rc_tags"), Icons.Rounded.Sell, tx(if (state.isAllTime) "ch_tags_years" else "ch_tags_months")) {
                val ts = tagStream
                if (ts != null) com.sanobld.laststats.ui.screens.recap.TagStreamCard(ts, header = false) else SkeletonBlock(height = 300.dp)
            }
        })
    }
    // Genres year by year: the whole history, whatever the period picked
    if (genres != null || (genresLoading && state.availableYears.size >= 2)) {
        out.add(Section(13, false) {
            // The whole history, with the year picked above put forward
            val focus = if (state.isAllTime) null else state.selectedYear
            val sub = if (focus != null && genres?.years?.contains(focus) == true) tx("ins_genres_sub_year", mapOf("y" to "$focus")) else tx("ins_genres_sub")
            ChartSec(13, tx("ins_genres_title"), Icons.Rounded.Timeline, sub) {
                val g = genres
                if (g != null) GenreYearsChart(g, year = focus) else SkeletonBlock(height = 220.dp)
            }
        })
    }
    // Where your artists come from and when your albums came out: the period picked, from the local history
    val hasPeriod = state.isAllTime || state.availableYears.contains(state.selectedYear)
    val rt = roots?.takeIf { it.year == (if (state.isAllTime) null else state.selectedYear) }
    val rootsPending = hasPeriod && rt == null && rootsLoading
    if (rt?.origins != null || rootsPending) {
        out.add(Section(15, true) {
            ChartSec(15, tx("ins_origins_title"), Icons.Rounded.Public, tx(if (state.isAllTime) "ins_origins_sub_all" else "ins_origins_sub_year")) {
                val o = rt?.origins
                if (o != null) OriginsCard(o) else SkeletonBlock(height = 260.dp)
            }
        })
    }
    if (rt?.decades != null || rootsPending) {
        out.add(Section(16, true) {
            ChartSec(16, tx("ins_decades_title"), Icons.Rounded.History, tx(if (state.isAllTime) "ins_decades_sub_all" else "ins_decades_sub_year")) {
                val d = rt?.decades
                if (d != null) DecadesCard(d) else SkeletonBlock(height = 260.dp)
            }
        })
    }
    // The figures of a newly picked period are being counted: a placeholder keeps their place
    val insPending = insights != null && ins == null && (state.isAllTime || state.availableYears.contains(state.selectedYear))
    if (insPending) {
        out.add(Section(12, false) { ChartSec(12, tx("ins_disc_title"), Icons.Rounded.Explore) { SkeletonBlock(height = 260.dp) } })
    }
    if (ins != null && ins.loyalty.plays > 0) {
        out.add(Section(12, false) {
            ChartSec(12, tx("ins_disc_title"), Icons.Rounded.Explore, tx(if (ins.year == null) "ins_disc_sub_all" else "ins_disc_sub_year")) {
                DiscoveryCard(ins.discovery, ins.loyalty)
            }
        })
    }
    val (hs, he) = heatRange(state, today)
    val calSub = if (state.isAllTime) {
        if (hs.year != he.year) tx("ui_daily_activity_to", mapOf("first" to "${hs.year}", "last" to "${he.year}")) else tx("ui_daily_activity_all_yea")
    } else if (hasFull) {
        tx("ui_daily_activity", mapOf("v_selectedY" to yearTxt))
    } else if (state.selectedYear != today.year) {
        tx("ui_load_history_to_see", mapOf("v_selectedY" to yearTxt))
    } else {
        tx("ui_daily_activity_last_12")
    }
    out.add(Section(6, false) {
        ChartSec(6, tx("ui_listening_calendar"), Icons.Rounded.GridOn, calSub) {
            if (state.isAllTime) {
                if (calendar != null && calendar.isNotEmpty()) ChartBody("calendar", state, today)
                else NoDataCard(0, onLoadHistory, tx("ui_all_years"))
            } else if (state.calendarLoading && calendar == null) SkeletonBlock(height = 180.dp)
            else if (calendar != null) ChartBody("calendar", state, today)
            else if (!hasFull && state.selectedYear != today.year) NoDataCard(state.selectedYear, onLoadHistory)
        }
    })
    if (calendar != null && calendar.isNotEmpty()) {
        out.add(Section(7, false) { ChartSec(7, tx("ui_listening_streaks"), Icons.Rounded.LocalFireDepartment) { ChartBody("streaks", state, today) } })
        out.add(Section(8, true) { ChartSec(8, tx("cx_intensity"), Icons.Rounded.BarChart) { ChartBody("intensity", state, today) } })
        out.add(Section(9, true) { ChartSec(9, tx("cx_busiest"), Icons.Rounded.EmojiEvents) { ChartBody("busiest", state, today) } })
    }
    // A detail of the habits: after the main charts
    if (ins != null && ins.grid.any { it > 0 }) {
        out.add(Section(11, false) { ChartSec(11, tx("ins_heat_title"), Icons.Rounded.GridView, tx("ins_heat_sub")) { HourWeekHeatmap(ins.grid) } })
    }
    return out
}

@Composable
private fun HistoryBanner(state: ChartsState, onLoad: () -> Unit) {
    val s = MaterialTheme.colorScheme
    val p = state.history
    // ListenBrainz never tells the total, so a full download (several years) counts as big too
    if (p.finished || p.isIdle) return
    if (p.total < BIG_SYNC && p.totalYears <= 1) return
    if (p.isLoading) {
        val yearLabel = if (p.currentYear > 0) " ${p.currentYear}" else ""
        val pct = (p.fraction * 100).toInt()
        Column(Modifier.fillMaxWidth().padding(bottom = 16.dp).clip(RoundedCornerShape(28.dp)).background(s.primaryContainer).padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(tx("ui_loading_history", mapOf("yearLabel" to yearLabel, "pct" to "$pct")), style = MaterialTheme.typography.bodySmall, color = s.onPrimaryContainer, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(s.onPrimaryContainer.copy(alpha = 0.18f))) {
                Box(Modifier.fillMaxWidth(p.fraction.toFloat().coerceIn(0f, 1f)).height(8.dp).clip(RoundedCornerShape(4.dp)).background(s.primary))
            }
            Spacer(Modifier.height(5.dp))
            Text(tx("ui_charts_will_be_more_ac"), fontSize = 10.sp, color = s.onPrimaryContainer.copy(alpha = 0.6f))
        }
    } else if (p.isIdle) {
        Row(Modifier.fillMaxWidth().padding(bottom = 16.dp).clip(RoundedCornerShape(28.dp)).background(s.surfaceContainerLow).padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.CloudDownload, null, Modifier.size(16.dp), tint = s.primary)
            Spacer(Modifier.width(10.dp))
            Text(tx("ui_load_the_full_history_"), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant)
            Spacer(Modifier.width(10.dp))
            M3LabelButton(label = tx("ui_load"), onClick = onLoad)
        }
    }
}

/** The groups of charts shown as tabs on the Charts page. [key] is saved in the settings. */
internal enum class ChartTab(val key: String, val label: String, val icon: ImageVector) {
    Pinned("pinned", "ch_tab_pinned", Icons.Rounded.PushPin),
    All("all", "ch_tab_all", Icons.Rounded.GridView),
    Habits("habits", "ch_tab_habits", Icons.Rounded.AccessTime),
    Tops("tops", "ch_tab_tops", Icons.Rounded.EmojiEvents),
    Genres("genres", "ch_tab_genres", Icons.Rounded.Equalizer),
    Roots("roots", "ch_tab_roots", Icons.Rounded.Public),
    Calendar("calendar", "ch_tab_calendar", Icons.Rounded.GridOn),
    ;

    companion object {
        fun from(key: String): ChartTab = entries.firstOrNull { it.key == key } ?: All

        /** The tab of a chart, by its section index (see chartSections). */
        fun of(index: Int): ChartTab = when (index) {
            0, 1, 5, 10, 11 -> Habits
            2, 3 -> Tops
            4, 13, 14 -> Genres
            12, 15, 16 -> Roots
            6, 7, 8, 9 -> Calendar
            else -> All
        }
    }
}

/** Material tabs, an icon and a name each, scrolled so the one picked stays in view. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ChartTabsRow(selected: ChartTab, tabs: List<ChartTab> = ChartTab.entries, onSelect: (ChartTab) -> Unit) {
    val s = MaterialTheme.colorScheme
    val haptic = com.sanobld.laststats.core.rememberHaptics()
    androidx.compose.material3.PrimaryScrollableTabRow(
        selectedTabIndex = tabs.indexOf(selected).coerceAtLeast(0),
        modifier = Modifier.fillMaxWidth(),
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        contentColor = s.primary,
        edgePadding = 12.dp,
        divider = { androidx.compose.material3.HorizontalDivider(color = s.outlineVariant.copy(alpha = 0.4f)) },
    ) {
        for (t in tabs) {
            val on = t == selected
            androidx.compose.material3.Tab(
                selected = on,
                onClick = {
                    if (!on) {
                        haptic(com.sanobld.laststats.core.M3Haptic.Selection)
                        onSelect(t)
                    }
                },
                selectedContentColor = s.primary,
                unselectedContentColor = s.onSurfaceVariant,
                modifier = Modifier.height(44.dp),
            ) {
                Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(t.icon, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(tx(t.label), style = MaterialTheme.typography.labelLarge, fontWeight = if (on) FontWeight.ExtraBold else FontWeight.SemiBold, maxLines = 1)
                }
            }
        }
    }
}
