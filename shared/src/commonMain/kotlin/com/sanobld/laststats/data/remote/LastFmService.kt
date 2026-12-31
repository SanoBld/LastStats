package com.sanobld.laststats.data.remote

import com.sanobld.laststats.data.local.DataCache
import com.sanobld.laststats.core.DataSource
import com.sanobld.laststats.core.Service
import com.sanobld.laststats.core.LocaleManager
import com.sanobld.laststats.core.asItems
import com.sanobld.laststats.core.asObject
import com.sanobld.laststats.core.int
import com.sanobld.laststats.core.path
import com.sanobld.laststats.core.text
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.model.Album
import com.sanobld.laststats.data.model.Artist
import com.sanobld.laststats.data.model.Friend
import com.sanobld.laststats.data.model.Period
import com.sanobld.laststats.data.model.Tag
import com.sanobld.laststats.data.model.Track
import com.sanobld.laststats.data.model.UserProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.datetime.Clock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.todayIn
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import okio.ByteString.Companion.encodeUtf8

/** One page of the listening history. */
data class RecentTracksPage(
    val tracks: List<Track>,
    val page: Int,
    val perPage: Int,
    val totalPages: Int,
    val total: Long,
    val user: String,
)

/** Rank (1 based, -1 when not found) and plays of one item in a top list. */
data class ItemStats(val rank: Int, val plays: Int)

/** Why a tag change cannot be sent to Last.fm. */
enum class TagError { NoSession, NoSecret, Unsupported }

/** Thrown before any request when the account cannot write tags (no session key, no secret...). */
class TagException(val reason: TagError) : Exception("Tag change not possible: $reason")

/** The key was refused (error 10 or 26, or HTTP 403): the fallback key can be tried. */
private class KeyRejected(message: String) : Exception(message)

/**
 * Last.fm API client. Every call goes through [ApiHttp], so it is counted and limited.
 * In ListenBrainz mode the calls are answered by [LbRouting] instead.
 * Top lists are returned as Last.fm gives them: the merge of remasters and
 * collaborations is applied by the library repository.
 */
