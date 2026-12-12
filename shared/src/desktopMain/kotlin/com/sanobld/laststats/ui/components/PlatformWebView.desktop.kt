package com.sanobld.laststats.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

actual val platformWebViewSupported: Boolean = false

@Composable
actual fun PlatformWebView(
    url: String,
    modifier: Modifier,
    userAgent: String?,
    startScript: String?,
    httpOnly: Boolean,
    onBridgeTokens: ((String, String) -> Unit)?,
    onProgress: (Float) -> Unit,
    onPageFinished: (url: String, page: WebPage) -> Unit,
    onError: (String) -> Unit,
) {
}
