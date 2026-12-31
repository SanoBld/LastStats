package com.sanobld.laststats.ui.screens.detail

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.Explicit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.fmtCompact
import com.sanobld.laststats.core.fmtDateDmy
import com.sanobld.laststats.core.fmtDuration
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.remote.ReleaseInfo
import com.sanobld.laststats.ui.navigation.DetailLauncher
import com.sanobld.laststats.ui.theme.m3Clickable

/** One fact of an item page: what it is, its value, and where a tap leads (null: nowhere). */
internal class Fact(val icon: ImageVector, val label: String, val value: String, val onClick: (() -> Unit)? = null)

/**
 * The facts of an item page (artist, album, length, release, label, genre, origin…) as a grid of tiles, two
 * per row: each with its own icon, the label above and the value in bold. A tile that leads somewhere has an
 * arrow. With an odd number of facts the last one takes the whole row.
 */
@Composable
internal fun FactsCard(facts: List<Fact>) {
    if (facts.isEmpty()) return
    val s = MaterialTheme.colorScheme
    com.sanobld.laststats.ui.theme.M3FadeIn {
        Column(
            Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp).fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 32.dp, topEnd = 14.dp, bottomEnd = 32.dp, bottomStart = 14.dp))
                .background(s.primaryContainer.copy(alpha = 0.55f))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(Modifier.padding(start = 6.dp, top = 2.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Info, null, Modifier.size(16.dp), tint = s.onPrimaryContainer)
                Spacer(Modifier.width(6.dp))
                Text(tx("dt_facts"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = s.onPrimaryContainer)
            }
            // On a phone the icon goes above the text, so words are not broken in the middle
            BoxWithConstraints {
                val stacked = maxWidth < 420.dp
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (pair in facts.chunked(2)) {
                        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (f in pair) FactTile(f, stacked, Modifier.weight(1f).fillMaxHeight())
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FactTile(f: Fact, stacked: Boolean, modifier: Modifier) {
    val s = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(20.dp)
    val click = f.onClick
    val base = (if (click != null) modifier.m3Clickable(onClick = click, shape = shape) else modifier).clip(shape).background(s.surface.copy(alpha = 0.72f))
    val badge: @Composable () -> Unit = {
        Box(Modifier.size(34.dp).background(s.primaryContainer, CircleShape), contentAlignment = Alignment.Center) {
            Icon(f.icon, null, Modifier.size(18.dp), tint = s.onPrimaryContainer)
        }
    }
    val words: @Composable (Modifier) -> Unit = { m ->
        Column(m) {
            Text(f.label, fontSize = 11.sp, color = s.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                f.value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = s.onSurface,
                maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 17.sp,
            )
        }
    }
    val chevron: @Composable () -> Unit = {
        if (click != null) Icon(Icons.Rounded.ChevronRight, null, Modifier.size(18.dp), tint = s.primary)
    }
    if (stacked) {
        Column(base.padding(horizontal = 12.dp, vertical = 11.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                badge()
                Spacer(Modifier.weight(1f))
                chevron()
            }
            Spacer(Modifier.height(8.dp))
            words(Modifier.fillMaxWidth())
        }
    } else {
        Row(base.padding(horizontal = 12.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
            badge()
            Spacer(Modifier.width(10.dp))
            words(Modifier.weight(1f))
            chevron()
        }
    }
}

private fun shortDate(raw: String): String =
    if (raw.length == 10) try { fmtDateDmy(kotlinx.datetime.LocalDate.parse(raw)) } catch (_: Exception) { raw.take(4) } else raw.take(4)

private fun releaseFacts(r: ReleaseInfo?, out: MutableList<Fact>, tracks: Boolean) {
    if (r == null) return
    if (r.date.isNotEmpty()) out += Fact(Icons.Rounded.CalendarMonth, tx("dt_released"), shortDate(r.date))
    if (r.label.isNotEmpty()) out += Fact(Icons.Rounded.Sell, tx("dt_label"), r.label)
    if (r.genres.isNotEmpty()) out += Fact(Icons.Rounded.Category, tx("dt_genre"), r.genres.take(2).joinToString(" · "))
    if (tracks && r.tracks > 0) out += Fact(Icons.Rounded.QueueMusic, tx("dt_tracks"), "${r.tracks}")
}

/** Artist, album, length of a track, then its release (Deezer). Artist and album open their page. */
@Composable
fun TrackExtra(model: DetailModel) {
    val facts = ArrayList<Fact>()
    if (model.artist.isNotEmpty()) facts += Fact(Icons.Rounded.Mic, tx("ds_type_artist"), model.artist) { DetailLauncher.open("artists", model.artist, "") }
    if (model.album.isNotEmpty()) facts += Fact(Icons.Rounded.Album, L.detailAlbumLabel, model.album) { DetailLauncher.open("albums", model.album, model.artist) }
    if (model.durationSeconds > 0) facts += Fact(Icons.Rounded.Timer, L.detailDuration, fmtDuration(model.durationSeconds))
    releaseFacts(model.release, facts, tracks = false)
    val c = model.credits
    if (c.featuring.isNotEmpty()) {
        facts += Fact(Icons.Rounded.People, tx("dt_featuring"), c.featuring.joinToString(", ")) { DetailLauncher.open("artists", c.featuring.first(), "") }
    }
    if (c.popularity > 0) facts += Fact(Icons.Rounded.Whatshot, tx("dt_popularity"), "${c.popularity} / 100")
    if (c.position > 0 && model.release?.type != "single") facts += Fact(Icons.Rounded.QueueMusic, tx("dt_position"), "${c.position}")
    if (c.explicit) facts += Fact(Icons.Rounded.Explicit, tx("dt_lyrics_kind"), tx("dt_explicit"))
    // Tempo: Deezer's BPM, or the one read from the preview once it played
    if (model.bpm > 0) facts += Fact(Icons.Rounded.GraphicEq, tx("dt_tempo"), "${model.bpm} BPM")
    FactsCard(facts)
}

/** Release, label, genre, number of tracks and length of an album, above its track list. */
@Composable
fun AlbumRelease(model: DetailModel) {
    val facts = ArrayList<Fact>()
    if (model.artist.isNotEmpty()) facts += Fact(Icons.Rounded.Mic, tx("ds_type_artist"), model.artist) { DetailLauncher.open("artists", model.artist, "") }
    releaseFacts(model.release, facts, tracks = model.tracklist.isEmpty())
    if (model.tracklist.isNotEmpty()) facts += Fact(Icons.Rounded.QueueMusic, tx("dt_tracks"), "${model.tracklist.size}")
    val r = model.release
    val seconds = if (model.durationSeconds > 0) model.durationSeconds else r?.seconds ?: 0
    if (seconds > 0) facts += Fact(Icons.Rounded.Timer, L.detailDuration, fmtDuration(seconds))
    if (r != null) {
        releaseType(r.type).takeIf { it.isNotEmpty() }?.let { facts += Fact(Icons.Rounded.Album, tx("dt_type"), it) }
        if (r.fans > 0) facts += Fact(Icons.Rounded.Favorite, tx("dt_fans"), fmtCompact(r.fans))
        if (r.explicit) facts += Fact(Icons.Rounded.Explicit, tx("dt_lyrics_kind"), tx("dt_explicit"))
    }
    // The artist alone is already in the title: the card waits for something more
    if (facts.size <= 1) return
    FactsCard(facts)
}

/** Where the artist comes from and when they started (MusicBrainz), how much they released, their style and label. */
@Composable
fun ArtistFacts(model: DetailModel) {
    val facts = ArrayList<Fact>()
    val o = model.origin
    if (o != null) {
        if (o.place.isNotEmpty()) facts += Fact(Icons.Rounded.Place, tx("dt_origin"), o.place)
        if (o.begin.isNotEmpty()) {
            val label = when (o.group) { true -> tx("dt_formed"); false -> tx("dt_born"); null -> tx("dt_since") }
            facts += Fact(Icons.Rounded.Event, label, shortDate(o.begin))
        }
        if (o.end.isNotEmpty()) {
            val label = when (o.group) { true -> tx("dt_split"); false -> tx("dt_died"); null -> tx("dt_until") }
            facts += Fact(Icons.Rounded.EventBusy, label, shortDate(o.end))
        }
    }
    val a = model.about
    if (a.albums > 0) facts += Fact(Icons.Rounded.Album, tx("dt_albums"), "${a.albums}")
    if (a.singles > 0) facts += Fact(Icons.Rounded.MusicNote, tx("dt_singles"), "${a.singles}")
    if (a.style.isNotEmpty()) facts += Fact(Icons.Rounded.Category, tx("dt_style"), a.style)
    if (a.mood.isNotEmpty()) facts += Fact(Icons.Rounded.Mood, tx("dt_mood"), a.mood)
    if (a.label.isNotEmpty()) facts += Fact(Icons.Rounded.Sell, tx("dt_label"), a.label)
    if (a.website.isNotEmpty()) {
        facts += Fact(Icons.Rounded.Language, tx("dt_website"), a.website.substringAfter("://").removePrefix("www.").trimEnd('/')) {
            com.sanobld.laststats.ui.components.M3Overlay.openUrl(a.website)
        }
    }
    FactsCard(facts)
}
