package com.sanobld.laststats.ui.screens.settings

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.SpatialAudioOff
import androidx.compose.material.icons.rounded.MusicVideo
import com.sanobld.laststats.ui.components.M3Chip
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.data.local.collectAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.MergeType
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.core.DataSource
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.fmtCompact
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.core.Service
import com.sanobld.laststats.core.txFor
import androidx.compose.material.icons.rounded.Public
import com.sanobld.laststats.data.remote.MotionArtworkService
import com.sanobld.laststats.data.remote.SpotifyCanvasService
import com.sanobld.laststats.ui.components.BrandIcon
import com.sanobld.laststats.ui.components.M3Overlay
import com.sanobld.laststats.ui.components.M3TonalButton
import com.sanobld.laststats.ui.navigation.NavController
import kotlinx.coroutines.launch

private enum class BtnStyle { Filled, Tonal, Outlined }

/** One card per linked service, with its status and a big button for each action. */
@Composable
fun ConnectionsPage(nav: NavController, username: String) {
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var spOn by remember { mutableStateOf(SpotifyCanvasService.isConnected()) }
    val body = MaterialTheme.typography.bodyMedium.copy(color = scheme.onSurfaceVariant)
    val small = MaterialTheme.typography.bodySmall

    fun openAccount(keysOnly: Boolean) {
        nav.push(if (keysOnly) "settings_account_keys" else "settings_account_manage") {
            AccountPage(it, username, keysOnly)
        }
    }

    SettingsPageFrame(nav, tx("conn_title")) {
        val settings = AppContainer.instance.settings
        val main = DataSource.main
        // Counts disconnections so the cards and the merge section follow
        var changes by remember { mutableStateOf(0) }
        val others = remember(changes) { DataSource.others(settings) }
        val both = others.isNotEmpty()
        var askOff by remember { mutableStateOf<Service?>(null) }

        @Composable
        fun logo(service: Service) {
            BrandIcon(service.icon, Icons.Rounded.GraphicEq, size = 24.dp, color = scheme.onPrimaryContainer)
        }

        // The main service
        ServiceCard(
            logo = { logo(main) },
            title = main.label,
            status = "@$username · " + tx("conn_main"),
            connected = true,
            description = { Text(tx("conn_desc_" + main.id), style = body) },
            actions = {
                when (main) {
                    Service.LFM -> ActionButton(BtnStyle.Filled, Icons.Rounded.Key, "${tx("conn_keys")} (${tx("rec")})") { openAccount(true) }
                    Service.LB, Service.SONO -> ActionButton(BtnStyle.Filled, Icons.Rounded.Key, txFor(main, "acct_lb_token")) { openAccount(true) }
                    // Nothing to set up: the records are public
                    Service.TEAL -> Unit
                }
                ActionButton(BtnStyle.Tonal, Icons.Rounded.ManageAccounts, tx("conn_manage")) { openAccount(false) }
            },
        )

        // Every other service: connect it here (the main one stays), then merge the histories.
        if (both) {
            androidx.compose.material3.Surface(
                color = scheme.tertiaryContainer, shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    for (service in listOf(main) + others.map { it.service }) {
                        BrandIcon(service.icon, Icons.Rounded.GraphicEq, size = 24.dp, color = scheme.onTertiaryContainer)
                        Spacer(Modifier.width(8.dp))
                    }
                    Spacer(Modifier.width(4.dp))
                    Text(
                        tx("conn_multi_on", mapOf("n" to "${others.size + 1}")),
                        color = scheme.onTertiaryContainer, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        for (service in Service.entries.filter { it != main }) {
            val account = others.firstOrNull { it.service == service }
            ServiceCard(
                logo = { logo(service) },
                title = service.label,
                status = account?.let { "@" + it.user } ?: tx("sp_off"),
                connected = account != null,
                description = {
                    Column {
                        Text(tx("conn_desc_" + service.id), style = body)
                        if (account != null) {
                            Spacer(Modifier.height(6.dp))
                            Text(tx("conn_other_on"), style = small, color = scheme.onSurfaceVariant)
                        }
                    }
                },
                actions = {
                    if (account != null) {
                        ActionButton(BtnStyle.Outlined, Icons.Rounded.Logout, tx("conn_disconnect")) { askOff = service }
                    } else {
                        ActionButton(BtnStyle.Tonal, Icons.Rounded.Login, tx("conn_connect")) {
                            nav.push("settings_add_other_" + service.id) { AddOtherPage(it, service) }
                        }
                    }
                },
            )
        }
        if (both) {
            // Options of the services together, in one group like the other settings
            var mergeOn by remember { mutableStateOf(DataSource.merge) }
            var friendsOn by remember { mutableStateOf(settings.get(Prefs.friendsCombine)) }
            // Friend lists can only be joined when two connected services have friends
            val twoFriendLists = (listOf(main) + others.map { it.service }).count { it.friends } >= 2
            SettingsSection(tx("conn_multi_section")) {
                row {
                    // New plays of the other services join the history at each sync
                    SettingSwitchRow(
                        icon = Icons.Rounded.MergeType,
                        title = tx("lfm_merge_t"),
                        subtitle = tx("lfm_merge_note"),
                        value = mergeOn,
                        onChanged = {
                            DataSource.setMerge(settings, it)
                            mergeOn = it
                            // Years already saved lack the other services: fill them now, not only the next 3 days
                            if (it && DataSource.mergeActive(settings)) MergeJob.start(autoAdd = true)
                            else if (!it) MergeJob.reset()
                        },
                    )
                }
                row {
                    SettingActionRow(
                        icon = Icons.Rounded.MergeType,
                        title = tx("multi_check_t"),
                        subtitle = tx("merge_open_s"),
                        onClick = { nav.push("settings_merge") { MergePage(it) } },
                    )
                }
                if (twoFriendLists) {
                    row {
                        // Friends of the services in one list (the same person is proposed to be shown once)
                        SettingSwitchRow(
                            icon = Icons.Rounded.Group,
                            title = tx("fl_combine_t"),
                            subtitle = tx("fl_combine_s"),
                            value = friendsOn,
                            onChanged = {
                                settings.put(Prefs.friendsCombine, it)
                                friendsOn = it
                            },
                        )
                    }
                }
                if (twoFriendLists && friendsOn) {
                    row {
                        // Same name on two services: only proposed when asked for (a stranger can share a name)
                        var sameOn by remember { mutableStateOf(settings.get(Prefs.friendsSameName)) }
                        SettingSwitchRow(
                            icon = Icons.Rounded.Group,
                            title = tx("fl_same_opt_t"),
                            subtitle = tx("fl_same_opt_s"),
                            value = sameOn,
                            onChanged = {
                                settings.put(Prefs.friendsSameName, it)
                                sameOn = it
                            },
                        )
                    }
                    row {
                        SettingActionRow(
                            icon = Icons.Rounded.MergeType,
                            title = tx("fl_page_t"),
                            subtitle = tx("fl_page_row_s"),
                            onClick = { nav.push("settings_friend_links") { FriendLinksPage(it) } },
                        )
                    }
                }
            }
        }
        askOff?.let { service ->
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { askOff = null },
                title = { Text(tx("conn_other_off_t", mapOf("other" to service.label))) },
                text = { Text(tx("conn_other_off_s")) },
                confirmButton = {
                    com.sanobld.laststats.ui.components.M3DialogButtons(
                        dismissLabel = L.commonCancel,
                        onDismiss = { askOff = null },
                        confirmLabel = tx("conn_disconnect"),
                        onConfirm = {
                            askOff = null
                            // Forgets this account only; the main one and the saved history stay
                            DataSource.disconnect(settings, service)
                            if (!DataSource.canMerge(settings)) {
                                DataSource.setMerge(settings, false)
                                MergeJob.reset()
                            }
                            changes++
                            M3Overlay.toast(tx("conn_other_off_done"))
                        },
                    )
                },
            )
        }

        ServiceCard(
            logo = { BrandIcon("assets/icons/spotify.svg", Icons.Rounded.GraphicEq, size = 24.dp, color = scheme.onPrimaryContainer) },
            title = "Spotify",
            status = tx(if (spOn) "sp_on" else "sp_off"),
            connected = spOn,
            description = {
                Column {
                    Text(tx("conn_sp_desc"), style = body)
                    Spacer(Modifier.height(6.dp))
                    Text(tx("sp_risk_note"), style = small, color = scheme.error)
                    Spacer(Modifier.height(6.dp))
                    Text(tx("sp_perf_note"), style = small, color = scheme.error)
                    Spacer(Modifier.height(6.dp))
                    Text(tx("conn_q_note"), style = small, color = scheme.onSurfaceVariant)
                }
            },
            actions = {
                ActionButton(
                    style = if (spOn) BtnStyle.Outlined else BtnStyle.Filled,
                    icon = if (spOn) Icons.Rounded.Logout else Icons.Rounded.Login,
                    label = tx(if (spOn) "conn_disconnect" else "conn_connect"),
                ) {
                    if (spOn) {
                        scope.launch {
                            SpotifyCanvasService.disconnect()
                            // Forget the video links looked up so far (they may hold old failures).
                            MotionArtworkService.clearMemory()
                            spOn = false
                            M3Overlay.toast(tx("sp_off_s"))
                        }
                    } else {
                        nav.openSpotifyLogin { ok ->
                            if (ok) scope.launch { MotionArtworkService.clearMemory() }
                            spOn = ok
                        }
                    }
                }
            },
        )
        // The history files (no login needed), and which source wins when two of them have the same play
        SettingsSection(tx("prio_section")) {
            row {
                val files = remember { com.sanobld.laststats.data.local.ImportFilesStore.list() }
                SettingActionRow(
                    icon = Icons.Rounded.History,
                    title = tx("imp_title"),
                    subtitle = if (files.isEmpty()) tx("imp_conn_s")
                    else tx("imp_conn_n", mapOf("f" to "${files.size}", "n" to fmtCompact(files.sumOf { it.plays }))),
                    onClick = { nav.openSpotifyImport() },
                )
            }
            row {
                SettingActionRow(
                    icon = Icons.Rounded.MergeType,
                    title = tx("prio_title"),
                    subtitle = tx("prio_row_s"),
                    onClick = { nav.push("settings_priority") { PriorityPage(it) } },
                )
            }
        }

        MusicPlatformSection()
    }
}

@Composable
private fun ActionButton(style: BtnStyle, icon: ImageVector, label: String, onClick: () -> Unit) {
    val sc = MaterialTheme.colorScheme
    val (bg, fg) = when (style) {
        BtnStyle.Filled -> sc.primary to sc.onPrimary
        BtnStyle.Tonal -> sc.surface to sc.primary
        BtnStyle.Outlined -> sc.surface to sc.onSurfaceVariant
    }
    M3TonalButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        color = bg,
        width = null,
        height = 42.dp,
    ) {
        Row(Modifier.align(Alignment.Center), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = fg, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(label, color = fg, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun ServiceCard(
    logo: @Composable () -> Unit,
    title: String,
    status: String,
    connected: Boolean,
    description: @Composable () -> Unit,
    actions: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    // The explanations open with a tap on the header: the whole page holds on one screen
    var open by remember(title) { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(scheme.surfaceContainerHighest)
            .animateContentSize()
            .padding(14.dp),
    ) {
        Row(Modifier.clickable { open = !open }, verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(scheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) { logo() }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(if (connected) scheme.primary else scheme.outline))
                    Spacer(Modifier.width(6.dp))
                    Text(status, style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                }
            }
            Icon(if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, tx("imp_details"), tint = scheme.onSurfaceVariant)
        }
        if (open) {
            Spacer(Modifier.height(10.dp))
            description()
        }
        Spacer(Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) { actions() }
    }
}

/** Which music platforms get a link on artist, album and track pages. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MusicPlatformSection() {
    val scheme = MaterialTheme.colorScheme
    val settings = AppContainer.instance.settings
    val platformRaw by settings.collectAsState(Prefs.musicPlatform)
    val platforms = platformRaw.split(',').filter { it.isNotEmpty() }.toSet()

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
                        "sonosphere" to Icons.Rounded.Public,
                        "spotify" to Icons.Rounded.SpatialAudioOff,
                        "ytmusic" to Icons.Rounded.MusicVideo,
                    )
                    for ((key, icon) in items) {
                        M3Chip(
                            label = when (key) {
                                "all" -> L.settingsShowAllPlatformLinks
                                "lastfm" -> L.platformLastfm
                                "listenbrainz" -> "ListenBrainz"
                                "sonosphere" -> "Sonosphere"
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
}
