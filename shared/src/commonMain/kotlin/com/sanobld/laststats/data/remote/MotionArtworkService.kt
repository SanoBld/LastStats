package com.sanobld.laststats.data.remote

import com.sanobld.laststats.core.parseJsonAsync
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.PlatformCaps
import com.sanobld.laststats.core.asArray
import com.sanobld.laststats.core.asObject
import com.sanobld.laststats.core.nowMillis
import com.sanobld.laststats.core.parseJson
import com.sanobld.laststats.core.platformKey
import com.sanobld.laststats.core.text
import com.sanobld.laststats.data.local.BoolPref
import com.sanobld.laststats.data.local.StringPref
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/** Settings of the animated covers, read once per request. */
data class MotionPrefs(
    val order: List<String>,
    /** "auto", "360", "480", "720" or "1080". */
    val quality: String,
    val tracks: Boolean,
    val albums: Boolean,
    val artists: Boolean,
    /** The person is logged in to Spotify. */
    val spotifyOn: Boolean,
    /** Allow YouTube for the dashboard cover (off by default). */
    val ytDash: Boolean,
) {
    val useApple: Boolean get() = order.contains("apple")
    val useSpotify: Boolean get() = order.contains("spotify") && spotifyOn
    val useYoutube: Boolean get() = order.contains("youtube")
    val height: Int get() = quality.toIntOrNull() ?: 0
    val sig: String get() = order.joinToString("-") + quality + (if (spotifyOn) "S" else "") + (if (ytDash) "D" else "")

    companion object {
        val defaultOrder = listOf("apple", "spotify", "youtube")
        private val orderPref = StringPref("ls_motion_order")
        private val sourcePref = StringPref("ls_motion_source", "auto")
        private val qualityPref = StringPref("ls_motion_quality", "auto")
        private val tracksPref = BoolPref("ls_motion_tracks", true)
        private val albumsPref = BoolPref("ls_motion_albums", true)
        private val artistsPref = BoolPref("ls_motion_artists", true)
        private val ytDashPref = BoolPref("ls_motion_yt_dash", false)

        fun load(): MotionPrefs {
            val s = AppContainer.instance.settings
            return MotionPrefs(
                order = readOrder(),
                quality = s.get(qualityPref),
                tracks = s.get(tracksPref),
                albums = s.get(albumsPref),
                artists = s.get(artistsPref),
                spotifyOn = SpotifyCanvasService.isConnected(),
                ytDash = s.get(ytDashPref),
            )
        }

        fun saveOrder(order: List<String>) {
            AppContainer.instance.settings.put(orderPref, order.joinToString(","))
        }

        fun readOrder(): List<String> {
            val s = AppContainer.instance.settings
            val saved = s.get(orderPref)
            if (saved.isNotEmpty()) {
                val l = saved.split(',').filter { defaultOrder.contains(it) }
                if (l.isNotEmpty()) return l
            }
            return when (s.get(sourcePref)) {
                "apple" -> listOf("apple")
                "youtube" -> listOf("youtube")
                "yt_first" -> listOf("youtube", "apple")
                else -> defaultOrder
            }
        }
    }
}

private class Cand(val collectionId: String, val pageUrl: String, val trackId: String?)

/**
 * Finds a short looping video for a track, an album or an artist.
 * Sources, in the person's order: Apple Music (editorial video), Spotify Canvas, YouTube.
 * A YouTube link ends with `#yt=<start seconds>,<length>` and may carry `&fb=<safe link>`.
 */
@OptIn(ExperimentalCoroutinesApi::class)
object MotionArtworkService {
    private const val TIMEOUT_MS = 8_000L
    private const val MAX_ENTRIES = 300
    private const val YT_TTL_MS = 90L * 60_000L

