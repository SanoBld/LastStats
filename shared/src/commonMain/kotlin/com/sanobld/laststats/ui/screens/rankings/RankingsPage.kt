package com.sanobld.laststats.ui.screens.rankings

import com.sanobld.laststats.ui.navigation.ScrollTopOnReselect
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.M3Haptic
import com.sanobld.laststats.core.fmtCompact
import com.sanobld.laststats.core.rememberHaptics
import com.sanobld.laststats.core.sanitizeName
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.ScrobblesStore
import kotlinx.datetime.todayIn
import com.sanobld.laststats.data.local.collectAsState
import com.sanobld.laststats.data.remote.LastFmService
import com.sanobld.laststats.data.repository.ScrobblesRepository
import com.sanobld.laststats.ui.components.M3Chip
import com.sanobld.laststats.ui.components.M3EmptyState
import com.sanobld.laststats.ui.components.M3LabelButton
import com.sanobld.laststats.ui.components.M3Loader
import com.sanobld.laststats.ui.components.M3NetImage
import com.sanobld.laststats.ui.components.M3TabSwitch
import com.sanobld.laststats.ui.components.SkeletonLayout
import com.sanobld.laststats.ui.components.SkeletonList
import com.sanobld.laststats.ui.components.rememberResolvedImage
import com.sanobld.laststats.ui.components.showTrackMenu
import com.sanobld.laststats.ui.navigation.DetailLauncher
import com.sanobld.laststats.ui.screens.charts.ChartHead
import com.sanobld.laststats.ui.theme.m3Clickable
import kotlinx.coroutines.flow.distinctUntilChanged

