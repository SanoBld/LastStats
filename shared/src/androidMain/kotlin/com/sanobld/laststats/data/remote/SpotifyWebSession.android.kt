package com.sanobld.laststats.data.remote

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.sanobld.laststats.AndroidPlatform
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

actual object SpotifyWebSession {
    actual val supported: Boolean = true

    private const val COOKIE_YEAR = 365L * 24 * 3600

    actual suspend fun readSpDc(): String? = withContext(Dispatchers.Main) {
        try {
            val all = CookieManager.getInstance().getCookie(SpotifyWebConst.SITE) ?: return@withContext null
            val v = all.split(';').map { it.trim() }.firstOrNull { it.startsWith("sp_dc=") }?.substringAfter('=')
            if (v.isNullOrEmpty()) null else v
        } catch (_: Exception) {
            null
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    actual suspend fun refresh(spDc: String): SpotifyTokens? {
        val tok = CompletableDeferred<Pair<String, String>?>()
        val tpl = CompletableDeferred<String?>()
        var web: WebView? = null
        try {
            withContext(Dispatchers.Main) {
                val cm = CookieManager.getInstance()
                cm.setAcceptCookie(true)
                cm.setCookie(SpotifyWebConst.SITE, "sp_dc=$spDc; Domain=.spotify.com; Path=/; Secure; HttpOnly; Max-Age=$COOKIE_YEAR")
                cm.flush()
                val w = WebView(AndroidPlatform.app)
                web = w
                w.settings.javaScriptEnabled = true
                w.settings.domStorageEnabled = true
                w.settings.userAgentString = SpotifyWebConst.UA
                w.addJavascriptInterface(object {
                    @JavascriptInterface
                    fun tokens(auth: String, clientToken: String) {
                        if (!tok.isCompleted) tok.complete(auth to clientToken)
                    }

                    @JavascriptInterface
                    fun search(json: String) {
                        if (!tpl.isCompleted) tpl.complete(json)
                    }
                }, "LSBridge")
                val early = WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)
                if (early) WebViewCompat.addDocumentStartJavaScript(w, SpotifyWebConst.HOOK, setOf("*"))
                w.webViewClient = object : WebViewClient() {
                    override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                        if (!early) view.evaluateJavascript(SpotifyWebConst.HOOK, null)
                    }
                }
                // A hidden web view has no size and may have its timers paused (another web view
                // of the app can pause them for all): give it a phone-sized page and wake it up,
                // or the web player never runs its search and no token comes.
                w.layout(0, 0, 1080, 2200)
                w.onResume()
                w.resumeTimers()
                w.settings.loadWithOverviewMode = true
                w.settings.useWideViewPort = true
                cm.setAcceptThirdPartyCookies(w, true)
                w.loadUrl(SpotifyWebConst.SEARCH_PAGE)
            }
            val t = withTimeoutOrNull(30_000) { tok.await() } ?: return null
            val q = withTimeoutOrNull(15_000) { tpl.await() }
            return SpotifyTokens(t.first, t.second, q)
        } catch (_: Exception) {
            return null
        } finally {
            withContext(Dispatchers.Main) {
                try {
                    web?.stopLoading()
                    web?.destroy()
                } catch (_: Exception) {
                }
            }
        }
    }

    actual suspend fun clear() {
        withContext(Dispatchers.Main) {
            suspendCoroutine { c ->
                try {
                    CookieManager.getInstance().removeAllCookies { c.resume(Unit) }
                } catch (_: Exception) {
                    c.resume(Unit)
                }
            }
        }
    }
}
