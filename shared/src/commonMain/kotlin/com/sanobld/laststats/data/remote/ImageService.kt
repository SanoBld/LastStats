package com.sanobld.laststats.data.remote

import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.DataSource
import com.sanobld.laststats.core.appDataDirectory
import com.sanobld.laststats.core.asArray
import com.sanobld.laststats.core.asObject
import com.sanobld.laststats.core.long
import com.sanobld.laststats.core.nowMillis
import com.sanobld.laststats.core.parseJson
import com.sanobld.laststats.core.text
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.StringPref
import com.sanobld.laststats.data.model.LASTFM_PLACEHOLDER_HASH
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okio.FileSystem
import okio.Path.Companion.toPath
import kotlin.math.roundToInt

/**
 * Finds a cover or a photo for an artist, an album or a track.
 * It asks several services one after the other (the order is a setting) and keeps the
 * answer, in memory and on disk, for a week. Last.fm's own picture is used last, and
 * never when it is the blank star.
 */
@OptIn(ExperimentalCoroutinesApi::class)
object ImageService {
    private const val TIMEOUT_MS = 6_000L
    private const val TTL_MS = 7L * 24 * 60 * 60 * 1000
    private const val MEM_CAP = 4000
    private val orderPref = StringPref("ls_img_order")

    val defaultOrder = listOf("apple", "ytmusic", "deezer", "audiodb", "musicbrainz", "wikipedia", "lastfm")
    private val artistDefault = listOf("apple", "deezer", "audiodb", "ytmusic", "musicbrainz", "wikipedia", "lastfm")

    private val displayNames = mapOf(
        "lastfm" to "Last.fm", "ytmusic" to "YouTube Music", "itunes" to "Apple Music",
        "deezer" to "Deezer", "audiodb" to "TheAudioDB", "musicbrainz" to "MusicBrainz", "wikipedia" to "Wikipedia",
    )

    // Memory state lives on this one-thread dispatcher.
    private val serial = Dispatchers.Default.limitedParallelism(1)
    private val scope = CoroutineScope(SupervisorJob() + serial)
    private val mem = LinkedHashMap<String, String>()
    private val sourceOf = HashMap<String, String>()
    private val stamp = HashMap<String, Long>()
    private var loaded = false
    private var saveScheduled = false

    private val fs = FileSystem.SYSTEM
    private val file by lazy { (appDataDirectory() + "/imgcache.json").toPath() }

    private fun touch(key: String) {
        mem.remove(key)?.let { mem[key] = it }
        while (mem.size > MEM_CAP) {
            val oldest = mem.keys.first()
            mem.remove(oldest)
            sourceOf.remove(oldest)
            stamp.remove(oldest)
        }
    }

    /** Loads the saved answers. Safe to call many times. */
    suspend fun init() = withContext(serial) { ensureLoaded() }

    private fun ensureLoaded() {
        if (loaded) return
        loaded = true
        try {
            if (!fs.exists(file)) return
            val root = parseJson(fs.read(file) { readUtf8() }).asObject() ?: return
            val now = nowMillis()
            for ((k, v) in root) {
                val e = v.asObject() ?: continue
                val url = e["url"].text()
                val src = e["source"].text()
                val ts = e["ts"].long()
                if (url.isEmpty() || src.isEmpty() || now - ts > TTL_MS) continue
                mem[k] = url
                sourceOf[k] = src
                stamp[k] = ts
            }
        } catch (_: Exception) {
        }
    }

    private fun scheduleSave() {
        if (saveScheduled) return
        saveScheduled = true
        scope.launch {
            delay(4_000)
            saveScheduled = false
            saveNow()
        }
    }

    private fun saveNow() {
        try {
            val root = buildJsonObject {
                for ((k, url) in mem) {
                    val src = sourceOf[k] ?: continue
                    put(k, buildJsonObject { put("url", url); put("ts", stamp[k] ?: 0L); put("source", src) })
                }
            }
            fs.createDirectories(file.parent!!)
            fs.write(file) { writeUtf8(root.toString()) }
        } catch (_: Exception) {
        }
    }

