package com.sanobld.laststats.data.remote

/** What the hidden web page of Spotify gave us. [search] is a recorded search request, used as a template. */
data class SpotifyTokens(val token: String, val clientToken: String, val search: String?)

/** Values shared by every platform implementation. */
object SpotifyWebConst {
    const val UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/141.0.0.0 Safari/537.36"
    const val SITE = "https://open.spotify.com"
    const val SEARCH_TERM = "hello"
    const val SEARCH_PAGE = "https://open.spotify.com/search/$SEARCH_TERM/tracks"

    /**
     * Runs before the page's own scripts. It watches the page's network calls, keeps the
     * Authorization and client-token headers, and records the first track search request.
     * The page host must offer `LSBridge.tokens(auth, clientToken)` and `LSBridge.search(json)`.
     */
    const val HOOK = """
(function () {
  if (window.__lsHook) return;
  window.__lsHook = true;
  var auth = null, ct = null;
  function push() { if (auth && ct && window.LSBridge) window.LSBridge.tokens(auth, ct); }
  function look(name, value) {
    if (!name || !value) return;
    name = String(name).toLowerCase();
    value = String(value);
    if (name === 'authorization' && value.indexOf('Bearer ') === 0) auth = value;
    else if (name === 'client-token') ct = value;
    push();
  }
  function scan(h) {
    if (!h) return;
    if (Array.isArray(h)) { h.forEach(function (p) { look(p[0], p[1]); }); }
    else if (typeof h.forEach === 'function') { h.forEach(function (v, k) { look(k, v); }); }
    else { for (var k in h) look(k, h[k]); }
  }
  var tplSent = false;
  function noteSearch(input, init) {
    if (tplSent) return;
    try {
      var url = typeof input === 'string' ? input : (input && input.url);
      url = String(url || '');
      if (url.indexOf('pathfinder') < 0) return;
      var body = init && typeof init.body === 'string' ? init.body : null;
      var op = null;
      if (body) { try { op = JSON.parse(body).operationName; } catch (e) {} }
      if (!op) { var m = url.match(/operationName=([^&]+)/); if (m) op = decodeURIComponent(m[1]); }
      if (!op || !/search/i.test(op) || /suggest|autocomplete/i.test(op)) return;
      tplSent = true;
      if (window.LSBridge) window.LSBridge.search(JSON.stringify({ method: (init && init.method) || 'GET', url: url, body: body, op: op }));
    } catch (e) {}
  }
  var f = window.fetch;
  window.fetch = function (input, init) {
    noteSearch(input, init);
    try {
      if (input && input.headers) scan(input.headers);
      if (init && init.headers) scan(init.headers);
    } catch (e) {}
    return f.apply(this, arguments);
  };
  var sh = XMLHttpRequest.prototype.setRequestHeader;
  XMLHttpRequest.prototype.setRequestHeader = function (k, v) {
    try { look(k, v); } catch (e) {}
    return sh.apply(this, arguments);
  };
})();
"""
}

/**
 * Hidden web page used to get a fresh Spotify token from the person's `sp_dc` cookie.
 * Needs a web view, so it exists on Android only for now.
 */
expect object SpotifyWebSession {
    /** False on platforms without a web view: Spotify animated covers are then unavailable. */
    val supported: Boolean

    /** The sp_dc cookie of the login page, or null. */
    suspend fun readSpDc(): String?

    /** Opens the Spotify search page with [spDc] and waits for the token (25 s) and a search request (10 s). */
    suspend fun refresh(spDc: String): SpotifyTokens?

    suspend fun clear()
}
