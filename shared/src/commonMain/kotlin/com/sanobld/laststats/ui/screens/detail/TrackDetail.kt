package com.sanobld.laststats.ui.screens.detail

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.fmtDuration
import com.sanobld.laststats.core.lovedKey
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.core.fmtDateDmy
import com.sanobld.laststats.ui.components.M3CircleButton
import com.sanobld.laststats.ui.components.M3Loader
import com.sanobld.laststats.ui.components.M3Overlay
import com.sanobld.laststats.ui.components.showTrackMenu
import com.sanobld.laststats.ui.navigation.DetailLauncher
import com.sanobld.laststats.ui.navigation.FolderAssignLauncher
import com.sanobld.laststats.ui.theme.m3Clickable
import androidx.compose.runtime.collectAsState as collectFlowAsState

/** The heart button of a track. A long press opens the track menu. */
@Composable
fun LoveButton(model: DetailModel, image: String) {
    val loved by AppContainer.instance.state.lovedTrackKeys.collectFlowAsState()
    val isLoved = loved.contains(lovedKey(model.artist, model.name))
    M3CircleButton(
        icon = if (isLoved) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
        busy = model.loveBusy,
        active = isLoved,
        tooltip = tx("tip_love"),
        onTap = {
            model.toggleLove(isLoved) { }
        },
        onLongPress = {
            showTrackMenu(
                name = model.name, artist = model.artist,
                onAddToFolder = { FolderAssignLauncher.open(model.name, model.artist, image) },
            )
        },
    )
}

@Composable
private fun ExtraCell(label: String, value: String, modifier: Modifier, onClick: (() -> Unit)?) {
    val s = MaterialTheme.colorScheme
    Column(
        modifier.then(if (onClick != null) Modifier.m3Clickable(onClick) else Modifier).padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Long values (a record label, a city and its country) end with "…" instead of being cut mid-letter
        Text(label, fontSize = 11.sp, color = s.onSurfaceVariant, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(value, fontWeight = FontWeight.Bold, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f, fill = false))
            if (onClick != null) Icon(Icons.Rounded.ChevronRight, null, tint = s.primary, modifier = Modifier.size(16.dp))
        }
    }
}

/** Artist, album and length of a track. */
@Composable
fun TrackExtra(model: DetailModel) {
    val cells = ArrayList<@Composable (Modifier) -> Unit>()
    // The artist is shown first and opens the artist page on tap
    if (model.artist.isNotEmpty()) {
        cells.add { m -> ExtraCell(tx("ds_type_artist"), model.artist, m) { DetailLauncher.open("artists", model.artist, "") } }
    }
    if (model.album.isNotEmpty()) {
        cells.add { m -> ExtraCell(L.detailAlbumLabel, model.album, m) { DetailLauncher.open("albums", model.album, model.artist) } }
    }
    if (model.durationSeconds > 0) {
        cells.add { m -> ExtraCell(L.detailDuration, fmtDuration(model.durationSeconds), m, null) }
    }
    val rel = releaseCells(model.release, withTracks = false)
    if (cells.isEmpty() && rel.isEmpty()) return
    AccentCard {
        if (cells.isNotEmpty()) Row(Modifier.fillMaxWidth()) { for (c in cells) c(Modifier.weight(1f)) }
        if (cells.isNotEmpty() && rel.isNotEmpty()) Spacer(Modifier.height(10.dp))
        if (rel.isNotEmpty()) Row(Modifier.fillMaxWidth()) { for (c in rel) c(Modifier.weight(1f)) }
    }
}

/** Release date, label and genre of an album (Deezer), as a card above its track list. */
@Composable
fun AlbumRelease(model: DetailModel) {
    val rel = releaseCells(model.release, withTracks = true)
    if (rel.isEmpty()) return
    com.sanobld.laststats.ui.theme.M3FadeIn {
        AccentCard { Row(Modifier.fillMaxWidth()) { for (c in rel) c(Modifier.weight(1f)) } }
    }
}

/** Where the artist comes from and when they started (MusicBrainz), above the artist's tracks. */
@Composable
fun ArtistOriginCard(model: DetailModel) {
    val o = model.origin ?: return
    val cells = ArrayList<@Composable (Modifier) -> Unit>()
    if (o.place.isNotEmpty()) cells.add { m -> ExtraCell(tx("dt_origin"), o.place, m, null) }
    if (o.begin.isNotEmpty()) {
        val label = when (o.group) { true -> tx("dt_formed"); false -> tx("dt_born"); null -> tx("dt_since") }
        cells.add { m -> ExtraCell(label, shortDate(o.begin), m, null) }
    }
    if (o.end.isNotEmpty()) {
        val label = when (o.group) { true -> tx("dt_split"); false -> tx("dt_died"); null -> tx("dt_until") }
        cells.add { m -> ExtraCell(label, shortDate(o.end), m, null) }
    }
    if (cells.isEmpty()) return
    com.sanobld.laststats.ui.theme.M3FadeIn {
        AccentCard { Row(Modifier.fillMaxWidth()) { for (c in cells) c(Modifier.weight(1f)) } }
    }
}

