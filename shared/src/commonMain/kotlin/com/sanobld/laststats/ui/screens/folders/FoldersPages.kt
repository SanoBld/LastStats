package com.sanobld.laststats.ui.screens.folders

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.L
import com.sanobld.laststats.data.local.FavoritesFoldersStore
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.collectAsState
import com.sanobld.laststats.data.model.FolderItem
import com.sanobld.laststats.data.model.Track
import com.sanobld.laststats.data.remote.LastFmService
import com.sanobld.laststats.ui.components.M3AppBar
import com.sanobld.laststats.ui.components.M3ButtonKind
import com.sanobld.laststats.ui.components.M3Chip
import com.sanobld.laststats.ui.components.M3CookieBadge
import com.sanobld.laststats.ui.components.M3EmptyState
import com.sanobld.laststats.ui.components.M3LabelButton
import com.sanobld.laststats.ui.components.M3Loader
import com.sanobld.laststats.ui.components.M3MenuAnchor
import com.sanobld.laststats.ui.components.M3MenuItem
import com.sanobld.laststats.ui.components.M3SearchField
import com.sanobld.laststats.ui.components.m3MenuAnchor
import com.sanobld.laststats.ui.components.showM3Menu
import com.sanobld.laststats.ui.navigation.DetailLauncher
import com.sanobld.laststats.ui.navigation.NavController
import com.sanobld.laststats.ui.theme.m3Clickable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.datetime.Clock
import androidx.compose.runtime.collectAsState as collectFlowAsState

