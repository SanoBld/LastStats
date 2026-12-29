package com.sanobld.laststats.ui.screens.setup

import com.sanobld.laststats.ui.components.ExpressiveSwitch
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.ContentPasteGo
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.DataSource
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.LocaleManager
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.AccountEntry
import com.sanobld.laststats.data.local.CacheOwner
import com.sanobld.laststats.data.local.FavoritesAuth
import com.sanobld.laststats.data.local.FavoritesAuthStart
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.remote.LastFmService
import com.sanobld.laststats.data.remote.LbAuth
import com.sanobld.laststats.data.remote.LbAuthResult
import com.sanobld.laststats.data.remote.LbAuthStatus
import com.sanobld.laststats.ui.components.M3ButtonKind
import com.sanobld.laststats.ui.components.M3CookieBadge
import com.sanobld.laststats.ui.components.M3LabelButton
import com.sanobld.laststats.ui.components.M3PressCard
import com.sanobld.laststats.ui.theme.AppSnackbarHost
import com.sanobld.laststats.ui.theme.CookieShape
import com.sanobld.laststats.ui.theme.LocalReducedMotion
import com.sanobld.laststats.ui.theme.M3Motion
import com.sanobld.laststats.ui.theme.showApp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import com.sanobld.laststats.data.repository.SourceSwitch
import com.sanobld.laststats.data.remote.InternalKeys
import com.sanobld.laststats.data.remote.LfmInLb
import androidx.compose.material.icons.rounded.MergeType
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material.icons.rounded.CloudDownload
import com.sanobld.laststats.data.repository.SwitchChoice
import kotlinx.coroutines.delay
import com.sanobld.laststats.system.BackupService
import com.sanobld.laststats.system.ScrobbleConflictMode
import androidx.compose.foundation.layout.fillMaxHeight
import kotlinx.coroutines.launch

/**
 * What the person typed. It lives outside the screen, so changing the language
 * (which rebuilds every screen) does not erase the form.
 */
internal object SetupDraft {
    var service by mutableStateOf<String?>(null) // null: choose, "lb", "lfm", "both"
    var username by mutableStateOf("")
    var displayName by mutableStateOf("")
    var apiKey by mutableStateOf("")
    var secret by mutableStateOf("")
    var lbToken by mutableStateOf("")
    var rememberMe by mutableStateOf(true)
    var enableFavorites by mutableStateOf(true)

    /** Use a personal Last.fm API key (and its secret) instead of the app's built-in one. */
    var ownKey by mutableStateOf(false)

    // "Both services" flow: step 0 Last.fm name, 1 ListenBrainz token, 2 main service + merge.
    var bothStep by mutableStateOf(0)
    var bLfmUser by mutableStateOf("")
    var bLbName by mutableStateOf("")
    var bLbToken by mutableStateOf("")
    var bMain by mutableStateOf("lfm")
    var bMerge by mutableStateOf(true)

    fun clear() {
        bothStep = 0
        bLfmUser = ""
        bLbName = ""
        bLbToken = ""
        bMain = "lfm"
        bMerge = true
        service = null
        username = ""
        displayName = ""
        apiKey = ""
        secret = ""
        ownKey = false
        lbToken = ""
        rememberMe = true
        enableFavorites = true
    }
}

private const val LB_SETTINGS_URL = "https://listenbrainz.org/settings/"
private const val LB_JOIN_URL = "https://listenbrainz.org/login/musicbrainz/?login_hint=register"
private const val LFM_JOIN_URL = "https://www.last.fm/join"
private const val LFM_API_URL = "https://www.last.fm/api/account/create"

private fun lbErrorText(r: LbAuthResult): String {
    val m = when (r.status) {
        LbAuthStatus.Empty -> tx("lb_empty")
        LbAuthStatus.BadFormat -> tx("lbl_err_format")
        LbAuthStatus.Invalid -> tx("lbl_err_invalid")
        LbAuthStatus.RateLimited -> tx("lbl_err_rate")
        LbAuthStatus.Server -> tx("lbl_err_server")
        LbAuthStatus.Network -> tx("lbl_err_net")
        LbAuthStatus.Ok -> ""
    }
    return if (r.detail.isEmpty()) m else m + "\n" + r.detail
}

/**
 * First screen when nobody is signed in. Step 1: choose ListenBrainz or Last.fm.
 * Step 2: ListenBrainz (paste the user token) or Last.fm (username and API key, optional favorites).
 *
 * [home] is given when nobody is signed in: it adds the news banner and the restore of a backup
 * (left out when an account is added from the settings).
 * Signing in saves the login and the app moves to the welcome tour by itself.
 */
