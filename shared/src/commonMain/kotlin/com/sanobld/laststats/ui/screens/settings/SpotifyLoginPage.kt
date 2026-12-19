package com.sanobld.laststats.ui.screens.settings

// settings-search: connections (reached from that page: its texts are found by the settings search)

import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.remote.SpotifyCanvasService
import com.sanobld.laststats.data.remote.SpotifyWebConst
import com.sanobld.laststats.data.remote.SpotifyWebSession
import com.sanobld.laststats.ui.components.PlatformWebView
import com.sanobld.laststats.ui.navigation.NavController
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val SPOTIFY_LOGIN_URL =
    "https://accounts.spotify.com/login?continue=https%3A%2F%2Fopen.spotify.com%2F"

/** Opens the Spotify sign-in page. [onDone] gets true after a login, false when the page was closed without one. */
fun NavController.openSpotifyLogin(onDone: (Boolean) -> Unit) {
    push("spotify_login") { nav -> SpotifyLoginPage(nav, onDone) }
}

/** Hosts of the "Continue with Google / Facebook / Apple" pages. They refuse to sign in inside an app. */
private val SOCIAL_HOSTS = listOf("accounts.google.com", "facebook.com", "appleid.apple.com")

private fun isSocialLogin(url: String): Boolean {
    val host = url.substringAfter("://", "").substringBefore('/').substringBefore('?').lowercase()
    return SOCIAL_HOSTS.any { host == it || host.endsWith(".$it") }
}

/**
 * Sign in on Spotify inside the app. The login is done when Spotify sets its `sp_dc` cookie: the page then
 * closes by itself. Tokens seen in the page are kept too; without them the first Canvas call gets fresh ones
 * from the cookie (see SpotifyCanvasService.session). Spotify Canvas covers need this login.
 *
 * The page keeps the phone's own web view identity: a desktop browser identity on a phone web view made
 * Spotify's login checks fail ("Oops! Something went wrong").
 */
@Composable
fun SpotifyLoginPage(nav: NavController, onDone: (Boolean) -> Unit) {
    val scope = rememberCoroutineScope()
    var done by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(0f) }
    var webError by remember { mutableStateOf<String?>(null) }
    var socialBlocked by remember { mutableStateOf(false) }
    var seenTokens by remember { mutableStateOf<Pair<String, String>?>(null) }

    // A page closed with the back arrow reports a failed login.
    DisposableEffect(Unit) {
        onDispose { if (!done) onDone(false) }
    }

    fun finish(spDc: String) {
        if (done) return
        done = true
        val tokens = seenTokens
        SpotifyCanvasService.saveLogin(spDc, tokens?.first.orEmpty(), tokens?.second.orEmpty())
        nav.pop()
        onDone(true)
    }

    // The login is over as soon as Spotify sets its session cookie, whatever page comes next
    LaunchedEffect(Unit) {
        while (!done) {
            delay(1_000)
            val spDc = SpotifyWebSession.readSpDc() ?: continue
            // Gives the next page a moment to show its tokens, so the first Canvas call is faster
            if (seenTokens == null) delay(1_500)
            finish(spDc)
        }
    }

    fun onTokens(bearer: String, clientToken: String) {
        if (done) return
        seenTokens = bearer to clientToken
        scope.launch { SpotifyWebSession.readSpDc()?.let { finish(it) } }
    }

    // The web page lives in its own window (a full screen dialog): inside the page, the
    // page animations (scale, blur, clip layers) left the web view blank on some phones
    val scheme = MaterialTheme.colorScheme
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().background(scheme.surface))
    androidx.compose.ui.window.Dialog(
        onDismissRequest = { nav.pop() },
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        androidx.compose.material3.Surface(Modifier.fillMaxSize(), color = scheme.surface) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                androidx.compose.foundation.layout.Row(
                    Modifier.fillMaxWidth().padding(start = 8.dp, top = 8.dp, end = 16.dp),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                ) {
                    com.sanobld.laststats.ui.components.M3BackButton({ nav.pop() })
                    androidx.compose.foundation.layout.Spacer(Modifier.padding(start = 8.dp))
                    Text(tx("sp_login_t"), style = MaterialTheme.typography.titleLarge)
                }
                if (progress < 1f) {
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                    )
                }
                Text(
                    tx("sp_login_hint"),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(start = 16.dp, top = 10.dp, end = 16.dp, bottom = 10.dp),
                )
                if (socialBlocked) {
                    Text(
                        tx("sp_social_blocked"),
                        color = scheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
                    )
                }
                PlatformWebView(
                    url = SPOTIFY_LOGIN_URL,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    startScript = SpotifyWebConst.HOOK,
                    httpOnly = true,
                    onBridgeTokens = { bearer, clientToken -> onTokens(bearer, clientToken) },
                    onProgress = { progress = it },
                    onPageFinished = { url, page ->
                        // Google, Facebook and Apple refuse logins made inside an app (their own rule).
                        // Instead of their error page, go back to the Spotify form and say why.
                        if (isSocialLogin(url)) {
                            socialBlocked = true
                            page.evaluate("history.back()") {}
                        }
                    },
                    onError = { webError = it },
                )
                // Shows why the page stays empty, so the problem can be reported
                webError?.let {
                    Text(
                        tx("sp_web_error", mapOf("e" to it)), color = scheme.error, style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        }
    }
}
