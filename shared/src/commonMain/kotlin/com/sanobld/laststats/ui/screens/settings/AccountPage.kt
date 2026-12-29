package com.sanobld.laststats.ui.screens.settings

import com.sanobld.laststats.core.launchSafely
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.DataSource
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.AccountEntry
import com.sanobld.laststats.data.local.AccountManager
import com.sanobld.laststats.data.local.CacheOwner
import com.sanobld.laststats.data.local.FavoritesAuth
import com.sanobld.laststats.data.local.FavoritesAuthStart
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.collectAsState
import com.sanobld.laststats.data.remote.InternalKeys
import com.sanobld.laststats.data.remote.LastFmService
import com.sanobld.laststats.ui.components.InternalKeyToggle
import com.sanobld.laststats.ui.components.M3NetImage
import com.sanobld.laststats.ui.components.M3Overlay
import com.sanobld.laststats.ui.components.M3Spinner
import com.sanobld.laststats.ui.navigation.NavController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private fun encodeUser(s: String): String {
    val sb = StringBuilder()
    for (b in s.encodeToByteArray()) {
        val c = b.toInt() and 0xFF
        val ch = c.toChar()
        if (ch.isLetterOrDigit() && c < 128 || ch == '-' || ch == '_' || ch == '.' || ch == '~') sb.append(ch)
        else sb.append('%').append(c.toString(16).uppercase().padStart(2, '0'))
    }
    return sb.toString()
}

