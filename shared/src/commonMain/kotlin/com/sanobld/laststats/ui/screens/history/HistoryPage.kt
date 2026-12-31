package com.sanobld.laststats.ui.screens.history

import com.sanobld.laststats.ui.navigation.ScrollTopOnReselect
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState as collectFlowAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.M3Haptic
import com.sanobld.laststats.core.rememberHaptics
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.ScrobblesStore
import com.sanobld.laststats.data.local.collectAsState
import com.sanobld.laststats.data.remote.LastFmService
import com.sanobld.laststats.domain.DayTrack
import com.sanobld.laststats.domain.HistoryEngine
import com.sanobld.laststats.domain.LibraryMerge
import com.sanobld.laststats.domain.PeriodStats
import com.sanobld.laststats.domain.PeriodStatsEngine
import com.sanobld.laststats.domain.StatScope
import com.sanobld.laststats.ui.components.M3AppBar
import com.sanobld.laststats.ui.components.M3Corners
import com.sanobld.laststats.ui.components.M3DatePickerDialog
import com.sanobld.laststats.ui.components.M3FilterGroup
import com.sanobld.laststats.ui.components.M3NetImage
import com.sanobld.laststats.ui.components.M3Refresh
import com.sanobld.laststats.ui.components.M3TabSwitch
import com.sanobld.laststats.ui.components.M3TonalButton
import com.sanobld.laststats.ui.components.SkeletonLayout
import com.sanobld.laststats.ui.components.SkeletonList
import com.sanobld.laststats.ui.components.rememberResolvedImage
import com.sanobld.laststats.ui.components.showTrackMenu
import com.sanobld.laststats.ui.navigation.DetailLauncher
import com.sanobld.laststats.ui.screens.charts.NoDataCard
import com.sanobld.laststats.ui.theme.m3Clickable
import kotlinx.coroutines.delay
import kotlinx.datetime.LocalDate

private fun dateFmt(d: LocalDate): String =
    "${d.dayOfMonth.toString().padStart(2, '0')}/${d.monthNumber.toString().padStart(2, '0')}/${d.year}"

