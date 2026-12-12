package com.sanobld.laststats.ui.screens.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MusicVideo
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.SpatialAudioOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.DataSource
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.collectAsState
import com.sanobld.laststats.ui.components.M3Chip
import com.sanobld.laststats.ui.navigation.NavController

/** Tab opened at launch and the music platforms shown as links. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StartupPage(nav: NavController) {
    val scheme = MaterialTheme.colorScheme
    val settings = AppContainer.instance.settings
    val tab by settings.collectAsState(Prefs.startupTab)
    val platformRaw by settings.collectAsState(Prefs.musicPlatform)
    val platforms = platformRaw.split(',').filter { it.isNotEmpty() }.toSet()
    val labels = buildStartupLabels()

    fun toggle(key: String) {
        val next = platforms.toMutableSet()
        if (key == "all") {
            if ("all" in next) next.clear() else { next.clear(); next.add("all") }
        } else {
            next.remove("all")
            if (!next.remove(key)) next.add(key)
        }
        settings.put(Prefs.musicPlatform, next.joinToString(","))
    }

    SettingsPageFrame(nav, L.settingsStartupPage) {
        SettingsSection(L.settingsStartupTab) {
            row {
                SettingChoiceRow(
                    icon = Icons.Rounded.RocketLaunch,
                    title = L.settingsStartupTab,
                    description = tx("ui_choose_the_tab_display"),
                    options = labels.mapIndexed { i, e -> ChoiceOption(i.toString(), e.second, e.first) },
                    value = tab.toString(),
                    onChanged = { v -> settings.put(Prefs.startupTab, v.toIntOrNull() ?: 0) },
                )
            }
        }
        SettingsSection(L.settingsMusicPlatform) {
            row {
                // Text and chips in one full-width block (the chips used to sit in a narrower box)
                Column(Modifier.fillMaxWidth()) {
                Text(
                    L.settingsMusicPlatformSub,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 10.dp),
                )
                FlowRow(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val items = listOf(
                        "all" to Icons.Rounded.DoneAll,
                        "lastfm" to Icons.Rounded.BarChart,
                        "listenbrainz" to Icons.Rounded.Album,
                        "spotify" to Icons.Rounded.SpatialAudioOff,
                        "ytmusic" to Icons.Rounded.MusicVideo,
                    )
                    for ((key, icon) in items) {
                        M3Chip(
                            label = when (key) {
                                "all" -> L.settingsShowAllPlatformLinks
                                "lastfm" -> L.platformLastfm
                                "listenbrainz" -> "ListenBrainz"
                                "spotify" -> L.platformSpotify
                                else -> L.platformYtMusic
                            },
                            selected = key in platforms,
                            onSelected = { toggle(key) },
                            icon = icon,
                        )
                    }
                }
                }
            }
        }
        SettingsNote(Icons.Rounded.Info, tx("ui_the_selected_tab_will_"), tone = 0)
    }
}
