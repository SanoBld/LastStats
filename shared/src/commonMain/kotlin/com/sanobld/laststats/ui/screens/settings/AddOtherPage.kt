package com.sanobld.laststats.ui.screens.settings

// settings-search: connections (reached from that page: its texts are found by the settings search)

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.DataSource
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.remote.InternalKeys
import com.sanobld.laststats.data.remote.LastFmService
import com.sanobld.laststats.data.remote.LbAuth
import com.sanobld.laststats.data.remote.LfmInLb
import com.sanobld.laststats.ui.components.M3Spinner
import com.sanobld.laststats.ui.navigation.NavController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Asks once, after a login, to also connect the other service (set by the setup screen). */
object OtherServicePrompt {
    var pending by mutableStateOf(false)
}

/**
 * Connects the second service without changing the main one. Returns the error text, or null
 * when the account is saved (shared by the settings page and the welcome tour).
 */
internal suspend fun connectOtherService(
    settings: com.sanobld.laststats.data.local.SettingsStore,
    toLb: Boolean,
    input: String,
): String? {
    if (toLb) {
        val r = LbAuth.validate(input)
        if (!r.ok) return tx("lbl_err_invalid")
        settings.putAll {
            Prefs.lbUsername.write(it, r.userName)
            Prefs.lbToken.write(it, r.token)
        }
        return null
    }
    val name = input.trim()
    val key = InternalKeys.pick(settings)
    if (name.isEmpty() || key.isEmpty()) return tx("ui_profile_not_found")
    val info = LfmInLb.allow { LastFmService(apiKey = key, username = name).getUserInfo(name) }
        ?: return tx("ui_profile_not_found")
    settings.put(Prefs.mergeLfmUser, info.name.ifEmpty { name })
    if (settings.get(Prefs.apiKey).isEmpty()) settings.put(Prefs.apiKey, key)
    return null
}

/** Name of the service that is not the main one. */
private fun otherName(): String = if (DataSource.lb) "Last.fm" else "ListenBrainz"

/**
 * Shown on the main screens: after a login with one service, proposes the other one
 * (only when it is not connected yet).
 */
@Composable
fun OtherServicePromptHost(nav: NavController) {
    if (!OtherServicePrompt.pending) return
    val settings = AppContainer.instance.settings
    if (DataSource.canMerge(settings)) {
        OtherServicePrompt.pending = false
        return
    }
    val other = otherName()
    AlertDialog(
        onDismissRequest = { OtherServicePrompt.pending = false },
        title = { Text(tx("merge_add_other", mapOf("other" to other))) },
        text = { Text(tx("merge_add_other_s")) },
        confirmButton = {
            com.sanobld.laststats.ui.components.M3DialogButtons(
                dismissLabel = tx("merge_later"),
                onDismiss = { OtherServicePrompt.pending = false },
                confirmLabel = tx("merge_connect"),
                onConfirm = {
                    OtherServicePrompt.pending = false
                    nav.push("settings_add_other") { AddOtherPage(it) }
                },
            )
        },
    )
}

/**
 * Connects the second service without changing the main one: a ListenBrainz token when the app
 * uses Last.fm, a Last.fm name when it uses ListenBrainz. Then offers to merge both histories.
 */
@Composable
fun AddOtherPage(nav: NavController) {
    val settings = AppContainer.instance.settings
    val scope = rememberCoroutineScope()
    val uri = LocalUriHandler.current
    val toLb = !DataSource.lb
    val other = otherName()
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var askMerge by remember { mutableStateOf(false) }

    fun connect() {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            try {
                val e = connectOtherService(settings, toLb, input)
                if (e != null) error = e else askMerge = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: tx("merge_error")
            } finally {
                busy = false
            }
        }
    }

    SettingsPageFrame(nav, tx("merge_add_other", mapOf("other" to other))) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text(
                if (toLb) tx("merge_lb_help") else tx("merge_lfm_help"),
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
            )
            if (toLb) {
                TextButton({
                    try {
                        uri.openUri("https://listenbrainz.org/settings/")
                    } catch (_: Exception) {
                    }
                }) { Text(tx("merge_lb_get")) }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = input, onValueChange = { input = it; error = null },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                label = { Text(if (toLb) tx("merge_lb_token") else tx("merge_lfm_user")) },
                isError = error != null,
                supportingText = error?.let { e -> { Text(e) } },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            )
            Spacer(Modifier.height(12.dp))
            Button(onClick = { connect() }, enabled = !busy && input.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
                Row {
                    if (busy) {
                        M3Spinner(Modifier.size(18.dp), color = MaterialTheme.colorScheme.onPrimary)
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(tx("merge_connect"))
                }
            }
        }
    }

    if (askMerge) {
        AlertDialog(
            onDismissRequest = { askMerge = false; nav.pop() },
            title = { Text(tx("merge_ask_t")) },
            text = { Text(tx("merge_ask_s", mapOf("other" to other))) },
            confirmButton = {
                com.sanobld.laststats.ui.components.M3DialogButtons(
                    dismissLabel = tx("merge_ask_no"),
                    onDismiss = { askMerge = false; nav.pop() },
                    confirmLabel = tx("merge_ask_yes"),
                    onConfirm = {
                        askMerge = false
                        nav.pop()
                        nav.push("settings_merge") { MergePage(it) }
                    },
                )
            },
        )
    }
}