/** "1993", or a full date as dd/mm/yyyy. */
private fun shortDate(raw: String): String =
    if (raw.length == 10) try { fmtDateDmy(kotlinx.datetime.LocalDate.parse(raw)) } catch (_: Exception) { raw.take(4) } else raw.take(4)

private fun releaseCells(r: com.sanobld.laststats.data.remote.ReleaseInfo?, withTracks: Boolean): List<@Composable (Modifier) -> Unit> {
    if (r == null) return emptyList()
    val out = ArrayList<@Composable (Modifier) -> Unit>()
    if (r.date.isNotEmpty()) {
        out.add { m -> ExtraCell(tx("dt_released"), shortDate(r.date), m, null) }
    }
    if (r.label.isNotEmpty()) out.add { m -> ExtraCell(tx("dt_label"), r.label, m, null) }
    if (r.genres.isNotEmpty()) out.add { m -> ExtraCell(tx("dt_genre"), r.genres.first(), m, null) }
    else if (withTracks && r.tracks > 0) out.add { m -> ExtraCell(tx("dt_tracks"), r.tracks.toString(), m, null) }
    return out
}

private const val LYRICS_PREVIEW = 12

/** The lyrics card: loading, not found, or the text with a copy button. */
@Composable
fun LyricsCard(model: DetailModel) {
    val s = MaterialTheme.colorScheme
    var expanded by remember(model.name) { mutableStateOf(false) }
    AccentCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                L.detailLyrics, Modifier.weight(1f), fontWeight = FontWeight.ExtraBold,
                style = MaterialTheme.typography.titleMedium, color = s.onPrimaryContainer,
            )
            if (model.lyrics.isNotEmpty()) {
                IconButton(onClick = { M3Overlay.copy(model.lyrics, L.detailLyricsCopied) }) {
                    Icon(Icons.Rounded.ContentCopy, L.detailCopyLyrics, tint = s.onPrimaryContainer, modifier = Modifier.size(18.dp))
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        val stage = when {
            model.loadingLyrics || !model.lyricsLoaded -> 0
            model.lyrics.isEmpty() -> 1
            else -> 2
        }
        com.sanobld.laststats.ui.theme.M3BlurSwap(stage) { st -> when {
            st == 0 -> Box(Modifier.fillMaxWidth().height(64.dp), contentAlignment = Alignment.Center) { M3Loader(size = 40.dp) }
            st == 1 -> Text(L.detailLyricsNotFound, color = s.onPrimaryContainer.copy(alpha = 0.8f), style = MaterialTheme.typography.bodyMedium)
            else -> {
                val lines = model.lyrics.lines()
                val cut = lines.size > LYRICS_PREVIEW
                Text(
                    if (cut && !expanded) lines.take(LYRICS_PREVIEW).joinToString("\n") + "…" else model.lyrics,
                    // The lyrics unroll smoothly when opened and roll back up when closed
                    Modifier.fillMaxWidth().animateContentSize(
                        androidx.compose.animation.core.spring(dampingRatio = 0.9f, stiffness = 180f),
                    ),
                    color = s.onPrimaryContainer, lineHeight = 22.sp,
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (cut) {
                    Spacer(Modifier.height(10.dp))
                    SmallPill(
                        if (expanded) L.detailBioReadLess else L.detailBioReadMore,
                        if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    ) { expanded = !expanded }
                }
            }
        } }
    }
}

/** A card that opens the Last.fm discussion of the item in the browser. */
@Composable
fun ShoutboxCard(model: DetailModel) {
    val s = MaterialTheme.colorScheme
    AccentCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Forum, null, tint = s.primary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(
                L.detailShoutbox, Modifier.weight(1f), fontWeight = FontWeight.ExtraBold,
                style = MaterialTheme.typography.titleMedium, color = s.onPrimaryContainer,
            )
        }
        Spacer(Modifier.height(10.dp))
        SmallPill(L.detailShoutboxReply, Icons.Rounded.OpenInNew) {
            M3Overlay.openUrl(shoutboxUrl(model.type, model.name, model.artist))
        }
    }
}
