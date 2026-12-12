package com.sanobld.laststats.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.remote.SpotifyWebConst
import com.sanobld.laststats.ui.components.M3LabelButton
import com.sanobld.laststats.ui.components.PageScaffold
import com.sanobld.laststats.ui.components.PlatformWebView
import com.sanobld.laststats.ui.components.platformWebViewSupported
import com.sanobld.laststats.ui.navigation.NavController
import com.sanobld.laststats.ui.screens.setup.SetupField
import io.ktor.http.decodeURLPart

/**
 * Finds the username in the Last.fm page once the person is signed in.
 * Returns the username, or an empty string when the page shows none.
 */
private const val FIND_USER_JS = """
(function () {
  var sels = ['a.auth-link[href^="/user/"]', 'header a[href^="/user/"]',
              'nav a[href^="/user/"]', '[class*="auth"] a[href^="/user/"]'];
  var a = null;
  for (var i = 0; i < sels.length && !a; i++) a = document.querySelector(sels[i]);
  if (a) {
    var m = a.getAttribute('href').match(/^\/user\/([^\/?#]+)/);
    if (m) return m[1];
  }
  var d = document.querySelector('[data-user-name],[data-username]');
  if (d) return d.getAttribute('data-user-name') || d.getAttribute('data-username') || '';
  return '';
})()
"""

private const val LASTFM_LOGIN_URL = "https://www.last.fm/login"

/** Opens the Last.fm sign-in page. [onUser] gets the username once it is known. */
fun NavController.openLastFmLogin(onUser: (String) -> Unit) {
    push("lastfm_login") { nav -> LastFmLoginPage(nav, onUser) }
}

/**
 * Sign in on the Last.fm website inside the app, then read the username from the page.
 * When the page shows no username, or this platform has no web view, the person types it.
 */
@Composable
fun LastFmLoginPage(nav: NavController, onUser: (String) -> Unit) {
    var done by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(0f) }
    var manual by remember { mutableStateOf(!platformWebViewSupported) }
    var typed by remember { mutableStateOf("") }

    fun finish(name: String) {
        if (done) return
        done = true
        nav.pop()
        onUser(name)
    }

    fun submitManual() {
        val n = typed.trim().removePrefix("@")
        if (n.isNotEmpty()) finish(n)
    }

    PageScaffold(title = tx("lfm_login_t"), onBack = { nav.pop() }) { inner ->
        Column(Modifier.fillMaxSize().padding(inner)) {
            if (platformWebViewSupported && progress < 1f) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                )
            }
            Text(
                tx("lfm_login_hint"),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(start = 16.dp, top = 10.dp, end = 16.dp, bottom = 10.dp),
            )
            if (platformWebViewSupported) {
                PlatformWebView(
                    url = LASTFM_LOGIN_URL,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    userAgent = SpotifyWebConst.UA,
                    onProgress = { progress = it },
                    onPageFinished = { url, page ->
                        if (!done) {
                            val path = url.substringAfter("://").substringAfter('/', "").substringBefore('?')
                            if (!path.contains("login") && !path.contains("join")) {
                                page.evaluate(FIND_USER_JS) { result ->
                                    if (!result.isNullOrEmpty()) finish(result.decodeURLPart())
                                    else if (!manual) manual = true
                                }
                            }
                        }
                    },
                )
            } else {
                Column(Modifier.weight(1f)) {}
            }
            if (manual) {
                Column(Modifier.fillMaxWidth().padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 16.dp)) {
                    Text(tx("lfm_manual_hint"), style = MaterialTheme.typography.bodySmall)
                    Row(
                        Modifier.padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SetupField(
                            value = typed,
                            onValueChange = { typed = it },
                            label = tx("lfm_manual_label"),
                            icon = Icons.Rounded.PersonOutline,
                            modifier = Modifier.weight(1f),
                            imeAction = ImeAction.Done,
                            onGo = { submitManual() },
                        )
                        M3LabelButton(label = tx("conn_connect"), onClick = { submitManual() })
                    }
                }
            }
        }
    }
}