@Composable
fun HistoryPage() {
    val settings = AppContainer.instance.settings
    val username by settings.collectAsState(Prefs.username)
    val apiKey by settings.collectAsState(Prefs.apiKey)
    val secret by settings.collectAsState(Prefs.secretKey)
    val sessionKey by settings.collectAsState(Prefs.sessionKey)
    val scope = rememberCoroutineScope()
    val vm = remember(username, apiKey, secret, sessionKey) { HistoryViewModel(LastFmService(apiKey, username, secret, sessionKey), scope) }
    DisposableEffect(vm) {
        vm.start()
        onDispose { vm.stop() }
    }
    val state by vm.state.collectFlowAsState()
    val s = MaterialTheme.colorScheme
    val haptic = rememberHaptics()
    var tab by remember { mutableStateOf(0) }
    var picking by remember { mutableStateOf(false) }
    // The lists show one day; the statistics can cover a longer period, and the arrows then move by it
    var picked by remember { mutableStateOf(StatScope.Day) }
    val onStats = tab == 2
    val narrow = with(androidx.compose.ui.platform.LocalDensity.current) { androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.width.toDp() } < 420.dp
    val span = if (onStats) picked else StatScope.Day
    val isToday = PeriodStatsEngine.range(span, state.date) == PeriodStatsEngine.range(span, vm.today())
    val hasData = !state.loading && state.error == null && state.tracks.isNotEmpty()
    val known = remember(username, state.tracks.size) { LibraryMerge.knownSync(username) }
    val revision by ScrobblesStore.revision.collectFlowAsState()
    // Tracks never played before this day
    val firsts by produceState(emptySet<String>(), state.date, state.tracks, revision) {
        value = if (state.loading) emptySet() else vm.firstPlays(state.date, state.tracks)
    }
    var statsMissing by remember { mutableStateOf(false) }
    val stats by produceState<PeriodStats?>(null, onStats, picked, state.date, state.tracks, state.loading, revision) {
        // A day waits for its own list: the one of the day before stays on screen for a moment
        if (!onStats || (picked == StatScope.Day && !hasData)) return@produceState
        val r = vm.stats(picked, state.date, state.tracks)
        statsMissing = r == null
        if (r == null || r.plays > 0 || picked != StatScope.Day) value = r
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, top = 12.dp, end = 16.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(L.historyTitle, Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = s.primary)
            FilledTonalIconButton(onClick = { vm.load() }, modifier = Modifier.size(44.dp)) { Icon(Icons.Rounded.Refresh, null, Modifier.size(22.dp)) }
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            M3TonalButton(
                onClick = { haptic(M3Haptic.Selection); vm.move(span, -1) }, width = 52.dp, padding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                radius = M3Corners.horizontal(24.dp, 8.dp),
            ) { Icon(Icons.Rounded.ChevronLeft, null, Modifier.align(Alignment.Center)) }
            Spacer(Modifier.width(2.dp))
            M3TonalButton(onClick = { picking = true }, modifier = Modifier.weight(1f), radius = M3Corners.all(8.dp)) {
                Row(Modifier.align(Alignment.Center), verticalAlignment = Alignment.CenterVertically) {
                    AnimatedContent(periodLabel(span, state.date, dateFmt(state.date)), transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(220)) }, label = "date") { t ->
                        Text(t, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                    }
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.Rounded.CalendarMonth, null, Modifier.size(18.dp), tint = s.primary)
                }
            }
            AnimatedVisibility(!isToday) {
                Row {
                    Spacer(Modifier.width(2.dp))
                    M3TonalButton(onClick = { haptic(M3Haptic.Selection); vm.goToday() }, color = s.primaryContainer, radius = M3Corners.all(8.dp)) {
                        Row(Modifier.align(Alignment.Center), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Today, L.historyToday, Modifier.size(18.dp), tint = s.onPrimaryContainer)
                            // A phone keeps the icon only, so that the date stays on one line
                            if (!narrow) {
                                Spacer(Modifier.width(6.dp))
                                Text(L.historyToday, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = s.onPrimaryContainer)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.width(2.dp))
            M3TonalButton(
                onClick = if (isToday) null else { { haptic(M3Haptic.Selection); vm.move(span, 1) } }, width = 52.dp,
                padding = androidx.compose.foundation.layout.PaddingValues(0.dp), radius = M3Corners.horizontal(8.dp, 24.dp),
            ) { Icon(Icons.Rounded.ChevronRight, null, Modifier.align(Alignment.Center)) }
        }
        Spacer(Modifier.height(8.dp))
        M3TabSwitch(
            labels = listOf(L.historyChronological, L.historyList, L.historyStats),
            selectedIndex = tab, onSelect = { tab = it },
            icons = listOf(Icons.Rounded.Timeline, Icons.Rounded.ViewList, Icons.Rounded.BarChart),
        )
        AnimatedContent(
            targetState = if (onStats) 2 else if (hasData) 1 else 0,
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(150)) },
            label = "histHead",
        ) { head ->
            when (head) {
                2 -> M3FilterGroup(
                    options = StatScope.entries, selected = picked, onSelected = { picked = it }, label = { scopeLabel(it) },
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                )
                1 -> DayHeader(state, known, firsts.size)
                else -> Box(Modifier.fillMaxWidth())
            }
        }
        val phase = if (state.loading) 0 else if (state.error != null) 1 else if (state.tracks.isEmpty()) 2 else 3
        // A longer period does not depend on the plays of the day picked
        val shown = if (onStats && (phase == 3 || picked != StatScope.Day)) 4 else phase
        AnimatedContent(
            targetState = (if (shown == 4) null else state.date) to shown,
            // Clipped: rows sliding in or pulled down no longer run over the header and the tabs
            modifier = Modifier.fillMaxWidth().weight(1f).clipToBounds(),
            transitionSpec = {
                val dir = state.direction
                if (dir == 0) fadeIn(tween(300)) togetherWith fadeOut(tween(300))
                else (slideInHorizontally(tween(300)) { it * dir / 4 } + fadeIn(tween(300))) togetherWith
                    (slideOutHorizontally(tween(300)) { -it * dir / 4 } + fadeOut(tween(200)))
            },
            label = "hist",
        ) { (_, p) ->
            when (p) {
                0 -> SkeletonList(layout = SkeletonLayout.History)
                1 -> com.sanobld.laststats.ui.components.M3ErrorState(state.error.orEmpty(), onRetry = { vm.load() })
                2 -> Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Icon(Icons.Rounded.MusicOff, null, Modifier.size(48.dp), tint = s.onSurfaceVariant.copy(alpha = 0.35f))
                    Spacer(Modifier.height(12.dp))
                    Text(L.historyNoTracks, style = MaterialTheme.typography.bodyMedium, color = s.onSurfaceVariant)
                }
                3 -> M3Refresh(onRefresh = { vm.reload() }) {
                    if (tab == 0) ChronView(state.tracks, firsts) else ListView(state.tracks, firsts)
                }
                // A day picked inside a longer period opens on its own statistics
                else -> StatsBody(stats, statsMissing, state, vm) { picked = StatScope.Day; vm.pick(it) }
            }
        }
    }
    if (picking) {
        M3DatePickerDialog(
            initial = state.date, first = LocalDate(2000, 1, 1), last = vm.today(),
            onDismiss = { picking = false }, onPick = { picking = false; vm.pick(it) }, title = L.historySelectDate,
            marks = { y, m -> vm.daysWithPlays(y, m) },
            markedYears = (ScrobblesStore.getCachedYears().filter { (ScrobblesStore.yearSize(it) ?: 0) > 0 } + com.sanobld.laststats.data.local.ImportedPlaysStore.years()).toSet(),
        )
    }
}

