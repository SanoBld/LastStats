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
import com.sanobld.laststats.core.Service
import com.sanobld.laststats.core.txFor
import com.sanobld.laststats.data.remote.TealAuth
import com.sanobld.laststats.data.remote.TealError
import com.sanobld.laststats.data.remote.TealException
import com.sanobld.laststats.data.remote.TealRepo
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.remote.InternalKeys
import com.sanobld.laststats.data.remote.LastFmService
import com.sanobld.laststats.data.remote.LbAuth
import com.sanobld.laststats.data.remote.LfmInLb
import com.sanobld.laststats.ui.components.M3Spinner
import com.sanobld.laststats.ui.navigation.NavController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Asks once, after a login, to also connect another service (set by the setup screen). */
object OtherServicePrompt {
    var pending by mutableStateOf(false)
}

/**
 * Connects another service without changing the main one. [input] is what the person typed: a user
 * token (ListenBrainz, Sonosphere), a Last.fm name or a teal.fm handle. Returns the error text, or
 * null when the account is saved (shared by the settings pages and the welcome tour).
 */
internal suspend fun connectOtherService(
    settings: com.sanobld.laststats.data.local.SettingsStore,
    service: Service,
    input: String,
): String? {
    when (service) {
        Service.LB, Service.SONO -> {
            val r = LbAuth.validate(input, service)
            if (!r.ok) return txFor(service, "lbl_err_invalid")
            LbAuth.remember(settings, service, r.userName, r.token)
        }
        Service.TEAL -> {
            val account = try {
                TealRepo.resolve(input)
            } catch (e: TealException) {
                return tx(if (e.reason == TealError.Network) "teal_err_net" else "teal_err_notfound")
            }
            TealAuth.remember(settings, account)
        }
        Service.LFM -> {
            val name = input.trim()
            val key = InternalKeys.pick(settings)
            if (name.isEmpty() || key.isEmpty()) return tx("ui_profile_not_found")
            val info = LfmInLb.allow { LastFmService(apiKey = key, username = name).getUserInfo(name) }
                ?: return tx("ui_profile_not_found")
            settings.put(Prefs.mergeLfmUser, info.name.ifEmpty { name })
            if (settings.get(Prefs.apiKey).isEmpty()) settings.put(Prefs.apiKey, key)
        }
    }
    return null
}

/**
 * Shown on the main screens: after a login with one service, proposes the others
 * (only when none is connected yet).
 */
@Composable
fun OtherServicePromptHost(nav: NavController) {
    if (!OtherServicePrompt.pending) return
    val settings = AppContainer.instance.settings
    if (DataSource.canMerge(settings)) {
        OtherServicePrompt.pending = false
        return
    }
    AlertDialog(
        onDismissRequest = { OtherServicePrompt.pending = false },
        title = { Text(tx("multi_prompt_t")) },
        text = { Text(tx("merge_add_other_s")) },
        confirmButton = {
            com.sanobld.laststats.ui.components.M3DialogButtons(
                dismissLabel = tx("merge_later"),
                onDismiss = { OtherServicePrompt.pending = false },
                confirmLabel = tx("merge_connect"),
                onConfirm = {
                    OtherServicePrompt.pending = false
                    val username = settings.get(Prefs.username)
                    nav.push("settings_connections") { ConnectionsPage(it, username) }
                },
            )
        },
    )
}

/** What connecting [service] asks for: the help text, the field label and the page to open, if any. */
internal fun connectHelp(service: Service): String = when (service) {
    Service.LFM -> tx("add_lfm_help")
    Service.LB -> tx("add_lb_help")
    Service.SONO -> tx("sono_step1_s")
    Service.TEAL -> tx("teal_intro")
}

internal fun connectLabel(service: Service): String = when (service) {
    Service.LFM -> tx("merge_lfm_user")
    Service.LB -> tx("merge_lb_token")
    Service.SONO -> txFor(service, "merge_lb_token")
    Service.TEAL -> tx("teal_handle")
}

/** The page where the token is copied; Last.fm and teal.fm need none. */
internal fun connectPage(service: Service): String? =
    if (service == Service.LB || service == Service.SONO) LbAuth.tokenPage(service) else null

/**
 * Connects [service] without changing the main one, then offers to merge the histories.
 */
@Composable
fun AddOtherPage(nav: NavController, service: Service) {
    val settings = AppContainer.instance.settings
    val scope = rememberCoroutineScope()
    val uri = LocalUriHandler.current
    val title = tx("merge_add_other", mapOf("other" to service.label))
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var askMerge by remember { mutableStateOf(false) }

    fun connect() {
        if (busy || input.isBlank()) return
        busy = true
        error = null
        scope.launch {
            try {
                val e = connectOtherService(settings, service, input)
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

    SettingsPageFrame(nav, title) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text(connectHelp(service), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            connectPage(service)?.let { page ->
                TextButton({
                    try {
                        uri.openUri(page)
                    } catch (_: Exception) {
                    }
                }) { Text(tx("merge_lb_get")) }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = input, onValueChange = { input = it; error = null },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                label = { Text(connectLabel(service)) },
                isError = error != null,
                supportingText = error?.let { e -> { Text(e) } },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { connect() }),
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
            text = { Text(tx("merge_ask_s", mapOf("other" to service.label))) },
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
