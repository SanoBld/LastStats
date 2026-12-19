package com.sanobld.laststats.ui.screens.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Percent
import androidx.compose.material.icons.rounded.ScreenRotationAlt
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState as collectFlowAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.LiteMode
import com.sanobld.laststats.core.PlatformCaps
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.collectAsState
import com.sanobld.laststats.domain.EcoModeController
import com.sanobld.laststats.ui.components.M3Corners
import com.sanobld.laststats.ui.components.M3CookieBadge
import com.sanobld.laststats.ui.components.M3ShapeMorph
import com.sanobld.laststats.ui.navigation.NavController

/** Power saving: three triggers, a live status card and the list of what changes. */
@Composable
fun BatterySaverPage(nav: NavController) {
    val container = AppContainer.instance
    val settings = container.settings
    val canSystem = EcoModeController.systemSaverSupported

    val manual by settings.collectAsState(Prefs.ecoModeManual)
    val system by settings.collectAsState(Prefs.ecoModeSystem)
    val auto by settings.collectAsState(Prefs.ecoModeAuto)
    val saved by settings.collectAsState(Prefs.ecoModeThreshold)
    val animLevel by settings.collectAsState(Prefs.animLevel)
    val lite by settings.collectAsState(Prefs.liteMode)
    var drag by remember { mutableStateOf<Int?>(null) }
    val threshold = drag ?: saved

    SettingsPageFrame(nav, tx("ui_battery_saver")) {
        StatusCard(container.state.ecoModeReason.collectFlowAsState().value, container.state.ecoBatteryLevel.collectFlowAsState().value)

        SettingsSection(tx("eco_trig")) {
            row {
                SettingSwitchRow(
                    icon = Icons.Rounded.BatterySaver,
                    title = tx("ui_always_on"),
                    subtitle = tx("ui_force_eco_mode_on_rega"),
                    value = manual,
                    onChanged = { settings.put(Prefs.ecoModeManual, it) },
                )
            }
            row {
                SettingSwitchRow(
                    icon = Icons.Rounded.Smartphone,
                    title = tx("eco_sys_t"),
                    subtitle = if (canSystem) tx("eco_sys_s") else tx("eco_sys_na"),
                    value = system && canSystem,
                    onChanged = if (canSystem) { v -> settings.put(Prefs.ecoModeSystem, v) } else null,
                )
            }
            row {
                SettingSwitchRow(
                    icon = Icons.Rounded.BatteryAlert,
                    title = tx("ui_turn_on_below_a_batter"),
                    subtitle = tx("ui_switches_on_by_itself_"),
                    value = auto,
                    onChanged = { settings.put(Prefs.ecoModeAuto, it) },
                )
            }
            row {
                SettingSliderRow(
                    icon = Icons.Rounded.Percent,
                    title = tx("ui_threshold"),
                    valueLabel = "$threshold%",
                    value = threshold.toFloat(),
                    min = 5f,
                    max = 90f,
                    divisions = 17,
                    enabled = auto,
                    onChanged = { drag = it.toInt() },
                    onChangeEnd = {
                        settings.put(Prefs.ecoModeThreshold, it.toInt())
                        drag = null
                    },
                )
            }
        }

        SettingsSection(tx("anim_sec")) {
            row {
                SettingChoiceRow(
                    icon = Icons.Rounded.Animation,
                    title = tx("anim_t"),
                    description = when (animLevel) {
                        2 -> tx("anim_none_s")
                        1 -> tx("anim_reduce_s")
                        else -> tx("anim_full_s")
                    },
                    options = listOf(
                        ChoiceOption("0", tx("anim_full")),
                        ChoiceOption("1", tx("anim_reduce")),
                        ChoiceOption("2", tx("anim_none")),
                    ),
                    value = animLevel.toString(),
                    onChanged = { settings.put(Prefs.animLevel, it.toIntOrNull() ?: 0) },
                )
            }
        }
        Text(
            tx("anim_perf_note"),
            modifier = Modifier.padding(horizontal = 16.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        SettingsSection(tx("lite_sec")) {
            row {
                SettingChoiceRow(
                    icon = Icons.Rounded.Memory,
                    title = tx("lite_t"),
                    description = when (lite) {
                        LiteMode.ON -> tx("lite_on_s")
                        LiteMode.OFF -> tx("lite_off_s")
                        else -> if (PlatformCaps.lowEnd) tx("lite_auto_on") else tx("lite_auto_off")
                    },
                    options = listOf(
                        ChoiceOption(LiteMode.AUTO, tx("lite_auto")),
                        ChoiceOption(LiteMode.ON, tx("lite_on")),
                        ChoiceOption(LiteMode.OFF, tx("lite_off")),
                    ),
                    value = lite,
                    onChanged = { settings.put(Prefs.liteMode, it) },
                )
            }
        }
        Text(
            tx("lite_note"),
            modifier = Modifier.padding(horizontal = 16.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        SettingsSection(tx("eco_chg")) {
            row { SettingTile(title = tx("eco_chg1"), icon = Icons.Rounded.ScreenRotationAlt) }
            row { SettingTile(title = tx("eco_chg2"), icon = Icons.Rounded.Speed) }
            row { SettingTile(title = tx("eco_chg3"), icon = Icons.Rounded.Sync) }
            row { SettingTile(title = tx("eco_chg4"), icon = Icons.Rounded.Animation) }
            row { SettingTile(title = tx("eco_chg5"), icon = Icons.Rounded.Vibration) }
            row { SettingTile(title = tx("eco_chg6"), icon = Icons.Rounded.CloudOff) }
        }

        Text(
            tx("eco_chg_note"),
            modifier = Modifier.padding(horizontal = 16.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun StatusCard(reason: String, level: Int) {
    val scheme = MaterialTheme.colorScheme
    val on = reason.isNotEmpty()
    val fg = if (on) scheme.onPrimaryContainer else scheme.onSurfaceVariant
    val sub = when (reason) {
        EcoModeController.REASON_MANUAL -> tx("eco_why_manual")
        EcoModeController.REASON_SYSTEM -> tx("eco_why_system")
        EcoModeController.REASON_BATTERY -> tx("eco_why_battery", mapOf("n" to level.toString()))
        else -> tx("eco_off_hint")
    }
    M3ShapeMorph(
        radius = M3Corners.all(if (on) 36.dp else 24.dp),
        color = if (on) scheme.primaryContainer else scheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
        padding = androidx.compose.foundation.layout.PaddingValues(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            M3CookieBadge(color = if (on) scheme.primary else scheme.surfaceContainerHighest, size = 60.dp) {
                AnimatedContent(
                    on,
                    transitionSpec = { (scaleIn(tween(250)) + fadeIn(tween(250))) togetherWith (scaleOut(tween(150)) + fadeOut(tween(150))) },
                    label = "ecoIcon",
                ) { v ->
                    Icon(
                        if (v) Icons.Rounded.BatterySaver else Icons.Rounded.BatteryFull,
                        null,
                        modifier = Modifier.size(30.dp),
                        tint = if (v) scheme.onPrimary else scheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.width(16.dp))
            AnimatedContent(
                reason,
                modifier = Modifier.weight(1f),
                transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(150)) },
                label = "ecoText",
            ) { _ ->
                Column {
                    Text(
                        if (on) tx("eco_on") else tx("eco_off"),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = fg,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(sub, style = MaterialTheme.typography.bodyMedium, color = fg.copy(alpha = 0.8f))
                }
            }
            if (level >= 0) {
                Spacer(Modifier.width(8.dp))
                M3ShapeMorph(
                    radius = M3Corners.all(14.dp),
                    color = scheme.secondaryContainer,
                    padding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Text(
                        "$level%",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = scheme.onSecondaryContainer,
                    )
                }
            }
        }
    }
}
