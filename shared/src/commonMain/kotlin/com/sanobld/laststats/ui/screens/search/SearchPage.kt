package com.sanobld.laststats.ui.screens.search

import com.sanobld.laststats.ui.navigation.ScrollTopOnReselect
import com.sanobld.laststats.ui.theme.leaveOnOutsideTouch
import androidx.compose.ui.unit.sp
import androidx.compose.animation.animateContentSize
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NorthWest
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState as collectFlowAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.M3Haptic
import com.sanobld.laststats.core.fmtCompact
import com.sanobld.laststats.core.rememberHaptics
import com.sanobld.laststats.core.sanitizeName
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.collectAsState
import com.sanobld.laststats.data.remote.LastFmService
import com.sanobld.laststats.domain.RecentItem
import com.sanobld.laststats.domain.SearchEngine
import com.sanobld.laststats.domain.SearchHit
import com.sanobld.laststats.domain.SearchTab
import com.sanobld.laststats.ui.components.M3CookieBadge
import com.sanobld.laststats.ui.components.M3EmptyState
import com.sanobld.laststats.ui.components.M3LabelButton
import com.sanobld.laststats.ui.components.M3LoadingIndicator
import com.sanobld.laststats.ui.components.M3NetImage
import com.sanobld.laststats.ui.components.SkeletonLayout
import com.sanobld.laststats.ui.components.SkeletonList
import com.sanobld.laststats.ui.components.rememberResolvedImage
import com.sanobld.laststats.ui.navigation.DetailLauncher
import com.sanobld.laststats.ui.navigation.FoldersLauncher
import com.sanobld.laststats.ui.navigation.ProfileLauncher
import com.sanobld.laststats.ui.theme.m3Clickable
import com.sanobld.laststats.ui.screens.detail.openConcerts
import androidx.compose.material.icons.rounded.ConfirmationNumber
import kotlinx.coroutines.flow.distinctUntilChanged

private fun typeOf(cat: Int): String = when (cat) {
    SearchTab.ARTISTS -> "artists"
    SearchTab.ALBUMS -> "albums"
    else -> "tracks"
}

@Composable
fun SearchPage() {
    val settings = AppContainer.instance.settings
    val username by settings.collectAsState(Prefs.username)
    val apiKey by settings.collectAsState(Prefs.apiKey)
    val secret by settings.collectAsState(Prefs.secretKey)
    val sessionKey by settings.collectAsState(Prefs.sessionKey)
    val scope = rememberCoroutineScope()
    val vm = remember(username, apiKey, secret, sessionKey) { SearchViewModel(LastFmService(apiKey, username, secret, sessionKey), settings, scope) }
    val state by vm.state.collectFlowAsState()
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val haptic = rememberHaptics()
    val nav = com.sanobld.laststats.ui.navigation.currentNav()
    val q = state.query.trim()
    val showResults = q.isNotEmpty() && state.submitted

    fun openHit(h: SearchHit) {
        focusManager.clearFocus()
        haptic(M3Haptic.Light)
        if (h.cat == SearchTab.PROFILES) {
            ProfileLauncher.open(h.name)
        } else {
            vm.remember(RecentItem(typeOf(h.cat), h.name, h.artist, h.image))
            DetailLauncher.open(typeOf(h.cat), h.name, h.artist)
        }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Spacer(Modifier.height(12.dp))
        SearchBar(state, vm, focus, focusManager) {
            focusManager.clearFocus()
            openConcerts(LastFmService(apiKey, username, secret, sessionKey), nav)
        }
        if (showResults) {
            Spacer(Modifier.height(12.dp))
            Rail(state.tab) { haptic(M3Haptic.Selection); vm.switchTab(it) }
        }
        Spacer(Modifier.height(8.dp))
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (showResults) Results(state, vm, ::openHit, focusManager)
            else Home(state, vm, q, ::openHit, focus)
        }
    }
}

