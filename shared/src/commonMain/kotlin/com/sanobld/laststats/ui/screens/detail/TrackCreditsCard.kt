package com.sanobld.laststats.ui.screens.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Star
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.remote.SampledTrack
import com.sanobld.laststats.ui.navigation.DetailLauncher
import com.sanobld.laststats.ui.theme.m3Clickable

private const val NAMES_SHOWN = 5

/** Who wrote, produced, mixed and played a song, and the songs it samples. Each name opens its page. */
@Composable
internal fun TrackCreditsCard(model: DetailModel) {
    val c = model.credits
    if (!c.hasPeople) return
    val s = MaterialTheme.colorScheme
    com.sanobld.laststats.ui.theme.M3FadeIn {
        Column(
            Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp).fillMaxWidth()
                .clip(RoundedCornerShape(28.dp)).background(s.surfaceContainer).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(tx("dt_credits"), fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium, color = s.onSurface)
            People(Icons.Rounded.Edit, tx("dt_writers"), c.writers.map { it to "" })
            People(Icons.Rounded.Star, tx("dt_producers"), c.producers.map { it to "" })
            People(Icons.Rounded.Headphones, tx("dt_mix"), c.mixers.map { it to "" })
            People(Icons.Rounded.People, tx("dt_musicians"), c.musicians)
            if (c.samples.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    GroupTitle(Icons.Rounded.MusicNote, tx("dt_samples"))
                    for (t in c.samples) SampleRow(t)
                }
            }
        }
    }
}

@Composable
private fun GroupTitle(icon: ImageVector, label: String) {
    val s = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(16.dp), tint = s.primary)
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = s.onSurfaceVariant)
    }
}

/** [names]: a name, then what they did ("" when the title says it all). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun People(icon: ImageVector, label: String, names: List<Pair<String, String>>) {
    if (names.isEmpty()) return
    var all by remember { mutableStateOf(false) }
    val shown = if (all || names.size <= NAMES_SHOWN + 1) names else names.take(NAMES_SHOWN)
    Column {
        GroupTitle(icon, label)
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for ((name, what) in shown) NameChip(name, what) { DetailLauncher.open("artists", name, "") }
            if (shown.size < names.size) NameChip("+${names.size - shown.size}", "") { all = true }
        }
    }
}

@Composable
private fun NameChip(name: String, what: String, onClick: () -> Unit) {
    val s = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    Column(Modifier.m3Clickable(onClick, shape = shape).clip(shape).background(s.secondaryContainer).padding(horizontal = 12.dp, vertical = 7.dp)) {
        Text(name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = s.onSecondaryContainer, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (what.isNotEmpty()) {
            Text(what, style = MaterialTheme.typography.labelSmall, color = s.onSecondaryContainer.copy(alpha = 0.75f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun SampleRow(t: SampledTrack) {
    val s = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier.fillMaxWidth().m3Clickable({ DetailLauncher.open("tracks", t.name, t.artist) }, shape = shape)
            .clip(shape).background(s.surfaceContainerHigh).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(t.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = s.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (t.artist.isNotEmpty()) Text(t.artist, style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.Rounded.ChevronRight, null, Modifier.size(20.dp), tint = s.primary)
    }
}
