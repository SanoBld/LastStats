package com.sanobld.laststats.ui.screens.detail

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.fmtDuration
import com.sanobld.laststats.ui.navigation.DetailLauncher

/** The tracks of an album, in order. */
@Composable
fun AlbumSections(model: DetailModel) {
    AlbumRelease(model)
    if (model.tracklist.isEmpty()) return
    SectionHeader(L.detailTracklist)
    Column(Modifier.padding(horizontal = 16.dp)) {
        model.tracklist.forEachIndexed { i, t ->
            com.sanobld.laststats.ui.theme.M3Reveal(delayMs = (i * 30).coerceAtMost(300)) {
            ItemTile(
                i, t.name, "", if (t.durationSeconds > 0) fmtDuration(t.durationSeconds) else "",
                t.image.real.ifEmpty { model.infoImage }, null,
            ) { DetailLauncher.open("tracks", t.name, model.artist) }
            }
        }
    }
}