    private suspend fun cached(key: String): String? = withContext(serial) {
        ensureLoaded()
        mem[key]?.also { touch(key) }
    }

    private suspend fun persist(key: String, url: String, source: String = ""): String {
        withContext(serial) {
            mem[key] = url
            if (source.isNotEmpty()) sourceOf[key] = source
            stamp[key] = nowMillis()
            touch(key)
            if (url.isNotEmpty()) scheduleSave()
        }
        return url
    }

    /** Name of the service that gave the picture, translated for the "image from" label. */
    suspend fun sourceLabel(type: String, artist: String, album: String = "", track: String = ""): String {
        val raw = withContext(serial) { sourceOf[keyFor(type, artist, album, track)] } ?: return ""
        return if (displayNames.containsKey(raw)) tx("img_src_$raw") else ""
    }

    suspend fun sourceName(type: String, artist: String, album: String = "", track: String = ""): String =
        displayNames[withContext(serial) { sourceOf[keyFor(type, artist, album, track)] }] ?: ""

    private fun keyFor(type: String, artist: String, album: String, track: String) = when (type) {
        "artist" -> "artist|$artist"
        "album" -> "album|$artist|$album"
        "track" -> "track|$artist|$track"
        else -> ""
    }

    private fun order(artist: Boolean): List<String> {
        val raw = AppContainer.instanceOrNull?.settings?.get(orderPref) ?: ""
        if (raw.isNotEmpty()) {
            val l = raw.split(',').filter { defaultOrder.contains(it) }
            if (l.isNotEmpty()) return l
        }
        return if (artist) artistDefault else defaultOrder
    }

    /** Saves the order of the services (Settings > API). */
    fun setOrder(ids: List<String>) {
        AppContainer.instanceOrNull?.settings?.put(orderPref, ids.joinToString(","))
    }

