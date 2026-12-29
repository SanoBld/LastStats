package com.sanobld.laststats.data.remote

import com.sanobld.laststats.core.parseJsonAsync
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.asArray
import com.sanobld.laststats.core.asObject
import com.sanobld.laststats.core.nowMillis
import com.sanobld.laststats.core.parseJson
import com.sanobld.laststats.core.text
import com.sanobld.laststats.data.local.LongPref
import com.sanobld.laststats.data.local.SettingsStore
import com.sanobld.laststats.data.local.StringPref
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

private class Sess(val bearer: String, val clientToken: String)

private class CanvasCand(val uri: String, val name: String, val artists: List<String>, val album: String)

private class Expired : Exception()

/**
 * Spotify Canvas (short looping videos of tracks), read with the web player's own requests.
 * Needs the person to log in to Spotify once (the sp_dc cookie is kept).
 */
object SpotifyCanvasService {
    const val DEFAULT_HASH = "575138ab27cd5c1b3e54da54d0a7cc8d85485402de26340c2145f0f6bb5e7a9f"
    private const val TIMEOUT_MS = 10_000L

    private val spDcPref = StringPref("ls_spotify_sp_dc")
    private val tokPref = StringPref("ls_spotify_token")
    private val ctPref = StringPref("ls_spotify_client_token")
    private val expPref = LongPref("ls_spotify_token_exp")
    private val tplPref = StringPref("ls_spotify_search_tpl")
    private val hashPref = StringPref("ls_spotify_canvas_hash")
    private val hashAtPref = LongPref("ls_spotify_canvas_hash_at")

    /** Last problem, for the diagnostics screen. */
    var lastError: String? = null
        private set
    var errorCount: Int = 0
        private set

    private fun err(m: String) {
        lastError = m
        errorCount++
    }

    private val settings: SettingsStore get() = AppContainer.instance.settings

    private var failedAt = 0L
    private var lastRefresh = 0L
    private val refreshGate = Mutex()
    private val hashGate = Mutex()

    fun isConnected(): Boolean = settings.get(spDcPref).isNotEmpty()

    /**
     * Saves a login made in the web view. Empty tokens are fine: the first call then gets fresh ones
     * from [spDc] (see [session]).
     */
    fun saveLogin(spDc: String, bearer: String, clientToken: String) {
        val s = settings
        s.remove(tplPref); s.remove(hashPref); s.remove(hashAtPref)
        failedAt = 0; lastRefresh = 0; lastError = null
        s.put(spDcPref, spDc)
        if (bearer.isNotEmpty() && clientToken.isNotEmpty()) {
            saveToken(bearer, clientToken)
        } else {
            s.remove(tokPref); s.remove(ctPref); s.remove(expPref)
        }
    }

    private fun saveToken(bearer: String, ct: String) {
        val s = settings
        s.put(tokPref, bearer)
        s.put(ctPref, ct)
        s.put(expPref, nowMillis() + 50 * 60_000L)
    }

    suspend fun disconnect() {
        val s = settings
        for (p in listOf(spDcPref, tokPref, ctPref, tplPref, hashPref)) s.remove(p)
        s.remove(expPref); s.remove(hashAtPref)
        failedAt = 0; lastRefresh = 0; lastError = null
        SpotifyWebSession.clear()
    }