/** All folders as a grid of cards. A tap opens a folder, a long press (or right click) edits it. */
@Composable
fun FoldersGridPage(nav: NavController) {
    val store = AppContainer.instance.folders
    val folders by store.folders.collectFlowAsState()
    val assign by store.assignments.collectFlowAsState()
    val s = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().background(s.surface)) {
        M3AppBar(L.searchFolders, onBack = { nav.pop() })
        Box(Modifier.weight(1f)) {
            if (folders.isEmpty()) {
                M3EmptyState(Icons.Rounded.FolderOpen, L.searchFoldersHint)
            } else {
                LazyVerticalGrid(
                    GridCells.Adaptive(160.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(folders, key = { it.id }) { f ->
                        // Rows slide to their new place when the list changes (Metrolist animateItem)
                        Box(Modifier.animateItem()) {
                        val anchor = remember { M3MenuAnchor() }
                        val count = assign.values.count { f.id in it }
                        val shape = RoundedCornerShape(topStart = 28.dp, topEnd = 12.dp, bottomEnd = 28.dp, bottomStart = 12.dp)
                        Column(
                            Modifier.m3MenuAnchor(anchor).m3Clickable(
                                    { nav.push("folder:${f.id}") { FolderDetailPage(f.id, it) } },
                                    onLongClick = { openFolderMenu(f.id, anchor) }, shape = shape,
                                ).clip(shape).background(Color(f.colorValue).copy(alpha = 0.18f))
                                .padding(16.dp).fillMaxWidth(),
                        ) {
                            M3CookieBadge(Color(f.colorValue).copy(alpha = 0.4f), size = 52.dp) { Text(f.emoji, fontSize = 26.sp) }
                            Spacer(Modifier.height(12.dp))
                            Text(f.name, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text("$count", color = s.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                        }
                    }
}
                }
            }
        }
        M3LabelButton(
            L.favFolderNew, onClick = { FolderSheets.editor = EditorRequest(null) },
            modifier = Modifier.padding(16.dp).navigationBarsPadding().fillMaxWidth(), kind = M3ButtonKind.Tonal,
            icon = Icons.Rounded.Add, height = 52.dp,
        )
    }
}

private fun openFolderMenu(id: String, anchor: M3MenuAnchor) {
    showM3Menu(
        listOf(listOf(M3MenuItem(L.settingsCustomColorEdit, Icons.Rounded.Edit, onTap = { FolderSheets.editor = EditorRequest(id) }))),
        anchor = anchor.rect,
    )
}

private enum class FolderSort { Recent, Oldest, ArtistAz, TitleAz, Custom }

private fun sortLabel(m: FolderSort): String = when (m) {
    FolderSort.Recent -> L.favSortRecent
    FolderSort.Oldest -> L.favSortOldest
    FolderSort.ArtistAz -> L.favSortArtistAz
    FolderSort.TitleAz -> L.favSortTitleAz
    FolderSort.Custom -> L.favFolderSortCustom
}

/** The tracks of one folder, with sorting, manual order, removal and a page to add tracks. */
@Composable
fun FolderDetailPage(folderId: String, nav: NavController) {
    val store = AppContainer.instance.folders
    val folders by store.folders.collectFlowAsState()
    val assign by store.assignments.collectFlowAsState()
    val meta by store.meta.collectFlowAsState()
    val order by store.order.collectFlowAsState()
    var sort by remember { mutableStateOf(FolderSort.Recent) }
    val anchor = remember { M3MenuAnchor() }
    val s = MaterialTheme.colorScheme
    val folder = folders.firstOrNull { it.id == folderId }
    if (folder == null) {
        LaunchedEffect(Unit) { nav.pop() }
        return
    }
    val rows: List<FolderItem> = remember(assign, meta, order, sort, folderId) {
        val base = if (sort == FolderSort.Custom) store.orderedItemsInFolder(folderId) else store.itemsInFolder(folderId)
        when (sort) {
            FolderSort.Recent -> base.sortedByDescending { it.addedAt }
            FolderSort.Oldest -> base.sortedBy { it.addedAt }
            FolderSort.ArtistAz -> base.sortedBy { it.artist.lowercase() }
            FolderSort.TitleAz -> base.sortedBy { it.name.lowercase() }
            FolderSort.Custom -> base
        }
    }
    Column(Modifier.fillMaxSize().background(s.surface)) {
        M3AppBar(
            folder.name, onBack = { nav.pop() }, subtitle = folder.description.ifEmpty { null },
            leading = { Text(folder.emoji, fontSize = 24.sp) },
            actions = {
                // Material 3 Expressive group: the pressed button widens, the other gives way
                com.sanobld.laststats.ui.components.M3PressRow(Modifier.padding(end = 8.dp), fill = false, spacing = 3.dp, expandedRatio = 0.3f, minGrowth = 14.dp) {
                    androidx.compose.material3.FilledTonalIconButton(
                        onClick = { FolderSheets.editor = EditorRequest(folderId) }, modifier = Modifier.ownWidth(),
                        shape = RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp, topEnd = 6.dp, bottomEnd = 6.dp),
                    ) { Icon(Icons.Rounded.Edit, null) }
                    androidx.compose.material3.FilledTonalIconButton(
                        onClick = { nav.push("folder_add:$folderId") { AddTracksToFolderPage(folderId, it) } }, modifier = Modifier.ownWidth(),
                        shape = RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 20.dp, bottomEnd = 20.dp),
                    ) { Icon(Icons.Rounded.Add, null) }
                }
            },
        )
        Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
            M3Chip(
                label = sortLabel(sort), selected = false, icon = Icons.Rounded.Sort, modifier = Modifier.m3MenuAnchor(anchor),
                onSelected = {
                    showM3Menu(
                        listOf(FolderSort.entries.map { m -> M3MenuItem(sortLabel(m), Icons.Rounded.Sort, selected = m == sort, onTap = { sort = m }) }),
                        anchor = anchor.rect,
                    )
                },
            )
        }
        if (rows.isEmpty()) {
            M3EmptyState(Icons.Rounded.MusicNote, L.favFolderEmpty)
        } else {
            LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
                items(rows.size, key = { rows[it].key }) { i ->
                    val row = rows[i]
                    TrackRow(
                        row.name, row.artist, row.image, onClick = { DetailLauncher.open("tracks", row.name, row.artist) },
                        trailing = {
                            if (sort == FolderSort.Custom) {
                                IconButton(
                                    enabled = i > 0,
                                    onClick = { store.reorderFolder(folderId, rows.map { x -> x.key }.toMutableList().also { l -> l.add(i - 1, l.removeAt(i)) }) },
                                ) { Icon(Icons.Rounded.ArrowUpward, null, modifier = Modifier.size(20.dp)) }
                                IconButton(
                                    enabled = i < rows.lastIndex,
                                    onClick = { store.reorderFolder(folderId, rows.map { x -> x.key }.toMutableList().also { l -> l.add(i + 1, l.removeAt(i)) }) },
                                ) { Icon(Icons.Rounded.ArrowDownward, null, modifier = Modifier.size(20.dp)) }
                            }
                            IconButton(onClick = { store.toggleItemInFolder(row.key, folderId, row) }) {
                                Icon(Icons.Rounded.Close, null, tint = s.onSurfaceVariant, modifier = Modifier.size(20.dp))
                            }
                        },
                    )
                }
            }
        }
    }
}