    private suspend fun run(key: String, artist: Boolean, lastfmUrl: String?, fetch: suspend (String) -> String): String {
        for (id in order(artist)) {
            if (id == "lastfm") {
                if (!DataSource.lb && ok(lastfmUrl)) return persist(key, lastfmUrl!!, "lastfm")
                continue
            }
            var url = ""
            try {
                url = fetch(id)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
            if (url.isNotEmpty()) return persist(key, url, if (id == "apple") "itunes" else id)
        }
        return persist(key, "")
    }

    suspend fun resolveArtist(artist: String, lastfmUrl: String? = null): String {
        val key = "artist|$artist"
        cached(key)?.let { return it }
        return run(key, true, lastfmUrl) { id ->
            when (id) {
                "apple" -> itunes(artist, "musicArtist", "artistTerm", artist)
                "ytmusic" -> ytMusic(artist, "artist", expectArtist = artist)
                "deezer" -> deezerArtist(artist)
                "audiodb" -> audioDbArtist(artist)
                "musicbrainz" -> mbArtistImage(artist)
                "wikipedia" -> wikipediaImage(artist, artist, isArtist = true)
                else -> ""
            }
        }
    }

    suspend fun resolveAlbum(album: String, artist: String, lastfmUrl: String? = null): String {
        val key = "album|$artist|$album"
        cached(key)?.let { return it }
        return run(key, false, lastfmUrl) { id ->
            when (id) {
                "apple" -> itunes("$artist $album", "album", null, artist, album)
                "ytmusic" -> ytMusic("$artist $album", "album", expectArtist = artist, expectTitle = album)
                "deezer" -> deezerAlbum(album, artist)
                "audiodb" -> audioDbAlbum(album, artist)
                "musicbrainz" -> mbAlbum(album, artist)
                "wikipedia" -> wikipediaImage("$artist $album album", album)
                else -> ""
            }
        }
    }

    suspend fun resolveTrack(track: String, artist: String, lastfmUrl: String? = null, album: String = ""): String {
        val key = "track|$artist|$track"
        cached(key)?.let { return it }
        return run(key, false, lastfmUrl) { id ->
            when (id) {
                "apple" -> itunes("$artist $track", "song", null, artist, track)
                "ytmusic" -> ytMusic("$artist $track", "song", expectArtist = artist, expectTitle = track)
                "deezer" -> deezerTrack(track, artist)
                "audiodb" -> audioDbTrack(track, artist)
                "musicbrainz" -> if (album.isEmpty()) "" else mbAlbum(album, artist)
                "wikipedia" -> wikipediaImage("$artist $track song", track)
                else -> ""
            }
        }
    }

    suspend fun urlCacheSize(): Int = withContext(serial) { mem.size }

    suspend fun clearUrlCache() = withContext(serial) { mem.clear() }

    suspend fun clearAll() = withContext(serial) {
        mem.clear(); sourceOf.clear(); stamp.clear()
        try {
            if (fs.exists(file)) fs.delete(file)
        } catch (_: Exception) {
        }
    }

    /** Removes answers older than a week. Returns how many were removed. */
    suspend fun pruneExpired(): Int = withContext(serial) {
        ensureLoaded()
        val now = nowMillis()
        val old = stamp.filter { now - it.value > TTL_MS }.keys.toList()
        for (k in old) { mem.remove(k); sourceOf.remove(k); stamp.remove(k) }
        if (old.isNotEmpty()) scheduleSave()
        old.size
    }

    // ── Matching helpers ─────────────────────────────────────────────────────

    private fun ok(url: String?): Boolean = !url.isNullOrEmpty() && !url.contains(LASTFM_PLACEHOLDER_HASH)

    private const val ACCENTS = "àâäáãåèêëéìîïíòôöóõùûüúñçÀÂÄÁÃÅÈÊËÉÌÎÏÍÒÔÖÓÕÙÛÜÚÑÇ"
    private const val PLAIN = "aaaaaaeeeeiiiiooooouuuuncAAAAAAEEEEIIIIOOOOOUUUUNC"
    private val leadingArticle = Regex("^(the|a|le|la|les)\\s+")
    private val qualifier = Regex("\\s*[(\\[].*?[)\\]]")
    private val titleTail = Regex("\\s+[-–—]\\s+(single|ep|deluxe|remaster\\w*|live|mono|stereo|version|edition|bonus|expanded|anniversary|\\d{4}).*$", RegexOption.IGNORE_CASE)
    private val featTail = Regex("\\s+(feat\\.?|ft\\.?|featuring)\\s.*$", RegexOption.IGNORE_CASE)
    private val creditSplit = Regex("\\s*(?:,|&|;|/|\\bfeat\\.?|\\bft\\.?|\\bfeaturing\\b|\\bwith\\b|\\bx\\b|\\band\\b)\\s*", RegexOption.IGNORE_CASE)

    private fun normalize(s: String): String {
        var n = s.lowercase().trim()
        val sb = StringBuilder()
        for (c in n) {
            val i = ACCENTS.indexOf(c)
            sb.append(if (i >= 0) PLAIN[i] else c)
        }
        n = leadingArticle.replaceFirst(sb.toString(), "")
        return n.filter { it.isLetterOrDigit() }
    }

    private fun titleKey(s: String): String {
        var t = qualifier.replace(s, "")
        t = titleTail.replace(t, "")
        t = featTail.replace(t, "")
        val k = normalize(t)
        return k.ifEmpty { normalize(s) }
    }

    internal fun sameTitle(expected: String, candidate: String): Boolean {
        val a = titleKey(expected)
        return a.isNotEmpty() && a == titleKey(candidate)
    }

    private fun words(s: String): Set<String> =
        Regex("[(\\[].*?[)\\]]").replace(s, " ").split(Regex("[^\\p{L}\\p{N}]+")).map { normalize(it) }.filter { it.isNotEmpty() }.toSet()

    private fun sharesAllWords(a: String, b: String): Boolean {
        val x = words(a)
        val y = words(b)
        if (x.isEmpty() || y.isEmpty()) return false
        val small = if (x.size <= y.size) x else y
        val big = if (small === x) y else x
        return small.joinToString("").length >= 3 && small.all { big.contains(it) }
    }

    private fun artistKey(s: String): String =
        normalize(qualifier.replace(s, "").replace("&", " and ").replace("+", " and "))

    internal fun sameArtist(expected: String, candidate: String): Boolean {
        val a = artistKey(expected)
        return a.isNotEmpty() && a == artistKey(candidate)
    }

    internal fun creditMatch(expected: String, candidate: String): Boolean {
        if (sameArtist(expected, candidate)) return true
        if (sharesAllWords(expected, candidate)) return true
        return candidate.split(creditSplit).any { it.trim().isNotEmpty() && (sameArtist(expected, it) || sharesAllWords(expected, it)) }
    }

    private fun JsonElement?.at(i: Int): JsonElement? = (this as? kotlinx.serialization.json.JsonArray)?.getOrNull(i)

    private suspend fun getJson(host: String, path: String, q: Map<String, String>): JsonElement? {
        val res = ApiHttp.get(ApiHttp.url(host, path, q), timeoutMs = TIMEOUT_MS)
        if (res.status != 200) return null
        return parseJson(res.text)
    }

    private suspend inline fun safe(block: () -> String): String = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        ""
    }

