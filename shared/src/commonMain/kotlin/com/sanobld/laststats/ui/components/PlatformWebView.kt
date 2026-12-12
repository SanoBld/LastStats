package com.sanobld.laststats.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Lets a page run JavaScript in the page that just loaded. The result is the string the script returned, or null. */
class WebPage(val evaluate: (script: String, onResult: (String?) -> Unit) -> Unit)

/** True when this platform can show a web page inside the app (Android for now). */
expect val platformWebViewSupported: Boolean

/**
 * A web page inside the app, used to sign in on Last.fm and Spotify.
 *
 * [startScript] runs before the page's own scripts. It can call `LSBridge.tokens(auth, clientToken)`,
 * which reaches [onBridgeTokens]. With [httpOnly] the page cannot leave to other app schemes.
 * Draws nothing when [platformWebViewSupported] is false.
 */
@Composable
expect fun PlatformWebView(
    url: String,
    modifier: Modifier = Modifier,
    userAgent: String? = null,
    startScript: String? = null,
    httpOnly: Boolean = false,
    onBridgeTokens: ((String, String) -> Unit)? = null,
    onProgress: (Float) -> Unit = {},
    onPageFinished: (url: String, page: WebPage) -> Unit = { _, _ -> },
    /** The page could not load (no network, blocked, web engine crashed): a short reason. */
    onError: (String) -> Unit = {},
)
