package com.sanobld.laststats.ui.screens.profile

import androidx.compose.foundation.clickable
import com.sanobld.laststats.ui.theme.m3Clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.core.DataSource
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.repository.FriendsRepository

private fun otherName() = if (DataSource.lb) "Last.fm" else "ListenBrainz"
private fun mainName() = if (DataSource.lb) "ListenBrainz" else "Last.fm"

/** Asks, one pair at a time, whether two friends with the same name on both services are the same person. */
@Composable
fun FriendLinkPromptHost() {
    val p = FriendsRepository.suggestions.firstOrNull() ?: return
    AlertDialog(
        onDismissRequest = { FriendsRepository.suggestions = FriendsRepository.suggestions.drop(1) },
        title = { Text(tx("fl_same_t")) },
        text = { Text(tx("fl_same_s", mapOf("name" to p.main, "main" to mainName(), "other" to otherName()))) },
        confirmButton = {
            com.sanobld.laststats.ui.components.M3DialogButtons(
                dismissLabel = tx("fl_same_no"),
                onDismiss = { FriendsRepository.refuse(p) },
                confirmLabel = tx("fl_same_yes"),
                onConfirm = { FriendsRepository.link(p.main, p.other) },
            )
        },
    )
}

/**
 * Links (or unlinks) a friend of the main service with an account of the second service, by hand:
 * the same person does not always use the same name on both.
 */
@Composable
fun FriendLinkDialog(username: String, onDone: () -> Unit) {
    val current = FriendsRepository.links()[username.lowercase()]
    var typed by remember { mutableStateOf("") }
    val names = FriendsRepository.otherNames
    AlertDialog(
        onDismissRequest = onDone,
        title = { Text(tx("fl_link_t", mapOf("other" to otherName()))) },
        text = {
            Column {
                if (current != null) {
                    Text(tx("fl_linked", mapOf("name" to current, "other" to otherName())), style = MaterialTheme.typography.bodyMedium)
                } else {
                    Text(tx("fl_link_s", mapOf("name" to username, "other" to otherName())), style = MaterialTheme.typography.bodyMedium)
                    OutlinedTextField(
                        typed, { typed = it.trim() }, Modifier.fillMaxWidth().padding(top = 8.dp),
                        singleLine = true, label = { Text(tx("fl_link_name", mapOf("other" to otherName()))) },
                    )
                    if (names.isNotEmpty()) {
                        Column(Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState()).padding(top = 8.dp)) {
                            for (n in names) {
                                Text(
                                    "@$n", Modifier.fillMaxWidth().m3Clickable(onClick = { typed = n }).padding(vertical = 8.dp),
                                    color = if (n == typed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            com.sanobld.laststats.ui.components.M3DialogButtons(
                dismissLabel = L.commonCancel,
                onDismiss = onDone,
                confirmLabel = if (current != null) tx("fl_unlink") else tx("fl_link_ok"),
                onConfirm = {
                    if (current != null) FriendsRepository.unlink(username)
                    else if (typed.isNotEmpty()) FriendsRepository.link(username, typed)
                    onDone()
                },
                confirmEnabled = current != null || typed.isNotEmpty(),
            )
        },
    )
}