    private suspend fun session(force: Boolean = false): Sess? {
        if (!SpotifyWebSession.supported) return null
        val s = settings
        val spDc = s.get(spDcPref)
        if (spDc.isEmpty()) return null
        val tok = s.get(tokPref)
        val ct = s.get(ctPref)
        if (!force && tok.isNotEmpty() && ct.isNotEmpty() && nowMillis() < s.get(expPref)) return Sess(tok, ct)
        if (!force && failedAt > 0 && nowMillis() - failedAt < 2 * 60_000L) {
            err("login/token failed recently, waiting")
            return null
        }
        return refreshGate.withLock {
            // Someone else may have refreshed while we waited.
            val t2 = s.get(tokPref)
            val c2 = s.get(ctPref)
            if (!force && t2.isNotEmpty() && c2.isNotEmpty() && nowMillis() < s.get(expPref)) return@withLock Sess(t2, c2)
            lastRefresh = nowMillis()
            val r = SpotifyWebSession.refresh(spDc)
            if (r == null) {
                failedAt = nowMillis()
                err("no token (login expired?)")
                return@withLock null
            }
            if (s.get(spDcPref).isEmpty()) return@withLock null
            failedAt = 0
            saveToken(r.token, r.clientToken)
            if (r.search != null) s.put(tplPref, r.search)
            Sess(r.token, r.clientToken)
        }
    }

    private suspend fun template(): JsonObject? {
        val s = settings
        var raw = s.get(tplPref)
        if (raw.isEmpty()) {
            if (lastRefresh == 0L || nowMillis() - lastRefresh >= 10 * 60_000L) {
                session(force = true)
                raw = s.get(tplPref)
            }
        }
        if (raw.isEmpty()) {
            err("no search template")
            return null
        }
        return parseJson(raw).asObject()
    }

    /** URL of the Canvas video of a track, or null. */
    suspend fun findTrack(artist: String, track: String): String? = withRetry { trackFlow(it, artist, track) }

    /** URL of a Canvas video of a track of the album, or null. */
    suspend fun findAlbum(artist: String, album: String): String? = withRetry { albumFlow(it, artist, album) }

    private suspend fun withRetry(fn: suspend (Sess) -> String?): String? {
        try {
            if (!isConnected()) return null
            var s = session() ?: return null
            return try {
                fn(s)
            } catch (_: Expired) {
                s = session(force = true) ?: return null
                fn(s)
            }
        } catch (_: Expired) {
            return null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            err("$e")
            return null
        }
    }

    private suspend fun trackFlow(s: Sess, artist: String, track: String): String? {
        val core = core(track)
        if (core.isEmpty()) return null
        val lead = artist.split(artistSplit).first()
        var tried = 0
        for (c in search(s, "$lead $core")) {
            if (tried >= 3) break
            if (!similar(track, c.name)) continue
            if (c.artists.none { artistMatch(artist, it) }) continue
            tried++
            canvas(s, c.uri)?.let { return it }
        }
        return null
    }

    private suspend fun albumFlow(s: Sess, artist: String, album: String): String? {
        val core = core(album)
        if (core.isEmpty()) return null
        val lead = artist.split(artistSplit).first()
        var tried = 0
        val seen = HashSet<String>()
        for (c in search(s, "$lead $core")) {
            if (tried >= 4) break
            if (!similar(album, c.album)) continue
            if (c.artists.none { artistMatch(artist, it) }) continue
            if (!seen.add(c.uri)) continue
            tried++
            canvas(s, c.uri)?.let { return it }
        }
        return null
    }

    private fun headers(s: Sess): Map<String, String> = mapOf(
        "Authorization" to s.bearer,
        "client-token" to s.clientToken,
        "Accept" to "application/json",
        "app-platform" to "WebPlayer",
        "Origin" to SpotifyWebConst.SITE,
        "Referer" to "${SpotifyWebConst.SITE}/",
        "User-Agent" to SpotifyWebConst.UA,
    )

    private fun swap(n: JsonElement, orig: String, query: String): JsonElement = when (n) {
        is JsonPrimitive -> if (n.isString && n.content == orig) JsonPrimitive(query) else n
        is JsonObject -> JsonObject(n.mapValues { swap(it.value, orig, query) })
        is JsonArray -> JsonArray(n.map { swap(it, orig, query) })
        else -> n
    }

