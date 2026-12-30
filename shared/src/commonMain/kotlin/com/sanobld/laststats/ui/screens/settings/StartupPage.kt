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

/** Tab opened at launch. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StartupPage(nav: NavController) {
    val settings = AppContainer.instance.settings
    val tab by settings.collectAsState(Prefs.startupTab)
    val labels = buildStartupLabels()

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
        SettingsNote(Icons.Rounded.Info, tx("ui_the_selected_tab_will_"), tone = 0)
    }
}