    private const val UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Safari/537.36"
    private const val UA_ANDROID_VR = "com.google.android.apps.youtube.vr.oculus/1.56.21 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"
    private const val UA_ANDROID = "com.google.android.youtube/20.10.38 (Linux; U; Android 11) gzip"
    private const val UA_IOS = "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)"

    /** Animated covers need a video player: Android, iPhone and Mac for now. */
    val supported: Boolean
        get() = PlatformCaps.name == "android" || PlatformCaps.name == "ios" || platformKey().startsWith("macos")

    // Caches live on one thread.
    private val serial = Dispatchers.Default.limitedParallelism(1)
    private val cache = LinkedHashMap<String, String?>()
    private val ytAt = HashMap<String, Long>()
    private var token: String? = null

    /** Apple answers that failed (quota, refused, offline), as opposed to "no video". */
    private var appleErrors = 0

    /** User agent a YouTube link must be played with. */
    fun ytUserAgentFor(url: String): String {
        val c = Regex("[?&]c=([A-Z_]+)").find(url)?.groupValues?.get(1)
        return when (c) {
            "ANDROID_VR" -> UA_ANDROID_VR
            "ANDROID" -> UA_ANDROID
            "IOS" -> UA_IOS
            else -> UA
        }
    }

    suspend fun cachedLinks(): Int = withContext(serial) { cache.values.count { it != null } }

    suspend fun cachedLookups(): Int = withContext(serial) { cache.size }

    suspend fun clearMemory() = withContext(serial) {
        cache.clear(); ytAt.clear(); token = null
    }

    /** Cached answer: null = not cached, Result with null link = "looked and found nothing". */
    private suspend fun fresh(key: String): Pair<Boolean, String?> = withContext(serial) {
        if (!cache.containsKey(key)) return@withContext false to null
        val t = ytAt[key]
        if (t == null || nowMillis() - t < YT_TTL_MS) return@withContext true to cache[key]
        cache.remove(key); ytAt.remove(key)
        false to null
    }

    private suspend fun remember(key: String, video: String?) = withContext(serial) {
        if (cache.size >= MAX_ENTRIES) cache.keys.firstOrNull()?.let { cache.remove(it); ytAt.remove(it) }
        cache[key] = video
        if (video != null && video.contains("#yt=")) ytAt[key] = nowMillis() else ytAt.remove(key)
    }

    /** Video for a track (when [track] is given) or an album. [dashboard]: the cover behind the profile. */
    suspend fun find(artist: String, album: String = "", track: String = "", dashboard: Boolean = false): String? {
        val cfg = MotionPrefs.load()
        if (if (track.isNotEmpty()) !cfg.tracks else !cfg.albums) return null
        val key = "${norm(artist)}|${norm(album)}|${norm(track)}|${cfg.sig}${if (dashboard) "|dash" else ""}"
        val hit = fresh(key)
        if (hit.first) return hit.second
        try {
            suspend fun viaApple(): String? {
                if (!cfg.useApple) return null
                var v: String? = null
                var pages = 0
                for (c in candidates(artist, album, track)) {
                    if (c.trackId != null) v = videoFromApi("songs", c.trackId, listOf("motionDetailSquare", "motionSquareVideo1x1", "motionDetailTall", "motionTallVideo3x4"))
                    if (v == null) v = videoFromApi("albums", c.collectionId, listOf("motionDetailSquare", "motionSquareVideo1x1", "motionDetailTall", "motionTallVideo3x4"))
                    if (v == null && pages < 2) {
                        pages++
                        v = videoFromPage(c.pageUrl)
                    }
                    if (v != null) break
                }
                return v?.let { pickVariant(it, cfg.height) }
            }

            suspend fun viaSpotify(): String? {
                if (!cfg.useSpotify) return null
                if (track.isNotEmpty()) return SpotifyCanvasService.findTrack(artist, track)
                if (album.isNotEmpty()) return SpotifyCanvasService.findAlbum(artist, album)
                return null
            }

            val ytOk = track.isNotEmpty() && (if (dashboard) cfg.ytDash else cfg.useYoutube)
            var video: String? = null
            var source = ""
            val spErrors = SpotifyCanvasService.errorCount
            val apErrors = appleErrors
            for (src in cfg.order) {
                if (video != null) break
                source = src
                when (src) {
                    "apple" -> video = viaApple()
                    "spotify" -> video = viaSpotify()
                    "youtube" -> if (ytOk) video = youtube(artist, track, cfg.height)
                }
            }
            if (video == null && ytOk && !cfg.useYoutube) video = youtube(artist, track, cfg.height)
            // Spotify failed this time: do not remember "nothing", try again later.
            if (video == null && cfg.useSpotify && SpotifyCanvasService.errorCount != spErrors) return null
            // Apple comes first but did not answer: show the other source now, ask Apple again next time.
            val appleSkipped = cfg.useApple && appleErrors != apErrors && source != "apple" &&
                cfg.order.indexOf("apple") < cfg.order.indexOf(source)
            if (appleSkipped || (video == null && appleErrors != apErrors)) return video
            remember(key, video)
            return video
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return null
        }
    }