/** Account management: avatar, display name, account list, API keys, favorites, logout. */
@Composable
fun AccountPage(nav: NavController, username: String, keysOnly: Boolean = false) {
    val container = AppContainer.instance
    val settings = container.settings
    val manager = container.accounts
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme
    val lb = DataSource.lb

    var accounts by remember { mutableStateOf(manager.getAll()) }
    var activeIndex by remember { mutableStateOf(manager.activeIndex().coerceIn(0, (manager.getAll().size - 1).coerceAtLeast(0))) }
    var avatar by remember { mutableStateOf<String?>(null) }
    var obscureKey by remember { mutableStateOf(true) }
    var obscureSecret by remember { mutableStateOf(true) }
    var connectingFav by remember { mutableStateOf(false) }
    var secretInput by remember { mutableStateOf("") }
    var keyFallback by remember { mutableStateOf(InternalKeys.fallbackOn(settings)) }
    var removeIndex by remember { mutableStateOf<Int?>(null) }
    var logoutDialog by remember { mutableStateOf(false) }
    var changeKeyDialog by remember { mutableStateOf(false) }
    var favConfirm by remember { mutableStateOf<kotlinx.coroutines.CompletableDeferred<Boolean>?>(null) }
    val secret by settings.collectAsState(Prefs.secretKey)
    val session by settings.collectAsState(Prefs.sessionKey)
    val savedName by settings.collectAsState(Prefs.displayName)
    var nameInput by remember { mutableStateOf(savedName) }

    fun reload() {
        val all = manager.getAll()
        accounts = all
        activeIndex = if (all.isEmpty()) 0 else manager.activeIndex().coerceIn(0, all.size - 1)
    }

    fun saveName() {
        val v = nameInput.trim()
        if (v != settings.get(Prefs.displayName)) settings.put(Prefs.displayName, v)
    }
    val saveNameNow by rememberUpdatedState(::saveName)
    DisposableEffect(Unit) { onDispose { saveNameNow() } }

    val active = accounts.getOrNull(activeIndex)

    LaunchedEffect(active?.username, active?.apiKey) {
        val a = active ?: return@LaunchedEffect
        if (lb) return@LaunchedEffect
        avatar = null
        try {
            val url = LastFmService(apiKey = a.apiKey, username = a.username).getUserInfo(a.username)?.image?.real.orEmpty()
            if (url.isNotEmpty()) avatar = url
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            // The initial letter stays.
        }
    }

    fun copyValue(v: String) = M3Overlay.copy(v, L.exportCopied)

    fun switchTo(index: Int) {
        if (index == activeIndex) return
        val acc = accounts.getOrNull(index) ?: return
        scope.launch {
            CacheOwner.ensure(settings, acc.username)
            manager.switchTo(index)
        }
    }

    fun connectFav(a: AccountEntry) {
        scope.launch {
            connectingFav = true
            try {
                when (val start = FavoritesAuth.begin(a.username, a.apiKey, secretInput)) {
                    FavoritesAuthStart.InvalidSecret -> M3Overlay.toast(L.favConnectInvalidSecret)
                    FavoritesAuthStart.Failed -> M3Overlay.toast(L.favConnectError)
                    is FavoritesAuthStart.Ready -> {
                        M3Overlay.openUrl(start.authUrl)
                        val wait = kotlinx.coroutines.CompletableDeferred<Boolean>()
                        favConfirm = wait
                        val ok = wait.await()
                        favConfirm = null
                        if (ok) {
                            if (FavoritesAuth.finish(settings, start)) {
                                secretInput = ""
                                M3Overlay.toast(L.favConnectSuccess)
                            } else {
                                M3Overlay.toast(L.favConnectError)
                            }
                        }
                    }
                }
            } finally {
                connectingFav = false
            }
        }
    }

    SettingsPageFrame(nav, if (keysOnly) tx("conn_keys") else L.settingsAccount) {
        if (active == null) return@SettingsPageFrame

        if (keysOnly) {
            if (lb) {
                LbTokenSection(active, obscureKey, { obscureKey = !obscureKey }, ::copyValue)
            } else {
                ApiKeysSection(
                    active = active,
                    obscureKey = obscureKey,
                    onToggleKey = { obscureKey = !obscureKey },
                    obscureSecret = obscureSecret,
                    onToggleSecret = { obscureSecret = !obscureSecret },
                    secret = secret,
                    session = session,
                    secretInput = secretInput,
                    onSecretInput = { secretInput = it },
                    connecting = connectingFav,
                    keyFallback = keyFallback,
                    onFallback = { v ->
                        keyFallback = v
                        InternalKeys.setFallback(settings, v)
                    },
                    onCopy = ::copyValue,
                    onChangeKey = { changeKeyDialog = true },
                    onConnect = { connectFav(active) },
                    onDisconnect = { FavoritesAuth.disconnect(settings) },
                )
            }
        } else {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                // The picture in its Material You shape only (no circle around it)
                Box(Modifier.size(96.dp), contentAlignment = Alignment.Center) {
                    val url = avatar
                    if (url != null) {
                        M3NetImage(url = url, size = 96.dp, seed = active.username)
                    } else {
                        Text(
                            active.username.take(1).uppercase(),
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold,
                            color = scheme.onPrimaryContainer,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("@${active.username}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(L.settingsConnectedProfile, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            }

            // API keys (or the ListenBrainz token) have their own page
            SettingsSection(tx("ap_sub_title")) {
                row {
                    SettingActionRow(
                        Icons.Rounded.Key, tx("conn_keys"),
                        subtitle = tx("sub_keys_s"),
                        onClick = { nav.push("settings_account_keys") { n -> AccountPage(n, username, keysOnly = true) } },
                    )
                }
            }

            SettingsSection(L.settingsDisplayNameSection) {
                row {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, top = 10.dp, end = 16.dp, bottom = 14.dp)
                            .onFocusChanged { if (!it.isFocused) saveName() },
                        label = { Text(L.settingsDisplayNameLabel) },
                        placeholder = { Text(L.settingsDisplayNameHint) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { saveName() }),
                    )
                }
            }

            SettingsSection(if (accounts.size > 1) L.acctMyAccounts(accounts.size, AccountManager.MAX_ACCOUNTS) else L.settingsAccount) {
                accounts.forEachIndexed { idx, acc ->
                    val isAct = idx == activeIndex
                    row {
                        SettingTile(
                            title = "@${acc.username}",
                            leading = {
                                val url = avatar
                                Box(
                                    Modifier.size(44.dp).then(
                                        if (isAct && url != null) Modifier
                                        else Modifier.clip(com.sanobld.laststats.ui.theme.ImageShape(com.sanobld.laststats.ui.theme.shapeIndexFor(acc.username)))
                                            .background(if (isAct) scheme.primary else scheme.surfaceContainerHighest),
                                    ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (isAct && url != null) {
                                        M3NetImage(url = url, size = 44.dp, seed = acc.username)
                                    } else {
                                        Text(
                                            acc.username.take(1).uppercase(),
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isAct) scheme.onPrimary else scheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            },
                            subtitle = if (accounts.size <= 1) null else if (isAct) L.acctActive else L.acctTapSwitchToActivate,
                            trailing = {
                                com.sanobld.laststats.ui.components.M3PressRow(fill = false, spacing = 0.dp) {
                                    if (!isAct) FilledTonalButton(onClick = { switchTo(idx) }, modifier = Modifier.ownWidth()) { Text(L.acctSwitch) }
                                    if (accounts.size > 1) {
                                        IconButton(onClick = { removeIndex = idx }, modifier = Modifier.ownWidth()) {
                                            Icon(Icons.Rounded.RemoveCircleOutline, L.acctRemoveAction, tint = scheme.error, modifier = Modifier.size(20.dp))
                                        }
                                    }
                                }
                            },
                            onClick = if (!isAct) ({ switchTo(idx) }) else null,
                        )
                    }
                }
            }

            if (!lb) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(28.dp))
                        .background(scheme.secondaryContainer.copy(alpha = 0.4f))
                        .padding(13.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(Icons.Rounded.Key, null, tint = scheme.onSecondaryContainer, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(L.acctApiKeyInfo, style = MaterialTheme.typography.bodySmall, color = scheme.onSecondaryContainer)
                }
            }

            SettingsSection(if (lb) tx("acct_lb_profile") else L.acctLastfmProfileSection) {
                row {
                    SettingTile(
                        title = if (lb) tx("acct_lb_view") else L.acctViewOnLastfm,
                        icon = Icons.Rounded.OpenInNew,
                        subtitle = if (lb) "listenbrainz.org/user/${active.username}" else "last.fm/user/${active.username}",
                        onClick = {
                            M3Overlay.openUrl(
                                if (lb) "https://listenbrainz.org/user/${encodeUser(active.username)}/"
                                else "https://www.last.fm/user/${encodeUser(active.username)}",
                            )
                        },
                    )
                }
            }

            // The second service, right under the main profile (when it is connected too)
            val acc2 = remember { DataSource.accounts(settings) }
            val second = if (lb) acc2.lfmUser else acc2.lbUser
            if (DataSource.canMerge(settings) && second.isNotEmpty()) {
                SettingsSection(if (lb) L.acctLastfmProfileSection else tx("acct_lb_profile")) {
                    row {
                        SettingTile(
                            title = "@$second",
                            icon = Icons.Rounded.OpenInNew,
                            subtitle = if (lb) "last.fm/user/$second" else "listenbrainz.org/user/$second",
                            onClick = {
                                M3Overlay.openUrl(
                                    if (lb) "https://www.last.fm/user/${encodeUser(second)}"
                                    else "https://listenbrainz.org/user/${encodeUser(second)}/",
                                )
                            },
                        )
                    }
                }
            }

            SettingsSection(tx("acct_switch")) {
                row {
                    SettingTile(
                        title = tx("acct_switch"),
                        icon = Icons.Rounded.SwapHoriz,
                        subtitle = tx("acct_switch_s"),
                        trailing = { Icon(Icons.Rounded.ChevronRight, null, tint = scheme.onSurfaceVariant) },
                        onClick = { nav.push("settings_add_account") { com.sanobld.laststats.ui.screens.setup.SetupScreen() } },
                    )
                }
            }

            SettingsSection(L.acctDangerZone) {
                row {
                    SettingTile(
                        title = L.settingsLogout,
                        icon = Icons.Rounded.Logout,
                        subtitle = L.acctLogoutAllSub,
                        danger = true,
                        onClick = { logoutDialog = true },
                    )
                }
            }
        }
    }

    val ri = removeIndex
    if (ri != null) {
        val acc = accounts.getOrNull(ri)
        if (acc != null) {
            AlertDialog(
                onDismissRequest = { removeIndex = null },
                title = { Text(L.acctRemoveTitle) },
                text = { Text(L.acctRemoveBody(acc.username)) },
                confirmButton = {
                    com.sanobld.laststats.ui.components.M3DialogButtons(
                        dismissLabel = L.commonCancel,
                        onDismiss = { removeIndex = null },
                        confirmLabel = L.acctRemoveAction,
                        onConfirm = {
                            removeIndex = null
                            scope.launchSafely {
                                val wasActive = ri == activeIndex
                                manager.remove(ri)
                                val remaining = manager.getAll()
                                if (wasActive && remaining.isNotEmpty()) CacheOwner.ensure(settings, remaining[0].username)
                                reload()
                            }
                        },
                        destructive = true,
                    )
                },
            )
        } else {
            removeIndex = null
        }
    }

    if (logoutDialog) {
        AlertDialog(
            onDismissRequest = { logoutDialog = false },
            title = { Text(L.settingsLogoutTitle) },
            text = { Text(L.acctLogoutAllBody) },
            confirmButton = {
                com.sanobld.laststats.ui.components.M3DialogButtons(
                    dismissLabel = L.commonCancel,
                    onDismiss = { logoutDialog = false },
                    confirmLabel = L.settingsLogoutConfirm,
                    onConfirm = {
                        logoutDialog = false
                        scope.launchSafely { logoutAll(settings) }
                    },
                    destructive = true,
                )
            },
        )
    }

    if (changeKeyDialog && active != null) {
        ChangeKeyDialog(
            username = active.username,
            currentKey = active.apiKey,
            hasFavorites = session.isNotEmpty() || secret.isNotEmpty(),
            onDismiss = { changeKeyDialog = false },
            onApplied = { newKey ->
                changeKeyDialog = false
                manager.updateKey(activeIndex, newKey)
                FavoritesAuth.disconnect(settings)
                reload()
                M3Overlay.toast(tx("key_change_success"))
            },
        )
    }

    if (favConfirm != null) {
        AlertDialog(
            onDismissRequest = { favConfirm?.complete(false) },
            title = { Text(L.favConnectDialogTitle) },
            text = { Text(L.favConnectDialogBody) },
            confirmButton = {
                com.sanobld.laststats.ui.components.M3DialogButtons(
                    dismissLabel = L.commonCancel,
                    onDismiss = { favConfirm?.complete(false) },
                    confirmLabel = L.favConnectDialogConfirm,
                    onConfirm = { favConfirm?.complete(true) },
                )
            },
        )
    }
}

/** Removes every login and every Last.fm cache. The app goes back to the sign-in screen by itself. */
private suspend fun logoutAll(settings: com.sanobld.laststats.data.local.SettingsStore) {
    // Signing out concerns this device only: without this, the cloud would sign it back in, or sign the others out
    com.sanobld.laststats.system.sync.CloudSync.disconnect()
    settings.remove(Prefs.accounts)
    settings.remove(Prefs.activeAccount)
    settings.remove(Prefs.lbUsername)
    settings.remove(Prefs.lbToken)
    settings.remove(Prefs.merge)
    settings.remove(Prefs.mergeLfmUser)
    settings.remove(Prefs.mergePending)
    // Last.fm data must not outlive the session.
    CacheOwner.purge(settings)
    settings.remove(Prefs.username)
    settings.remove(Prefs.apiKey)
}

@Composable
private fun KeyRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: androidx.compose.ui.graphics.Color,
    title: String,
    value: String,
    hidden: Boolean,
    mono: Boolean,
    copyable: Boolean,
    onToggle: () -> Unit,
    onCopy: (String) -> Unit,
    copyFirst: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    SettingTile(
        title = title,
        leading = { Icon(icon, null, tint = iconTint, modifier = Modifier.size(20.dp)) },
        subtitleContent = {
            Text(
                if (hidden) "•".repeat(20) else value,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                fontFamily = if (mono) FontFamily.Monospace else null,
            )
        },
        trailing = if (!copyable) null else ({
            com.sanobld.laststats.ui.components.M3PressRow(fill = false, spacing = 0.dp) {
                if (copyFirst) {
                    IconButton(onClick = { onCopy(value) }, modifier = Modifier.ownWidth()) { Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(20.dp)) }
                    IconButton(onClick = onToggle, modifier = Modifier.ownWidth()) { Icon(if (hidden) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff, null) }
                } else {
                    IconButton(onClick = onToggle, modifier = Modifier.ownWidth()) { Icon(if (hidden) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff, null, modifier = Modifier.size(20.dp)) }
                    IconButton(onClick = { onCopy(value) }, modifier = Modifier.ownWidth()) { Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(20.dp)) }
                }
            }
        }),
        onClick = if (copyable) ({ onCopy(value) }) else null,
    )
}

@Composable
private fun LbTokenSection(active: AccountEntry, obscure: Boolean, onToggle: () -> Unit, onCopy: (String) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    SettingsSection(tx("acct_lb_token")) {
        row {
            KeyRow(
                icon = Icons.Rounded.Key, iconTint = scheme.primary, title = tx("acct_lb_token"),
                value = active.apiKey, hidden = obscure, mono = true, copyable = true,
                onToggle = onToggle, onCopy = onCopy, copyFirst = false,
            )
        }
        row {
            Text(
                tx("acct_lb_info"),
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ApiKeysSection(
    active: AccountEntry,
    obscureKey: Boolean,
    onToggleKey: () -> Unit,
    obscureSecret: Boolean,
    onToggleSecret: () -> Unit,
    secret: String,
    session: String,
    secretInput: String,
    onSecretInput: (String) -> Unit,
    connecting: Boolean,
    keyFallback: Boolean,
    onFallback: (Boolean) -> Unit,
    onCopy: (String) -> Unit,
    onChangeKey: () -> Unit,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val internal = InternalKeys.isInternal(active.apiKey)
    SettingsSection(L.acctApiKeysSection) {
        row {
            if (internal) {
                SettingTile(
                    title = L.acctApiKeyLabel,
                    leading = { Icon(Icons.Rounded.Key, null, tint = scheme.primary, modifier = Modifier.size(20.dp)) },
                    subtitle = tx("key_internal_active"),
                )
            } else {
                KeyRow(
                    icon = Icons.Rounded.Key, iconTint = scheme.primary, title = L.acctApiKeyLabel,
                    value = active.apiKey, hidden = obscureKey, mono = true, copyable = true,
                    onToggle = onToggleKey, onCopy = onCopy, copyFirst = true,
                )
            }
        }
        row {
            SettingTile(
                title = if (internal) tx("key_use_own") else tx("key_change_title"),
                leading = { Icon(Icons.Rounded.SwapHoriz, null, tint = scheme.primary, modifier = Modifier.size(20.dp)) },
                subtitle = if (internal) tx("key_change_sub_internal") else tx("key_change_sub"),
                trailing = { Icon(Icons.Rounded.ChevronRight, null, tint = scheme.onSurfaceVariant) },
                onClick = onChangeKey,
            )
        }
        if (internal) {
            row {
                Text(
                    tx("key_internal_fav_note"),
                    modifier = Modifier.padding(start = 16.dp, top = 10.dp, end = 16.dp, bottom = 14.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
        if (InternalKeys.enabled && !internal) {
            row {
                SettingSwitchRow(
                    icon = Icons.Rounded.Shield,
                    title = tx("key_fallback_title"),
                    subtitle = tx("key_fallback_sub"),
                    value = keyFallback,
                    onChanged = onFallback,
                )
            }
        }
        if (!internal) {
            row {
                if (secret.isEmpty()) {
                    SettingTile(
                        title = L.acctSecretKeyLabel,
                        leading = { Icon(Icons.Rounded.Favorite, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp)) },
                        subtitle = L.acctSecretKeyNotSet,
                    )
                } else {
                    KeyRow(
                        icon = Icons.Rounded.Favorite, iconTint = scheme.primary, title = L.acctSecretKeyLabel,
                        value = secret, hidden = obscureSecret, mono = true, copyable = true,
                        onToggle = onToggleSecret, onCopy = onCopy, copyFirst = true,
                    )
                }
            }
            row {
                Column(Modifier.fillMaxWidth().padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 14.dp)) {
                    Text(L.acctFavoritesExplain, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    if (session.isNotEmpty()) {
                        SettingActionGroup(
                            listOf(ActionGroupItem(label = L.acctDisconnectFavorites, icon = Icons.Rounded.LinkOff, danger = true, onClick = onDisconnect)),
                        )
                    } else {
                        OutlinedTextField(
                            value = secretInput,
                            onValueChange = onSecretInput,
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(L.acctSecretKeyLabel) },
                            leadingIcon = { Icon(Icons.Rounded.VpnKey, null) },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            shape = RoundedCornerShape(16.dp),
                        )
                        Spacer(Modifier.height(10.dp))
                        SettingActionGroup(
                            listOf(
                                ActionGroupItem(
                                    label = L.acctConnectFavorites,
                                    icon = Icons.Rounded.FavoriteBorder,
                                    primary = true,
                                    onClick = if (connecting) null else onConnect,
                                ),
                            ),
                        )
                    }
                }
            }
        }
    }
}

/** Swap the API key of the active account after Last.fm accepted the new one. */
@Composable
private fun ChangeKeyDialog(
    username: String,
    currentKey: String,
    hasFavorites: Boolean,
    onDismiss: () -> Unit,
    onApplied: (String) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val settings = AppContainer.instance.settings
    val scope = rememberCoroutineScope()
    val currentInternal = InternalKeys.isInternal(currentKey)
    var input by remember { mutableStateOf("") }
    var useInternal by remember { mutableStateOf(false) }
    var obscure by remember { mutableStateOf(true) }
    var checking by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun submit() {
        val key = if (useInternal) InternalKeys.pick(settings) else input.trim()
        if (!useInternal && key.length != 32) {
            error = tx("key_change_invalid_len")
            return
        }
        if (key == currentKey) {
            error = tx("key_change_same")
            return
        }
        checking = true
        error = null
        scope.launch {
            // The backup key is off meanwhile, so a wrong key cannot look valid.
            val saved = LastFmService.fallbackKey
            LastFmService.fallbackKey = ""
            var ok = false
            try {
                ok = LastFmService(apiKey = key, username = username).getUserInfo() != null
            } catch (e: CancellationException) {
                LastFmService.fallbackKey = saved
                throw e
            } catch (_: Throwable) {
                ok = false
            } finally {
                LastFmService.fallbackKey = saved
            }
            checking = false
            if (ok) onApplied(key) else error = tx("key_change_check_failed")
        }
    }

    AlertDialog(
        onDismissRequest = { if (!checking) onDismiss() },
        title = { Text(if (currentInternal) tx("key_use_own") else tx("key_change_title")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    if (currentInternal) tx("key_change_intro_internal") else tx("key_change_intro"),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                if (InternalKeys.enabled && !currentInternal) {
                    InternalKeyToggle(value = useInternal, onChanged = { useInternal = it; error = null })
                }
                if (!useInternal) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it; error = null },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !checking,
                        label = { Text(L.acctApiKeyLabel) },
                        supportingText = { Text(tx("key_change_hint"), maxLines = 3) },
                        leadingIcon = { Icon(Icons.Rounded.Key, null) },
                        trailingIcon = {
                            IconButton(onClick = { obscure = !obscure }) {
                                Icon(if (obscure) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff, null)
                            }
                        },
                        singleLine = true,
                        visualTransformation = if (obscure) PasswordVisualTransformation() else VisualTransformation.None,
                        shape = RoundedCornerShape(16.dp),
                    )
                }
                if (hasFavorites) {
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(Icons.Rounded.Info, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(tx("key_change_favorites_warn"), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    }
                }
                val e = error
                if (e != null) {
                    Spacer(Modifier.height(10.dp))
                    Text(e, color = scheme.error, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            com.sanobld.laststats.ui.components.M3DialogButtons(
                dismissLabel = L.commonCancel,
                onDismiss = onDismiss,
                dismissEnabled = !checking,
                confirmLabel = tx("key_change_apply"),
                onConfirm = { submit() },
                confirmEnabled = !checking,
                busy = checking,
            )
        },
    )
}