@Composable
fun SetupScreen(home: SetupHome? = null) {
    val container = AppContainer.instance
    val settings = container.settings
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme
    val uriHandler = LocalUriHandler.current
    val clipboard = LocalClipboardManager.current
    val focusManager = LocalFocusManager.current
    val snackbar = remember { SnackbarHostState() }
    val language by LocaleManager.code.collectAsState()
    val reduced = LocalReducedMotion.current
    val windowFocused = LocalWindowInfo.current.isWindowFocused

    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var clipToken by remember { mutableStateOf("") }
    var obscureKey by remember { mutableStateOf(true) }
    var obscureSecret by remember { mutableStateOf(true) }
    var obscureLb by remember { mutableStateOf(true) }
    var showLbOptions by remember { mutableStateOf(false) }
    var showLanguage by remember { mutableStateOf(false) }
    var restoring by remember { mutableStateOf(false) }
    var cloudPick by remember { mutableStateOf(false) }
    var cloudKind by remember { mutableStateOf<String?>(null) }
    var favWait by remember { mutableStateOf<CompletableDeferred<Boolean>?>(null) }
    // Switching Last.fm <-> ListenBrainz with a saved history: what to do with it (as in the original app).
    var switchAsk by remember { mutableStateOf<Pair<Int, Boolean>?>(null) }
    var switchWait by remember { mutableStateOf<CompletableDeferred<SwitchChoice?>?>(null) }
    var switchBusy by remember { mutableStateOf<String?>(null) }

    val draft = SetupDraft

    fun open(url: String) {
        try {
            uriHandler.openUri(url)
        } catch (_: Exception) {
        }
    }

    fun checkClipboard() {
        try {
            val t = clipboard.getText()?.text.orEmpty()
            if (t.isEmpty() || t.length > 400 || !LbAuth.looksLikeToken(t)) {
                if (clipToken.isNotEmpty()) clipToken = ""
                return
            }
            val tok = LbAuth.clean(t)
            if (tok != LbAuth.clean(draft.lbToken)) clipToken = tok
        } catch (_: Exception) {
        }
    }

    // A token copied in the browser is offered as soon as the person comes back to the app.
    LaunchedEffect(draft.service, windowFocused) {
        if (windowFocused && draft.service == "lb") checkClipboard()
    }

    suspend fun askSwitch(count: Int, toLb: Boolean): SwitchChoice? {
        val wait = CompletableDeferred<SwitchChoice?>()
        switchWait = wait
        switchAsk = count to toLb
        val result = wait.await()
        switchAsk = null
        switchWait = null
        return result
    }

    /**
     * Asks what to do with the saved history when the service changes, then does it.
     * Call after [DataSource] points at the new service and before the cache owner check.
     */
    suspend fun handleSwitch(fromLb: Boolean, toLb: Boolean, username: String, key: String) {
        val count = SourceSwitch.begin(settings, fromLb, toLb)
        if (count == 0) return
        // Closing the dialog keeps the data: merge never deletes anything.
        val choice = askSwitch(count, toLb) ?: SwitchChoice.Merge
        switchBusy = ""
        try {
            val ok = SourceSwitch.complete(settings, choice, fromLb, toLb, username, key) { switchBusy = it }
            if (!ok) scope.launch { snackbar.showApp(tx("sw_fail")) }
        } finally {
            switchBusy = null
        }
    }

    suspend fun lbConnect() {
        if (loading) return
        focusManager.clearFocus()
        loading = true
        error = null
        clipToken = ""
        try {
            val r = LbAuth.validate(draft.lbToken)
            if (!r.ok) {
                error = lbErrorText(r)
                return
            }
            try {
                if (!DataSource.lb) {
                    // The token must be known before the history of the new service can be read.
                    settings.putAll {
                        Prefs.lbUsername.write(it, r.userName)
                        Prefs.lbToken.write(it, r.token)
                    }
                    DataSource.set(settings, listenbrainz = true)
                    handleSwitch(fromLb = false, toLb = true, username = r.userName, key = r.token)
                }
                CacheOwner.ensure(settings, "lb:" + r.userName)
                val custom = draft.displayName.trim()
                if (custom.isNotEmpty()) settings.put(Prefs.displayName, custom)
                container.setOnboardingPending(true)
                settings.put(Prefs.sessionOnly, false)
                LbAuth.save(settings, container.accounts, r.userName, r.token)
                draft.clear()
                // The other service (and the merge) is offered by the first step of the welcome tour
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                container.setOnboardingPending(false)
                error = tx("lbl_err_after", mapOf("e" to (e.message ?: e.toString()).removePrefix("Exception: ")))
            }
        } finally {
            loading = false
        }
    }

    suspend fun askFavoritesConfirm(): Boolean {
        val wait = CompletableDeferred<Boolean>()
        favWait = wait
        val result = wait.await()
        favWait = null
        return result
    }

    suspend fun connectFavorites(username: String, apiKey: String, secret: String) {
        val say: (String) -> Unit = { msg -> scope.launch { snackbar.showApp(msg) } }
        when (val start = FavoritesAuth.begin(username, apiKey, secret)) {
            FavoritesAuthStart.InvalidSecret -> say(L.favConnectInvalidSecret)
            FavoritesAuthStart.Failed -> say(L.favConnectError)
            is FavoritesAuthStart.Ready -> {
                open(start.authUrl)
                if (!askFavoritesConfirm()) return
                if (FavoritesAuth.finish(settings, start)) say(L.favConnectSuccess) else say(L.favConnectError)
            }
        }
    }

    suspend fun lfmConnect() {
        if (loading) return
        val username = draft.username.trim()
        if (username.isEmpty()) {
            error = tx("ui_please_fill_both_field")
            return
        }
        // Built-in key from the build secrets (LS_KEYS), or the person's own key when chosen.
        val own = draft.ownKey && draft.apiKey.isNotBlank()
        if (draft.ownKey && draft.apiKey.trim().length != 32) {
            error = tx("setup_own_key_bad")
            return
        }
        // A secret only works with the key it was made with: with an own key, the own secret
        if (own && draft.enableFavorites && draft.secret.trim().length != 32) {
            error = tx("setup_own_secret_needed")
            return
        }
        val apiKey = if (own) draft.apiKey.trim() else InternalKeys.pick(settings)
        if (apiKey.isEmpty()) {
            error = tx("lfm_key_missing_build")
            return
        }
        focusManager.clearFocus()
        loading = true
        error = null
        try {
            // Always checked on Last.fm, even when the app still points at ListenBrainz
            // (changing service): without this the check went to ListenBrainz ("User not found").
            LfmInLb.allow { LastFmService(apiKey = apiKey, username = username).getUserInfo(username) }
                ?: throw IllegalStateException(tx("ui_profile_not_found"))

            val wasLb = DataSource.lb
            if (wasLb) {
                DataSource.set(settings, listenbrainz = false)
                handleSwitch(fromLb = true, toLb = false, username = username, key = apiKey)
            }
            CacheOwner.ensure(settings, username)
            if (draft.enableFavorites) {
                // Built-in keys bring their own secret (LS_SECRETS).
                connectFavorites(username, apiKey, draft.secret)
                // Leaves the message on screen for a moment before the screen changes.
                delay(900)
            }

            val fromLb = wasLb
            DataSource.set(settings, listenbrainz = false)
            val custom = draft.displayName.trim()
            if (custom.isNotEmpty()) settings.put(Prefs.displayName, custom)
            val keep = draft.rememberMe
            if (keep && (fromLb || container.accounts.getAll().isEmpty())) {
                container.accounts.setSingle(AccountEntry(username = username, apiKey = apiKey))
            }
            container.setOnboardingPending(true)
            settings.putAll {
                Prefs.sessionOnly.write(it, !keep)
                Prefs.username.write(it, username)
                Prefs.apiKey.write(it, apiKey)
            }
            // Own key: its secret is kept too (the built-in key brings its own)
            if (own && draft.secret.trim().length == 32) settings.put(Prefs.secretKey, draft.secret.trim())
            draft.clear()
            // The other service (and the merge) is offered by the first step of the welcome tour
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            container.setOnboardingPending(false)
            error = (e.message ?: e.toString()).removePrefix("Exception: ")
        } finally {
            loading = false
        }
    }

    /** The person's own Last.fm key when chosen, otherwise the built-in one. */
    fun lfmKeyFor(): String =
        if (draft.ownKey && draft.apiKey.trim().length == 32) draft.apiKey.trim() else InternalKeys.pick(settings)

    // ── Both services: Last.fm name, ListenBrainz token, then the main service ──
    suspend fun bothNextLfm() {
        if (loading) return
        val name = draft.bLfmUser.trim()
        if (name.isEmpty()) {
            error = tx("ui_please_fill_both_field")
            return
        }
        if (draft.ownKey && draft.apiKey.trim().length != 32) {
            error = tx("setup_own_key_bad")
            return
        }
        val key = lfmKeyFor()
        if (key.isEmpty()) {
            error = tx("lfm_key_missing_build")
            return
        }
        focusManager.clearFocus()
        loading = true
        error = null
        try {
            val info = LfmInLb.allow { LastFmService(apiKey = key, username = name).getUserInfo(name) }
                ?: throw IllegalStateException(tx("ui_profile_not_found"))
            draft.bLfmUser = info.name.ifEmpty { name }
            draft.bothStep = 1
            checkClipboard()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = (e.message ?: e.toString()).removePrefix("Exception: ")
        } finally {
            loading = false
        }
    }

    suspend fun bothNextLb() {
        if (loading) return
        focusManager.clearFocus()
        loading = true
        error = null
        clipToken = ""
        try {
            val r = LbAuth.validate(draft.lbToken)
            if (!r.ok) {
                error = lbErrorText(r)
                return
            }
            draft.bLbName = r.userName
            draft.bLbToken = r.token
            draft.bothStep = 2
        } finally {
            loading = false
        }
    }

    suspend fun bothFinish() {
        if (loading || draft.bLbToken.isEmpty()) return
        loading = true
        error = null
        try {
            val fromLb = DataSource.lb
            val mainLb = draft.bMain == "lb"
            val lfmUser = draft.bLfmUser
            val lfmKey = lfmKeyFor()
            if (!mainLb && lfmKey.isEmpty()) {
                error = tx("lfm_key_missing_build")
                return
            }
            // Both logins are kept; the main one decides what the app reads first.
            val ownKey = draft.ownKey && draft.apiKey.trim().length == 32
            val wantFav = !mainLb && draft.enableFavorites
            if (wantFav && ownKey && draft.secret.trim().length != 32) {
                error = tx("setup_own_secret_needed")
                return
            }
            settings.putAll {
                Prefs.mergeLfmUser.write(it, lfmUser)
                Prefs.mergeLfmKey.write(it, if (ownKey) lfmKey else "")
                Prefs.lbUsername.write(it, draft.bLbName)
                Prefs.lbToken.write(it, draft.bLbToken)
            }
            val user = if (mainLb) draft.bLbName else lfmUser
            val key = if (mainLb) draft.bLbToken else lfmKey
            DataSource.set(settings, listenbrainz = mainLb)
            handleSwitch(fromLb = fromLb, toLb = mainLb, username = user, key = key)
            CacheOwner.ensure(settings, if (mainLb) "lb:$user" else user)
            DataSource.setMerge(settings, draft.bMerge)
            val custom = draft.displayName.trim()
            if (custom.isNotEmpty()) settings.put(Prefs.displayName, custom)
            container.setOnboardingPending(true)
            if (mainLb) {
                settings.put(Prefs.sessionOnly, false)
                LbAuth.save(settings, container.accounts, user, key)
            } else {
                container.accounts.setSingle(AccountEntry(username = user, apiKey = key))
                settings.remove(Prefs.secretKey)
                settings.remove(Prefs.sessionKey)
                if (ownKey && draft.secret.trim().length == 32) settings.put(Prefs.secretKey, draft.secret.trim())
                if (wantFav) {
                    // Opens Last.fm to allow the app, then keeps the session (built-in keys bring their own secret)
                    connectFavorites(user, key, draft.secret)
                    delay(900)
                }
                settings.putAll {
                    Prefs.sessionOnly.write(it, false)
                    Prefs.username.write(it, user)
                    Prefs.apiKey.write(it, key)
                }
            }
            draft.clear()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            container.setOnboardingPending(false)
            error = tx("lbl_err_after", mapOf("e" to (e.message ?: e.toString()).removePrefix("Exception: ")))
        } finally {
            loading = false
        }
    }

    // ── Sign in from another device (Devices page of a device already signed in) ──
    var linking by remember { mutableStateOf(false) }
    if (linking) {
        com.sanobld.laststats.ui.screens.settings.SetupLinkDialog(
            onDismiss = { linking = false },
            onSignedIn = {
                linking = false
                // Same end as a restored backup: already set up, no welcome tour
                container.setOnboardingPending(false)
                try {
                    com.sanobld.laststats.system.BackgroundTasks.scheduleAll()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Planned again at the next start.
                }
            },
        )
    }

    if (cloudPick) {
        AlertDialog(
            onDismissRequest = { cloudPick = false },
            title = { Text(tx("cs_setup_t")) },
            text = { Text(tx("cs_how")) },
            confirmButton = {
                val drive = com.sanobld.laststats.system.sync.GoogleAuth.available
                com.sanobld.laststats.ui.components.M3DialogButtons(
                    dismissLabel = tx("cs_server_t"), onDismiss = { cloudPick = false; cloudKind = "dav" },
                    confirmLabel = if (drive) "Google Drive" else null, onConfirm = { cloudPick = false; cloudKind = "drive" },
                )
            },
        )
    }
    cloudKind?.let { kind ->
        com.sanobld.laststats.ui.screens.settings.CloudConnectDialog(
            kind, onDismiss = { cloudKind = null }, askSide = false,
            onDone = {
                if (settings.get(Prefs.username).isEmpty()) {
                    scope.launch { snackbar.showApp(tx("su_restore_nologin")) }
                } else {
                    // A device filled from the cloud is already set up
                    container.setOnboardingPending(false)
                    runCatching { com.sanobld.laststats.system.BackgroundTasks.scheduleAll() }
                }
            },
        )
    }

    // ── Restore a backup (only from the signed-out home) ──
    suspend fun restoreBackup() {
        val say: (String) -> Unit = { msg -> scope.launch { snackbar.showApp(msg) } }
        val file = try {
            com.sanobld.laststats.system.SystemHost.files.pickFile(BackupService.fileTypes)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        } ?: return // cancelled
        val raw = BackupService.readBackup(file.bytes).orEmpty()
        val preview = BackupService.previewBackup(raw)
        if (preview == null) {
            say(L.importInvalidFormat)
            return
        }
        // Broken years of history are skipped: the first sync downloads them again.
        val mode = if (preview.hasScrobbles && BackupService.checkScrobbles(preview.raw).hasErrors) {
            ScrobbleConflictMode.SkipAndRefetch
        } else {
            ScrobbleConflictMode.KeepAnyway
        }
        // A restored app is already set up: no welcome tour after it.
        container.setOnboardingPending(false)
        val r = BackupService.applyBackupJson(
            preview.raw,
            restoreApiKey = true,
            restoreSecretKey = true,
            restoreScrobbles = preview.hasScrobbles,
            scrobbleMode = mode,
        )
        when {
            !r.success -> say(L.importInvalidFormat)
            settings.get(Prefs.username).isEmpty() || settings.get(Prefs.apiKey).isEmpty() -> say(tx("su_restore_nologin"))
            else -> try {
                com.sanobld.laststats.system.BackgroundTasks.scheduleAll()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Planned again at the next start.
            }
        }
    }

    // ── Entrance: top bar, title, preview, then the form ──
    val appear = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!reduced) appear.animateTo(1f, tween(1100, easing = M3Motion.EaseOutCubic))
    }
    fun stage(from: Float, to: Float, dy: Dp): Modifier = Modifier.graphicsLayer {
        val t = ((appear.value - from) / (to - from)).coerceIn(0f, 1f)
        alpha = t
        translationY = (1f - t) * dy.toPx()
    }

    val spin: State<Float> = if (reduced) {
        remember { mutableStateOf(0f) }
    } else {
        rememberInfiniteTransition(label = "setupSpin").animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(90_000, easing = LinearEasing), RepeatMode.Restart),
            label = "setupSpinValue",
        )
    }

    @Composable
    fun LanguagePill() {
        val (flag, name) = currentLanguageLabel(language)
        HeaderPill(label = name, onClick = { showLanguage = true }, leading = { Text(flag, fontSize = 18.sp) }, showArrow = true)
    }

    @Composable
    fun BrandRow(big: Boolean) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SetupMark(if (big) 44.dp else 36.dp)
            Spacer(Modifier.width(12.dp))
            Text(
                "LastStats",
                style = if (big) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = scheme.onSurface,
            )
        }
    }

    /** Service choice on the home, or the sign-in form of the chosen service in a card. */
    @Composable
    fun FormArea() {
        AnimatedContent(
            targetState = draft.service,
            transitionSpec = {
                fadeIn(tween(280, easing = M3Motion.EaseOutCubic)) togetherWith fadeOut(tween(120))
            },
            label = "setupStep",
        ) { svc ->
            if (svc == null) {
                Column(Modifier.fillMaxWidth()) {
                    ChoiceStep(
                        onLb = {
                            draft.service = "lb"
                            error = null
                            checkClipboard()
                        },
                        onLfm = {
                            draft.service = "lfm"
                            error = null
                        },
                        onBoth = {
                            draft.service = "both"
                            draft.bothStep = 0
                            error = null
                        },
                        open = ::open,
                        restoring = restoring,
                        onLinkDevice = if (home == null) null else ({ linking = true }),
                        onCloud = if (home == null) null else ({ cloudPick = true }),
                        onRestore = if (home == null) null else ({
                            if (!restoring) {
                                scope.launch {
                                    restoring = true
                                    try {
                                        restoreBackup()
                                    } finally {
                                        restoring = false
                                    }
                                }
                            }
                        }),
                    )
                }
            } else {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(32.dp))
                        .background(scheme.surfaceContainer)
                        .animateContentSize(M3Motion.spatialFast())
                        .padding(20.dp),
                ) {
                    when (svc) {
                        "both" -> BothStep(
                            loading = loading,
                            error = error,
                            obscure = obscureLb,
                            onToggleObscure = { obscureLb = !obscureLb },
                            obscureKey = obscureKey,
                            onToggleKey = { obscureKey = !obscureKey },
                            onBack = {
                                error = null
                                clipToken = ""
                                if (draft.bothStep == 0) draft.service = null else draft.bothStep -= 1
                            },
                            onPaste = {
                                scope.launch {
                                    val t = try {
                                        clipboard.getText()?.text.orEmpty()
                                    } catch (_: Exception) {
                                        ""
                                    }
                                    if (t.trim().isNotEmpty()) {
                                        draft.lbToken = LbAuth.clean(t)
                                        error = null
                                    }
                                }
                            },
                            onNextLfm = { scope.launch { bothNextLfm() } },
                            onNextLb = { scope.launch { bothNextLb() } },
                            onFinish = { scope.launch { bothFinish() } },
                            open = ::open,
                        )
                        "lb" -> LbStep(
                            loading = loading,
                            error = error,
                            clipToken = clipToken,
                            obscure = obscureLb,
                            showOptions = showLbOptions,
                            onToggleObscure = { obscureLb = !obscureLb },
                            onToggleOptions = { showLbOptions = !showLbOptions },
                            onBack = {
                                draft.service = null
                                error = null
                                clipToken = ""
                            },
                            onTokenChange = {
                                draft.lbToken = it
                                error = null
                            },
                            onPaste = {
                                scope.launch {
                                    val t = try {
                                        clipboard.getText()?.text.orEmpty()
                                    } catch (_: Exception) {
                                        ""
                                    }
                                    if (t.trim().isNotEmpty()) {
                                        draft.lbToken = LbAuth.clean(t)
                                        error = null
                                        clipToken = ""
                                        if (LbAuth.looksLikeToken(t)) lbConnect()
                                    }
                                }
                            },
                            onUseClip = {
                                draft.lbToken = clipToken
                                clipToken = ""
                                scope.launch { lbConnect() }
                            },
                            onConnect = { scope.launch { lbConnect() } },
                            open = ::open,
                        )
                        else -> LfmStep(
                            loading = loading,
                            error = error,
                            obscureKey = obscureKey,
                            obscureSecret = obscureSecret,
                            onToggleKey = { obscureKey = !obscureKey },
                            onToggleSecret = { obscureSecret = !obscureSecret },
                            onBack = {
                                draft.service = null
                                error = null
                            },
                            onConnect = { scope.launch { lfmConnect() } },
                        )
                    }
                    if (svc == "lfm") {
                        Spacer(Modifier.height(4.dp))
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            M3LabelButton(
                                label = L.setupGetApiKey,
                                onClick = { open(LFM_API_URL) },
                                kind = M3ButtonKind.Text,
                                icon = Icons.Rounded.OpenInNew,
                                height = 44.dp,
                            )
                        }
                    }
                }
            }
        }
    }

    Box(Modifier.fillMaxSize().background(scheme.surface)) {
        SetupBackground(spin)
        BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            val wide = maxWidth >= 860.dp
            if (wide) {
                // Big screens: the app on the left, the sign-in on the right
                Row(Modifier.fillMaxSize()) {
                    Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.CenterStart) {
                        Column(
                            Modifier
                                .widthIn(max = 640.dp)
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 56.dp, vertical = 32.dp),
                        ) {
                            Box(stage(0f, 0.35f, 12.dp)) { BrandRow(big = true) }
                            Spacer(Modifier.height(36.dp))
                            Column(stage(0.1f, 0.5f, 20.dp)) {
                                if (home != null) {
                                    NewsBanner(home)
                                    Spacer(Modifier.height(20.dp))
                                }
                                SetupHero(big = true)
                            }
                            Spacer(Modifier.height(28.dp))
                            Column(stage(0.25f, 0.7f, 28.dp)) {
                                SetupArt(height = 260.dp)
                                Spacer(Modifier.height(14.dp))
                                FeaturePills()
                            }
                        }
                    }
                    Box(Modifier.width(500.dp).fillMaxHeight(), contentAlignment = Alignment.Center) {
                        Column(
                            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 8.dp, end = 32.dp, top = 24.dp, bottom = 24.dp),
                        ) {
                            Row(Modifier.fillMaxWidth().then(stage(0f, 0.35f, 12.dp))) {
                                Spacer(Modifier.weight(1f))
                                LanguagePill()
                            }
                            Spacer(Modifier.height(20.dp))
                            Box(stage(0.35f, 0.9f, 32.dp)) { FormArea() }
                        }
                    }
                }
            } else {
                // Phones: one column; the presentation folds away once a service is chosen
                Column(
                    Modifier
                        .align(Alignment.TopCenter)
                        .widthIn(max = 520.dp)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                ) {
                    Row(Modifier.fillMaxWidth().then(stage(0f, 0.35f, 12.dp)), verticalAlignment = Alignment.CenterVertically) {
                        BrandRow(big = false)
                        Spacer(Modifier.weight(1f))
                        LanguagePill()
                    }
                    Spacer(Modifier.height(24.dp))
                    androidx.compose.animation.AnimatedVisibility(
                        visible = draft.service == null,
                        enter = fadeIn(tween(220)) + androidx.compose.animation.expandVertically(M3Motion.spatialFast()),
                        exit = fadeOut(tween(120)) + androidx.compose.animation.shrinkVertically(M3Motion.spatialFast()),
                    ) {
                        Column(Modifier.fillMaxWidth()) {
                            Column(stage(0.1f, 0.5f, 20.dp)) {
                                if (home != null) {
                                    NewsBanner(home)
                                    Spacer(Modifier.height(18.dp))
                                }
                                SetupHero(big = false)
                            }
                            Spacer(Modifier.height(22.dp))
                            Column(stage(0.25f, 0.7f, 28.dp)) {
                                SetupArt()
                                Spacer(Modifier.height(12.dp))
                                FeaturePills()
                            }
                            Spacer(Modifier.height(32.dp))
                        }
                    }
                    Box(stage(0.35f, 0.9f, 32.dp)) { FormArea() }
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
        AppSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }

    if (showLanguage) LanguageSheet(onDismiss = { showLanguage = false })
    if (favWait != null) ConnectFavoritesDialog { favWait?.complete(it) }
    val ask = switchAsk
    if (ask != null) SourceSwitchDialog(ask.first, ask.second) { switchWait?.complete(it) }
    val busy = switchBusy
    if (busy != null) SourceSwitchBusy(busy)
}