    /** Video for an artist page (Apple Music only). */
    suspend fun findArtist(artist: String): String? {
        val cfg = MotionPrefs.load()
        if (!cfg.artists || !cfg.useApple) return null
        val key = "artist|${norm(artist)}|${cfg.sig}"
        val hit = fresh(key)
        if (hit.first) return hit.second
        try {
            var video: String? = null
            var pages = 0
            for (r in itunes(artist, "musicArtist", 5)) {
                if (!similar(artist, r["artistName"].text())) continue
                val id = r["artistId"].text()
                val url = r["artistLinkUrl"].text().substringBefore('?')
                if (id.isNotEmpty()) {
                    video = videoFromApi(
                        "artists", id,
                        listOf(
                            "motionArtistSquare1x1", "motionSquareVideo1x1", "motionDetailSquare", "motionArtistFullscreen16x9",
                            "motionDetailTall", "motionTallVideo3x4", "motionArtistWide16x9",
                        ),
                    )
                }
                if (video == null && url.isNotEmpty() && pages < 2) {
                    pages++
                    video = videoFromPage(url)
                }
                if (video != null) break
            }
            if (video != null) video = pickVariant(video, cfg.height)
            remember(key, video)
            return video
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return null
        }
    }

    // ── Matching ─────────────────────────────────────────────────────────────

    private const val FROM = "àáâãäåçèéêëìíîïñòóôõöùúûüýÿ"
    private const val TO = "aaaaaaceeeeiiiinooooouuuuyy"
    private val bracketed = Regex("\\s*[(\\[][^)\\]]*[)\\]]")
    private val dashTail = Regex("\\s+-\\s+.*$")
    private val artistSplit = Regex("\\s*,\\s*|\\s+(&|feat\\.?|ft\\.?|x|and)\\s+", RegexOption.IGNORE_CASE)

    private fun norm(s: String): String {
        val sb = StringBuilder()
        for (c in s.lowercase()) {
            val i = FROM.indexOf(c)
            val d = if (i >= 0) TO[i] else c
            if (d in 'a'..'z' || d in '0'..'9') sb.append(d)
        }
        return sb.toString()
    }

    private fun core(s: String): String = dashTail.replace(bracketed.replace(s, ""), "").trim()

    private fun similar(a: String, b: String): Boolean {
        for ((p, q) in listOf(a to b, core(a) to core(b))) {
            val x = norm(p)
            val y = norm(q)
            if (x.isEmpty() || y.isEmpty()) continue
            if (x == y) return true
            val s = if (x.length <= y.length) x else y
            val l = if (x.length <= y.length) y else x
            if (s.length >= 4 && l.contains(s)) return true
        }
        return false
    }

