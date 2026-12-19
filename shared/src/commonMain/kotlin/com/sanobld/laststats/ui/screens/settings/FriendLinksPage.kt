package com.sanobld.laststats.ui.screens.settings

// settings-search: connections (reached from that page: its texts are found by the settings search)

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.DataSource
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.remote.LastFmService
import com.sanobld.laststats.data.repository.FriendsRepository
import com.sanobld.laststats.ui.components.M3Spinner
import com.sanobld.laststats.ui.navigation.NavController
import com.sanobld.laststats.ui.screens.profile.FriendLinkDialog
import kotlinx.coroutines.CancellationException

/**
 * Says by hand who is who: each friend of the main service can be linked with an account of
 * the second service (names often differ, and the same name can be a stranger).
 */
@Composable
fun FriendLinksPage(nav: NavController) {
    val settings = AppContainer.instance.settings
    val scheme = MaterialTheme.colorScheme
    val other = if (DataSource.lb) "Last.fm" else "ListenBrainz"
    var mainFriends by remember { mutableStateOf<List<String>?>(null) }
    var editing by remember { mutableStateOf<String?>(null) }
    // Read again after each change so the rows show the new links
    var version by remember { mutableStateOf(0) }
    val links = remember(version) { FriendsRepository.links() }

    LaunchedEffect(Unit) {
        val user = settings.get(Prefs.username)
        val key = settings.get(Prefs.apiKey)
        mainFriends = try {
            LastFmService(apiKey = key, username = user).getFriends(limit = 100, withRecentTrack = false)
                .map { it.name }.filter { !it.equals(user, ignoreCase = true) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
        // The names of the second service, offered in the link dialog
        try {
            val o = FriendsRepository.otherService()
            if (o != null) {
                FriendsRepository.otherNames = o.getFriends(limit = 100, withRecentTrack = false)
                    .map { it.name }.filter { !it.equals(o.username, ignoreCase = true) }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }

    SettingsPageFrame(nav, tx("fl_page_t")) {
        Text(
            tx("fl_page_s", mapOf("other" to other)),
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 12.dp),
        )
        val list = mainFriends
        if (list == null) {
            M3Spinner(Modifier.padding(16.dp).size(24.dp))
        } else if (list.isEmpty()) {
            Text(tx("fl_page_none"), color = scheme.onSurfaceVariant, modifier = Modifier.padding(16.dp))
        } else {
            SettingsSection(tx("fl_page_friends")) {
                for (name in list) {
                    row {
                        val linked = links[name.lowercase()]
                        SettingActionRow(
                            icon = if (linked != null) Icons.Rounded.Link else Icons.Rounded.Person,
                            title = name,
                            subtitle = if (linked != null) "$other : @$linked" else tx("fl_page_unlinked"),
                            onClick = { editing = name },
                            trailing = {
                                Icon(
                                    if (linked != null) Icons.Rounded.LinkOff else Icons.Rounded.Link, null,
                                    tint = scheme.primary,
                                )
                            },
                        )
                    }
                }
            }
        }
        Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {}
    }

    val e = editing
    if (e != null) {
        FriendLinkDialog(e) {
            editing = null
            version++
        }
    }
}
