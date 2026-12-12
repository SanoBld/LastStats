package com.sanobld.laststats.ui.screens.settings
// settings-search: appearance

import com.sanobld.laststats.ui.theme.m3Clickable
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddToHomeScreen
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import com.sanobld.laststats.core.decodeImageBitmap
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.resources.Res
import com.sanobld.laststats.system.AppIconService

private val IconGroups = listOf(
    "ic_group_main" to listOf("default", "white", "nothing_white", "blue", "red"),
    "ic_group_colors" to listOf("google", "google_rose", "google_magenta", "google_violet", "google_blue", "google_cyan", "google_turquoise", "google_green", "google_lime", "google_yellow", "google_orange", "google_gray"),
    "ic_group_thin" to listOf("old_default", "old_white", "old_nothing_black", "old_nothing_white", "old_blue", "old_red"),
)

/** Launcher icon picker for Settings > Appearance: one swipeable row per group. Shown only where the platform can switch icons. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppIconSection() {
    if (!AppIconService.supported) return
    val scheme = MaterialTheme.colorScheme
    // the dark "Nothing" icon is now the main one
    var current by remember { mutableStateOf(AppIconService.current().let { if (it == "nothing_black") "default" else it }) }

    val all = remember { IconGroups.flatMap { it.second } }
    val starts = remember { IconGroups.runningFold(0) { acc, g -> acc + g.second.size }.dropLast(1) }
    val state = rememberLazyListState(initialFirstVisibleItemIndex = (all.indexOf(current) - 1).coerceAtLeast(0))
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val haptic = com.sanobld.laststats.core.rememberHaptics()
    // Group of the first fully visible icon, to light its chip
    val shownGroup by androidx.compose.runtime.remember {
        androidx.compose.runtime.derivedStateOf {
            val first = state.firstVisibleItemIndex + if (state.firstVisibleItemScrollOffset > 0) 1 else 0
            starts.indexOfLast { it <= first }.coerceAtLeast(0)
        }
    }

    SettingsSection(tx("ic_title")) {
        row {
            Column(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 14.dp)) {
                // Groups: chips that jump to the group in the single row below
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(IconGroups.size) { g ->
                        com.sanobld.laststats.ui.components.M3Chip(
                            label = tx(IconGroups[g].first),
                            selected = g == shownGroup,
                            onSelected = { scope.launch { state.animateScrollToItem(starts[g]) } },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                LazyRow(
                    state = state,
                    flingBehavior = rememberSnapFlingBehavior(state),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    all.forEachIndexed { i, k ->
                        if (i > 0 && i in starts) {
                            item(key = "sep$i") {
                                androidx.compose.foundation.layout.Box(
                                    Modifier.padding(top = 20.dp, start = 4.dp, end = 4.dp).width(1.dp).height(40.dp)
                                        .background(scheme.outlineVariant),
                                )
                            }
                        }
                        item(key = k) {
                            IconTile(k, k == current) {
                                if (k != current && AppIconService.set(k)) {
                                    haptic(com.sanobld.laststats.core.M3Haptic.Medium)
                                    current = k
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    tx("ic_note"),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                Spacer(Modifier.height(12.dp))
                FilledTonalButton(onClick = { AppIconService.pin(current) }, modifier = Modifier.padding(horizontal = 16.dp)) {
                    Icon(Icons.Rounded.AddToHomeScreen, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(tx("ic_pin"))
                }
            }
        }
    }
}

@Composable
private fun IconTile(key: String, selected: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val bitmap by produceIcon(key)
    val border by animateColorAsState(if (selected) scheme.primary else Color.Transparent, label = "icBorder")
    val fill by animateColorAsState(if (selected) scheme.primaryContainer else Color.Transparent, label = "icFill")
    Column(
        Modifier.width(76.dp).clip(RoundedCornerShape(24.dp)).m3Clickable(onClick = onClick, shape = RoundedCornerShape(24.dp)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier
                .clip(RoundedCornerShape(24.dp))
                .background(fill)
                .border(3.dp, border, RoundedCornerShape(24.dp))
                .padding(4.dp),
        ) {
            val bmp = bitmap
            if (bmp != null) {
                Image(bmp, null, Modifier.size(56.dp).clip(RoundedCornerShape(18.dp)))
            } else {
                Spacer(Modifier.size(56.dp).clip(RoundedCornerShape(20.dp)).background(scheme.surfaceContainerHighest))
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            tx("ic_$key"),
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
            color = if (selected) scheme.primary else scheme.onSurface,
        )
    }
}

@OptIn(org.jetbrains.compose.resources.ExperimentalResourceApi::class)
@Composable
private fun produceIcon(key: String): androidx.compose.runtime.State<ImageBitmap?> =
    androidx.compose.runtime.produceState<ImageBitmap?>(null, key) {
        value = try {
            decodeImageBitmap(Res.readBytes("files/app_icons/$key.png"), 192)
        } catch (_: Exception) {
            null
        }
    }