    private fun artistMatch(a: String, b: String): Boolean =
        similar(a, b) || similar(a.split(artistSplit).first(), b) || similar(a, b.split(artistSplit).first())

    // ── Apple Music ──────────────────────────────────────────────────────────

    private suspend fun itunes(term: String, entity: String, limit: Int): List<JsonObject> = try {
        val res = ApiHttp.get(
            ApiHttp.url("itunes.apple.com", "/search", mapOf("term" to term, "entity" to entity, "media" to "music", "limit" to "$limit")),
            timeoutMs = TIMEOUT_MS,
        )
        if (res.status != 200) { appleErrors++; emptyList() }
        else parseJsonAsync(res.text).asObject()?.get("results").asArray()?.mapNotNull { it.asObject() } ?: emptyList()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        appleErrors++
        emptyList()
    }

    private suspend fun candidates(artist: String, album: String, track: String): List<Cand> {
        val out = ArrayList<Cand>()
        val seen = HashSet<String>()
        fun add(item: JsonObject, song: Boolean) {
            val id = item["collectionId"].text()
            val url = item["collectionViewUrl"].text()
            if (id.isEmpty() || url.isEmpty()) return
            val tid = if (song) item["trackId"].text() else ""
            if (!seen.add("$id|$tid")) return
            out.add(Cand(id, url.substringBefore('?'), tid.ifEmpty { null }))
        }

        val res = coroutineScope {
            val jobs = ArrayList<kotlinx.coroutines.Deferred<List<JsonObject>>>()
            if (track.isNotEmpty()) jobs.add(async { itunes("$artist ${core(track)}", "song", 25) })
            if (album.isNotEmpty()) jobs.add(async { itunes("$artist ${core(album)}", "album", 10) })
            if (track.isNotEmpty()) jobs.add(async { itunes("$artist ${core(track)}", "album", 10) })
            jobs.awaitAll()
        }
        var i = 0
        val songs = if (track.isNotEmpty()) res[i++] else emptyList()
        val matches = songs.filter { artistMatch(artist, it["artistName"].text()) && similar(track, it["trackName"].text()) }
        if (album.isNotEmpty()) {
            for (r in matches) if (similar(album, r["collectionName"].text())) add(r, true)
            for (r in res[i++]) if (artistMatch(artist, r["artistName"].text()) && similar(album, r["collectionName"].text())) add(r, false)
        }
        for (r in matches) add(r, true)
        if (track.isNotEmpty()) {
            for (r in res[i]) if (artistMatch(artist, r["artistName"].text()) && similar(track, r["collectionName"].text())) add(r, false)
        }
        return out.take(8)
    }