    private suspend fun search(s: Sess, query: String): List<CanvasCand> {
        val tpl = template() ?: return emptyList()
        val orig = SpotifyWebConst.SEARCH_TERM
        val rawUrl = tpl["url"].text()
        val absolute = if (rawUrl.startsWith("http")) rawUrl else SpotifyWebConst.SITE + (if (rawUrl.startsWith("/")) "" else "/") + rawUrl
        val body = tpl["body"].text()
        val res = if (tpl["method"].text().uppercase() == "POST" && body.isNotEmpty()) {
            val swapped = swap(parseJson(body) ?: return emptyList(), orig, query)
            ApiHttp.postJson(absolute, swapped.toString(), headers(s), timeoutMs = TIMEOUT_MS)
        } else {
            val base = absolute.substringBefore('?')
            val params = LinkedHashMap<String, String>()
            absolute.substringAfter('?', "").split('&').filter { it.isNotEmpty() }.forEach {
                params[ApiHttp.decode(it.substringBefore('='))] = ApiHttp.decode(it.substringAfter('=', ""))
            }
            params["variables"]?.let { v -> parseJson(v)?.let { params["variables"] = swap(it, orig, query).toString() } }
            ApiHttp.get(base + "?" + params.entries.joinToString("&") { ApiHttp.encode(it.key) + "=" + ApiHttp.encode(it.value) }, headers(s), timeoutMs = TIMEOUT_MS)
        }
        if (res.status == 401) throw Expired()
        if (res.status != 200) {
            err("search ${res.status}")
            return emptyList()
        }
        val out = ArrayList<CanvasCand>()
        parseJsonAsync(res.text)?.let { collect(it, out) }
        if (out.isEmpty()) lastError = "search: no tracks in answer"
        return out
    }

    private fun collect(n: JsonElement, out: MutableList<CanvasCand>) {
        when (n) {
            is JsonObject -> {
                val uri = (n["uri"] as? JsonPrimitive)?.takeIf { it.isString }?.content
                val name = (n["name"] as? JsonPrimitive)?.takeIf { it.isString }?.content
                if (uri != null && uri.startsWith("spotify:track:") && name != null) {
                    val names = ArrayList<String>()
                    n["artists"]?.let { names(it, names) }
                    out.add(CanvasCand(uri, name, names, n["albumOfTrack"].asObject()?.get("name").text()))
                }
                for (v in n.values) collect(v, out)
            }
            is JsonArray -> for (v in n) collect(v, out)
            else -> {}
        }
    }

    private fun names(n: JsonElement, out: MutableList<String>) {
        when (n) {
            is JsonObject -> {
                (n["name"] as? JsonPrimitive)?.takeIf { it.isString }?.let { out.add(it.content) }
                for (v in n.values) names(v, out)
            }
            is JsonArray -> for (v in n) names(v, out)
            else -> {}
        }
    }

    private suspend fun canvasRaw(s: Sess, trackUri: String): Pair<Int, String> {
        val hash = settings.get(hashPref).ifEmpty { DEFAULT_HASH }
        val body = buildJsonObject {
            put("operationName", "canvas")
            put("variables", buildJsonObject { put("trackUri", trackUri) })
            put("extensions", buildJsonObject {
                put("persistedQuery", buildJsonObject { put("version", 1); put("sha256Hash", hash) })
            })
        }
        val res = ApiHttp.postJson("https://api-partner.spotify.com/pathfinder/v2/query", body.toString(), headers(s), timeoutMs = TIMEOUT_MS)
        return res.status to res.text
    }