/** The day in full, then what it holds. */
@Composable
private fun DayHeader(state: HistoryState, known: Set<String>, newTracks: Int) {
    val s = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth()) {
        Text(L.dayLabel(state.date), Modifier.fillMaxWidth().padding(horizontal = 16.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        val pills = remember(state.tracks, known, newTracks) {
            listOfNotNull(
                Icons.Rounded.Headphones to L.historyScrobbles(state.tracks.size),
                Icons.Rounded.Mic to L.historyArtistsCount(HistoryEngine.uniqueArtists(state.tracks, known)),
                Icons.Rounded.Album to L.historyAlbumsCount(HistoryEngine.uniqueAlbums(state.tracks)),
                if (newTracks > 0) Icons.Rounded.AutoAwesome to "${tx("hs_new_tracks")} · $newTracks" else null,
            )
        }
        // Centred while they fit, slid from side to side when they do not
        LazyRow(Modifier.fillMaxWidth().height(32.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
            items(pills) { (ic, label) ->
                Row(Modifier.clip(RoundedCornerShape(28.dp)).background(s.primary).padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(ic, null, Modifier.size(14.dp), tint = s.onPrimary)
                    Spacer(Modifier.width(6.dp))
                    Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = s.onPrimary)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
    }
}

/** The statistics tab: slides to the side when the period changes. */
@Composable
private fun StatsBody(stats: PeriodStats?, missing: Boolean, state: HistoryState, vm: HistoryViewModel, onPick: (LocalDate) -> Unit) {
    if (missing) {
        Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.TopCenter) {
            NoDataCard(state.date.year, { vm.downloadHistory() })
        }
        return
    }
    AnimatedContent(
        stats,
        transitionSpec = {
            val dir = targetState?.from.let { b -> initialState?.from.let { a -> if (a == null || b == null || initialState?.scope != targetState?.scope) 0 else b.compareTo(a) } }.coerceIn(-1, 1)
            if (dir == 0) fadeIn(tween(300)) togetherWith fadeOut(tween(200))
            else (slideInHorizontally(tween(300)) { it * dir / 4 } + fadeIn(tween(300))) togetherWith
                (slideOutHorizontally(tween(300)) { -it * dir / 4 } + fadeOut(tween(200)))
        },
        contentKey = { it?.let { p -> p.scope to p.from } },
        label = "histStats",
    ) { p ->
        if (p == null) SkeletonList(layout = SkeletonLayout.History)
        else M3Refresh(onRefresh = { vm.reload() }) { HistoryStatsView(p, onPick) }
    }
}

@Composable
private fun Reveal(index: Int, content: @Composable () -> Unit) {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay((index * 20L).coerceAtMost(200L))
        a.animateTo(1f, tween(300, easing = FastOutSlowInEasing))
    }
    Box(Modifier.graphicsLayer { alpha = a.value; translationY = (1f - a.value) * 20f }) { content() }
}

@Composable
private fun rowCardColor() = MaterialTheme.colorScheme.let { lerp(it.primaryContainer, it.surface, 0.55f) }

@Composable
private fun TrackCard(t: DayTrack, showTime: Boolean, showAlbumLine: Boolean, first: Boolean = false) {
    val s = MaterialTheme.colorScheme
    val haptic = rememberHaptics()
    val img by rememberResolvedImage("tracks", t.name, t.artist, t.image)
    val shape = RoundedCornerShape(28.dp)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp).m3Clickable(
                onClick = { haptic(M3Haptic.Light); DetailLauncher.open("tracks", t.name, t.artist) },
                onLongClick = { showTrackMenu(name = t.name, artist = t.artist) },
                shape = shape,
            ).clip(shape).background(rowCardColor())
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showTime) {
            Text(HistoryEngine.timeString(t.ts), Modifier.width(40.dp), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, color = s.primary)
            Spacer(Modifier.width(8.dp))
        }
        M3NetImage(url = img, size = 44.dp, seed = t.name + t.artist, label = t.name)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(t.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(
                if (!showAlbumLine && t.album.isNotEmpty()) "${t.artist} · ${t.album}" else t.artist,
                maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant,
            )
            if (showAlbumLine && t.album.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Album, null, Modifier.size(11.dp), tint = s.onSurfaceVariant.copy(alpha = 0.6f))
                    Spacer(Modifier.width(3.dp))
                    Text(t.album, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 11.sp, color = s.onSurfaceVariant.copy(alpha = 0.7f))
                }
            }
        }
        if (first) {
            // First play ever of this track
            Spacer(Modifier.width(8.dp))
            Row(
                Modifier.clip(RoundedCornerShape(50)).background(s.tertiaryContainer).padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(12.dp), tint = s.onTertiaryContainer)
                Spacer(Modifier.width(4.dp))
                Text(tx("hs_new_badge"), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = s.onTertiaryContainer, maxLines = 1)
            }
        }
        if (!showTime) {
            Spacer(Modifier.width(8.dp))
            Text(HistoryEngine.timeString(t.ts), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, color = s.primary)
        }
    }
}