/** Search a track, or pick one of the recent plays, and put it in the folder with one tap. */
@Composable
fun AddTracksToFolderPage(folderId: String, nav: NavController) {
    val store = AppContainer.instance.folders
    val assign by store.assignments.collectFlowAsState()
    val settings = AppContainer.instance.settings
    val me by settings.collectAsState(Prefs.username)
    val apiKey by settings.collectAsState(Prefs.apiKey)
    val service = remember(me, apiKey) { LastFmService(apiKey, me) }
    var query by remember { mutableStateOf("") }
    var tracks by remember { mutableStateOf<List<Track>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    val s = MaterialTheme.colorScheme

    LaunchedEffect(query, service) {
        val q = query.trim()
        if (q.isNotEmpty()) delay(500)
        loading = true
        tracks = try {
            if (q.isEmpty()) {
                service.getRecentTracks(limit = 40).tracks.distinctBy { FavoritesFoldersStore.itemKey(it.name, it.artist) }
            } else {
                service.searchTracks(q, limit = 30)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
        loading = false
    }

    Column(Modifier.fillMaxSize().background(s.surface)) {
        M3AppBar(L.favFolderAssignTitle, onBack = { nav.pop() })
        M3SearchField(hint = L.searchHintTracks, onChanged = { query = it })
        if (query.isBlank()) {
            Text(
                L.favFolderRecentlyPlayed, Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelMedium, color = s.onSurfaceVariant,
            )
        }
        Box(Modifier.weight(1f)) {
            when {
                loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { M3Loader() }
                tracks.isEmpty() -> Text(L.commonNoResults, Modifier.fillMaxWidth().padding(24.dp), textAlign = TextAlign.Center, color = s.onSurfaceVariant)
                else -> LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
                    items(tracks.distinctBy { FavoritesFoldersStore.itemKey(it.name, it.artist) + it.playedAt }, key = { FavoritesFoldersStore.itemKey(it.name, it.artist) + it.playedAt }) { t ->
                        // Rows slide to their new place when the list changes (Metrolist animateItem)
                        Box(Modifier.animateItem()) {
                        val key = FavoritesFoldersStore.itemKey(t.name, t.artist)
                        val inFolder = (assign[key] ?: emptyList()).contains(folderId)
                        TrackRow(
                            t.name, t.artist, t.image.real,
                            onClick = {
                                store.toggleItemInFolder(key, folderId, FolderItem(key, t.name, t.artist, t.image.real, Clock.System.now().toEpochMilliseconds()))
                            },
                            trailing = {
                                Icon(
                                    if (inFolder) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null,
                                    tint = if (inFolder) s.primary else s.onSurfaceVariant, modifier = Modifier.padding(8.dp),
                                )
                            },
                        )
                    }
}
                }
            }
        }
    }
}