    // ── YouTube Music ────────────────────────────────────────────────────────

    private const val YTM_KEY = "AIzaSyAO_FJ2SlqU8Q4STEHLGCilw_Y9_11qcW8"
    private val ytmFilters = mapOf(
        "artist" to "EgWKAQIgAWoKEAMQBBAJEAoQBQ%3D%3D",
        "album" to "EgWKAQIYAWoKEAMQBBAJEAoQBQ%3D%3D",
        "song" to "EgWKAQIIAWoKEAMQBBAJEAoQBQ%3D%3D",
    )

    private suspend fun ytMusic(term: String, type: String, expectArtist: String? = null, expectTitle: String? = null): String = safe {
        val body = buildJsonObject {
            put("context", buildJsonObject {
                put("client", buildJsonObject {
                    put("clientName", "WEB_REMIX"); put("clientVersion", "1.20240101.01.00"); put("hl", "en"); put("gl", "US")
                })
            })
            put("query", term)
            put("params", ytmFilters[type] ?: "")
        }
        val res = ApiHttp.postJson(
            ApiHttp.url("music.youtube.com", "/youtubei/v1/search", mapOf("key" to YTM_KEY)),
            body.toString(),
            headers = mapOf(
                "Origin" to "https://music.youtube.com",
                "Referer" to "https://music.youtube.com/",
                "X-YouTube-Client-Name" to "67",
                "X-YouTube-Client-Version" to "1.20240101.01.00",
                "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36",
            ),
            timeoutMs = TIMEOUT_MS,
        )
        if (res.status != 200) return@safe ""
        val data = parseJson(res.text)
        val sections = data.asObject()?.get("contents").asObject()?.get("tabbedSearchResultsRenderer").asObject()
            ?.get("tabs").at(0).asObject()?.get("tabRenderer").asObject()?.get("content").asObject()
            ?.get("sectionListRenderer").asObject()?.get("contents").asArray() ?: return@safe ""

        for (section in sections) {
            val s = section.asObject() ?: continue
            val card = s["musicCardShelfRenderer"].asObject()
            if (card != null) {
                val title = card["title"].asObject()?.get("runs").at(0).asObject()?.get("text").text()
                val cardRuns = card["subtitle"].asObject()?.get("runs").asArray() ?: emptyList()
                val match = expectArtist == null || (if (type == "artist") sameArtist(expectArtist, title)
                else cardRuns.any { creditMatch(expectArtist, it.asObject()?.get("text").text()) })
                if (match && (expectTitle == null || sameTitle(expectTitle, title))) {
                    val url = bestThumbnail(card["thumbnail"])
                    if (url.isNotEmpty()) return@safe url
                }
            }
            val items = s["musicShelfRenderer"].asObject()?.get("contents").asArray()
            if (items.isNullOrEmpty()) continue
            for (entry in items.take(5)) {
                val item = entry.asObject()?.get("musicResponsiveListItemRenderer").asObject() ?: continue
                val flex = item["flexColumns"].asArray()
                val title = flex.at(0).asObject()?.get("musicResponsiveListItemFlexColumnRenderer").asObject()
                    ?.get("text").asObject()?.get("runs").at(0).asObject()?.get("text").text()
                val subRuns = if (flex != null && flex.size > 1) {
                    flex[1].asObject()?.get("musicResponsiveListItemFlexColumnRenderer").asObject()
                        ?.get("text").asObject()?.get("runs").asArray() ?: emptyList()
                } else emptyList()
                if (expectArtist != null) {
                    val okArtist = if (type == "artist") sameArtist(expectArtist, title)
                    else subRuns.any { creditMatch(expectArtist, it.asObject()?.get("text").text()) }
                    if (!okArtist) continue
                }
                if (expectTitle != null && !sameTitle(expectTitle, title)) continue
                val url = bestThumbnail(item["thumbnail"])
                if (url.isNotEmpty()) return@safe url
            }
        }
        ""
    }