    /** Public token of the Apple Music web player, found in its scripts. */
    internal suspend fun getToken(): String? {
        token?.let { return it }
        val home = ApiHttp.get("https://music.apple.com/us/browse", mapOf("User-Agent" to UA), timeoutMs = TIMEOUT_MS)
        if (home.status != 200) return null
        val scripts = Regex("src=\"(/assets/[^\"]+\\.js)\"").findAll(home.text).map { it.groupValues[1] }
            .sortedByDescending { if (it.contains("/index")) 1 else 0 }.toList()
        for (path in scripts.take(6)) {
            try {
                val js = ApiHttp.get("https://music.apple.com$path", mapOf("User-Agent" to UA), timeoutMs = 15_000)
                if (js.status != 200) continue
                // Megabytes of script: searched off the UI thread
                val t = withContext(Dispatchers.Default) { webPlayerToken(js.text) }
                if (t != null) {
                    token = t
                    return t
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
        return null
    }

    /**
     * The script holds several tokens: the web player's one is signed for "AMPWebPlay" and not
     * about to expire. Adapted from Metrolist (AnimatedArtworkService.kt), GPL-3.0.
     */
    @OptIn(ExperimentalEncodingApi::class)
    private fun webPlayerToken(js: String): String? {
        val now = nowMillis() / 1000
        return Regex("eyJ[A-Za-z0-9_-]{20,}\\.[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+").findAll(js).mapNotNull { m ->
            val payload = try {
                val part = m.value.split('.')[1]
                val padded = part.padEnd((part.length + 3) / 4 * 4, '=')
                parseJson(Base64.UrlSafe.decode(padded).decodeToString()).asObject()
            } catch (_: Exception) {
                null
            } ?: return@mapNotNull null
            val expires = payload["exp"].text().toLongOrNull() ?: return@mapNotNull null
            if (payload["iss"].text() == "AMPWebPlay" && expires > now + 300) m.value to expires else null
        }.maxByOrNull { it.second }?.first
    }

    /** [kind]: "songs", "albums" or "artists". Returns the first video found under [keys]. */
    private suspend fun videoFromApi(kind: String, id: String, keys: List<String>): String? {
        try {
            val t = getToken() ?: run { appleErrors++; return null }
            val res = ApiHttp.get(
                ApiHttp.url("amp-api.music.apple.com", "/v1/catalog/us/$kind/$id", mapOf("extend" to "editorialVideo")),
                mapOf("Authorization" to "Bearer $t", "Origin" to "https://music.apple.com", "User-Agent" to UA),
                timeoutMs = TIMEOUT_MS,
            )
            if (res.status == 401) token = null
            if (res.status != 200) {
                if (res.status != 404) appleErrors++
                return null
            }
            val data = parseJsonAsync(res.text).asObject()?.get("data").asArray() ?: return null
            val ev = data.firstOrNull().asObject()?.get("attributes").asObject()?.get("editorialVideo").asObject() ?: return null
            for (k in keys) {
                val v = ev[k].asObject()?.get("video").text()
                if (v.isNotEmpty()) return v
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            appleErrors++
        }
        return null
    }

    private suspend fun videoFromPage(pageUrl: String): String? {
        val res = ApiHttp.get(pageUrl, mapOf("User-Agent" to UA, "Accept-Language" to "en-US,en;q=0.9"), timeoutMs = TIMEOUT_MS)
        if (res.status != 200) { appleErrors++; return null }
        return withContext(Dispatchers.Default) { videoInPage(res.text) }
    }

    private fun videoInPage(html: String): String? {
        val found = ArrayList<Pair<String, String>>()
        Regex("<script[^>]*id=\"serialized-server-data\"[^>]*>(.*?)</script>", RegexOption.DOT_MATCHES_ALL).find(html)?.let { m ->
            parseJson(m.groupValues[1])?.let { walk(it, "", found) }
        }
        if (found.isEmpty()) {
            for (x in Regex("https:[^\"\\\\\\s]+\\.m3u8[^\"\\\\\\s]*").findAll(html)) found.add("" to x.value.replace("\\/", "/"))
        }
        if (found.isEmpty()) return null
        found.firstOrNull { it.first.lowercase().contains("square") }?.let { return it.second }
        found.firstOrNull { it.first == "video" }?.let { return it.second }
        found.firstOrNull { !it.first.lowercase().contains("tall") }?.let { return it.second }
        return found.first().second
    }

    private fun walk(n: JsonElement, key: String, out: MutableList<Pair<String, String>>) {
        when (n) {
            is JsonObject -> n.forEach { (k, v) -> walk(v, k, out) }
            is JsonArray -> n.forEach { walk(it, key, out) }
            is JsonPrimitive -> if (n.isString && n.content.startsWith("http") && n.content.contains(".m3u8")) out.add(key to n.content)
            else -> {}
        }
    }

    /** For an HLS playlist: the variant closest to (and not above) [height], or the smallest one. */
    private suspend fun pickVariant(url: String, height: Int): String {
        if (height == 0 || !url.contains(".m3u8")) return url
        return try {
            val res = ApiHttp.get(url, mapOf("User-Agent" to UA), timeoutMs = TIMEOUT_MS)
            if (res.status != 200) return url
            val lines = res.text.lines()
            var best: String? = null
            var lowest: String? = null
            var bestH = -1
            var lowH = Int.MAX_VALUE
            for (i in 0 until lines.size - 1) {
                if (!lines[i].startsWith("#EXT-X-STREAM-INF")) continue
                val h = Regex("RESOLUTION=\\d+x(\\d+)").find(lines[i])?.groupValues?.get(1)?.toIntOrNull() ?: continue
                val uri = resolve(url, lines[i + 1].trim())
                if (h <= height && h > bestH) { bestH = h; best = uri }
                if (h < lowH) { lowH = h; lowest = uri }
            }
            val pick = best ?: lowest ?: return url
            val chk = ApiHttp.get(pick, mapOf("User-Agent" to UA), timeoutMs = TIMEOUT_MS)
            if (chk.status != 200 || !chk.text.contains("#EXTM3U")) url else pick
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            url
        }
    }

    private fun resolve(base: String, ref: String): String {
        if (ref.startsWith("http")) return ref
        val origin = base.substringBefore("://") + "://" + base.substringAfter("://").substringBefore('/')
        if (ref.startsWith("/")) return origin + ref
        return base.substringBefore('?').substringBeforeLast('/') + "/" + ref
    }

    // ── YouTube (official video of the track) ────────────────────────────────

    private val ytBad = Regex("cover|live|reaction|remix|karaoke|instrumental|lyric|slowed|sped|8d|nightcore|tutorial|mashup|acoustic|audio only")

    private data class YtVideo(val id: String, val title: String, val author: String, val seconds: Int)

    private suspend fun ytSearch(query: String): List<YtVideo> {
        val body = buildJsonObject {
            put("context", buildJsonObject {
                put("client", buildJsonObject { put("clientName", "WEB"); put("clientVersion", "2.20250101.00.00"); put("hl", "en") })
            })
            put("query", query)
            put("params", "EgIQAQ%3D%3D")
        }
        val res = ApiHttp.postJson(
            ApiHttp.url("www.youtube.com", "/youtubei/v1/search", mapOf("prettyPrint" to "false")),
            body.toString(), mapOf("User-Agent" to UA, "Accept-Language" to "en-US"), timeoutMs = TIMEOUT_MS,
        )
        if (res.status != 200) return emptyList()
        val sections = parseJsonAsync(res.text).asObject()?.get("contents").asObject()?.get("twoColumnSearchResultsRenderer").asObject()
            ?.get("primaryContents").asObject()?.get("sectionListRenderer").asObject()?.get("contents").asArray() ?: return emptyList()
        val out = ArrayList<YtVideo>()
        for (sec in sections) {
            val items = sec.asObject()?.get("itemSectionRenderer").asObject()?.get("contents").asArray() ?: continue
            for (it in items) {
                val v = it.asObject()?.get("videoRenderer").asObject() ?: continue
                val len = v["lengthText"].asObject()?.get("simpleText").text()
                if (len.isEmpty()) continue
                val parts = len.split(':').mapNotNull { p -> p.toIntOrNull() }
                val secs = parts.fold(0) { acc, p -> acc * 60 + p }
                out.add(
                    YtVideo(
                        v["videoId"].text(),
                        v["title"].asObject()?.get("runs").asArray()?.firstOrNull().asObject()?.get("text").text(),
                        v["ownerText"].asObject()?.get("runs").asArray()?.firstOrNull().asObject()?.get("text").text(),
                        secs,
                    ),
                )
            }
        }
        return out
    }

    private class YtStreams(val muxed: String?, val adaptive: List<Pair<Int, String>>)

    /** Direct links of a video, asked like the YouTube VR app does (these links need no signature). */
    private suspend fun ytStreams(id: String): YtStreams? {
        val body = buildJsonObject {
            put("videoId", id)
            put("contentCheckOk", true)
            put("racyCheckOk", true)
            put("context", buildJsonObject {
                put("client", buildJsonObject {
                    put("clientName", "ANDROID_VR"); put("clientVersion", "1.56.21"); put("deviceMake", "Oculus")
                    put("deviceModel", "Quest 3"); put("osName", "Android"); put("osVersion", "12L")
                    put("androidSdkVersion", 32); put("hl", "en")
                })
            })
        }
        val res = ApiHttp.postJson(
            ApiHttp.url("www.youtube.com", "/youtubei/v1/player", mapOf("prettyPrint" to "false")),
            body.toString(),
            mapOf("User-Agent" to UA_ANDROID_VR, "X-YouTube-Client-Name" to "28", "X-YouTube-Client-Version" to "1.56.21"),
            timeoutMs = 15_000,
        )
        if (res.status != 200) return null
        val data = parseJsonAsync(res.text).asObject()?.get("streamingData").asObject() ?: return null
        fun withClient(url: String): String = if (url.contains("c=ANDROID_VR")) url else url + (if (url.contains('?')) "&" else "?") + "c=ANDROID_VR"

        val mux = data["formats"].asArray()?.mapNotNull { it.asObject() }
            ?.filter { it["mimeType"].text().startsWith("video/mp4") && it["url"].text().isNotEmpty() }
            ?.maxByOrNull { it["bitrate"].text().toLongOrNull() ?: 0L }
        val adaptive = data["adaptiveFormats"].asArray()?.mapNotNull { it.asObject() }
            ?.filter { it["mimeType"].text().startsWith("video/mp4") && it["mimeType"].text().contains("avc") && it["url"].text().isNotEmpty() }
            ?.map { (it["height"].text().toIntOrNull() ?: 0) to withClient(it["url"].text()) }
            ?.sortedByDescending { it.first } ?: emptyList()
        return YtStreams(mux?.get("url")?.text()?.let { withClient(it) }, adaptive)
    }

    private suspend fun ytReachable(url: String, deep: Boolean = false): Boolean = try {
        val from = if (deep) 1_500_000 else 0
        val res = ApiHttp.get(url, mapOf("User-Agent" to ytUserAgentFor(url), "Range" to "bytes=$from-${from + 1023}"), timeoutMs = TIMEOUT_MS)
        res.status == 200 || res.status == 206
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        false
    }

    private suspend fun youtube(artist: String, track: String, height: Int): String? {
        if (track.isEmpty()) return null
        try {
            val coreTitle = norm(core(track))
            val lead = norm(artist.split(artistSplit).first())
            if (coreTitle.isEmpty() || lead.isEmpty()) return null
            val results = ytSearch("$artist ${core(track)} official video")
            val want = if (height == 0) 720 else height
            var tried = 0
            for (v in results.take(10)) {
                if (tried >= 3) break
                if (v.seconds < 90 || v.seconds > 600) continue
                if (ytBad.containsMatchIn(v.title.lowercase()) && !ytBad.containsMatchIn(track.lowercase())) continue
                if (!norm(v.title).contains(coreTitle)) continue
                if (!norm("${v.title} ${v.author}").contains(lead)) continue
                tried++
                try {
                    val st = ytStreams(v.id) ?: continue
                    var safe: String? = null
                    if (st.muxed != null && ytReachable(st.muxed)) safe = st.muxed
                    var best: String? = null
                    if (want > 360) {
                        var probes = 0
                        for ((h, u) in st.adaptive.filter { it.first <= want }) {
                            if (probes++ >= 2) break
                            if (ytReachable(u, deep = true)) { best = u; break }
                        }
                    }
                    val primary = best ?: safe ?: continue
                    val start = (v.seconds * 0.35).toInt()
                    val fb = if (best != null && safe != null) "&fb=${ApiHttp.encode(safe)}" else ""
                    return "$primary#yt=$start,12$fb"
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
        return null
    }
}
