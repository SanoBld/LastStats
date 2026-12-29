package com.sanobld.laststats.ui.screens.recap

import kotlinx.coroutines.launch
import com.sanobld.laststats.data.local.StorageIo
import com.sanobld.laststats.data.local.RecapAudioCache
import com.sanobld.laststats.AppContainer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.sanobld.laststats.core.PreviewPlayer
import com.sanobld.laststats.core.asItems
import com.sanobld.laststats.core.createPreviewPlayer
import com.sanobld.laststats.core.parseJson
import com.sanobld.laststats.core.path
import com.sanobld.laststats.core.text
import com.sanobld.laststats.data.remote.ApiHttp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonElement

/**
 * Plays the 30 second Deezer preview of the song of the slide that is shown.
 * Use it from the main thread. Call [poll] a few times a second to refresh [progress] and [playing].
 */
internal class YrPreview {
    /** Title of the song that is ready or playing. Empty when there is nothing to play. */
    var title by mutableStateOf("")
        private set
    var playing by mutableStateOf(false)

    /** Cover of the song that plays ("" when unknown), shown in the spinning disc. */
    var cover by mutableStateOf("")
        private set
    var progress by mutableStateOf(0f)
        private set

    /** Loudness and beats of the song that plays (read from its MP3), null while unknown. */
    var pulse by mutableStateOf<PulseTrack?>(null)
        private set
    private val pulseCache = HashMap<String, PulseTrack?>()

    /** Beats of the MP3 [bytes], on the exact tempo of the catalogue when Deezer knows it. */
    private suspend fun analyze(bytes: ByteArray, res: PvRes): PulseTrack? {
        val track = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { analyzeMp3Pulse(bytes) } ?: return null
        val catalog = if (res.id.isNotEmpty()) com.sanobld.laststats.data.remote.TrackTempo.bpm(res.id) else null
        val refined = if (catalog != null) track.withCatalogTempo(catalog) else track
        return kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { refined.withHaptics(bytes) }
    }

    /** Play position in seconds, or -1 when nothing plays. */
    val positionSec: Double
        get() {
            val p = player ?: return -1.0
            if (!started || !playing) return -1.0
            return try {
                p.positionMs / 1000.0
            } catch (_: Exception) {
                -1.0
            }
        }

    private var player: PreviewPlayer? = null
    private val cache = HashMap<String, PvRes?>()

    /** Songs kept on the device (see [RecapAudioCache]): web link -> local file. */
    private val local = HashMap<String, String>()
    private fun src(url: String) = local[url] ?: url