    private fun bestThumbnail(renderer: JsonElement?): String {
        val r = renderer.asObject() ?: return ""
        val thumbs = r["musicThumbnailRenderer"].asObject()?.get("thumbnail").asObject()?.get("thumbnails").asArray()
            ?: r["musicAnimatedThumbnailRenderer"].asObject()?.get("backupRenderer").asObject()?.get("thumbnail").asObject()?.get("thumbnails").asArray()
            ?: r["croppedSquareThumbnailRenderer"].asObject()?.get("thumbnail").asObject()?.get("thumbnails").asArray()
        val raw = thumbs?.lastOrNull().asObject()?.get("url").text()
        return if (raw.isEmpty()) "" else upsizeYt(raw)
    }

    private val ytSize = Regex("=w(\\d+)-h(\\d+)")
    private val ytSizeTail = Regex("=w\\d+-h\\d+.*$")

    private fun upsizeYt(url: String): String {
        val m = ytSize.find(url) ?: return url
        val w = m.groupValues[1].toIntOrNull() ?: 0
        val h = m.groupValues[2].toIntOrNull() ?: 0
        if (w <= 0 || h <= 0) return url
        val scale = 1200.0 / maxOf(w, h)
        return ytSizeTail.replaceFirst(url, "=w${(w * scale).roundToInt()}-h${(h * scale).roundToInt()}")
    }

    // ── Apple Music (iTunes search) ──────────────────────────────────────────

    private suspend fun itunes(term: String, entity: String, attribute: String? = null, expectArtist: String? = null, expectTitle: String? = null): String = safe {
        val q = mutableMapOf("term" to term, "entity" to entity, "limit" to "8", "media" to "music")
        if (attribute != null) q["attribute"] = attribute
        val results = getJson("itunes.apple.com", "/search", q).asObject()?.get("results").asArray() ?: return@safe ""
        for (e in results) {
            val r = e.asObject() ?: continue
            if (expectArtist != null) {
                val nm = r["artistName"].text()
                if (!(if (entity == "musicArtist") sameArtist(expectArtist, nm) else creditMatch(expectArtist, nm))) continue
            }
            if (expectTitle != null) {
                val field = if (entity == "song") "trackName" else "collectionName"
                if (!sameTitle(expectTitle, r[field].text())) continue
            }
            val raw = r["artworkUrl100"].text()
            if (raw.isEmpty()) continue
            return@safe raw.replace("100x100bb", "3000x3000bb").replace("100x100", "3000x3000")
        }
        ""
    }

    // ── Deezer ───────────────────────────────────────────────────────────────

    private suspend fun deezerList(path: String, q: String): List<JsonObject> =
        getJson("api.deezer.com", path, mapOf("q" to q, "limit" to "10")).asObject()?.get("data").asArray()?.mapNotNull { it.asObject() } ?: emptyList()