private val TYPES = listOf("artists", "albums", "tracks")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RankingsPage() {
    val settings = AppContainer.instance.settings
    val username by settings.collectAsState(Prefs.username)
    val apiKey by settings.collectAsState(Prefs.apiKey)
    val secret by settings.collectAsState(Prefs.secretKey)
    val sessionKey by settings.collectAsState(Prefs.sessionKey)
    val scope = rememberCoroutineScope()
    val haptic = rememberHaptics()
    val service = remember(username, apiKey, secret, sessionKey) { LastFmService(apiKey, username, secret, sessionKey) }
    val lists = remember(service) { TYPES.map { RankList(it, service, scope) } }
    var tab by remember { mutableStateOf(0) }
    // Opens on the latest year (the one being lived, or the last one with plays); "All years" stays one tap away
    var year by remember {
        mutableStateOf<Int?>(
            ScrobblesRepository.localYears().maxOrNull()
                ?: kotlinx.datetime.Clock.System.todayIn(kotlinx.datetime.TimeZone.currentSystemDefault()).year,
        )
    }
    var month by remember { mutableStateOf(0) }
    var picking by remember { mutableStateOf(false) }
    val progress by ScrobblesRepository.progress.collectFlowAsState()
    val years = remember(progress.loaded, progress.finished) { ScrobblesRepository.localYears().reversed() }

    LaunchedEffect(lists, year, month) {
        for (l in lists) l.load(year, month)
    }
    val s = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, top = 12.dp, end = 16.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(L.rankingsTitle, Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = s.primary)
            M3Chip(
                label = if (year == null) L.rankingsAllYears else if (month == 0) "$year" else "${L.cap(L.monthsFull.getOrElse(month) { "" })} $year",
                selected = year != null,
                onSelected = { haptic(M3Haptic.Selection); picking = true },
                icon = Icons.Rounded.CalendarMonth,
            )
        }
        Spacer(Modifier.height(10.dp))
        M3TabSwitch(
            labels = listOf(L.commonArtists, L.commonAlbums, L.commonTracks),
            selectedIndex = tab,
            onSelect = { tab = it },
            icons = listOf(Icons.Rounded.Mic, Icons.Rounded.Album, Icons.Rounded.MusicNote),
        )
        RankBody(TYPES[tab], lists[tab], key = "${TYPES[tab]}_${year}_$month")
    }

    if (picking) {
        ModalBottomSheet(onDismissRequest = { picking = false }) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 28.dp + com.sanobld.laststats.ui.navigation.LocalBottomBarSpace.current)) {
                SheetTitle(L.rankingsAllYears)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (y in listOf(0) + years) {
                        M3Chip(
                            label = if (y == 0) L.rankingsAllYears else "$y",
                            selected = if (y == 0) year == null else y == year,
                            onSelected = { haptic(M3Haptic.Selection); year = if (y == 0) null else y; month = 0 },
                        )
                    }
                }
                if (year != null) {
                    SheetTitle(L.rankingsWholeYear)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (m in 0..12) {
                            M3Chip(
                                label = if (m == 0) L.rankingsWholeYear else L.cap(L.monthsFull.getOrElse(m) { "" }),
                                selected = m == month,
                                onSelected = { haptic(M3Haptic.Selection); month = m },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetTitle(text: String) {
    Text(text, Modifier.padding(start = 4.dp, top = 12.dp, bottom = 8.dp), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun RankBody(type: String, list: RankList, key: String) {
    val state by list.state.collectFlowAsState()
    val s = MaterialTheme.colorScheme
    val phase = if (state.loading) 0 else if (state.error != null) 1 else if (state.items.isEmpty()) 2 else 3
    com.sanobld.laststats.ui.theme.M3Switcher(phase, label = "rank") { p ->
        when (p) {
            0 -> SkeletonList(layout = SkeletonLayout.Ranking)
            1 -> com.sanobld.laststats.ui.components.M3ErrorState(state.error.orEmpty(), onRetry = { list.reload() })
            2 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(L.commonNoResults, color = s.onSurfaceVariant)
            }
            else -> RankListView(type, list, state, key)
        }
    }
}

@Composable
private fun RankListView(type: String, list: RankList, state: RankListState, key: String) {
    val items = state.items
    val listState = rememberLazyListState()
    ScrollTopOnReselect(listState)
    val hasPodium = items.size >= 3
    val offset = if (hasPodium) 3 else 0
    LaunchedEffect(listState, list) {
        snapshotFlow { val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0; last >= listState.layoutInfo.totalItemsCount - 4 }
            .distinctUntilChanged()
            .collect { if (it) list.loadMore() }
    }
    com.sanobld.laststats.ui.components.ScrollbarBox(
        listState, Modifier.fillMaxSize(), androidx.compose.foundation.layout.PaddingValues(bottom = com.sanobld.laststats.ui.navigation.LocalBottomBarSpace.current),
    ) {
        LazyColumn(Modifier.fillMaxSize(), listState, contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = com.sanobld.laststats.ui.navigation.LocalBottomBarSpace.current)) {
            if (hasPodium) {
                item(key = "podium_$key") { com.sanobld.laststats.ui.theme.M3Reveal { Podium(items.take(3), type) } }
            }
            itemsIndexed(items.drop(offset), key = { i, it -> "${i + offset}_${it.name}_${it.artist}" }) { i, item ->
                // Rows slide to their new place when the list changes (Metrolist animateItem)
                Box(Modifier.animateItem()) {
                    com.sanobld.laststats.ui.theme.M3Reveal(delayMs = if (i < 12) i * 30 else 0) { RankTile(type, item, i + offset) }
                }
            }
            item(key = "more") {
                Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                    if (state.loadingMore) M3Loader()
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RankTile(type: String, item: RankItem, index: Int) {
    val s = MaterialTheme.colorScheme
    val haptic = rememberHaptics()
    val name = sanitizeName(item.name)
    val artist = sanitizeName(item.artist)
    val img by rememberResolvedImage(type, item.name, item.artist, item.image)
    val plays = "${fmtCompact(item.plays)} ${L.commonPlays}"
    val reveal = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay((index * 25L).coerceAtMost(250L))
        reveal.animateTo(1f, tween(300, easing = FastOutSlowInEasing))
    }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 1.dp)
            .graphicsReveal(reveal.value)
            .clip(RoundedCornerShape(20.dp))
            .m3Clickable(
                onClick = { haptic(M3Haptic.Light); DetailLauncher.open(type, item.name, item.artist) },
                onLongClick = { showTrackMenu(name = item.name, artist = item.artist, type = type) },
                shape = RoundedCornerShape(20.dp),
            )
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("${index + 1}", Modifier.width(34.dp), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = s.primary)
        M3NetImage(url = img, size = 52.dp, seed = item.name + item.artist, label = item.name)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Text(
                if (type != "artists" && artist.isNotEmpty()) "$artist · $plays" else plays,
                maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant,
            )
        }
    }
}

private fun Modifier.graphicsReveal(p: Float): Modifier = this.graphicsLayer {
    alpha = p
    translationY = (1f - p) * 24f
}

@Composable
private fun Podium(items: List<RankItem>, type: String) {
    val s = MaterialTheme.colorScheme
    val haptic = rememberHaptics()
    val order = listOf(1, 0, 2)
    val heights = listOf(96.dp, 128.dp, 78.dp)
    val sizes = listOf(56.dp, 68.dp, 48.dp)
    val shapes = listOf(0, 2, 7)
    val ladder = com.sanobld.laststats.ui.theme.podiumColors(s)
    val bars = ladder.map { it.first }
    val barsOn = ladder.map { it.second }
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 4.dp)) {
        ChartHead(L.rankingsPodium, Icons.Rounded.EmojiEvents)
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            for (col in 0 until 3) {
                val di = order[col]
                val item = items[di]
                val name = sanitizeName(item.name)
                val art = if (type != "artists") sanitizeName(item.artist) else ""
                val img by rememberResolvedImage(type, item.name, item.artist, item.image)
                val h = remember { Animatable(0f) }
                LaunchedEffect(Unit) { h.animateTo(1f, tween(550 + col * 80, easing = FastOutSlowInEasing)) }
                Column(
                    Modifier.weight(1f).padding(horizontal = 5.dp).clip(RoundedCornerShape(20.dp))
                        .m3Clickable(onClick = { haptic(M3Haptic.Light); DetailLauncher.open(type, item.name, item.artist) }, shape = RoundedCornerShape(20.dp)),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom,
                ) {
                    Box {
                        // One shape only: a shaped box around an already shaped image cut both shapes into a
                        // jagged outline that is not a Material shape
                        M3NetImage(url = img, size = sizes[col], seed = item.name, shapeIndex = shapes[col])
                        Box(
                            Modifier.align(Alignment.BottomEnd).size(22.dp).background(s.surface, CircleShape).padding(2.dp).background(s.primary, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) { com.sanobld.laststats.ui.components.BadgeNumber("${di + 1}", s.onPrimary) }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    if (art.isNotEmpty()) Text(art, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, fontSize = 10.sp, color = s.onSurfaceVariant)
                    Text("${fmtCompact(item.plays)} ${L.commonPlays}", fontSize = 10.sp, color = s.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    // Podium step: rank number inside, first place in the vivid primary colour.
                    Box(
                        Modifier.fillMaxWidth().height(heights[col] * h.value)
                            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 8.dp, bottomEnd = 8.dp))
                            .background(bars[di]),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        Text(
                            "${di + 1}",
                            Modifier.padding(top = 10.dp).graphicsLayer { alpha = h.value.coerceIn(0f, 1f) },
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Black,
                            color = barsOn[di],
                        )
                    }
                }
            }
        }
    }
}
