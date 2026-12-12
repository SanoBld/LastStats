package com.sanobld.laststats.ui.components

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import org.json.JSONTokener

actual val platformWebViewSupported: Boolean = true

private val HTTP_ONLY_SCHEMES = setOf("http", "https", "about", "blob", "data")

/** evaluateJavascript gives JSON text. A string comes back quoted, so it is read as JSON. */
private fun decodeJsResult(raw: String?): String? {
    if (raw == null) return null
    return try {
        JSONTokener(raw).nextValue() as? String
    } catch (_: Exception) {
        null
    }
}

/** The object the page reaches as `LSBridge`. Calls come from a browser thread, so they are posted to the UI thread. */
private class LsBridge(private val view: WebView, private val onTokens: (String, String) -> Unit) {
    @JavascriptInterface
    fun tokens(auth: String, clientToken: String) {
        view.post { onTokens(auth, clientToken) }
    }

    @JavascriptInterface
    fun search(json: String) {
    }
}

@SuppressLint("SetJavaScriptEnabled")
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
    val tokens by rememberUpdatedState(onBridgeTokens)
    val progress by rememberUpdatedState(onProgress)
    val finished by rememberUpdatedState(onPageFinished)
    val failed by rememberUpdatedState(onError)

    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                // A white page while it loads (a dark empty view looked like nothing was there)
                setBackgroundColor(android.graphics.Color.WHITE)
                layoutParams = android.view.ViewGroup.LayoutParams(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                )
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.javaScriptCanOpenWindowsAutomatically = true
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                if (userAgent != null) settings.userAgentString = userAgent

                val cookies = CookieManager.getInstance()
                cookies.setAcceptCookie(true)
                cookies.setAcceptThirdPartyCookies(this, true)

                if (onBridgeTokens != null) {
                    addJavascriptInterface(
                        LsBridge(this) { auth, clientToken -> tokens?.invoke(auth, clientToken) },
                        "LSBridge",
                    )
                }

                val early = startScript != null &&
                    WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)
                if (early) WebViewCompat.addDocumentStartJavaScript(this, startScript!!, setOf("*"))

                webViewClient = object : WebViewClient() {
                    override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                        if (startScript != null && !early) view.evaluateJavascript(startScript, null)
                    }

                    override fun onPageFinished(view: WebView, url: String?) {
                        val page = WebPage { script, onResult ->
                            view.evaluateJavascript(script) { raw -> onResult(decodeJsResult(raw)) }
                        }
                        finished(url.orEmpty(), page)
                    }

                    override fun onReceivedError(view: WebView, request: WebResourceRequest, error: android.webkit.WebResourceError) {
                        if (request.isForMainFrame) failed("${error.errorCode}: ${error.description}")
                    }

                    override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, response: android.webkit.WebResourceResponse) {
                        if (request.isForMainFrame) failed("HTTP ${response.statusCode}")
                    }

                    override fun onRenderProcessGone(view: WebView, detail: android.webkit.RenderProcessGoneDetail): Boolean {
                        failed("web engine stopped")
                        return true
                    }

                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                        if (!httpOnly) return false
                        val scheme = request.url.scheme.orEmpty()
                        return scheme !in HTTP_ONLY_SCHEMES
                    }
                }
                webChromeClient = object : WebChromeClient() {
                    override fun onProgressChanged(view: WebView, newProgress: Int) {
                        progress(newProgress / 100f)
                    }
                }
                loadUrl(url)
            }
        },
        onRelease = { view ->
            try {
                view.stopLoading()
                view.destroy()
            } catch (_: Exception) {
            }
        },
    )
}
