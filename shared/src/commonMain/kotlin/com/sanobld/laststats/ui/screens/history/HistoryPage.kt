package com.sanobld.laststats.ui.screens.history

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.collectAsState
import com.sanobld.laststats.data.remote.LastFmService
import com.sanobld.laststats.domain.DayTrack
import com.sanobld.laststats.domain.HistoryEngine
import com.sanobld.laststats.domain.LibraryMerge
import com.sanobld.laststats.ui.components.M3AppBar
import com.sanobld.laststats.ui.components.M3Corners
import com.sanobld.laststats.ui.components.M3DatePickerDialog
import com.sanobld.laststats.ui.components.M3EmptyState
import com.sanobld.laststats.ui.components.M3LabelButton
import com.sanobld.laststats.ui.components.M3NetImage
import com.sanobld.laststats.ui.components.M3Refresh
import com.sanobld.laststats.ui.components.M3TabSwitch
import com.sanobld.laststats.ui.components.M3TonalButton
import com.sanobld.laststats.ui.components.SkeletonLayout
import com.sanobld.laststats.ui.components.SkeletonList
import com.sanobld.laststats.ui.components.rememberResolvedImage
import com.sanobld.laststats.ui.components.showTrackMenu
import com.sanobld.laststats.ui.navigation.DetailLauncher
import com.sanobld.laststats.ui.screens.charts.ChartHead
import com.sanobld.laststats.ui.screens.charts.chartCard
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
    val isToday = state.date == vm.today()
    val hasData = !state.loading && state.error == null && state.tracks.isNotEmpty()
    val known = remember(username, state.tracks.size) { LibraryMerge.knownSync(username) }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, top = 12.dp, end = 16.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(L.historyTitle, Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = s.primary)
            FilledTonalIconButton(onClick = { vm.load() }, modifier = Modifier.size(44.dp)) { Icon(Icons.Rounded.Refresh, null, Modifier.size(22.dp)) }
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            M3TonalButton(
                onClick = { haptic(M3Haptic.Selection); vm.prev() }, width = 52.dp, padding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                radius = M3Corners.horizontal(24.dp, 8.dp),
            ) { Icon(Icons.Rounded.ChevronLeft, null, Modifier.align(Alignment.Center)) }
            Spacer(Modifier.width(2.dp))
            M3TonalButton(onClick = { picking = true }, modifier = Modifier.weight(1f), radius = M3Corners.all(8.dp)) {
                Row(Modifier.align(Alignment.Center), verticalAlignment = Alignment.CenterVertically) {
                    AnimatedContent(dateFmt(state.date), transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(220)) }, label = "date") { t ->
                        Text(t, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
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
                            Icon(Icons.Rounded.Today, null, Modifier.size(18.dp), tint = s.onPrimaryContainer)
                            Spacer(Modifier.width(6.dp))
                            Text(L.historyToday, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = s.onPrimaryContainer)
                        }
                    }
                }
            }
            Spacer(Modifier.width(2.dp))
            M3TonalButton(
                onClick = if (isToday) null else { { haptic(M3Haptic.Selection); vm.next() } }, width = 52.dp,
                padding = androidx.compose.foundation.layout.PaddingValues(0.dp), radius = M3Corners.horizontal(8.dp, 24.dp),
            ) { Icon(Icons.Rounded.ChevronRight, null, Modifier.align(Alignment.Center)) }
        }
        Spacer(Modifier.height(8.dp))
        if (hasData) {
            Text(L.dayLabel(state.date), Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            val pills = remember(state.tracks, known) {
                listOf(
                    Icons.Rounded.Headphones to L.historyScrobbles(state.tracks.size),
                    Icons.Rounded.Mic to L.historyArtistsCount(HistoryEngine.uniqueArtists(state.tracks, known)),
                    Icons.Rounded.Album to L.historyAlbumsCount(HistoryEngine.uniqueAlbums(state.tracks)),
                )
            }
            LazyRow(Modifier.fillMaxWidth().height(32.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(pills) { (ic, label) ->
                    Row(Modifier.clip(RoundedCornerShape(28.dp)).background(s.primary).padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(ic, null, Modifier.size(14.dp), tint = s.onPrimary)
                        Spacer(Modifier.width(6.dp))
                        Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = s.onPrimary)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            M3TabSwitch(
                labels = listOf(L.historyChronological, L.historyList, L.historyStats),
                selectedIndex = tab, onSelect = { tab = it },
                icons = listOf(Icons.Rounded.Timeline, Icons.Rounded.ViewList, Icons.Rounded.BarChart),
            )
        }
        val phase = if (state.loading) 0 else if (state.error != null) 1 else if (state.tracks.isEmpty()) 2 else 3
        AnimatedContent(
            targetState = state.date to phase,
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
                else -> M3Refresh(onRefresh = { vm.reload() }) {
                    when (tab) {
                        0 -> ChronView(state.tracks)
                        1 -> ListView(state.tracks)
                        else -> StatsView(state.tracks)
                    }
                }
            }
        }
    }
    if (picking) {
        M3DatePickerDialog(
            initial = state.date, first = LocalDate(2000, 1, 1), last = vm.today(),
            onDismiss = { picking = false }, onPick = { picking = false; vm.pick(it) }, title = L.historySelectDate,
        )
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
private fun TrackCard(t: DayTrack, showTime: Boolean, showAlbumLine: Boolean) {
    val s = MaterialTheme.colorScheme
    val haptic = rememberHaptics()
    val img by rememberResolvedImage("tracks", t.name, t.artist, t.image)
    val shape = RoundedCornerShape(28.dp)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp).clip(shape).background(rowCardColor())
            .m3Clickable(
                onClick = { haptic(M3Haptic.Light); DetailLauncher.open("tracks", t.name, t.artist) },
                onLongClick = { showTrackMenu(name = t.name, artist = t.artist) },
                shape = shape,
            )
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showTime) {
            Text(HistoryEngine.timeString(t.ts), Modifier.width(40.dp), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, color = s.primary)
            Spacer(Modifier.width(8.dp))
        }
        M3NetImage(url = img, size = 44.dp, seed = t.name + t.artist)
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
        if (!showTime) {
            Spacer(Modifier.width(8.dp))
            Text(HistoryEngine.timeString(t.ts), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, color = s.primary)
        }
    }
}

