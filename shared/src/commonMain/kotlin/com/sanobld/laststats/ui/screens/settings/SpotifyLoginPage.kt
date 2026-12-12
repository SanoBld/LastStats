package com.sanobld.laststats.ui.screens.settings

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

/**
 * Sign in on Spotify inside the app. The page is watched: when it makes its first
 * authenticated call, the tokens are kept with the `sp_dc` cookie and the page closes by itself.
 * Spotify Canvas covers need this login.
 */
@Composable
fun SpotifyLoginPage(nav: NavController, onDone: (Boolean) -> Unit) {
    val scope = rememberCoroutineScope()
    var done by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(0f) }
    var webError by remember { mutableStateOf<String?>(null) }

    // A page closed with the back arrow reports a failed login.
    DisposableEffect(Unit) {
        onDispose { if (!done) onDone(false) }
    }

    fun onTokens(bearer: String, clientToken: String) {
        if (done) return
        scope.launch {
            // The cookie can arrive a moment after the first call, so it is awaited up to 5 s.
            var spDc: String? = null
            var tries = 0
            while (spDc == null && tries < 10) {
                spDc = SpotifyWebSession.readSpDc()
                if (spDc == null) delay(500)
                tries++
            }
            if (spDc == null || done) return@launch
            done = true
            SpotifyCanvasService.saveLogin(spDc, bearer, clientToken)
            nav.pop()
            onDone(true)
        }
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
                PlatformWebView(
                    url = SPOTIFY_LOGIN_URL,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    userAgent = SpotifyWebConst.UA,
                    startScript = SpotifyWebConst.HOOK,
                    httpOnly = true,
                    onBridgeTokens = { bearer, clientToken -> onTokens(bearer, clientToken) },
                    onProgress = { progress = it },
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
