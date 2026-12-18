package com.sanobld.laststats.ui.screens.detail

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.fmtCompact
import com.sanobld.laststats.core.fmtDateDmy
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.ui.components.M3TabSwitch
import com.sanobld.laststats.ui.navigation.DetailLauncher
import kotlinx.datetime.LocalDate

/** Top tracks (most played, or newest) and top albums of an artist. */
@Composable
fun ArtistSections(model: DetailModel) {
    ArtistOriginCard(model)
    val hasPopular = model.topTracks.isNotEmpty()
    val hasRecent = model.recentSongs.isNotEmpty()
    if (hasPopular || hasRecent) {
        var tab by remember { mutableStateOf(0) }
        val shown = if (hasPopular && hasRecent) tab else if (hasPopular) 0 else 1
        SectionHeader(L.detailTopTracks)
        if (hasPopular && hasRecent) {
            M3TabSwitch(
                listOf(tx("art_popular"), tx("art_recent")), tab, { tab = it },
                icons = listOf(Icons.Rounded.Whatshot, Icons.Rounded.History),
            )
        }
        com.sanobld.laststats.ui.theme.M3Switcher(shown, Modifier.padding(horizontal = 16.dp)) { shownTab ->
        Column {
            if (shownTab == 0) {
                val popular = model.topTracks.sortedByDescending { if (it.playCount > 0) it.playCount else it.listeners }
                val max = popular.firstOrNull()?.let { if (it.playCount > 0) it.playCount else it.listeners } ?: 0L
                popular.forEachIndexed { i, t ->
                    val plays = if (t.playCount > 0) t.playCount else t.listeners
                    com.sanobld.laststats.ui.theme.M3Reveal(delayMs = (i * 35).coerceAtMost(300)) {
                    ItemTile(
                        i, t.name, t.album, if (plays > 0) fmtCompact(plays) else "", t.image.real,
                        if (max > 0) plays.toFloat() / max else null,
                        type = "tracks", artist = model.name,
                    ) { DetailLauncher.open("tracks", t.name, model.name) }
                    }
                }
            } else {
                model.recentSongs.forEachIndexed { i, t ->
                    com.sanobld.laststats.ui.theme.M3Reveal(delayMs = (i * 35).coerceAtMost(300)) {
                    ItemTile(i, t.name, t.album, releaseDay(t.date), t.image, null, type = "tracks", artist = model.name) {
                        DetailLauncher.open("tracks", t.name, model.name)
                    }
                    }
                }
            }
        }
        }
    }
    if (model.topAlbums.isNotEmpty()) {
        SectionHeader(L.detailTopAlbums)
        Column(Modifier.padding(horizontal = 16.dp)) {
            val max = model.topAlbums.maxOf { it.playCount }
            model.topAlbums.forEachIndexed { i, a ->
                com.sanobld.laststats.ui.theme.M3Reveal(delayMs = (i * 35).coerceAtMost(300)) {
                ItemTile(i, a.name, "", if (a.playCount > 0) fmtCompact(a.playCount) else "", a.image.real, if (max > 0) a.playCount.toFloat() / max else null, type = "albums", artist = model.name) {
                    DetailLauncher.open("albums", a.name, model.name)
                }
                }
            }
        }
    }
}

private fun releaseDay(raw: String): String = try {
    fmtDateDmy(LocalDate.parse(raw.take(10)))
} catch (_: Exception) {
    raw
}