@Composable
private fun rememberFirstTimes(tracks: List<DayTrack>, firsts: Set<String>): Set<Pair<Long, String>> = remember(tracks, firsts) {
    // Played several times that day: only the first play of the day is the first ever
    val left = firsts.toHashSet()
    tracks.sortedBy { it.ts }.mapNotNullTo(HashSet()) { t ->
        val key = PeriodStatsEngine.trackKey(t.name, t.artist)
        if (left.remove(key)) t.ts to t.name else null
    }
}

@Composable
private fun ChronView(tracks: List<DayTrack>, firsts: Set<String>) {
    val firstTimes = rememberFirstTimes(tracks, firsts)
    val s = MaterialTheme.colorScheme
    val groups = remember(tracks) { HistoryEngine.byHour(tracks) }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    ScrollTopOnReselect(listState)
    com.sanobld.laststats.ui.components.ScrollbarBox(
        listState, Modifier.fillMaxSize(), androidx.compose.foundation.layout.PaddingValues(bottom = com.sanobld.laststats.ui.navigation.LocalBottomBarSpace.current),
    ) {
        LazyColumn(Modifier.fillMaxSize(), listState, contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp + com.sanobld.laststats.ui.navigation.LocalBottomBarSpace.current)) {
            groups.forEachIndexed { gi, (hour, list) ->
                item(key = "h_$hour") {
                    Row(Modifier.fillMaxWidth().padding(start = 16.dp, top = if (gi > 0) 16.dp else 10.dp, end = 16.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.clip(RoundedCornerShape(topStart = 18.dp, topEnd = 8.dp, bottomEnd = 18.dp, bottomStart = 8.dp)).background(s.primary)
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                        ) { Text(hour, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = s.onPrimary) }
                        Spacer(Modifier.width(10.dp))
                        Text("${list.size} ${L.historyHourTracks}${if (list.size > 1) "s" else ""}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = s.primary)
                    }
                }
                itemsIndexed(list, key = { i, t -> "t_${hour}_${t.ts}_${i}_${t.name}" }) { i, t ->
                    Reveal(i) { TrackCard(t, showTime = true, showAlbumLine = true, first = (t.ts to t.name) in firstTimes) }
                }
            }
        }
    }
}

@Composable
private fun ListView(tracks: List<DayTrack>, firsts: Set<String>) {
    val firstTimes = rememberFirstTimes(tracks, firsts)
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    ScrollTopOnReselect(listState)
    com.sanobld.laststats.ui.components.ScrollbarBox(
        listState, Modifier.fillMaxSize(), androidx.compose.foundation.layout.PaddingValues(bottom = com.sanobld.laststats.ui.navigation.LocalBottomBarSpace.current),
    ) {
        LazyColumn(Modifier.fillMaxSize(), listState, contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp + com.sanobld.laststats.ui.navigation.LocalBottomBarSpace.current)) {
            itemsIndexed(tracks, key = { i, t -> "l_${t.ts}_${i}_${t.name}" }) { i, t ->
                Reveal(i) { TrackCard(t, showTime = false, showAlbumLine = false, first = (t.ts to t.name) in firstTimes) }
            }
        }
    }
}