class LastFmService(
    val apiKey: String,
    val username: String,
    val secret: String = "",
    val sessionKey: String = "",
    /**
     * Which service answers, whatever the app's main one is: "" = the main one, else the id of a
     * [Service]. Used for the other accounts (friends, profiles).
     */
    val route: String = "",
) {
    companion object {
        private const val HOST = "ws.audioscrobbler.com"
        private const val PATH = "/2.0/"
        private const val TIMEOUT_MS = 15_000L
        private val keyErrors = setOf(10, 26)

        /** Key used when the person's own key is refused (set from the settings). */
        var fallbackKey: String = ""

        /** Public Last.fm calls also used in ListenBrainz mode (nothing about the person). */
        private val lbPublicFromLfm = setOf(
            "artist.getInfo", "album.getInfo", "track.getInfo",
            "artist.getTopTags", "artist.getSimilar", "artist.getTopTracks", "artist.getTopAlbums",
            "track.getSimilar", "track.getTopTags", "album.getTopTags",
            // Global charts: the Last.fm weekly chart and the chart of a country. ListenBrainz has no country
            // chart (the country row showed the world chart) and its weekly stats are led by a few heavy listeners.
            "chart.getTopTracks", "chart.getTopArtists", "geo.getTopTracks", "geo.getTopArtists",
        )

        /** "builtin1", "builtin2"... for the shipped keys, "user" for the person's own. */
        fun keyLabel(key: String): String {
            val i = InternalKeys.pool.indexOf(key)
            return if (i < 0) "user" else "builtin${i + 1}"
        }
    }

    private suspend fun call(params: Map<String, String>): JsonElement {
        val forced = Service.of(route)
        if (forced != null && forced != Service.LFM) return LbRouting.call(forced, params, username)
        if (route != "lfm" && DataSource.lb && !LfmInLb.active()) {
            // ListenBrainz mode: public facts about artists, albums and songs (listeners, plays,
            // bio, tags, similar...) still come from Last.fm with a built-in key, so both modes
            // show the same data. ListenBrainz answers when Last.fm cannot.
            val m = params["method"].orEmpty()
            val key = InternalKeys.pool.firstOrNull { it.isNotEmpty() }
            if (m in lbPublicFromLfm && key != null && InternalKeys.enabled) {
                try {
                    val lfm = LastFmService(apiKey = key, username = "")
                    return LfmInLb.allow { lfm.call(params - "username") }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Falls back to ListenBrainz below.
                }
            }
            return LbRouting.call(DataSource.main, params, username)
        }
        // Answers are kept for a while (memory + disk): opening a page again shows its data at once
        // instead of downloading it again. A failed download falls back to the last answer.
        val bucket = LfmCache.bucketOf(params["method"].orEmpty()) ?: return callRaw(params)
        // Very long lists (history downloads) are not worth keeping twice
        if ((params["limit"]?.toIntOrNull() ?: 0) > 200) return callRaw(params)
        val key = LfmCache.key(bucket, params)
        if (!LfmCache.bypass()) DataCache.get(key)?.let { return it }
        return try {
            val fresh = LfmCache.shared(key) { callRaw(params) }
            DataCache.set(key, fresh)
            fresh
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            DataCache.getStale(key) ?: throw e
        }
    }

    private suspend fun callRaw(params: Map<String, String>): JsonElement {
        try {
            return get(params, apiKey)
        } catch (e: KeyRejected) {
            val fb = fallbackKey
            if (fb.isEmpty() || fb == apiKey) throw e
            return get(params, fb)
        }
    }

    private suspend fun get(params: Map<String, String>, key: String): JsonElement {
        if (route != "lfm" && DataSource.lb && !LfmInLb.active()) throw Exception("Last.fm is disabled in ListenBrainz mode")
        if (!InternalKeys.enabled && InternalKeys.isInternal(key)) throw Exception(tx("lbl_key_needed"))
        val url = ApiHttp.url(HOST, PATH, params + mapOf("api_key" to key, "format" to "json"))
        var res = ApiHttp.get(url, keyLabel = keyLabel(key), timeoutMs = TIMEOUT_MS)
        if (res.status == 429) {
            delay(1_500)
            res = ApiHttp.get(url, keyLabel = keyLabel(key), timeoutMs = TIMEOUT_MS)
        }
        if (res.status == 429) throw Exception("Last.fm rate limit reached (HTTP 429)")
        if (res.status != 200) {
            val err = runCatching { ApiHttp.decodeJson(res).asObject() }.getOrNull()
            val code = err?.get("error").int(-1)
            val msg = err?.get("message").text()
            if (res.status == 403 || code in keyErrors) throw KeyRejected(msg.ifEmpty { "HTTP ${res.status}" })
            throw Exception(if (msg.isEmpty()) "HTTP ${res.status}" else "$msg (HTTP ${res.status})")
        }
        val body = ApiHttp.decodeJsonAsync(res)
        val obj = body.asObject()
        if (obj != null && obj["error"] != null) {
            val msg = obj["message"].text().ifEmpty { "Last.fm API error" }
            if (keyErrors.contains(obj["error"].int(-1))) throw KeyRejected(msg)
            throw Exception(msg)
        }
        return body
    }

    // ── Signed calls (login, love) ───────────────────────────────────────────

    private fun sign(params: Map<String, String>): String {
        val sb = StringBuilder()
        for (k in params.keys.sorted()) {
            sb.append(k)
            sb.append(params[k])
        }
        // A built-in key signs with its own shared secret (from LS_SECRETS).
        sb.append(secret.ifEmpty { InternalKeys.secretFor(apiKey) })
        return sb.toString().encodeUtf8().md5().hex()
    }

    private suspend fun callSigned(params: Map<String, String>, post: Boolean = false, forceLfm: Boolean = false): JsonElement {
        val forced = Service.of(route)?.takeIf { it != Service.LFM }
        if (!forceLfm && (forced != null || (route != "lfm" && DataSource.lb))) {
            return LbRouting.callSigned(forced ?: DataSource.main, params, apiKey)
        }
        val base = params + ("api_key" to apiKey)
        val full = base + mapOf("api_sig" to sign(base), "format" to "json")
        val res = if (post) {
            ApiHttp.postForm(ApiHttp.url(HOST, PATH), full, keyLabel = keyLabel(apiKey), timeoutMs = TIMEOUT_MS)
        } else {
            ApiHttp.get(ApiHttp.url(HOST, PATH, full), keyLabel = keyLabel(apiKey), timeoutMs = TIMEOUT_MS)
        }
        if (res.status != 200) {
            val msg = runCatching { ApiHttp.decodeJson(res).asObject()?.get("message").text() }.getOrNull().orEmpty()
            throw Exception(if (msg.isEmpty()) "HTTP ${res.status}" else "$msg (HTTP ${res.status})")
        }
        val body = ApiHttp.decodeJsonAsync(res)
        val obj = body.asObject()
        if (obj != null && obj["error"] != null) throw Exception(obj["message"].text().ifEmpty { "Last.fm API error" })
        return body
    }

    /** Step 1 of the login: a temporary token. */
    suspend fun getAuthToken(): String = callSigned(mapOf("method" to "auth.getToken")).path("token").text()

    /** Page where the person approves the token. */
    fun authUrl(token: String): String = "https://www.last.fm/api/auth/?api_key=$apiKey&token=$token"

    /** Step 3 of the login: the permanent session key. */
    suspend fun getSessionKey(token: String): String =
        callSigned(mapOf("method" to "auth.getSession", "token" to token)).path("session", "key").text()

    suspend fun loveTrack(track: String, artist: String) {
        callSigned(mapOf("method" to "track.love", "track" to track, "artist" to artist, "sk" to sessionKey), post = true)
    }

    suspend fun unloveTrack(track: String, artist: String) {
        callSigned(mapOf("method" to "track.unlove", "track" to track, "artist" to artist, "sk" to sessionKey), post = true)
    }

    // ── Tags (write access: needs a session key and the shared secret) ───────

    /** True when this client can sign tag requests. */
    fun canEditTags(): Boolean = tagBlocker() == null

    /** Null when tags can be written, otherwise the reason they cannot. */
    fun tagBlocker(): TagError? = when {
        (route.isNotEmpty() && route != "lfm") || DataSource.lb -> TagError.Unsupported
        sessionKey.isEmpty() -> TagError.NoSession
        secret.ifEmpty { InternalKeys.secretFor(apiKey) }.isEmpty() -> TagError.NoSecret
        else -> null
    }

    /**
     * Last.fm tags are sent as a comma separated list, so a comma inside a tag would split it in two.
     * Whitespace is collapsed and the tag is trimmed. Empty result = nothing to send.
     */
    fun cleanTag(raw: String): String = raw.replace(',', ' ').replace(Regex("\\s+"), " ").trim()

    /**
     * Builds the signed POST of a tag method. [type] is "tracks", "albums" or "artists".
     * Last.fm methods: track|album|artist.addTags (tags=a,b,c, 10 max) and .removeTag (tag=a, one at a time).
     * Parameters: artist, plus track or album when relevant, then api_key, api_sig and sk.
     */
    private suspend fun tagCall(type: String, action: String, name: String, artist: String, tagParam: Pair<String, String>) {
        tagBlocker()?.let { throw TagException(it) }
        val (prefix, target) = when (type) {
            "artists" -> "artist" to mapOf("artist" to name)
            "albums" -> "album" to mapOf("artist" to artist, "album" to name)
            else -> "track" to mapOf("artist" to artist, "track" to name)
        }
        val params = target + mapOf("method" to "$prefix.$action", tagParam.first to tagParam.second, "sk" to sessionKey)
        callSigned(params, post = true, forceLfm = true)
        // The cached info of this item still holds the old tags: drop it so the next visit downloads it again.
        // The params must match the ones of getArtistInfo / getAlbumInfo / getTrackInfo to give the same cache key.
        val lang = LocaleManager.code.value
        val infoParams = when (type) {
            "artists" -> mapOf("method" to "artist.getInfo", "artist" to name, "username" to username, "lang" to lang, "autocorrect" to "1")
            "albums" -> mapOf("method" to "album.getInfo", "album" to name, "artist" to artist, "username" to username, "lang" to lang, "autocorrect" to "1")
            else -> mapOf("method" to "track.getInfo", "track" to name, "artist" to artist, "username" to username, "autocorrect" to "1")
        }
        try {
            DataCache.invalidate(LfmCache.key("lfm_slow", infoParams))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // A cache that cannot be cleared is not a failure of the tag change itself.
        }
    }

    /** Adds one or several tags (max 10 per Last.fm call) to a track, album or artist of the signed-in account. */
    suspend fun addTags(type: String, name: String, artist: String, tags: List<String>) {
        val clean = tags.map { cleanTag(it) }.filter { it.isNotEmpty() }.distinct().take(10)
        if (clean.isEmpty()) return
        tagCall(type, "addTags", name, artist, "tags" to clean.joinToString(","))
    }

    /**
     * The tags the signed-in account itself put on a track, album or artist (X.getTags with user=), straight from
     * Last.fm and never from the cache, so the page shows what is really saved there. getInfo only gives the most
     * used tags of everybody, which a single person's tag does not change.
     */
    suspend fun getUserTags(type: String, name: String, artist: String): List<String> {
        if (username.isEmpty() || tagBlocker() == TagError.Unsupported) return emptyList()
        val (prefix, target) = when (type) {
            "artists" -> "artist" to mapOf("artist" to name)
            "albums" -> "album" to mapOf("artist" to artist, "album" to name)
            else -> "track" to mapOf("artist" to artist, "track" to name)
        }
        val res = callRaw(target + mapOf("method" to "$prefix.getTags", "user" to username))
        return res.path("tags", "tag").asItems().map { it.asObject()?.get("name").text().trim() }.filter { it.isNotEmpty() }.distinct()
    }

    /** Removes one tag the account had put on a track, album or artist. */
    suspend fun removeTag(type: String, name: String, artist: String, tag: String) {
        val clean = cleanTag(tag)
        if (clean.isEmpty()) return
        tagCall(type, "removeTag", name, artist, "tag" to clean)
    }

    // ── Charts and discovery ─────────────────────────────────────────────────

    /**
     * True when the chart and country chart calls really reach Last.fm. In ListenBrainz mode with no built-in
     * Last.fm key they fall back on the ListenBrainz sitewide stats, which would only repeat that list.
     */
    fun lastfmChartsReal(): Boolean = when {
        route == "lfm" -> true
        route.isNotEmpty() -> false
        !DataSource.lb -> true
        else -> InternalKeys.enabled && InternalKeys.pool.any { it.isNotEmpty() }
    }

    suspend fun getChartTopTracks(limit: Int = 15): List<Track> =
        Track.listFrom(call(mapOf("method" to "chart.getTopTracks", "limit" to "$limit")).path("tracks", "track"))

    suspend fun getChartTopArtists(limit: Int = 15): List<Artist> =
        Artist.listFrom(call(mapOf("method" to "chart.getTopArtists", "limit" to "$limit")).path("artists", "artist"))

    suspend fun getSimilarArtists(artist: String, limit: Int = 15): List<Artist> =
        Artist.listFrom(
            call(mapOf("method" to "artist.getSimilar", "artist" to artist, "limit" to "$limit")).path("similarartists", "artist"),
        )

    suspend fun getGeoTopTracks(country: String, limit: Int = 15): List<Track> =
        Track.listFrom(call(mapOf("method" to "geo.getTopTracks", "country" to country, "limit" to "$limit")).path("tracks", "track"))

    suspend fun getGeoTopArtists(country: String, limit: Int = 15): List<Artist> =
        Artist.listFrom(call(mapOf("method" to "geo.getTopArtists", "country" to country, "limit" to "$limit")).path("topartists", "artist"))

    suspend fun getTagTopTracks(tag: String, limit: Int = 15): List<Track> =
        Track.listFrom(call(mapOf("method" to "tag.getTopTracks", "tag" to tag, "limit" to "$limit")).path("tracks", "track"))

    // ── User ─────────────────────────────────────────────────────────────────

    suspend fun getUserInfo(user: String? = null): UserProfile? =
        UserProfile.fromJson(call(mapOf("method" to "user.getInfo", "user" to (user ?: username))).path("user"))

    suspend fun getTopArtists(period: Period = Period.Overall, limit: Int = 50, page: Int = 1, user: String? = null): List<Artist> =
        Artist.listFrom(topCall("user.getTopArtists", period, limit, page, user).path("topartists", "artist"))

    suspend fun getTopAlbums(period: Period = Period.Overall, limit: Int = 50, page: Int = 1, user: String? = null): List<Album> =
        Album.listFrom(topCall("user.getTopAlbums", period, limit, page, user).path("topalbums", "album"))

    suspend fun getTopTracks(period: Period = Period.Overall, limit: Int = 50, page: Int = 1, user: String? = null): List<Track> =
        Track.listFrom(topCall("user.getTopTracks", period, limit, page, user).path("toptracks", "track"))

    private suspend fun topCall(method: String, period: Period, limit: Int, page: Int, user: String?): JsonElement =
        call(
            mapOf(
                "method" to method,
                "user" to (user ?: username),
                "period" to period.apiValue,
                "limit" to "$limit",
                "page" to "$page",
            ),
        )

    suspend fun getRecentTracks(limit: Int = 50, page: Int = 1, from: Long? = null, to: Long? = null, user: String? = null): RecentTracksPage {
        val p = mutableMapOf(
            "method" to "user.getRecentTracks",
            "user" to (user ?: username),
            "limit" to "$limit",
            "page" to "$page",
        )
        if (from != null) p["from"] = "$from"
        if (to != null) p["to"] = "$to"
        val root = call(p).path("recenttracks")
        val attr = root.path("@attr")
        return RecentTracksPage(
            tracks = Track.listFrom(root.path("track")),
            page = attr.path("page").int(page),
            perPage = attr.path("perPage").int(limit),
            totalPages = attr.path("totalPages").int(),
            total = attr.path("total").text().toLongOrNull() ?: 0L,
            user = attr.path("user").text().ifEmpty { user ?: username },
        )
    }

    /** The track playing right now, or null. */
    suspend fun getNowPlaying(): Track? = try {
        getRecentTracks(limit = 1).tracks.firstOrNull()?.takeIf { it.nowPlaying }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    /** Scrobbles per month for the last [months] months, keyed "YYYY-MM". */
    suspend fun getMonthlyScrobbles(months: Int = 12): Map<String, Int> {
        val tz = TimeZone.currentSystemDefault()
        val base = Clock.System.todayIn(tz)
        val keys = ArrayList<String>()
        val ranges = ArrayList<Pair<Long, Long>>()
        for (i in months - 1 downTo 0) {
            val from = firstOfMonth(base.year, base.monthNumber - i)
            val to = firstOfMonth(base.year, base.monthNumber - i + 1)
            keys.add("${from.year}-${from.monthNumber.toString().padStart(2, '0')}")
            ranges.add(from.atStartOfDayIn(tz).epochSeconds to to.atStartOfDayIn(tz).epochSeconds)
        }
        val totals = coroutineScope {
            ranges.map { (from, to) ->
                async {
                    try {
                        call(
                            mapOf(
                                "method" to "user.getRecentTracks",
                                "user" to username,
                                "from" to "$from",
                                "to" to "$to",
                                "limit" to "1",
                            ),
                        ).path("recenttracks", "@attr", "total").text().toIntOrNull() ?: 0
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        0
                    }
                }
            }.awaitAll()
        }
        return keys.indices.associate { keys[it] to totals[it] }
    }

    /** Day 1 of a month; [month] may be below 1 or above 12 (the year follows). */
    private fun firstOfMonth(year: Int, month: Int): LocalDate {
        val zero = year * 12 + (month - 1)
        val year0 = if (zero >= 0) zero / 12 else -((-zero + 11) / 12)
        val month0 = zero - year0 * 12
        return LocalDate(year0, month0 + 1, 1)
    }

    suspend fun getLovedTracks(limit: Int = 50): List<Track> =
        Track.listFrom(call(mapOf("method" to "user.getLovedTracks", "user" to username, "limit" to "$limit")).path("lovedtracks", "track"))

    suspend fun getLovedTracksCount(): Int =
        call(mapOf("method" to "user.getLovedTracks", "user" to username, "limit" to "1")).path("lovedtracks", "@attr", "total").text().toIntOrNull() ?: 0

    // ── Artist, album, track details ─────────────────────────────────────────

    private suspend inline fun <T> safe(default: T, block: () -> T): T = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        default
    }

    suspend fun getArtistInfo(artist: String): Artist? = safe(null) {
        val d = call(
            mapOf(
                "method" to "artist.getInfo", "artist" to artist, "username" to username,
                "lang" to LocaleManager.code.value, "autocorrect" to "1",
            ),
        )
        d.path("artist")?.let { Artist.fromJson(it) }
    }

    suspend fun getArtistListeners(artist: String): Int? =
        getArtistInfo(artist)?.listeners?.takeIf { it > 0 }?.toInt()

    suspend fun getArtistTopTracks(artist: String, limit: Int = 10): List<Track> = safe(emptyList()) {
        Track.listFrom(
            call(mapOf("method" to "artist.getTopTracks", "artist" to artist, "limit" to "$limit", "autocorrect" to "1"))
                .path("toptracks", "track"),
        )
    }

    suspend fun getArtistTopAlbums(artist: String, limit: Int = 10): List<Album> = safe(emptyList()) {
        Album.listFrom(
            call(mapOf("method" to "artist.getTopAlbums", "artist" to artist, "limit" to "$limit", "autocorrect" to "1"))
                .path("topalbums", "album"),
        )
    }

    suspend fun getArtistTopTags(artist: String): List<Tag> = safe(emptyList()) {
        Tag.listFrom(call(mapOf("method" to "artist.getTopTags", "artist" to artist, "autocorrect" to "1")).path("toptags", "tag"))
    }

    suspend fun getAlbumInfo(album: String, artist: String): Album? = safe(null) {
        val d = call(
            mapOf(
                "method" to "album.getInfo", "album" to album, "artist" to artist, "username" to username,
                "lang" to LocaleManager.code.value, "autocorrect" to "1",
            ),
        )
        d.path("album")?.let { Album.fromJson(it) }
    }

    suspend fun getTrackInfo(track: String, artist: String): Track? = safe(null) {
        val d = call(
            mapOf("method" to "track.getInfo", "track" to track, "artist" to artist, "username" to username, "autocorrect" to "1"),
        )
        d.path("track")?.let { Track.fromJson(it) }
    }

    // ── Friends ──────────────────────────────────────────────────────────────

    suspend fun getFriends(limit: Int = 50, page: Int = 1, withRecentTrack: Boolean = true): List<Friend> =
        Friend.listFrom(
            call(
                mapOf(
                    "method" to "user.getFriends", "user" to username, "limit" to "$limit",
                    "page" to "$page", "recenttracks" to if (withRecentTrack) "1" else "0",
                ),
            ).path("friends", "user"),
        )

    /** Rank and plays of one item in the top 200 of [period]. [type]: "artists", "albums" or "tracks". */
    suspend fun getUserItemStats(type: String, name: String, artistName: String = "", period: Period = Period.Overall): ItemStats {
        val items: List<Pair<String, Pair<String, Long>>> = when (type) {
            "artists" -> getTopArtists(period = period, limit = 200).map { it.name to ("" to it.playCount) }
            "albums" -> getTopAlbums(period = period, limit = 200).map { it.name to (it.artist to it.playCount) }
            else -> getTopTracks(period = period, limit = 200).map { it.name to (it.artist to it.playCount) }
        }
        for ((i, item) in items.withIndex()) {
            val (n, rest) = item
            val (a, plays) = rest
            if (n.equals(name, ignoreCase = true) && (type == "artists" || a.equals(artistName, ignoreCase = true))) {
                return ItemStats(i + 1, plays.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
            }
        }
        return ItemStats(-1, 0)
    }

    // ── Search ───────────────────────────────────────────────────────────────

    /** Finds users. Falls back to an exact name lookup when the search finds nothing. */
    suspend fun searchUsers(query: String, limit: Int = 15, page: Int = 1): List<Friend> {
        try {
            val d = call(mapOf("method" to "user.search", "user" to query, "limit" to "$limit", "page" to "$page"))
            val raw = d.path("results", "usermatches", "user")
            val list = raw.asItems().filter { it is JsonObject }.map { Friend.fromJson(it) }.filter { it.name.isNotEmpty() }
            return list.ifEmpty { searchUserFallback(query) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // user.search is unreliable (unknown method, empty answers, odd HTTP codes).
            // Only a rate limit is worth reporting; anything else falls back to an exact lookup.
            if ((e.message ?: "").contains("429")) throw e
            return searchUserFallback(query)
        }
    }

    private suspend fun searchUserFallback(query: String): List<Friend> = safe(emptyList()) {
        val info = getUserInfo(query) ?: return@safe emptyList()
        listOf(
            Friend(
                name = info.name, realName = info.realName, url = info.url, image = info.image,
                country = info.country, playCount = info.playCount, registeredAt = info.registeredAt,
            ),
        )
    }

    suspend fun searchArtists(query: String, limit: Int = 15, page: Int = 1): List<Artist> =
        Artist.listFrom(
            call(mapOf("method" to "artist.search", "artist" to query, "limit" to "$limit", "page" to "$page"))
                .path("results", "artistmatches", "artist"),
        )

    suspend fun searchAlbums(query: String, limit: Int = 15, page: Int = 1): List<Album> =
        Album.listFrom(
            call(mapOf("method" to "album.search", "album" to query, "limit" to "$limit", "page" to "$page"))
                .path("results", "albummatches", "album"),
        )

    suspend fun searchTracks(query: String, limit: Int = 15, page: Int = 1): List<Track> =
        Track.listFrom(
            call(mapOf("method" to "track.search", "track" to query, "limit" to "$limit", "page" to "$page"))
                .path("results", "trackmatches", "track"),
        )
}


/** Which Last.fm answers are cached, and for how long (see the "lfm_" prefixes in DataCache). */
object LfmCache {
    /** Until this time (ms) answers are downloaded again: set by pull to refresh. */
    private var bypassUntil = 0L

    private fun nowMs() = kotlinx.datetime.Clock.System.now().toEpochMilliseconds()

    /** Pull to refresh: the next few seconds of calls skip the cache. */
    fun refreshNow() {
        bypassUntil = nowMs() + 6_000
    }

    fun bypass(): Boolean = nowMs() < bypassUntil

    private val inFlight = HashMap<String, kotlinx.coroutines.Deferred<JsonElement>>()
    private val lock = kotlinx.coroutines.sync.Mutex()

    /** Null: never cached (recent and now playing tracks, login, favourites). */
    fun bucketOf(method: String): String? = when {
        method.startsWith("auth.") || method == "user.getRecentTracks" || method.startsWith("track.love") ||
            method.startsWith("track.unlove") || method.startsWith("track.scrobble") || method.startsWith("track.updateNowPlaying") -> null
        method.startsWith("artist.") || method.startsWith("album.") || method.startsWith("track.") || method.startsWith("tag.") -> "lfm_slow"
        method.startsWith("chart.") || method.startsWith("geo.") -> "lfm_chart"
        method == "user.getFriends" || method == "user.getLovedTracks" || method == "user.getInfo" -> "lfm_fast"
        else -> "lfm_mid"
    }

    fun key(bucket: String, params: Map<String, String>): String =
        bucket + "|" + params.entries.filter { it.key != "api_key" }.sortedBy { it.key }.joinToString("&") { "${it.key}=${it.value}" }.lowercase()

    /** Two pages asking for the same thing at the same time share one download. */
    suspend fun shared(key: String, block: suspend () -> JsonElement): JsonElement {
        val job = lock.withLock {
            inFlight[key] ?: kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Default).async(start = kotlinx.coroutines.CoroutineStart.LAZY) { block() }
                .also { inFlight[key] = it }
        }
        return try {
            job.await()
        } finally {
            lock.withLock { if (inFlight[key] === job) inFlight.remove(key) }
        }
    }

}
