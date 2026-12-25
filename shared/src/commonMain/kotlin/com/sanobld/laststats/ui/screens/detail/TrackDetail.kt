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
                com.sanobld.laststats.ui.components.M3TonalButton(
                    onClick = { M3Overlay.copy(model.lyrics, L.detailLyricsCopied) }, color = s.secondaryContainer,
                    width = 40.dp, height = 40.dp, radius = com.sanobld.laststats.ui.components.M3Corners.all(20.dp),
                    padding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                ) {
                    Icon(
                        Icons.Rounded.ContentCopy, L.detailCopyLyrics, tint = s.onSecondaryContainer,
                        modifier = Modifier.size(18.dp).align(Alignment.Center),
                    )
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
