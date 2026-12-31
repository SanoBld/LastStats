package com.sanobld.laststats.ui.screens.detail

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.fmtCompact
import com.sanobld.laststats.core.fmtDateDmy
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.ui.components.M3NetImage
import com.sanobld.laststats.ui.components.M3TabSwitch
import com.sanobld.laststats.ui.navigation.DetailLauncher
import com.sanobld.laststats.ui.theme.m3Clickable
import kotlinx.datetime.LocalDate

/** The artist's "About" card, latest release, top tracks (most played, or newest), top albums, facts and similar artists. */
@Composable
fun ArtistSections(model: DetailModel, image: String, onAbout: () -> Unit) {
    com.sanobld.laststats.ui.theme.M3FadeIn { Column { ArtistAboutCard(model, image, onAbout) } }
    MyTracksSection(model)
    LatestRelease(model)
    val hasPopular = model.topTracks.isNotEmpty()
    val hasRecent = model.recentSongs.isNotEmpty()
    if (hasPopular || hasRecent) {
        Appear {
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
            if (shownTab == 0) {
                val popular = model.topTracks.sortedByDescending { if (it.playCount > 0) it.playCount else it.listeners }
                val max = popular.firstOrNull()?.let { if (it.playCount > 0) it.playCount else it.listeners } ?: 0L
                TopList(popular) { i, t ->
                    val plays = if (t.playCount > 0) t.playCount else t.listeners
                    ItemTile(
                        i, t.name, t.album, if (plays > 0) fmtCompact(plays) else "", t.image.real,
                        if (max > 0) plays.toFloat() / max else null,
                        type = "tracks", artist = model.name,
                    ) { DetailLauncher.open("tracks", t.name, model.name) }
                }
            } else {
                TopList(model.recentSongs) { i, t ->
                    ItemTile(i, t.name, t.album, releaseDay(t.date), t.image, null, type = "tracks", artist = model.name) {
                        DetailLauncher.open("tracks", t.name, model.name)
                    }
                }
            }
        }
        }
    }
    if (model.topAlbums.isNotEmpty()) Appear {
        SectionHeader(L.detailTopAlbums)
        val max = model.topAlbums.maxOf { it.playCount }
        TopList(model.topAlbums, Modifier.padding(horizontal = 16.dp)) { i, a ->
            ItemTile(
                i, a.name, "", if (a.playCount > 0) fmtCompact(a.playCount) else "", a.image.real,
                if (max > 0) a.playCount.toFloat() / max else null, type = "albums", artist = model.name,
            ) { DetailLauncher.open("albums", a.name, model.name) }
        }
    }
    ArtistFacts(model)
    SimilarArtists(model)
}

/** The songs the person played of this artist or album, with their counts. */
@Composable
internal fun MyTracksSection(model: DetailModel) {
    val mine = model.myTracks
    if (mine.isEmpty()) return
    val max = mine.first().plays
    Appear {
    SectionHeader(tx("dt_my_tracks"))
    TopList(mine.take(MY_TRACKS), Modifier.padding(horizontal = 16.dp)) { i, t ->
        ItemTile(
            i, t.name, if (model.type == "albums") "" else t.album, fmtCompact(t.plays.toLong()), "",
            t.plays.toFloat() / max, type = "tracks", artist = model.artist,
        ) { DetailLauncher.open("tracks", t.name, model.artist) }
    }
    }
}

/** Songs the list holds once unrolled. */
private const val MY_TRACKS = 50

/** The newest single or album (Deezer), with its cover and its day. */
@Composable
private fun LatestRelease(model: DetailModel) {
    val r = model.about.latest ?: return
    val s = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(28.dp)
    Appear {
        SectionHeader(tx("dt_latest"))
        Row(
            Modifier.padding(horizontal = 16.dp).fillMaxWidth()
                .m3Clickable({ DetailLauncher.open("albums", r.title, model.name) }, shape = shape)
                .clip(shape).background(s.secondaryContainer).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            M3NetImage(r.image, 84.dp, seed = r.title)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(r.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = s.onSecondaryContainer, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    listOf(releaseType(r.type), releaseDay(r.date)).filter { it.isNotEmpty() }.joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium, color = s.onSecondaryContainer.copy(alpha = 0.8f),
                )
            }
            Icon(Icons.Rounded.ChevronRight, null, Modifier.size(24.dp), tint = s.onSecondaryContainer)
        }
    }
}

/** Deezer's kind of release in words, "" when it is not one of the usual ones. */
internal fun releaseType(raw: String): String = when (raw) {
    "album" -> tx("ds_type_album")
    "single" -> tx("dt_type_single")
    "ep" -> "EP"
    "compile", "compilation" -> tx("dt_type_compilation")
    else -> ""
}

private fun releaseDay(raw: String): String = try {
    fmtDateDmy(LocalDate.parse(raw.take(10)))
} catch (_: Exception) {
    raw
}

/** A part of the page that arrives later opens into place instead of popping up (nothing moves in eco mode). */
@Composable
internal fun Appear(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    com.sanobld.laststats.ui.theme.M3FadeIn { Column(content = content) }
}