    private suspend fun deezerArtist(artist: String): String = safe {
        var best: JsonObject? = null
        for (it in deezerList("/search/artist", artist)) {
            if (!sameArtist(artist, it["name"].text())) continue
            val pic = it["picture_xl"].text().ifEmpty { it["picture_big"].text() }
            if (pic.isEmpty() || pic.contains("/images/artist//")) continue
            if (best == null || it["nb_fan"].long() > best["nb_fan"].long()) best = it
        }
        val b = best ?: return@safe ""
        b["picture_xl"].text().ifEmpty { b["picture_big"].text() }
    }

    private suspend fun deezerAlbum(album: String, artist: String): String = safe {
        for (it in deezerList("/search/album", "$artist $album")) {
            if (!sameTitle(album, it["title"].text())) continue
            if (!creditMatch(artist, it["artist"].asObject()?.get("name").text())) continue
            val cover = it["cover_xl"].text().ifEmpty { it["cover_big"].text() }
            if (cover.isNotEmpty() && !cover.contains("/images/cover//")) return@safe cover
        }
        ""
    }

    private suspend fun deezerTrack(track: String, artist: String): String = safe {
        for (it in deezerList("/search/track", "$artist $track")) {
            if (!sameTitle(track, it["title"].text())) continue
            if (!creditMatch(artist, it["artist"].asObject()?.get("name").text())) continue
            val a = it["album"].asObject()
            val cover = (a?.get("cover_xl").text()).ifEmpty { a?.get("cover_big").text() }
            if (cover.isNotEmpty() && !cover.contains("/images/cover//")) return@safe cover
        }
        ""
    }

    // ── TheAudioDB (shared public test key "123") ────────────────────────────

    private suspend fun audioDbList(file: String, field: String, q: Map<String, String>): List<JsonObject> =
        getJson("www.theaudiodb.com", "/api/v1/json/123/$file", q).asObject()?.get(field).asArray()?.mapNotNull { it.asObject() } ?: emptyList()

    private suspend fun audioDbAlbum(album: String, artist: String): String = safe {
        for (it in audioDbList("searchalbum.php", "album", mapOf("s" to artist, "a" to album))) {
            if (!sameTitle(album, it["strAlbum"].text()) || !creditMatch(artist, it["strArtist"].text())) continue
            val img = it["strAlbumThumb"].text()
            if (img.isNotEmpty()) return@safe img
        }
        ""
    }

    private suspend fun audioDbTrack(track: String, artist: String): String = safe {
        for (it in audioDbList("searchtrack.php", "track", mapOf("s" to artist, "t" to track))) {
            if (!sameTitle(track, it["strTrack"].text()) || !creditMatch(artist, it["strArtist"].text())) continue
            val img = it["strTrackThumb"].text()
            if (img.isNotEmpty()) return@safe img
        }
        ""
    }

    private suspend fun audioDbArtist(artist: String): String = safe {
        for (it in audioDbList("search.php", "artists", mapOf("s" to artist))) {
            if (!sameArtist(artist, it["strArtist"].text())) continue
            val img = it["strArtistThumb"].text().ifEmpty { it["strArtistFanart"].text() }
            if (img.isNotEmpty()) return@safe img
        }
        ""
    }

    // ── MusicBrainz, Wikipedia ───────────────────────────────────────────────

    private suspend fun mbArtistImage(artist: String): String = safe {
        val found = getJson("musicbrainz.org", "/ws/2/artist/", mapOf("query" to "artist:\"$artist\"", "limit" to "5", "fmt" to "json"))
            .asObject()?.get("artists").asArray()?.mapNotNull { it.asObject() } ?: return@safe ""
        val cand = found.firstOrNull { sameArtist(artist, it["name"].text()) } ?: return@safe ""
        val mbid = cand["id"].text()
        if (mbid.isEmpty()) return@safe ""
        val rels = getJson("musicbrainz.org", "/ws/2/artist/$mbid", mapOf("inc" to "url-rels", "fmt" to "json"))
            .asObject()?.get("relations").asArray()?.mapNotNull { it.asObject() } ?: return@safe ""
        val pageUrl = rels.firstOrNull { it["type"].text() == "image" }?.get("url").asObject()?.get("resource").text()
        if (pageUrl.isEmpty()) return@safe ""
        val title = percentDecode(pageUrl.substringAfterLast("/wiki/"))
        val pages = getJson(
            "commons.wikimedia.org", "/w/api.php",
            mapOf("action" to "query", "titles" to title, "prop" to "imageinfo", "iiprop" to "url", "format" to "json", "origin" to "*"),
        ).asObject()?.get("query").asObject()?.get("pages").asObject() ?: return@safe ""
        for (p in pages.values) {
            val info = p.asObject()?.get("imageinfo").asArray()
            if (!info.isNullOrEmpty()) return@safe info.first().asObject()?.get("url").text()
        }
        ""
    }

