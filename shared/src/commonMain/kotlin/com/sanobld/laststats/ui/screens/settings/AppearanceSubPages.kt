package com.sanobld.laststats.ui.screens.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.system.SystemHost
import com.sanobld.laststats.system.WidgetService
import com.sanobld.laststats.ui.navigation.NavController
import com.sanobld.laststats.data.local.collectAsState
import kotlinx.coroutines.launch

/**
 * The big groups of the Appearance page open as pages of their own (covers, interface, widgets),
 * so the colours stay on top and nothing needs a long scroll to the bottom.
 */
@Composable
internal fun AppearanceSubPageLinks(nav: NavController) {
    SettingsSection(tx("ap_sub_title")) {
        row {
            SettingActionRow(
                Icons.Rounded.PhotoLibrary, tx("ap_sub_covers"),
                subtitle = tx("ap_sub_covers_s"),
                onClick = { nav.push("settings_covers") { n -> SettingsPageFrame(n, tx("ap_sub_covers")) { AppearanceCoverSections() } } },
            )
        }
        row {
            SettingActionRow(
                Icons.Rounded.TouchApp, tx("ap_sub_ui"),
                subtitle = tx("ap_sub_ui_s"),
                onClick = { nav.push("settings_interface") { n -> SettingsPageFrame(n, tx("ap_sub_ui")) { AppearanceInterfaceSections() } } },
            )
        }
        if (SystemHost.widgets.supported) {
            row {
                SettingActionRow(
                    Icons.Rounded.Widgets, tx("ap_sub_widgets"),
                    subtitle = tx("ap_sub_widgets_s"),
                    onClick = { nav.push("settings_widgets") { n -> SettingsPageFrame(n, tx("ap_sub_widgets")) { AppearanceWidgetSections(n) } } },
                )
            }
        }
    }
}

/** Home screen widgets: gallery, colours, background and artist photos. */
@Composable
internal fun AppearanceWidgetSections(nav: NavController) {
    val settings = AppContainer.instance.settings
    val scope = rememberCoroutineScope()
    val widgetTint by settings.collectAsState(Prefs.widgetTint)
    val widgetBg by settings.collectAsState(Prefs.widgetBg)
    val widgetImages by settings.collectAsState(Prefs.widgetImages)

    SettingsSection(tx("ui_android_widgets")) {
        row {
            SettingActionRow(
                Icons.Rounded.Widgets, tx("wg_title"),
                subtitle = tx("wg_row_s"),
                onClick = { nav.push("widget_gallery") { n -> WidgetGalleryPage(n) } },
            )
        }
        row {
            SettingSwitchRow(
                Icons.Rounded.Palette, tx("ui_colored_widgets"), widgetTint,
                { v ->
                    settings.put(Prefs.widgetTint, v)
                    scope.launch { WidgetService.updateAll(themeOnly = true) }
                },
                subtitle = tx("ui_applies_the_accent_col"),
            )
        }
        row {
            SettingSwitchRow(
                Icons.Rounded.Image, tx("ui_widget_images"), widgetImages,
                { v ->
                    settings.put(Prefs.widgetImages, v)
                    scope.launch { WidgetService.updateAll() }
                },
                subtitle = tx("ui_widget_images_d"),
            )
        }
        row {
            SettingChoiceRow(
                icon = Icons.Rounded.Wallpaper,
                title = tx("ui_widget_bg"),
                description = tx("ui_widget_bg_d"),
                options = listOf(
                    ChoiceOption("poster", tx("ui_widget_bg_poster")),
                    ChoiceOption("plain", tx("ui_widget_bg_plain")),
                    ChoiceOption("none", tx("ui_widget_bg_none")),
                ),
                value = widgetBg,
                onChanged = { v ->
                    settings.put(Prefs.widgetBg, v)
                    scope.launch { WidgetService.updateAll(themeOnly = true) }
                },
            )
        }
    }
}