    /**
     * Downloads every song of the story before it starts (link, MP3 and beats), so nothing loads
     * while it is watched. [onStep] is called after each song.
     */
    suspend fun prefetch(reqs: List<PvReq>, onStep: () -> Unit) {
        for (q in reqs) {
            try {
                val res = lookup(q)
                if (res != null) {
                    if (!local.containsKey(res.url)) {
                        download(q, res, 15_000)
                    } else {
                        // Two requests can play the same song: both find it next time
                        RecapAudioCache.save(keyOf(q), res.url, res.title, res.cover, res.id)
                        if (!pulseCache.containsKey(res.url)) pulseCache[res.url] = localBytes(res.url)?.let { analyze(it, res) }
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                // This song will stream instead.
            }
            onStep()
        }
    }

    private fun keyOf(q: PvReq) = "${q.type}|${q.artist}|${q.name}"

    private fun localBytes(url: String): ByteArray? =
        local[url]?.let { StorageIo.readBytes(StorageIo.path(it.removePrefix("file://"))) }

    /** Downloads the song of [res], keeps it on the device and reads its beats. */
    private suspend fun download(q: PvReq, res: PvRes, timeoutMs: Long) {
        val r = ApiHttp.get(res.url, timeoutMs = timeoutMs)
        if (r.status != 200 || r.bytes.size <= 4096) return
        if (!pulseCache.containsKey(res.url)) pulseCache[res.url] = analyze(r.bytes, res)
        // Not kept (disk full): this song will stream instead
        RecapAudioCache.save(keyOf(q), res.url, res.title, res.cover, res.id, r.bytes)?.let { local[res.url] = "file://$it" }
    }
    private var token = 0
    private var userPaused = false
    private var started = false
    private var pendingUrl: String? = null
    private var lastUrl: String? = null
    private var current: PvReq? = null

    /** Stops what plays and clears the title. */
    fun stop() {
        token++
        looping = false
        next?.release()
        next = null
        current = null
        pulse = null
        title = ""
        cover = ""
        progress = 0f
        playing = false
        started = false
        pendingUrl = null
        try {
            player?.pause()
        } catch (_: Exception) {
            // The player was already stopped.
        }
    }

    /** Stops the current song and plays the one of [req] (nothing when [req] is null or has no preview). */
    suspend fun playFor(req: PvReq?) {
        // The next slide plays the same song: let it run instead of restarting it
        if (req != null && req == current && started) return
        if (req == null) {
            stop()
            return
        }
        // Looks the new song up first: when it has no preview, the current song keeps playing
        // (a slide is never silent because one song is missing)
        val before = token
        val res = lookup(req)
        if (before != token) return
        if (res == null) {
            if (!started) {
                current = req
            }
            return
        }
        stop()
        current = req
        val tok = token
        title = res.title
        cover = res.cover
        if (!pulseCache.containsKey(res.url)) {
            // The beat of the song, so the shapes and the vibrations follow the music
            try {
                val saved = localBytes(res.url)
                if (saved != null) pulseCache[res.url] = analyze(saved, res) else download(req, res, 10_000)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                // No beats: the song still plays.
            }
            if (tok != token) return
        }
        pulse = pulseCache[res.url]
        if (userPaused) {
            pendingUrl = res.url
            return
        }
        startUrl(res.url)
    }

    /** Plays the preview at [url], already found by the caller, over and over like the others. */
    suspend fun playUrl(url: String, name: String) {
        stop()
        val tok = token
        title = name
        if (userPaused) pendingUrl = url else startUrl(url)
        // The beat of the song, read while it plays
        if (!pulseCache.containsKey(url)) {
            try {
                val r = ApiHttp.get(url, timeoutMs = 10_000)
                if (r.status == 200 && r.bytes.size > 4096) pulseCache[url] = analyze(r.bytes, PvRes(url, name, "", ""))
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // No beats: the song still plays.
            }
        }
        if (tok == token) pulse = pulseCache[url]
    }

    private var startedAtMs = 0L
    private var looping = false

    private fun nowMs() = kotlinx.datetime.Clock.System.now().toEpochMilliseconds()

    private fun startUrl(url: String) {
        val p = player ?: createPreviewPlayer().also { player = it }
        lastUrl = url
        // Starts silent, then fades in (see poll)
        p.setVolume(0f)
        p.load(src(url))
        startedAtMs = nowMs()
        started = true
        playing = true
    }

    // Paused because the app went to the background (not by the person): played again when it is back
    private var heldByApp = false

    /** The app is hidden (home button, another app, locked screen): the song stops, and goes on when it is shown again. */
    fun appVisible(visible: Boolean) {
        if (!visible) {
            if (userPaused) return
            heldByApp = true
            userPaused = true
            try {
                player?.pause()
                next?.pause()
            } catch (_: Exception) {
                // The player was already stopped.
            }
            playing = false
        } else if (heldByApp) {
            heldByApp = false
            playing = false
            toggle()
        }
    }

    fun toggle() {
        val p = player
        if (playing) {
            userPaused = true
            p?.pause()
            playing = false
            return
        }
        userPaused = false
        val pending = pendingUrl
        val last = lastUrl
        when {
            pending != null -> {
                pendingUrl = null
                startUrl(pending)
            }
            p != null && p.ended && last != null -> startUrl(last)
            p != null -> {
                p.resume()
                playing = true
            }
        }
    }

    // Second player used to blend the end of the song into its start (seamless loop)
    private var next: PreviewPlayer? = null
    private var blendStartMs = 0L
    private val blendMs = 4000L
    private val prepMs = 4000L
    private var nextStarted = false

    fun poll() {
        val p = player ?: return
        if (!started) return
        val d = p.durationMs
        val pos = p.positionMs
        progress = if (d > 0) (pos.toFloat() / d).coerceIn(0f, 1f) else 0f
        playing = !userPaused && !p.ended && !p.failed
        val url = lastUrl
        // The slide stays longer than the 30 s preview: the same song is loaded again a few
        // seconds before the end (paused, so it is ready), starts under the end of the first one,
        // and both are mixed at a constant loudness: a real transition, no cut, no dip.
        if (playing && url != null && d > blendMs * 3 && next == null && d - pos <= blendMs + prepMs) {
            val n = createPreviewPlayer()
            n.setVolume(0f)
            n.load(src(url))
            n.pause()
            next = n
            nextStarted = false
        }
        val n = next
        if (n != null) {
            if (userPaused) {
                n.pause()
                return
            }
            if (!nextStarted && (d - pos <= blendMs || p.ended)) {
                n.resume()
                nextStarted = true
                blendStartMs = nowMs()
            }
            if (!nextStarted) return
            // The mix only moves on once the new copy is really heard
            if (n.positionMs <= 0L) blendStartMs = nowMs()
            val a = if (p.ended) 1f else ((nowMs() - blendStartMs).toFloat() / blendMs).coerceIn(0f, 1f)
            // Equal-power mix: cos / sin keep the sum of both at the same level
            p.setVolume(kotlin.math.cos(a * kotlin.math.PI.toFloat() / 2))
            n.setVolume(kotlin.math.sin(a * kotlin.math.PI.toFloat() / 2))
            if (a >= 1f && n.positionMs > 0L) {
                n.setVolume(1f)
                p.release()
                player = n
                next = null
                looping = true
            }
            return
        }
        if (p.ended && !userPaused && !p.failed && url != null) {
            // Length unknown: restart the song when it ends
            looping = true
            startUrl(url)
            return
        }
        if (!playing) return
        if (!looping) {
            // First start only: the song fades in
            val v = ((nowMs() - startedAtMs) / 1200f).coerceIn(0f, 1f)
            p.setVolume(v * v * (3f - 2f * v))
        } else {
            p.setVolume(1f)
        }
    }

    fun release() {
        token++
        try {
            next?.release()
            next = null
            player?.release()
        } catch (_: Exception) {
            // Nothing more to free.
        }
        player = null
        local.clear()
        AppContainer.instance.appScope.launch { RecapAudioCache.prune() }
    }

    private fun same(a: String, b: String) = a.trim().equals(b.trim(), ignoreCase = true)

    /** Letters and digits only, lower case, accents removed, so spellings compare alike. */
    private fun norm(x: String): String {
        val d = x.lowercase()
            .replace('é', 'e').replace('è', 'e').replace('ê', 'e').replace('ë', 'e')
            .replace('à', 'a').replace('â', 'a').replace('ä', 'a').replace('î', 'i').replace('ï', 'i')
            .replace('ô', 'o').replace('ö', 'o').replace('ù', 'u').replace('û', 'u').replace('ü', 'u')
            .replace('ç', 'c').replace('ñ', 'n')
        return d.filter { it.isLetterOrDigit() }
    }

    /** Same artist, even when one side adds "feat." names or writes the separator differently. */
    private fun sameArtist(found: String, wanted: String): Boolean {
        val a = norm(found)
        val b = norm(wanted)
        if (a.isEmpty() || b.isEmpty()) return false
        return a == b || a.contains(b) || b.contains(a)
    }

    /** Deezer allows about 50 requests per 5 s: requests go one at a time, ~130 ms apart. */
    private val gate = kotlinx.coroutines.sync.Mutex()
    private var lastCallMs = 0L

    /**
     * Asks Deezer. Throws when the answer is not usable (network, quota, server error), so the
     * caller does NOT remember "no preview" for a song that only failed to load this time.
     */
    private suspend fun get(host: String, path: String, query: Map<String, String>): JsonElement? {
        var lastError: Exception? = null
        for (attempt in 0 until 3) {
            try {
                val res = gate.withLock {
                    val wait = 130L - (nowMs() - lastCallMs)
                    if (wait > 0) kotlinx.coroutines.delay(wait)
                    try {
                        ApiHttp.get(ApiHttp.url(host, path, query), timeoutMs = 8_000)
                    } finally {
                        lastCallMs = nowMs()
                    }
                }
                if (res.status == 404) return null
                if (res.status != 200) throw IllegalStateException("Deezer ${res.status}")
                val json = parseJson(res.text)
                // Deezer answers 200 with an "error" object when the quota is used up
                if (json.path("error").path("code").text().isNotEmpty()) throw IllegalStateException("Deezer quota")
                return json
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                kotlinx.coroutines.delay(700L * (attempt + 1))
            }
        }
        throw lastError ?: IllegalStateException("Deezer")
    }

    private fun pick(list: List<JsonElement>, artist: String? = null): PvRes? {
        for (t in list) {
            val preview = t.path("preview").text()
            if (preview.isEmpty()) continue
            val an = t.path("artist", "name").text()
            if (artist.isNullOrEmpty() || sameArtist(an, artist)) {
                return PvRes(preview, "${t.path("title").text()} — $an", t.path("album", "cover_medium").text(), t.path("id").text())
            }
        }
        return null
    }

    private suspend fun lookup(q: PvReq): PvRes? {
        val key = keyOf(q)
        if (cache.containsKey(key)) return cache[key]
        // Kept from an earlier visit: no request at all
        RecapAudioCache.find(key)?.let { saved ->
            local[saved.url] = "file://${RecapAudioCache.pathOf(saved)}"
            return PvRes(saved.url, saved.title, saved.cover, saved.id).also { cache[key] = it }
        }
        var res: PvRes? = null
        // True when Deezer really answered "nothing": only then the result is remembered
        var definitive = true
        try {
            when (q.type) {
                "tracks" -> {
                    res = pick(
                        get("api.deezer.com", "/search", mapOf("q" to "artist:\"${q.artist}\" track:\"${q.name}\"", "limit" to "5"))
                            .path("data").asItems(),
                        q.artist,
                    )
                    if (res == null) {
                        res = pick(
                            get("api.deezer.com", "/search", mapOf("q" to "${q.artist} ${q.name}", "limit" to "10"))
                                .path("data").asItems(),
                            q.artist,
                        )
                    }
                    if (res == null) {
                        // Title only: some tracks are filed under another artist spelling
                        val wanted = norm(q.name)
                        val list = get("api.deezer.com", "/search", mapOf("q" to "track:\"${q.name}\"", "limit" to "15"))
                            .path("data").asItems()
                        res = pick(list.filter { val t = norm(it.path("title").text()); t == wanted || t.startsWith(wanted) }, q.artist)
                    }
                    // Last resort: a top song of the same artist (its real title is shown)
                    if (res == null) res = artistTop(q.artist)
                }
                "artists" -> res = artistTop(q.name)
                else -> {
                    val als = get("api.deezer.com", "/search/album", mapOf("q" to "${q.artist} ${q.name}", "limit" to "5")).path("data").asItems()
                    val a = als.firstOrNull { sameArtist(it.path("artist", "name").text(), q.artist) }
                    if (a != null) {
                        val tracks = get("api.deezer.com", "/album/${a.path("id").text()}/tracks", mapOf("limit" to "10")).path("data").asItems()
                        for (t in tracks) {
                            val u = t.path("preview").text()
                            if (u.isNotEmpty()) {
                                res = PvRes(u, "${t.path("title").text()} — ${q.artist}", a.path("cover_medium").text(), t.path("id").text())
                                break
                            }
                        }
                    }
                    if (res == null) res = artistTop(q.artist)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Network or quota problem: not remembered, so the slide itself asks again later
            definitive = false
        }
        if (res != null || definitive) cache[key] = res
        return res
    }

    /** A top song with a preview of the artist [name] (null when Deezer has none). */
    private suspend fun artistTop(name: String): PvRes? {
        val arts = get("api.deezer.com", "/search/artist", mapOf("q" to name, "limit" to "5")).path("data").asItems()
        val a = arts.firstOrNull { sameArtist(it.path("name").text(), name) } ?: return null
        return pick(get("api.deezer.com", "/artist/${a.path("id").text()}/top", mapOf("limit" to "15")).path("data").asItems())
    }
}