@Composable
private fun ChronView(tracks: List<DayTrack>) {
    val s = MaterialTheme.colorScheme
    val groups = remember(tracks) { HistoryEngine.byHour(tracks) }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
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
                    Reveal(i) { TrackCard(t, showTime = true, showAlbumLine = true) }
                }
            }
        }
    }
}

@Composable
private fun ListView(tracks: List<DayTrack>) {
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    com.sanobld.laststats.ui.components.ScrollbarBox(
        listState, Modifier.fillMaxSize(), androidx.compose.foundation.layout.PaddingValues(bottom = com.sanobld.laststats.ui.navigation.LocalBottomBarSpace.current),
    ) {
        LazyColumn(Modifier.fillMaxSize(), listState, contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp + com.sanobld.laststats.ui.navigation.LocalBottomBarSpace.current)) {
            itemsIndexed(tracks, key = { i, t -> "l_${t.ts}_${i}_${t.name}" }) { i, t ->
                Reveal(i) { TrackCard(t, showTime = false, showAlbumLine = false) }
            }
        }
    }
}

@Composable
private fun StatsView(tracks: List<DayTrack>) {
    val artists = remember(tracks) { HistoryEngine.topCounts(tracks.map { it.artist }) }
    val albums = remember(tracks) { HistoryEngine.topCounts(tracks.map { it.album }) }
    val names = remember(tracks) { HistoryEngine.topCounts(tracks.map { it.name }) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 24.dp + com.sanobld.laststats.ui.navigation.LocalBottomBarSpace.current)) {
        item { Reveal(0) { StatSection(L.historyTopArtists, Icons.Rounded.Mic, artists) } }
        item { Spacer(Modifier.height(20.dp)); Reveal(4) { StatSection(L.historyTopAlbums, Icons.Rounded.Album, albums) } }
        item { Spacer(Modifier.height(20.dp)); Reveal(9) { StatSection(L.historyTopTracks, Icons.Rounded.MusicNote, names) } }
    }
}

@Composable
private fun StatSection(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, data: List<Pair<String, Int>>) {
    if (data.isEmpty()) return
    val s = MaterialTheme.colorScheme
    val maxV = data.first().second
    Column(Modifier.fillMaxWidth()) {
        ChartHead(title, icon)
        Spacer(Modifier.height(12.dp))
        Column(Modifier.fillMaxWidth().chartCard(s, s.secondaryContainer).padding(12.dp)) {
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(s.primaryContainer).padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(36.dp).background(s.primary, CircleShape), contentAlignment = Alignment.Center) {
                    Text("1", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = s.onPrimary)
                }
                Spacer(Modifier.width(12.dp))
                Text(data.first().first, Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = s.onPrimaryContainer)
                Spacer(Modifier.width(8.dp))
                Box(Modifier.clip(RoundedCornerShape(28.dp)).background(s.tertiaryContainer).padding(horizontal = 10.dp, vertical = 4.dp)) {
                    Text("${data.first().second}×", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold, color = s.onTertiaryContainer)
                }
            }
            for (i in 1 until data.size) {
                val frac = remember { Animatable(0f) }
                LaunchedEffect(data) { frac.animateTo(if (maxV > 0) data[i].second.toFloat() / maxV else 0f, tween(600, easing = FastOutSlowInEasing)) }
                Row(Modifier.fillMaxWidth().padding(start = 6.dp, top = 10.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(26.dp).background(s.surfaceContainerHighest, CircleShape), contentAlignment = Alignment.Center) {
                        Text("${i + 1}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = s.onSurfaceVariant)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(data[i].first, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(5.dp))
                        Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(s.surfaceContainerHighest.copy(alpha = 0.6f))) {
                            Box(
                                Modifier.fillMaxWidth(frac.value.coerceIn(0.03f, 1f)).height(8.dp).clip(RoundedCornerShape(4.dp))
                                    .background(Brush.horizontalGradient(listOf(s.primary.copy(alpha = 0.45f), s.primary))),
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Text("${data[i].second}×", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = s.onSurfaceVariant)
                }
            }
        }
    }
}
