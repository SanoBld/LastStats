package com.sanobld.laststats.ui.screens.favorites

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.HeartBroken
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.lovedKey
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.collectAsState
import com.sanobld.laststats.data.model.Track
import com.sanobld.laststats.data.remote.LastFmService
import com.sanobld.laststats.data.repository.FavoritesRepository
import com.sanobld.laststats.ui.components.M3AppBar
import com.sanobld.laststats.ui.components.M3Chip
import com.sanobld.laststats.ui.components.M3EmptyState
import com.sanobld.laststats.ui.components.M3MenuAnchor
import com.sanobld.laststats.ui.components.M3MenuItem
import com.sanobld.laststats.ui.components.M3SearchField
import com.sanobld.laststats.ui.components.SkeletonLayout
import com.sanobld.laststats.ui.components.SkeletonList
import com.sanobld.laststats.ui.components.m3MenuAnchor
import com.sanobld.laststats.ui.components.showM3Menu
import com.sanobld.laststats.ui.components.showTrackMenu
import com.sanobld.laststats.ui.navigation.DetailLauncher
import com.sanobld.laststats.ui.navigation.FolderAssignLauncher
import com.sanobld.laststats.ui.navigation.NavController
import com.sanobld.laststats.ui.screens.folders.TrackRow
import com.sanobld.laststats.ui.theme.m3Clickable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private enum class SortMode { Recent, Oldest, ArtistAz, TitleAz }

private fun sortLabel(m: SortMode): String = when (m) {
    SortMode.Recent -> L.favSortRecent
    SortMode.Oldest -> L.favSortOldest
    SortMode.ArtistAz -> L.favSortArtistAz
    SortMode.TitleAz -> L.favSortTitleAz
}

private fun signature(l: List<Track>): String =
    "${l.size}|${l.firstOrNull()?.name.orEmpty()}|${l.lastOrNull()?.name.orEmpty()}"

/** Loved tracks: search, sort, remove one or many, add to a folder (long press on the heart). */
@Composable
fun FavoritesPage(nav: NavController) {
    val settings = AppContainer.instance.settings
    val me by settings.collectAsState(Prefs.username)
    val apiKey by settings.collectAsState(Prefs.apiKey)
    val secret by settings.collectAsState(Prefs.secretKey)
    val sessionKey by settings.collectAsState(Prefs.sessionKey)
    val service = remember(me, apiKey, secret, sessionKey) { LastFmService(apiKey, me, secret, sessionKey) }
    val scope = rememberCoroutineScope()
    var tracks by remember { mutableStateOf(FavoritesRepository.cached().orEmpty()) }
    var loading by remember { mutableStateOf(tracks.isEmpty()) }
    var query by remember { mutableStateOf("") }
    var sort by remember { mutableStateOf(SortMode.Recent) }
    val selected = remember { mutableStateListOf<String>() }
    val anchor = remember { M3MenuAnchor() }
    val s = MaterialTheme.colorScheme

    LaunchedEffect(service) {
        try {
            val fresh = FavoritesRepository.load(service)
            if (signature(fresh) != signature(tracks)) tracks = fresh
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // The saved list stays on screen.
        }
        loading = false
    }

    fun remove(t: Track) {
        val at = tracks.indexOf(t)
        tracks = tracks - t
        scope.launch {
            val ok = FavoritesRepository.setLoved(service, t.artist, t.name, false)
            if (!ok) tracks = tracks.toMutableList().also { it.add(at.coerceIn(0, it.size), t) }
        }
    }

    val q = query.trim().lowercase()
    val shown = remember(tracks, q, sort) {
        val filtered = tracks.filter { q.isEmpty() || it.name.lowercase().contains(q) || it.artist.lowercase().contains(q) }
        when (sort) {
            SortMode.Recent -> filtered
            SortMode.Oldest -> filtered.reversed()
            SortMode.ArtistAz -> filtered.sortedBy { it.artist.lowercase() }
            SortMode.TitleAz -> filtered.sortedBy { it.name.lowercase() }
        }
    }

    Column(Modifier.fillMaxSize().background(s.surface)) {
        M3AppBar(L.favPageTitle, onBack = { nav.pop() })
        if (loading) {
            SkeletonList(layout = SkeletonLayout.Favorites)
        } else {
            M3SearchField(hint = L.favSearchHint, onChanged = { query = it })
            if (selected.isNotEmpty()) {
                Row(Modifier.padding(start = 16.dp, end = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(tx("sel_count", mapOf("n" to "${selected.size}")), Modifier.weight(1f), fontWeight = FontWeight.Bold)
                    com.sanobld.laststats.ui.components.M3PressRow(fill = false, spacing = 0.dp) {
                    IconButton(modifier = Modifier.ownWidth(), onClick = {
                        val list = tracks.filter { selected.contains(lovedKey(it.artist, it.name)) }
                        selected.clear()
                        list.forEach { remove(it) }
                    }) { Icon(Icons.Rounded.HeartBroken, tx("sel_remove")) }
                    IconButton(onClick = { selected.clear() }, modifier = Modifier.ownWidth()) { Icon(Icons.Rounded.Close, tx("sel_cancel")) }
                    }
                }
            }
            Row(Modifier.padding(horizontal = 16.dp)) {
                M3Chip(
                    label = sortLabel(sort), selected = false, icon = Icons.Rounded.Sort, modifier = Modifier.m3MenuAnchor(anchor),
                    onSelected = {
                        showM3Menu(
                            listOf(SortMode.entries.map { m -> M3MenuItem(sortLabel(m), Icons.Rounded.Sort, selected = m == sort, onTap = { sort = m }) }),
                            anchor = anchor.rect,
                        )
                    },
                )
            }
            Box(Modifier.weight(1f).padding(top = 8.dp)) {
                if (shown.isEmpty()) {
                    M3EmptyState(Icons.Rounded.FavoriteBorder, L.favEmpty)
                } else {
                    val favListState = androidx.compose.foundation.lazy.rememberLazyListState()
                    com.sanobld.laststats.ui.components.ScrollbarBox(favListState, Modifier.fillMaxSize()) {
                        LazyColumn(state = favListState, contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
                            items(shown.distinctBy { lovedKey(it.artist, it.name) }, key = { lovedKey(it.artist, it.name) }) { t ->
                                // Rows slide to their new place when the list changes (Metrolist animateItem)
                                Box(Modifier.animateItem()) {
                                    val key = lovedKey(t.artist, t.name)
                                    val selecting = selected.isNotEmpty()
                                    val picked = selected.contains(key)
                                    fun toggle() {
                                        if (picked) selected.remove(key) else selected.add(key)
                                    }
                                    TrackRow(
                                        t.name, t.artist, t.image.real, selected = picked,
                                        onClick = { if (selecting) toggle() else DetailLauncher.open("tracks", t.name, t.artist) },
                                        onLongClick = { if (!selecting) toggle() },
                                        trailing = {
                                            if (selecting) {
                                                Checkbox(picked, { toggle() })
                                            } else {
                                                Box(
                                                    Modifier.size(44.dp).m3Clickable(
                                                        { remove(t) },
                                                        onLongClick = {
                                                            showTrackMenu(
                                                                name = t.name, artist = t.artist,
                                                                onAddToFolder = { FolderAssignLauncher.open(t.name, t.artist, t.image.real) },
                                                            )
                                                        },
                                                        shape = CircleShape,
                                                    ),
                                                    contentAlignment = Alignment.Center,
                                                ) { Icon(Icons.Rounded.Favorite, null, tint = s.primary) }
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