    /** The web player changes the id of its "canvas" query now and then: read the new one from its scripts. */
    private suspend fun refreshHash(): Boolean = hashGate.withLock {
        try {
            if (!isConnected()) return@withLock false
            val s = settings
            val now = nowMillis()
            if (now - s.get(hashAtPref) < 6 * 3_600_000L) return@withLock false
            s.put(hashAtPref, now)
            val hdr = mapOf("User-Agent" to SpotifyWebConst.UA, "Accept" to "*/*")

            suspend fun fetch(u: String): String? = try {
                val r = ApiHttp.get(u, hdr, timeoutMs = TIMEOUT_MS)
                if (r.status == 200) r.text else null
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }

            val home = fetch("${SpotifyWebConst.SITE}/") ?: return@withLock false
            val queue = ArrayDeque<String>()
            Regex("<script[^>]+src=\"([^\"]+\\.js)\"").findAll(home).forEach {
                val src = it.groupValues[1]
                queue.add(if (src.startsWith("http")) src else SpotifyWebConst.SITE + (if (src.startsWith("/")) "" else "/") + src)
            }
            val seen = HashSet<String>()
            val patterns = listOf(
                Regex("\"canvas\"\\s*,\\s*\"query\"\\s*,\\s*\"([0-9a-f]{64})\""),
                Regex("operationName[\"']?\\s*[:=]\\s*[\"']canvas[\"'][\\s\\S]{0,240}?([0-9a-f]{64})"),
            )
            val chunk = Regex("https://open\\.spotifycdn\\.com/cdn/build/web-player/[A-Za-z0-9_.\\-]+\\.js")
            while (queue.isNotEmpty() && seen.size < 16) {
                val u = queue.removeFirst()
                if (!seen.add(u)) continue
                val js = fetch(u) ?: continue
                for (re in patterns) {
                    val m = re.find(js) ?: continue
                    val h = m.groupValues[1]
                    if (h == s.get(hashPref).ifEmpty { DEFAULT_HASH }) return@withLock false
                    s.put(hashPref, h)
                    return@withLock true
                }
                for (m in chunk.findAll(js)) if (queue.size < 24) queue.add(m.value)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
        false
    }

    private suspend fun canvas(s: Sess, trackUri: String, retry: Boolean = true): String? {
        val (code, body) = canvasRaw(s, trackUri)
        if (code == 401) throw Expired()
        if (retry && (body.contains("PersistedQueryNotFound") || code == 400 || code == 404)) {
            if (refreshHash()) return canvas(s, trackUri, retry = false)
        }
        if (code != 200) {
            err("canvas $code")
            return null
        }
        if (body.contains("PersistedQueryNotFound")) {
            err("canvas hash outdated")
            return null
        }
        val v = parseJson(body)?.let { findMp4(it) }
        if (v == null) lastError = "canvas: no mp4 in answer: ${body.take(160)}"
        return v
    }

    private fun findMp4(n: JsonElement): String? = when (n) {
        is JsonObject -> n.values.firstNotNullOfOrNull { findMp4(it) }
        is JsonArray -> n.firstNotNullOfOrNull { findMp4(it) }
        is JsonPrimitive -> n.content.takeIf { n.isString && it.startsWith("http") && it.contains("canvaz.scdn.co") && it.contains(".mp4") }
        else -> null
    }

    private val bracketed = Regex("\\s*[(\\[][^)\\]]*[)\\]]")
    private val dashTail = Regex("\\s+-\\s+.*$")
    private val artistSplit = Regex("\\s*,\\s*|\\s+(&|feat\\.?|ft\\.?|x|and)\\s+", RegexOption.IGNORE_CASE)

    private fun norm(s: String): String = s.lowercase().filter { it.isLetterOrDigit() }

    private fun core(s: String): String = dashTail.replace(bracketed.replace(s, ""), "").trim()

    private fun similar(a: String, b: String): Boolean {
        for ((p, q) in listOf(a to b, core(a) to core(b))) {
            val x = norm(p)
            val y = norm(q)
            if (x.isEmpty() || y.isEmpty()) continue
            if (x == y) return true
            val sh = if (x.length <= y.length) x else y
            val lo = if (x.length <= y.length) y else x
            if (sh.length >= 4 && lo.contains(sh)) return true
        }
        return false
    }

    private fun artistMatch(a: String, b: String): Boolean =
        similar(a, b) || similar(a.split(artistSplit).first(), b) || similar(a, b.split(artistSplit).first())
}