// ── Step 1: choose a service ─────────────────────────────────────────────────

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChoiceStep(
    onLb: () -> Unit,
    onLfm: () -> Unit,
    onBoth: () -> Unit,
    open: (String) -> Unit,
    restoring: Boolean,
    onRestore: (() -> Unit)?,
    onLinkDevice: (() -> Unit)? = null,
    onCloud: (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    Text(tx("su_start"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
    Spacer(Modifier.height(4.dp))
    Text(tx("su_start_s"), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
    Spacer(Modifier.height(16.dp))
    ServiceCard(
        asset = "listenbrainz",
        fallback = Icons.Rounded.Favorite,
        title = "ListenBrainz",
        badge = "",
        subtitle = tx("svc_lb_s"),
        main = false,
        warn = false,
        onClick = onLb,
    )
    Spacer(Modifier.height(10.dp))
    ServiceCard(
        asset = "lastfm",
        fallback = Icons.Rounded.GraphicEq,
        title = "Last.fm",
        badge = "",
        subtitle = tx("svc_lfm_s"),
        main = false,
        warn = false,
        onClick = onLfm,
    )
    Spacer(Modifier.height(10.dp))
    ServiceCard(
        asset = "",
        fallback = Icons.Rounded.MergeType,
        title = tx("lfm_both_t"),
        badge = "",
        subtitle = tx("lfm_both_s"),
        main = false,
        warn = false,
        onClick = onBoth,
    )
    Spacer(Modifier.height(8.dp))
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
    ) {
        M3LabelButton(
            label = tx("lb_create"),
            onClick = { open(LB_JOIN_URL) },
            kind = M3ButtonKind.Text,
            icon = Icons.Rounded.OpenInNew,
            height = 44.dp,
        )
        M3LabelButton(
            label = tx("lfm_create"),
            onClick = { open(LFM_JOIN_URL) },
            kind = M3ButtonKind.Text,
            icon = Icons.Rounded.OpenInNew,
            height = 44.dp,
        )
    }
    if (onRestore != null) {
        Spacer(Modifier.height(8.dp))
        M3PressCard(color = scheme.surfaceContainerLow, padding = 14.dp, onClick = onRestore) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                M3CookieBadge(color = scheme.tertiaryContainer, size = 40.dp) {
                    Icon(Icons.Rounded.UploadFile, null, tint = scheme.onTertiaryContainer, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(L.setupRestoreBackup, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(L.setupRestoreBackupSub, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
                if (restoring) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Rounded.ChevronRight, null, tint = scheme.onSurfaceVariant)
                }
            }
        }
    }
    if (onCloud != null) {
        Spacer(Modifier.height(8.dp))
        M3PressCard(color = scheme.surfaceContainerLow, padding = 14.dp, onClick = onCloud) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                M3CookieBadge(color = scheme.primaryContainer, size = 40.dp) {
                    Icon(Icons.Rounded.CloudDownload, null, tint = scheme.onPrimaryContainer, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(tx("cs_setup_t"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(tx("cs_setup_s"), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
                Icon(Icons.Rounded.ChevronRight, null, tint = scheme.onSurfaceVariant)
            }
        }
    }
    if (onLinkDevice != null) {
        // First sign-in in one tap: another device of the person sends its account and settings
        Spacer(Modifier.height(8.dp))
        M3PressCard(color = scheme.surfaceContainerLow, padding = 14.dp, onClick = onLinkDevice) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                M3CookieBadge(color = scheme.secondaryContainer, size = 40.dp) {
                    Icon(Icons.Rounded.Devices, null, tint = scheme.onSecondaryContainer, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(tx("dev_setup_t"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(tx("dev_setup_s"), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
                Icon(Icons.Rounded.ChevronRight, null, tint = scheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun BackRow(onBack: () -> Unit) {
    Box(Modifier.fillMaxWidth()) {
        M3LabelButton(
            label = tx("svc_back"),
            onClick = onBack,
            kind = M3ButtonKind.Text,
            icon = Icons.Rounded.ArrowBack,
            height = 44.dp,
        )
    }
}

@Composable
private fun VisibilityToggle(obscured: Boolean, onToggle: () -> Unit) {
    IconButton(onClick = onToggle) {
        Icon(if (obscured) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff, null)
    }
}

@Composable
private fun PrivacyNote(text: String) {
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(start = 4.dp, top = 4.dp)) {
        Icon(Icons.Outlined.Shield, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
    }
}

@Composable
private fun SwitchRow(checked: Boolean, onChange: (Boolean) -> Unit, label: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.width(12.dp))
        ExpressiveSwitch(checked = checked, onCheckedChange = null)
    }
}

// ── Step 2a: ListenBrainz ────────────────────────────────────────────────────

@Composable
private fun LbStep(
    loading: Boolean,
    error: String?,
    clipToken: String,
    obscure: Boolean,
    showOptions: Boolean,
    onToggleObscure: () -> Unit,
    onToggleOptions: () -> Unit,
    onBack: () -> Unit,
    onTokenChange: (String) -> Unit,
    onPaste: () -> Unit,
    onUseClip: () -> Unit,
    onConnect: () -> Unit,
    open: (String) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val draft = SetupDraft
    val typed = draft.lbToken.trim().isNotEmpty()
    val formatOk = LbAuth.looksLikeToken(draft.lbToken)

    BackRow(onBack)
    Text(tx("lb_title"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
    Spacer(Modifier.height(14.dp))

    StepBlock(n = 1, title = tx("lbl_step1_t"), subtitle = tx("lbl_step1_s"), done = typed) {
        M3LabelButton(
            label = tx("lbl_open"),
            onClick = { open(LB_SETTINGS_URL) },
            kind = M3ButtonKind.Tonal,
            icon = Icons.Rounded.OpenInNew,
            expand = true,
        )
    }
    Spacer(Modifier.height(12.dp))
    StepBlock(n = 2, title = tx("lbl_step2_t"), subtitle = "", done = formatOk) {
        Column(Modifier.fillMaxWidth()) {
            Reveal(clipToken.isNotEmpty()) {
                Row(
                    Modifier
                        .padding(bottom = 10.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(scheme.primaryContainer)
                        .padding(start = 12.dp, top = 8.dp, end = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Rounded.ContentPasteGo,
                        null,
                        tint = scheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        tx("lbl_detected"),
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onPrimaryContainer,
                    )
                    Button(onClick = onUseClip, enabled = !loading) { Text(tx("lbl_use")) }
                }
            }
            SetupField(
                value = draft.lbToken,
                onValueChange = onTokenChange,
                label = tx("lb_token"),
                icon = Icons.Rounded.Key,
                obscure = obscure,
                secret = true,
                imeAction = ImeAction.Go,
                onGo = onConnect,
                trailing = {
                    Row {
                        VisibilityToggle(obscure, onToggleObscure)
                        IconButton(onClick = onPaste, enabled = !loading) {
                            Icon(Icons.Rounded.ContentPaste, contentDescription = tx("lbl_paste"))
                        }
                    }
                },
            )
            Reveal(typed) {
                Row(Modifier.padding(start = 4.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (formatOk) Icons.Rounded.CheckCircle else Icons.Outlined.Info,
                        null,
                        tint = if (formatOk) scheme.primary else scheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (formatOk) tx("lbl_format_ok") else tx("lbl_format_bad"),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (formatOk) scheme.primary else scheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    M3LabelButton(
        label = if (loading) L.setupConnecting else tx("lb_connect"),
        onClick = onConnect,
        icon = Icons.Rounded.ArrowForward,
        expand = true,
        loading = loading,
    )
    ErrorBox(error)
    Spacer(Modifier.height(6.dp))
    Box(Modifier.fillMaxWidth()) {
        M3LabelButton(
            label = tx("lbl_options"),
            onClick = onToggleOptions,
            kind = M3ButtonKind.Text,
            icon = if (showOptions) Icons.Rounded.ExpandLess else Icons.Rounded.Tune,
            height = 44.dp,
        )
    }
    Reveal(showOptions) {
        Box(Modifier.padding(top = 4.dp, bottom = 6.dp)) {
            SetupField(
                value = draft.displayName,
                onValueChange = { draft.displayName = it },
                label = L.settingsDisplayNameLabel,
                icon = Icons.Outlined.Badge,
                hint = L.settingsDisplayNameHint,
                imeAction = ImeAction.Done,
            )
        }
    }
    PrivacyNote(tx("lbl_why"))
}

// ── Step 2b: Last.fm ─────────────────────────────────────────────────────────

@Composable
private fun LfmStep(
    loading: Boolean,
    error: String?,
    obscureKey: Boolean,
    obscureSecret: Boolean,
    onToggleKey: () -> Unit,
    onToggleSecret: () -> Unit,
    onBack: () -> Unit,
    onConnect: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val draft = SetupDraft

    BackRow(onBack)
    Spacer(Modifier.height(14.dp))
    Text(tx("wl_title"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
    Spacer(Modifier.height(4.dp))
    Text(tx("wl_sub"), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
    Spacer(Modifier.height(18.dp))

    SetupField(
        value = draft.username,
        onValueChange = { draft.username = it },
        label = L.setupUsernameLabel,
        icon = Icons.Rounded.PersonOutline,
    )
    Spacer(Modifier.height(12.dp))
    SetupField(
        value = draft.displayName,
        onValueChange = { draft.displayName = it },
        label = L.settingsDisplayNameLabel,
        icon = Icons.Outlined.Badge,
        hint = L.settingsDisplayNameHint,
    )
    // By default no key to type (built-in key). A personal key can be used instead;
    // its secret is asked only when the favourites need it.
    Spacer(Modifier.height(4.dp))
    OwnKeyBlock(obscureKey, onToggleKey)
    SwitchRow(draft.enableFavorites, { draft.enableFavorites = it }, L.setupEnableFavorites)
    Reveal(draft.enableFavorites) {
        Column(Modifier.fillMaxWidth()) {
            Text(
                L.setupFavoritesExplain,
                Modifier.fillMaxWidth().padding(bottom = 8.dp),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
            Reveal(draft.ownKey) {
                Column(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    SetupField(
                        value = draft.secret,
                        onValueChange = { draft.secret = it.trim() },
                        label = L.setupSecretKeyLabel,
                        icon = Icons.Rounded.Key,
                        hint = tx("setup_own_secret_need"),
                        obscure = obscureSecret,
                        secret = true,
                        trailing = { VisibilityToggle(obscureSecret, onToggleSecret) },
                    )
                }
            }
        }
    }
    SwitchRow(draft.rememberMe, { draft.rememberMe = it }, L.setupRememberMe)
    Spacer(Modifier.height(12.dp))
    M3LabelButton(
        label = if (loading) L.setupConnecting else tx("conn_connect"),
        onClick = onConnect,
        icon = Icons.Rounded.ArrowForward,
        expand = true,
        loading = loading,
    )
    ErrorBox(error)
}

/** "Use my own API key" switch and its key field (no secret here: only the favourites need it). */
@Composable
private fun OwnKeyBlock(obscureKey: Boolean, onToggleKey: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val draft = SetupDraft
    SwitchRow(draft.ownKey, { draft.ownKey = it }, tx("setup_own_key"))
    Reveal(draft.ownKey) {
        Column(Modifier.fillMaxWidth()) {
            Text(
                tx("setup_own_key_s2"),
                Modifier.fillMaxWidth().padding(bottom = 8.dp),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
            SetupField(
                value = draft.apiKey,
                onValueChange = { draft.apiKey = it.trim() },
                label = L.setupApiKeyLabel,
                icon = Icons.Rounded.Key,
                hint = L.setupApiKeyHint,
                obscure = obscureKey,
                secret = true,
                trailing = { VisibilityToggle(obscureKey, onToggleKey) },
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}

// ── Step 2c: both services ───────────────────────────────────────────────────

@Composable
private fun BothStep(
    loading: Boolean,
    error: String?,
    obscure: Boolean,
    onToggleObscure: () -> Unit,
    obscureKey: Boolean,
    onToggleKey: () -> Unit,
    onBack: () -> Unit,
    onPaste: () -> Unit,
    onNextLfm: () -> Unit,
    onNextLb: () -> Unit,
    onFinish: () -> Unit,
    open: (String) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val draft = SetupDraft
    val step = draft.bothStep
    BackRow(onBack)
    Text(tx("lfm_both_t"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
    Spacer(Modifier.height(10.dp))
    // Step dots
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        for (i in 0 until 3) {
            val w by androidx.compose.animation.core.animateDpAsState(if (i == step) 24.dp else 8.dp, label = "bothDot")
            Box(
                Modifier.padding(horizontal = 4.dp).width(w).height(8.dp).clip(RoundedCornerShape(4.dp))
                    .background(if (i <= step) scheme.primary else scheme.surfaceContainerHighest),
            )
        }
    }
    Spacer(Modifier.height(14.dp))
    when (step) {
        0 -> {
            StepBlock(n = 1, title = tx("lfm_both_step1"), subtitle = tx("lfm_both_step1_s"), done = draft.bLfmUser.isNotBlank()) {
                Column(Modifier.fillMaxWidth()) {
                    SetupField(
                        value = draft.bLfmUser,
                        onValueChange = { draft.bLfmUser = it },
                        label = L.setupUsernameLabel,
                        icon = Icons.Rounded.PersonOutline,
                        imeAction = ImeAction.Go,
                        onGo = onNextLfm,
                    )
                    Spacer(Modifier.height(4.dp))
                    OwnKeyBlock(obscureKey, onToggleKey)
                }
            }
            Spacer(Modifier.height(12.dp))
            M3LabelButton(label = tx("lfm_both_next"), onClick = onNextLfm, icon = Icons.Rounded.ArrowForward, expand = true, loading = loading)
        }
        1 -> {
            StepBlock(n = 2, title = tx("lfm_both_step2"), subtitle = tx("lbl_step1_s"), done = LbAuth.looksLikeToken(draft.lbToken)) {
                Column(Modifier.fillMaxWidth()) {
                    M3LabelButton(
                        label = tx("lbl_open"), onClick = { open("https://listenbrainz.org/settings/") },
                        kind = M3ButtonKind.Tonal, icon = Icons.Rounded.OpenInNew, expand = true,
                    )
                    Spacer(Modifier.height(10.dp))
                    SetupField(
                        value = draft.lbToken,
                        onValueChange = { draft.lbToken = it },
                        label = tx("lb_token"),
                        icon = Icons.Rounded.Key,
                        obscure = obscure,
                        secret = true,
                        imeAction = ImeAction.Go,
                        onGo = onNextLb,
                        trailing = {
                            Row {
                                VisibilityToggle(obscure, onToggleObscure)
                                androidx.compose.material3.IconButton(onClick = onPaste) {
                                    Icon(Icons.Rounded.ContentPaste, tx("lbl_paste"))
                                }
                            }
                        },
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            M3LabelButton(label = tx("lfm_both_next"), onClick = onNextLb, icon = Icons.Rounded.ArrowForward, expand = true, loading = loading)
        }
        else -> {
            StepBlock(n = 3, title = tx("lfm_both_step3"), subtitle = tx("lfm_both_step3_s"), done = false) {
                Column(Modifier.fillMaxWidth()) {
                    for ((id, title, asset) in listOf(Triple("lfm", "Last.fm", "lastfm"), Triple("lb", "ListenBrainz", "listenbrainz"))) {
                        val on = draft.bMain == id
                        M3PressCard(
                            color = if (on) scheme.primaryContainer else scheme.surfaceContainerHigh,
                            padding = 12.dp,
                            onClick = { draft.bMain = id },
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                com.sanobld.laststats.ui.components.BrandIcon(
                                    asset, if (id == "lb") Icons.Rounded.Favorite else Icons.Rounded.GraphicEq,
                                    size = 24.dp, color = scheme.onSurface,
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                                androidx.compose.material3.RadioButton(selected = on, onClick = { draft.bMain = id })
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    SwitchRow(draft.bMerge, { draft.bMerge = it }, tx("lfm_merge_t"))
                    Text(tx("lfm_merge_s"), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    if (draft.bMain == "lfm") {
                        // Loved tracks on Last.fm need the app to be allowed once
                        SwitchRow(draft.enableFavorites, { draft.enableFavorites = it }, L.setupEnableFavorites)
                        Reveal(draft.enableFavorites) {
                            Column(Modifier.fillMaxWidth()) {
                                Text(
                                    L.setupFavoritesExplain,
                                    Modifier.fillMaxWidth().padding(bottom = 8.dp),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant,
                                )
                                if (draft.ownKey) {
                                    var hide by remember { mutableStateOf(true) }
                                    SetupField(
                                        value = draft.secret,
                                        onValueChange = { draft.secret = it.trim() },
                                        label = L.setupSecretKeyLabel,
                                        icon = Icons.Rounded.Key,
                                        hint = tx("setup_own_secret_need"),
                                        obscure = hide,
                                        secret = true,
                                        trailing = { VisibilityToggle(hide) { hide = !hide } },
                                    )
                                }
                            }
                        }
                    } else {
                        // ListenBrainz keeps its own loved tracks: nothing to connect
                        Text(tx("setup_fav_lb_note"), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            M3LabelButton(
                label = if (loading) L.setupConnecting else tx("lb_connect"),
                onClick = onFinish, icon = Icons.Rounded.Check, expand = true, loading = loading,
            )
        }
    }
    ErrorBox(error)
}

// ── Background and logo ──────────────────────────────────────────────────────

/** Two big slow turning cookie shapes behind the card. */
@Composable
private fun SetupBackground(spin: State<Float>) {
    val scheme = MaterialTheme.colorScheme
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = maxWidth
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .offset(x = w * 0.30f, y = -(w * 0.30f))
                .requiredSize(w * 0.95f)
                .graphicsLayer { rotationZ = spin.value }
                .background(scheme.primary.copy(alpha = 0.08f), CookieShape(lobes = 7, amplitude = 0.08f)),
        )
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .offset(x = -(w * 0.35f), y = w * 0.35f)
                .requiredSize(w * 0.90f)
                .graphicsLayer { rotationZ = -spin.value }
                .background(scheme.tertiary.copy(alpha = 0.07f), CookieShape(lobes = 5, amplitude = 0.08f)),
        )
    }
}