@Composable
private fun SearchBar(state: SearchState, vm: SearchViewModel, focus: FocusRequester, focusManager: androidx.compose.ui.focus.FocusManager, onConcerts: () -> Unit) {
    val s = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(56.dp).clip(RoundedCornerShape(28.dp))
            .background(lerp(s.surfaceContainerHigh, s.primaryContainer, 0.5f)).padding(start = 18.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (state.submitted) {
            Icon(Icons.Rounded.ArrowBack, null, Modifier.m3Clickable(onClick = { vm.setSubmitted(false); focus.requestFocus() }, shape = CircleShape), tint = s.primary)
        } else {
            Icon(Icons.Rounded.Search, null, tint = s.primary)
        }
        Spacer(Modifier.width(12.dp))
        Box(Modifier.weight(1f)) {
            if (state.query.isEmpty()) {
                Text(L.searchHintBar, style = MaterialTheme.typography.bodyLarge, color = s.onSurfaceVariant.copy(alpha = 0.8f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            BasicTextField(
                value = state.query,
                onValueChange = { vm.onChanged(it) },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.merge(TextStyle(color = s.onSurface, fontWeight = FontWeight.SemiBold)),
                cursorBrush = SolidColor(s.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { vm.submit(state.query); focusManager.clearFocus() }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus).leaveOnOutsideTouch(),
            )
        }
        if (state.searching) {
            M3LoadingIndicator(size = 28.dp, modifier = Modifier.padding(horizontal = 8.dp))
        }
        if (state.query.isEmpty()) {
            IconButton(onClick = onConcerts) { Icon(Icons.Rounded.ConfirmationNumber, tx("dt_concerts_t"), tint = s.primary) }
            IconButton(onClick = { FoldersLauncher.open() }) { Icon(Icons.Rounded.Folder, L.searchFolders, tint = s.primary) }
        } else {
            IconButton(onClick = { vm.clear(); focus.requestFocus() }) { Icon(Icons.Rounded.Close, null, tint = s.primary) }
        }
    }
}

@Composable
private fun Rail(tab: Int, onSelect: (Int) -> Unit) {
    val tabs = listOf(
        Triple(SearchTab.ALL, L.searchAll, Icons.Rounded.Apps),
        Triple(SearchTab.PROFILES, L.searchProfiles, Icons.Rounded.Person),
        Triple(SearchTab.ARTISTS, L.commonArtists, Icons.Rounded.Mic),
        Triple(SearchTab.ALBUMS, L.commonAlbums, Icons.Rounded.Album),
        Triple(SearchTab.TRACKS, L.commonTracks, Icons.Rounded.MusicNote),
    )
    com.sanobld.laststats.ui.components.M3FilterGroup(
        options = tabs,
        selected = tabs.firstOrNull { it.first == tab },
        onSelected = { onSelect(it.first) },
        label = { it.second },
        icon = { it.third },
    )
}

/** "You: 73 plays" on a result the user already listens to. */
@Composable
private fun MinePill(mine: Long) {
    val s = MaterialTheme.colorScheme
    Row(
        Modifier.padding(top = 3.dp).clip(RoundedCornerShape(10.dp)).background(s.tertiaryContainer).padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Headphones, null, Modifier.size(12.dp), tint = s.onTertiaryContainer)
        Spacer(Modifier.width(4.dp))
        Text(tx("sr_mine", mapOf("n" to fmtCompact(mine))), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = s.onTertiaryContainer, maxLines = 1)
    }
}

@Composable
private fun SectionTitle(text: String, onClear: (() -> Unit)? = null) {
    val s = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(start = 4.dp, top = 14.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = s.primary)
        if (onClear != null) IconButton(onClick = onClear) { Icon(Icons.Rounded.Close, null, tint = s.onSurfaceVariant) }
    }
}

@Composable
private fun cardColor() = MaterialTheme.colorScheme.let { lerp(it.primaryContainer, it.surface, 0.55f) }

@Composable
private fun HitRow(
    hit: SearchHit, rank: String = "", plain: Boolean = false, showListeners: Boolean = false,
    fav: Boolean = false, onFav: () -> Unit = {}, onOpen: (SearchHit) -> Unit,
) {
    val s = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(if (plain) 16.dp else 22.dp)
    val mod = Modifier.fillMaxWidth().then(if (plain) Modifier else Modifier.padding(vertical = 3.dp)).clip(shape)
        .then(if (plain) Modifier else Modifier.m3Clickable(onClick = { onOpen(hit) }, shape = shape).background(cardColor()))
        .padding(horizontal = 8.dp, vertical = if (plain) 4.dp else 6.dp)
    Row(mod, verticalAlignment = Alignment.CenterVertically) {
        if (rank.isNotEmpty()) {
            Text(rank, Modifier.width(30.dp), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = s.primary)
        }
        if (hit.cat == SearchTab.PROFILES) {
            Box(Modifier.size(48.dp).clip(CircleShape).background(s.primaryContainer), contentAlignment = Alignment.Center) {
                if (hit.image.isNotEmpty()) M3NetImage(url = hit.image, size = 48.dp, seed = hit.name)
                else Text(hit.name.take(1).uppercase().ifEmpty { "?" }, color = s.primary, fontWeight = FontWeight.Black)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(hit.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                if (hit.plays > 0) Text("${fmtCompact(hit.plays)} ${L.commonPlays}", maxLines = 1, style = MaterialTheme.typography.labelSmall, color = s.onSurfaceVariant)
            }
            IconButton(onClick = onFav) {
                Icon(if (fav) Icons.Rounded.Star else Icons.Rounded.StarOutline, null, tint = if (fav) s.primary else s.onSurfaceVariant)
            }
        } else {
            val img by rememberResolvedImage(typeOf(hit.cat), hit.name, hit.artist, hit.image)
            M3NetImage(url = img, size = 52.dp, seed = hit.name + hit.artist, label = hit.name)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(sanitizeName(hit.name), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                val sub = if (showListeners) "${fmtCompact(hit.listeners)} ${L.commonListeners}" else sanitizeName(hit.artist)
                if (sub.isNotEmpty()) Text(sub, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant)
                if (hit.mine > 0) MinePill(hit.mine)
            }
        }
    }
}

@Composable
private fun Results(state: SearchState, vm: SearchViewModel, onOpen: (SearchHit) -> Unit, focusManager: androidx.compose.ui.focus.FocusManager) {
    val s = MaterialTheme.colorScheme
    val q = state.query.trim()
    val phase = if (state.searching) 0 else if (state.error != null) 1 else 2
    com.sanobld.laststats.ui.theme.M3Switcher(phase, label = "res") { p ->
        when (p) {
            0 -> SkeletonList(layout = SkeletonLayout.Search)
            1 -> com.sanobld.laststats.ui.components.M3ErrorState(state.error.orEmpty(), onRetry = { vm.retry() })
            else -> if (state.tab == SearchTab.ALL) {
                val order = remember(state.all, q) { SearchEngine.sectionOrder(state.all, q) }
                if (order.isEmpty()) NoResults()
                else LazyColumn(Modifier.fillMaxSize(), rememberLazyListState().also { ScrollTopOnReselect(it) }, contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 32.dp + com.sanobld.laststats.ui.navigation.LocalBottomBarSpace.current)) {
                    item(key = "best") { BestCard(state, order.first(), vm, onOpen) }
                    if (state.local.isNotEmpty()) {
                        item(key = "lib_title") { SectionTitle(tx("sr_in_library")) }
                        itemsIndexed(state.local.distinctBy { it.key }, key = { _, it -> "lib_${it.key}" }) { i, h ->
                            com.sanobld.laststats.ui.theme.M3Reveal(delayMs = (i * 30).coerceAtMost(150)) { HitRow(h, onOpen = onOpen) }
                        }
                    }
                    for (c in order) {
                        item(key = "title_$c") {
                            SectionTitle(
                                when (c) {
                                    SearchTab.PROFILES -> L.searchProfiles
                                    SearchTab.ARTISTS -> L.commonArtists
                                    SearchTab.ALBUMS -> L.commonAlbums
                                    else -> L.commonTracks
                                },
                            )
                        }
                        itemsIndexed(state.all[c].orEmpty().distinctBy { it.key }, key = { _, it -> "r_${it.key}" }) { i, h ->
                            com.sanobld.laststats.ui.theme.M3Reveal(delayMs = (i * 30).coerceAtMost(240)) {
                                HitRow(h, fav = h.name in state.favProfiles, onFav = { vm.toggleFav(h.name) }, onOpen = onOpen)
                            }
                        }
                    }
                }
            } else if (state.results.isEmpty()) NoResults()
            else {
                val ls = rememberLazyListState()
                ScrollTopOnReselect(ls)
                LaunchedEffect(ls, vm) {
                    snapshotFlow { ls.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 >= ls.layoutInfo.totalItemsCount - 4 }
                        .distinctUntilChanged().collect { if (it) vm.loadMore() }
                }
                LazyColumn(Modifier.fillMaxSize(), ls, contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = com.sanobld.laststats.ui.navigation.LocalBottomBarSpace.current)) {
                    val rows = state.results.distinctBy { it.key }
                    items(rows.size, key = { "m_${rows[it].key}" }) { i ->
                        val h = rows[i]
                        com.sanobld.laststats.ui.theme.M3Reveal(delayMs = if (i < 10) i * 30 else 0) { HitRow(
                            h, rank = if (h.cat == SearchTab.PROFILES) "" else "${i + 1}", showListeners = h.cat == SearchTab.ARTISTS,
                            fav = h.name in state.favProfiles, onFav = { vm.toggleFav(h.name) }, onOpen = onOpen,
                        ) }
                    }
                    item(key = "more") {
                        Box(Modifier.fillMaxWidth().height(64.dp), contentAlignment = Alignment.Center) {
                            if (state.loadingMore) M3LoadingIndicator(size = 28.dp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NoResults() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(L.commonNoResults, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun BestCard(state: SearchState, topCat: Int, vm: SearchViewModel, onOpen: (SearchHit) -> Unit) {
    val s = MaterialTheme.colorScheme
    val top = state.all[topCat].orEmpty().first()
    val tracks = state.all[SearchTab.TRACKS].orEmpty().drop(if (topCat == SearchTab.TRACKS) 1 else 0).take(3)
    Column(Modifier.fillMaxWidth()) {
        SectionTitle(tx("sr_best"))
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp))
                .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(s.primaryContainer, lerp(s.tertiaryContainer, s.surface, 0.3f))))
                .padding(12.dp),
        ) {
            // The best answer big: picture in a Material shape, name, kind and the user's plays
            val shape = RoundedCornerShape(26.dp)
            Row(
                Modifier.fillMaxWidth().clip(shape).m3Clickable(onClick = { onOpen(top) }, shape = shape).padding(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (top.cat == SearchTab.PROFILES) {
                    Box(Modifier.size(84.dp).clip(CircleShape).background(s.primary.copy(alpha = 0.2f)), contentAlignment = Alignment.Center) {
                        if (top.image.isNotEmpty()) M3NetImage(url = top.image, size = 84.dp, seed = top.name)
                        else Text(top.name.take(1).uppercase().ifEmpty { "?" }, color = s.primary, fontWeight = FontWeight.Black, fontSize = 30.sp)
                    }
                } else {
                    val img by rememberResolvedImage(typeOf(top.cat), top.name, top.artist, top.image)
                    M3NetImage(url = img, size = 84.dp, seed = top.name + top.artist, label = top.name)
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(sanitizeName(top.name), maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, color = s.onPrimaryContainer)
                    val kind = when (top.cat) {
                        SearchTab.PROFILES -> L.searchProfiles
                        SearchTab.ARTISTS -> L.commonArtists
                        SearchTab.ALBUMS -> L.commonAlbums
                        else -> L.commonTracks
                    }
                    Text(
                        if (top.artist.isNotEmpty()) "$kind · ${sanitizeName(top.artist)}" else kind,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium, color = s.onPrimaryContainer.copy(alpha = 0.75f),
                    )
                    if (top.mine > 0) MinePill(top.mine)
                }
                if (top.cat == SearchTab.PROFILES) {
                    val fav = top.name in state.favProfiles
                    IconButton(onClick = { vm.toggleFav(top.name) }) {
                        Icon(if (fav) Icons.Rounded.Star else Icons.Rounded.StarOutline, null, tint = if (fav) s.primary else s.onSurfaceVariant)
                    }
                }
            }
            if (tracks.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(s.surface.copy(alpha = 0.6f)).padding(6.dp)) {
                    for (tr in tracks) HitRow(tr, plain = true, onOpen = onOpen)
                }
            }
        }
    }
}

@Composable
private fun SuggestRow(text: String, history: Boolean, onSubmit: (String) -> Unit, onFill: (String) -> Unit) {
    val s = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().m3Clickable(onClick = { onSubmit(text) }).padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (history) {
            Box(Modifier.padding(8.dp)) { Icon(Icons.Rounded.History, null, tint = s.onSurfaceVariant) }
        } else {
            Box(Modifier.size(40.dp).background(s.primaryContainer, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Search, null, Modifier.size(20.dp), tint = s.primary)
            }
        }
        Spacer(Modifier.width(14.dp))
        Text(text, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        IconButton(onClick = { onFill(text) }) { Icon(Icons.Rounded.NorthWest, null, tint = s.onSurfaceVariant) }
    }
}

@Composable
private fun Home(state: SearchState, vm: SearchViewModel, q: String, onOpen: (SearchHit) -> Unit, focus: FocusRequester) {
    val s = MaterialTheme.colorScheme
    fun fill(t: String) {
        vm.onChanged(t)
        focus.requestFocus()
    }
    if (q.isEmpty()) {
        if (state.recents.isEmpty() && state.recentItems.isEmpty()) {
            EmptyState(state.tab)
            return
        }
        LazyColumn(Modifier.fillMaxSize(), rememberLazyListState().also { ScrollTopOnReselect(it) }, contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp + com.sanobld.laststats.ui.navigation.LocalBottomBarSpace.current)) {
            if (state.recentItems.isNotEmpty()) {
                item { SectionTitle(tx("sr_from_recent"), onClear = { vm.clearRecentItems() }) }
                item {
                    LazyRow(Modifier.fillMaxWidth().height(220.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        items(state.recentItems.distinctBy { it.type + it.name + it.artist }, key = { it.type + it.name + it.artist }) { r -> RecentCard(r) { 
                            val cat = when (r.type) { "artists" -> SearchTab.ARTISTS; "albums" -> SearchTab.ALBUMS; else -> SearchTab.TRACKS }
                            onOpen(SearchHit(cat, r.name, r.artist, r.image))
                        } }
                    }
                }
            }
            if (state.recents.isNotEmpty()) {
                item { SectionTitle(tx("sr_recent"), onClear = { vm.clearRecents() }) }
                items(state.recents.distinct(), key = { "rec_$it" }) { r -> SuggestRow(r, true, { vm.submit(it) }, ::fill) }
            }
        }
        return
    }
    val names = remember(state.all, state.results) {
        (if (state.tab == SearchTab.ALL) state.all[SearchTab.ARTISTS].orEmpty() + state.all[SearchTab.TRACKS].orEmpty() else state.results).map { it.name }
    }
    val sugg = remember(q, state.recents, names) { SearchEngine.suggestions(q, state.recents, names) }
    val order = remember(state.all, q) { SearchEngine.sectionOrder(state.all, q) }
    val best: SearchHit? = if (state.searching) null else if (state.tab == SearchTab.ALL) order.firstOrNull()?.let { state.all[it]?.firstOrNull() } else state.results.firstOrNull()
    LazyColumn(Modifier.fillMaxSize(), rememberLazyListState().also { ScrollTopOnReselect(it) }, contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp + com.sanobld.laststats.ui.navigation.LocalBottomBarSpace.current)) {
        if (state.local.isNotEmpty()) {
            item(key = "lib_title") { SectionTitle(tx("sr_in_library")) }
            items(state.local.distinctBy { it.key }, key = { "lib_${it.key}" }) { h ->
                Box(Modifier.animateItem()) { HitRow(h, onOpen = onOpen) }
            }
        }
        if (sugg.isNotEmpty()) {
            item { SectionTitle(tx("sr_suggestions")) }
            item {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(s.surfaceContainerLow)) {
                    for (t in sugg) SuggestRow(t, false, { vm.submit(it) }, ::fill)
                }
            }
        }
        if (best != null) {
            item { SectionTitle(tx("sr_recommended")) }
            item { HitRow(best, fav = best.name in state.favProfiles, onFav = { vm.toggleFav(best.name) }, onOpen = onOpen) }
        }
    }
}

@Composable
private fun RecentCard(r: RecentItem, onClick: () -> Unit) {
    val s = MaterialTheme.colorScheme
    val img by rememberResolvedImage(r.type, r.name, r.artist, r.image)
    Column(Modifier.width(156.dp).clip(RoundedCornerShape(20.dp)).m3Clickable(onClick = onClick, shape = RoundedCornerShape(20.dp))) {
        M3NetImage(url = img, size = 156.dp, seed = r.name + r.artist, label = r.name)
        Spacer(Modifier.height(8.dp))
        Text(sanitizeName(r.name), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
        Text(if (r.type == "artists") L.commonArtists else sanitizeName(r.artist), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant)
    }
}

@Composable
private fun EmptyState(tab: Int) {
    val s = MaterialTheme.colorScheme
    val hints: List<Pair<ImageVector, String>> = listOf(
        Icons.Rounded.Person to if (com.sanobld.laststats.core.DataSource.main.userSearch) L.searchHintProfiles else com.sanobld.laststats.core.tx("teal_search_hint"),
        Icons.Rounded.Mic to L.searchHintArtists,
        Icons.Rounded.Album to L.searchHintAlbums,
        Icons.Rounded.MusicNote to L.searchHintTracks,
    )
    val t = hints[tab.coerceIn(0, 3)]
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        M3CookieBadge(color = s.primaryContainer, size = 96.dp) { Icon(t.first, null, Modifier.size(42.dp), tint = s.primary) }
        Spacer(Modifier.height(18.dp))
        Text(t.second, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(L.searchTypePrompt, style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant)
    }
}
