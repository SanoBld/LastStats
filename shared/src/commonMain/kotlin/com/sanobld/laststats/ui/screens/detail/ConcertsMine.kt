package com.sanobld.laststats.ui.screens.detail

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.remote.ConcertCity
import com.sanobld.laststats.data.remote.ConcertService
import com.sanobld.laststats.data.remote.Show
import com.sanobld.laststats.data.remote.nearFirst
import com.sanobld.laststats.ui.components.M3LabelButton
import com.sanobld.laststats.ui.navigation.NavController
import com.sanobld.laststats.ui.theme.m3Clickable

/** Sections opened or closed by the person, kept while the app runs. */
private val opened = mutableStateMapOf<String, Boolean>()

/** A place: its name, whether it is shown opened at first, and its concerts by date. */
internal class Place(val key: String, val title: String, val open: Boolean, val shows: List<Show>)

/**
 * Near the town first, then the town's country, then the other countries, the ones with most dates first.
 * Inside a country, town by town would scatter the dates: they stay in date order.
 */
internal fun places(shows: List<Show>, town: ConcertCity?, nearName: String, elsewhere: String): List<Place> {
    val near = shows.filter { it.near }
    val rest = shows.filterNot { it.near }.groupBy { it.country }
    val home = town?.countryName?.ifEmpty { null } ?: if (town?.country == "FR" || town?.country == "@") "France" else null
    val order = rest.keys.sortedWith(
        compareBy<String>({ it.isEmpty() }, { !it.equals(home, ignoreCase = true) }, { -(rest[it]?.size ?: 0) }, { it }),
    )
    return listOfNotNull(if (near.isEmpty()) null else Place("near", nearName, true, near.sortedBy { it.date })) +
        order.map { c -> Place("c:$c", c.ifEmpty { elsewhere }, near.isEmpty() && c.equals(home, ignoreCase = true), rest.getValue(c).sortedBy { it.date }) }
}

/** The concerts of the library, gathered by artist (most played first, those nearby on top) or by place. */
internal fun LazyListScope.mineList(
    shows: List<Show>,
    ranking: List<String>,
    byPlace: Boolean,
    town: ConcertCity?,
    columns: Int,
    nav: NavController,
) {
    if (byPlace) {
        for (place in places(shows, town, tx("dt_near_you"), tx("dt_elsewhere"))) {
            val open = opened[place.key] ?: place.open
            item(key = "p_${place.key}") { PlaceHeader(place, open) { opened[place.key] = !open } }
            if (open) {
                items(place.shows.chunked(columns), key = { "p_${place.key}|${it.first().id}|${it.first().artist}" }) { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (show in row) ShowCard(show, nav, Modifier.weight(1f))
                        if (row.size < columns) Spacer(Modifier.weight((columns - row.size).toFloat()))
                    }
                }
            }
        }
    } else {
        val rank = ranking.withIndex().associate { it.value to it.index }
        val artists = shows.groupBy { it.artist }.entries
            .sortedWith(compareBy({ e -> e.value.none { it.near } }, { rank[it.key] ?: Int.MAX_VALUE }))
        items(artists.chunked(columns), key = { "a_${it.first().key}" }) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (entry in row) ArtistCard(entry.key, entry.value.nearFirst(), nav, Modifier.weight(1f))
                if (row.size < columns) Spacer(Modifier.weight((columns - row.size).toFloat()))
            }
        }
    }
}

@Composable
private fun PlaceHeader(place: Place, open: Boolean, onToggle: () -> Unit) {
    val s = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier.fillMaxWidth().m3Clickable(onClick = onToggle, shape = shape).clip(shape)
            .background(if (place.key == "near") s.primaryContainer else s.surfaceContainerHigh)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val color = if (place.key == "near") s.onPrimaryContainer else s.onSurface
        Text(place.title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = color)
        Text(tx("dt_dates_n", mapOf("n" to "${place.shows.size}")), style = MaterialTheme.typography.labelLarge, color = color)
        Spacer(Modifier.width(8.dp))
        Icon(if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = color)
    }
}

/** One artist: how many dates and the closest one; a tap unfolds them all. */
@Composable
private fun ArtistCard(artist: String, shows: List<Show>, nav: NavController, modifier: Modifier) {
    val s = MaterialTheme.colorScheme
    val key = "a:$artist"
    val open = opened[key] ?: false
    var limit by rememberSaveable(artist) { mutableStateOf(6) }
    val first = shows.first()
    val photo = rememberArtistPhoto(first)
    val shape = RoundedCornerShape(24.dp)
    Column(modifier.animateContentSize().clip(shape).background(s.surfaceContainer)) {
        Row(
            Modifier.fillMaxWidth().m3Clickable({ opened[key] = !open }, shape = shape).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ArtistDot(photo, 64)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(artist, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = s.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val place = listOf(first.city.ifEmpty { first.venue }, first.km?.let { "$it km" }.orEmpty()).filter { it.isNotEmpty() }.joinToString(" · ")
                Text(
                    listOf(tx("dt_dates_n", mapOf("n" to "${shows.size}")), dateText(first.date)).joinToString(" · "),
                    style = MaterialTheme.typography.labelMedium, color = s.onSurfaceVariant,
                )
                if (place.isNotEmpty()) {
                    Text(
                        place, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                        color = if (first.near) s.primary else s.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Icon(if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = s.onSurfaceVariant)
        }
        if (open) {
            Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for (show in shows.take(limit)) ShowRow(show, nav)
                if (shows.size > limit) M3LabelButton(tx("dt_events_more"), onClick = { limit += 12 })
                ArtistLink(artist, photo)
            }
        }
    }
}
