package com.sanobld.laststats.ui.screens.detail

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.fmtDuration
import com.sanobld.laststats.ui.navigation.DetailLauncher

/** The facts of an album, then its tracks in order. */
@Composable
fun AlbumSections(model: DetailModel) {
    AlbumRelease(model)
    MyTracksSection(model)
    if (model.tracklist.isEmpty()) return
    Appear {
    SectionHeader(L.detailTracklist)
    TopList(model.tracklist, Modifier.padding(horizontal = 16.dp)) { i, t ->
        ItemTile(
            i, t.name, "", if (t.durationSeconds > 0) fmtDuration(t.durationSeconds) else "",
            t.image.real.ifEmpty { model.infoImage }, null,
        ) { DetailLauncher.open("tracks", t.name, model.artist) }
    }
    }
}
