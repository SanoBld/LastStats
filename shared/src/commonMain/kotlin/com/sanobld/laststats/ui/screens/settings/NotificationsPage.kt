package com.sanobld.laststats.ui.screens.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CircleNotifications
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.DonutLarge
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.DataSource
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.collectAsState
import com.sanobld.laststats.system.BackgroundTasks
import com.sanobld.laststats.system.NotificationCenter
import com.sanobld.laststats.ui.navigation.NavController
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch


/** What is switched on, and when. Every change re-registers the background tasks. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsPage(nav: NavController) {
    val settings = AppContainer.instance.settings
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme

    var hasPermission by remember { mutableStateOf(NotificationCenter.hasPermission()) }
    var testSent by remember { mutableStateOf(false) }
    var timeDialog by remember { mutableStateOf<String?>(null) }

    val milestoneOn by settings.collectAsState(Prefs.notifMilestoneEnabled)
    val interval by settings.collectAsState(Prefs.notifMilestoneInterval)
    val grandOn by settings.collectAsState(Prefs.notifGrandEnabled)
    val dailyOn by settings.collectAsState(Prefs.notifDailyEnabled)
    val dailyHour by settings.collectAsState(Prefs.notifDailyHour)
    val dailyMin by settings.collectAsState(Prefs.notifDailyMin)
    val weeklyOn by settings.collectAsState(Prefs.notifWeeklyEnabled)
    val weeklyDay by settings.collectAsState(Prefs.notifWeeklyDay)
    val weeklyHour by settings.collectAsState(Prefs.notifWeeklyHour)
    val weeklyMin by settings.collectAsState(Prefs.notifWeeklyMin)
    val newsOn by settings.collectAsState(Prefs.notifNewsEnabled)
    val showBadge by settings.collectAsState(Prefs.showNewsBadge)
    val syncOn by settings.collectAsState(Prefs.notifSyncEnabled)
    val syncFullOn by settings.collectAsState(Prefs.notifSyncFullEnabled)
    val syncDetail by settings.collectAsState(Prefs.notifSyncProgressDetail)
    val dlOn by settings.collectAsState(Prefs.notifDownloadEnabled)

    LaunchedEffect(testSent) {
        if (testSent) {
            delay(3000)
            testSent = false
        }
    }

    fun setBool(pref: com.sanobld.laststats.data.local.BoolPref, v: Boolean) {
        settings.put(pref, v)
        BackgroundTasks.scheduleAll()
    }

    fun changeInterval(v: Int) {
        settings.put(Prefs.notifMilestoneInterval, v)
        // Reset so the new interval is detected fresh.
        BackgroundTasks.resetMilestoneCount()
        BackgroundTasks.scheduleAll()
    }

    SettingsPageFrame(nav, L.settingsNotifications) {
        val active = listOf(milestoneOn, grandOn, dailyOn, weeklyOn, newsOn, syncOn).count { it }
        val on = hasPermission && active > 0
        SettingsStatusCard(
            on = on,
            iconOn = Icons.Rounded.NotificationsActive,
            iconOff = Icons.Rounded.NotificationsOff,
            title = tx(if (on) "st_notif_on" else "st_notif_off"),
            subtitle = when {
                !hasPermission -> tx("st_notif_perm")
                active == 0 -> tx("st_notif_none")
                else -> tx("st_notif_count", mapOf("n" to "$active"))
            },
        )

        if (!hasPermission) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(scheme.errorContainer)
                    .padding(16.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(Icons.Rounded.NotificationsOff, null, tint = scheme.onErrorContainer, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(L.notifPermissionDisabledTitle, color = scheme.onErrorContainer, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(L.notifPermissionDisabledBody, color = scheme.onErrorContainer, fontSize = 13.sp)
                    Spacer(Modifier.height(10.dp))
                    FilledTonalButton(
                        onClick = { scope.launch { hasPermission = NotificationCenter.requestPermission() } },
                        colors = androidx.compose.material3.ButtonDefaults.filledTonalButtonColors(
                            containerColor = scheme.onErrorContainer,
                            contentColor = scheme.errorContainer,
                        ),
                    ) { Text(L.notifGrantPermission) }
                }
            }
        }

        SettingsNote(Icons.Rounded.Info, L.notifWorkManagerInfo, tone = 1)

        // Milestones and recaps use the Last.fm API: hidden with ListenBrainz.
        if (!DataSource.lb) {
            SettingsSection(L.onboardMilestonesSection) {
                row {
                    SettingSwitchRow(
                        Icons.Rounded.EmojiEvents, L.onboardGrandMilestonesTitle, grandOn,
                        if (hasPermission) ({ v -> setBool(Prefs.notifGrandEnabled, v) }) else null,
                        subtitle = "1K · 5K · 10K · 25K · 50K · 100K · 250K · 500K · 1M",
                    )
                }
                if (grandOn) {
                    row { GrandMilestoneInfo() }
                }
                row {
                    SettingSwitchRow(
                        Icons.Rounded.Flag, L.notifIntervalTitle, milestoneOn,
                        if (hasPermission) ({ v -> setBool(Prefs.notifMilestoneEnabled, v) }) else null,
                        subtitle = L.notifIntervalSubtitle,
                    )
                }
                if (milestoneOn) {
                    row {
                        SettingChoiceRow(
                            icon = Icons.Rounded.Tune,
                            title = L.notifIntervalTitle,
                            description = L.notifIntervalDescription,
                            options = (setOf(100, 250, 500, 1000, interval)).sorted().map { ChoiceOption("$it", "$it") },
                            value = "$interval",
                            onChanged = { changeInterval(it.toInt()) },
                        )
                    }
                    row {
                        SettingTextRow(
                            icon = Icons.Rounded.Edit,
                            title = L.notifCustomValueLabel,
                            hint = "scrobbles",
                            value = "$interval",
                            numeric = true,
                            onChanged = { v ->
                                val parsed = v.toIntOrNull()
                                if (parsed != null && parsed > 0) changeInterval(parsed)
                            },
                        )
                    }
                }
            }

            SettingsSection(L.notifRecapsSection) {
                row {
                    SettingSwitchRow(
                        Icons.Rounded.Today, L.onboardDailyRecapTitle, dailyOn,
                        if (hasPermission) ({ v -> setBool(Prefs.notifDailyEnabled, v) }) else null,
                        subtitle = L.notifDailyRecapSubtitle,
                    )
                }
                if (dailyOn) {
                    row {
                        SettingTimeRow(Icons.Rounded.Schedule, L.notifTimeNotifyAt, dailyHour, dailyMin, { timeDialog = "daily" })
                    }
                }
                row {
                    SettingSwitchRow(
                        Icons.Rounded.DateRange, L.onboardWeeklyRecapTitle, weeklyOn,
                        if (hasPermission) ({ v -> setBool(Prefs.notifWeeklyEnabled, v) }) else null,
                        subtitle = L.notifWeeklyRecapSubtitle,
                    )
                }
                if (weeklyOn) {
                    row {
                        SettingChoiceRow(
                            icon = Icons.Rounded.Event,
                            title = L.notifDayOfWeek,
                            options = (0 until 7).map { ChoiceOption("${it + 1}", L.weekdaysShort[it]) },
                            value = "$weeklyDay",
                            onChanged = { v ->
                                settings.put(Prefs.notifWeeklyDay, v.toInt())
                                BackgroundTasks.scheduleAll()
                            },
                        )
                    }
                    row {
                        SettingTimeRow(Icons.Rounded.Schedule, L.notifTimeNotifyAt, weeklyHour, weeklyMin, { timeDialog = "weekly" })
                    }
                }
            }
        }

        SettingsSection(L.notifSyncSection) {
            row {
                SettingSwitchRow(
                    Icons.Rounded.History, L.notifSyncFullTitle, syncFullOn,
                    if (hasPermission) ({ v -> setBool(Prefs.notifSyncFullEnabled, v) }) else null,
                    subtitle = L.notifSyncFullSubtitle,
                )
            }
            row {
                SettingSwitchRow(
                    Icons.Rounded.Sync, L.notifSyncOtherTitle, syncOn,
                    if (hasPermission) ({ v -> setBool(Prefs.notifSyncEnabled, v) }) else null,
                    subtitle = L.notifSyncOtherSubtitle,
                )
            }
            if (syncOn || syncFullOn) {
                row {
                    SettingSwitchRow(
                        Icons.Rounded.DonutLarge, L.notifSyncDetailTitle, syncDetail,
                        { v -> setBool(Prefs.notifSyncProgressDetail, v) },
                        subtitle = L.notifSyncDetailSubtitle,
                    )
                }
            }
        }

        SettingsSection(tx("ntf_dl_section")) {
            row {
                SettingSwitchRow(
                    Icons.Rounded.Download, tx("ntf_dl_title"), dlOn,
                    if (hasPermission) ({ v -> setBool(Prefs.notifDownloadEnabled, v) }) else null,
                    subtitle = tx("ntf_dl_sub"),
                )
            }
        }

        SettingsSection(L.notifNewsSection) {
            row {
                SettingSwitchRow(
                    Icons.Rounded.Campaign, L.onboardNewsTitle, newsOn,
                    if (hasPermission) ({ v -> setBool(Prefs.notifNewsEnabled, v) }) else null,
                    subtitle = L.notifNewsSubtitle,
                )
            }
            row {
                SettingSwitchRow(
                    Icons.Rounded.CircleNotifications, L.notifBadgeOnDashboard, showBadge,
                    { v -> settings.put(Prefs.showNewsBadge, v) },
                    subtitle = L.notifBadgeSubtitle,
                )
            }
        }

        if (hasPermission) {
            SettingsSection(L.notifTestLabel) {
                row {
                    SettingTile(
                        title = L.notifSendTest,
                        leading = {
                            Icon(
                                if (testSent) Icons.Rounded.CheckCircle else Icons.Rounded.NotificationsActive,
                                null,
                                tint = if (testSent) scheme.tertiary else scheme.primary,
                            )
                        },
                        subtitle = if (testSent) L.notifSentCheckBar else L.notifMakeSureWorks,
                        trailing = {
                            AnimatedContent(testSent, label = "testBtn") { sent ->
                                if (sent) {
                                    Text(L.notifSentBang, color = scheme.tertiary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                } else {
                                    FilledTonalButton(onClick = {
                                        NotificationCenter.showTest()
                                        testSent = true
                                    }) { Text(L.notifSendButton) }
                                }
                            }
                        },
                    )
                }
            }
        }
    }

    val which = timeDialog
    if (which != null) {
        val h = if (which == "daily") dailyHour else weeklyHour
        val m = if (which == "daily") dailyMin else weeklyMin
        TimeDialog(
            hour = h,
            minute = m,
            onDismiss = { timeDialog = null },
            onPicked = { nh, nm ->
                timeDialog = null
                if (which == "daily") {
                    settings.put(Prefs.notifDailyHour, nh)
                    settings.put(Prefs.notifDailyMin, nm)
                } else {
                    settings.put(Prefs.notifWeeklyHour, nh)
                    settings.put(Prefs.notifWeeklyMin, nm)
                }
                BackgroundTasks.scheduleAll()
            },
        )
    }
}

/** 24 hour time picker in a dialog. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TimeDialog(hour: Int, minute: Int, onDismiss: () -> Unit, onPicked: (Int, Int) -> Unit) {
    val state = rememberTimePickerState(initialHour = hour, initialMinute = minute, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { TimePicker(state = state) },
        confirmButton = {
            com.sanobld.laststats.ui.components.M3DialogButtons(
                dismissLabel = L.commonCancel,
                onDismiss = onDismiss,
                confirmLabel = L.commonApply,
                onConfirm = { onPicked(state.hour, state.minute) },
            )
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GrandMilestoneInfo() {
    val scheme = MaterialTheme.colorScheme
    val msgs = L.notifThresholdMessages
    val examples = listOf("1,000", "10,000", "100,000", "1,000,000").mapIndexed { i, c -> c to msgs.getOrElse(i) { "" } }
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 14.dp)) {
        Text(L.notifThresholdIntro, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (t in listOf("1K", "5K", "10K", "25K", "50K", "100K", "250K", "500K", "1M")) {
                Text(
                    t,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = scheme.onPrimaryContainer,
                    modifier = Modifier
                        .clip(RoundedCornerShape(24.dp))
                        .background(scheme.primaryContainer)
                        .border(1.dp, scheme.primary.copy(alpha = 0.3f), RoundedCornerShape(24.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        for ((count, msg) in examples) {
            Row(Modifier.padding(bottom = 6.dp), verticalAlignment = Alignment.Top) {
                Text(
                    count,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(scheme.surfaceContainerLow)
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(msg, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            }
        }
    }
}