    private fun percentDecode(s: String): String {
        val bytes = ArrayList<Byte>()
        var i = 0
        while (i < s.length) {
            if (s[i] == '%' && i + 2 < s.length + 0 && s.length - i >= 3) {
                val v = s.substring(i + 1, i + 3).toIntOrNull(16)
                if (v != null) { bytes.add(v.toByte()); i += 3; continue }
            }
            bytes.addAll(s[i].toString().encodeToByteArray().toList())
            i++
        }
        return bytes.toByteArray().decodeToString()
    }

    private val musicHints = listOf(
        "singer", "musician", "band", "rapper", "songwriter", "composer", "dj", "record producer", "music group", "vocalist",
        "guitarist", "drummer", "rock band", "pop group", "album", "song by", "music duo", "hip hop group", "girl group",
        "boy band", "instrumentalist", "orchestra",
    )

    private suspend fun wikipediaImage(query: String, expectName: String, isArtist: Boolean = false): String = safe {
        val pages = getJson(
            "en.wikipedia.org", "/w/api.php",
            mapOf(
                "action" to "query", "generator" to "search", "gsrsearch" to query, "gsrlimit" to "5",
                "prop" to "pageimages|pageterms", "piprop" to "thumbnail", "pithumbsize" to "600",
                "wbptterms" to "description", "format" to "json", "origin" to "*",
            ),
        ).asObject()?.get("query").asObject()?.get("pages").asObject() ?: return@safe ""
        val ordered = pages.values.mapNotNull { it.asObject() }.sortedBy { it["index"].text().toIntOrNull() ?: 99 }
        for (p in ordered) {
            val thumb = p["thumbnail"].asObject()?.get("source").text()
            if (thumb.isEmpty()) continue
            val title = p["title"].text()
            if (!(if (isArtist) sameArtist(expectName, title) else sameTitle(expectName, title))) continue
            val desc = p["terms"].asObject()?.get("description").asArray()?.firstOrNull().text().lowercase()
            if (desc.isNotEmpty() && musicHints.none { desc.contains(it) }) continue
            return@safe thumb
        }
        ""
    }

    private suspend fun mbAlbum(album: String, artist: String): String = safe {
        val releases = getJson(
            "musicbrainz.org", "/ws/2/release/",
            mapOf("query" to "release:\"$album\" AND artist:\"$artist\"", "limit" to "6", "fmt" to "json"),
        ).asObject()?.get("releases").asArray()?.mapNotNull { it.asObject() } ?: return@safe ""
        for (c in releases) {
            if (!sameTitle(album, c["title"].text())) continue
            val credits = c["artist-credit"].asArray()?.mapNotNull { it.asObject() } ?: emptyList()
            val okArtist = credits.any {
                creditMatch(artist, it["name"].text()) || creditMatch(artist, it["artist"].asObject()?.get("name").text())
            }
            if (!okArtist) continue
            val mbid = c["id"].text()
            if (mbid.isEmpty()) continue
            val res = ApiHttp.get("https://coverartarchive.org/release/$mbid/front", timeoutMs = TIMEOUT_MS)
            if (res.status == 200 || res.status == 307) return@safe "https://coverartarchive.org/release/$mbid/front-500"
        }
        ""
    }
}
