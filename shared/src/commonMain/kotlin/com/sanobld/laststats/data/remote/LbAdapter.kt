package com.sanobld.laststats.data.remote

import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.DataSource
import com.sanobld.laststats.core.Service
import com.sanobld.laststats.core.asArray
import com.sanobld.laststats.core.asItems
import com.sanobld.laststats.core.asObject
import com.sanobld.laststats.core.bool
import com.sanobld.laststats.core.long
import com.sanobld.laststats.core.nowMillis
import com.sanobld.laststats.core.text
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.AccountEntry
import com.sanobld.laststats.data.local.Prefs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** One listen with only the fields the history needs. */
data class LbListenRow(val ts: Long, val track: String, val artist: String, val album: String)

/**
 * Lets the whole app work with ListenBrainz: it answers Last.fm style calls with
 * Last.fm shaped JSON built from ListenBrainz and MusicBrainz data, so
 * [LastFmService] and the models do not know which service is behind.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class LbAdapter private constructor(
    /** ListenBrainz, or Sonosphere which answers the same API at its own address. */
    private val service: Service,
    private val host: String,
) : LbHandler {
    companion object {
        private const val LB_HOST = "api.listenbrainz.org"
        private const val TIMEOUT_MS = 20_000L
        private const val MAX_LISTENS = 100
        private const val CACHE_TTL_MS = 60_000L
        private const val SIM_ALGO = "session_based_days_9000_session_300_contribution_5_threshold_15_limit_50_skip_30"

        /** Sonosphere gives at most this many rows of a top list per request. */
        private const val SONO_STATS_MAX = 100

        val lb = LbAdapter(Service.LB, LB_HOST)
        val sono = LbAdapter(Service.SONO, "sonosphere.fm")

        fun of(service: Service): LbAdapter = if (service == Service.SONO) sono else lb

        /** Registers the adapters so [LbRouting] can reach them. */
        fun install() {
            LbRouting.register(Service.LB, lb)
            LbRouting.register(Service.SONO, sono)
        }

        /** Forgets the "network is down" pause (after the person taps retry). */
        fun resetCooldown() {
            lb.downUntil = 0
            sono.downUntil = 0
        }

        // MusicBrainz asks for one request a second from the whole app
        private val mbGate = Mutex()
        private var mbLast = 0L
    }

    private val ranges = mapOf(
        "overall" to "all_time", "7day" to "week", "1month" to "month",
        "3month" to "quarter", "6month" to "half_yearly", "12month" to "year",
    )

    /** Last status line, shown in network error messages. */
    var lastCode: String = ""
        private set

    // All the caches below are touched only on this one-thread dispatcher.
    private val serial = Dispatchers.Default.limitedParallelism(1)

    private class Cached(val at: Long, val res: ApiResponse)

    private val cache = HashMap<String, Cached>()
    private val aliases = HashMap<String, String>()
    private val cursors = HashMap<String, Int>()
    private val counts = HashMap<String, Pair<Long, Int>>()
    private val activity = HashMap<String, Pair<Long, Map<Long, Int>>>()
    private val rangeCache = HashMap<String, Pair<Long, List<JsonObject>>>()
    private val popularity = HashMap<String, Pair<String, String>>()
    private val mbCache = HashMap<String, JsonObject>()
    private var downUntil = 0L

    private fun isNet(e: Throwable): Boolean {
        val m = e.toString().lowercase()
        return m.contains("handshake") || m.contains("socket") || m.contains("timeout") ||
            m.contains("connect") || m.contains("host") || m.contains("resolve") || m.contains("network") || m.contains("ssl")
    }

    private fun tokenPref() = if (service == Service.SONO) Prefs.sonoToken else Prefs.lbToken

    private fun neterr() = tx("lb_neterr").replace("ListenBrainz", service.label)

    private fun authHeaders(url: String): Map<String, String> {
        if (!url.startsWith("https://$host/")) return emptyMap()
        val token = AppContainer.instanceOrNull?.settings?.get(tokenPref()) ?: ""
        return if (token.isEmpty()) emptyMap() else mapOf("Authorization" to "Token $token")
    }

    private fun staleResponse(url: String): ApiResponse? {
        val bytes = LbStaleCache.load(url) ?: return null
        return ApiResponse(200, mapOf("content-type" to "application/json", "x-laststats-stale" to "1"), bytes, host)
    }

    /** A GET with retries, a pause when the network is down, and saved answers as a last resort. */
    private suspend fun fetch(url: String): ApiResponse {
        val headers = authHeaders(url)
        if (nowMillis() < downUntil) {
            staleResponse(url)?.let { return it }
            throw Exception("${neterr()}\nCode: pause")
        }
        var last: Exception? = null
        for (i in 0 until 4) {
            try {
                val res = ApiHttp.get(url, headers, timeoutMs = TIMEOUT_MS)
                if (res.status == 429 && i < 3) {
                    val secs = (res.headers["x-ratelimit-reset-in"] ?: res.headers["retry-after"])?.toIntOrNull() ?: ((i + 1) * 2)
                    delay(secs.coerceIn(1, 10) * 1000L)
                    continue
                }
                if (res.status >= 500 && i < 3) {
                    delay(700L * (i + 1))
                    continue
                }
                if (res.status == 200) {
                    downUntil = 0
                    NetStatus.clear()
                    LbStaleCache.save(url, res.bytes)
                }
                return res
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                last = e
                if (isNet(e) && i >= 1 && staleResponse(url) != null) break
                delay(700L * (i + 1))
            }
        }
        val l = last
        if (l != null && isNet(l)) {
            downUntil = nowMillis() + 60_000
            val short = (l.toString().replace('\n', ' ')).take(200)
            NetStatus.report("${neterr()}\nCode: $short")
            staleResponse(url)?.let { return it }
            throw Exception("${neterr()}\nCode: ${short.take(110)}")
        }
        throw l ?: Exception("${service.label} error")
    }

    /** Same as [fetch], with a one minute memory cache. */
    private suspend fun getRetry(url: String): ApiResponse {
        val hit = withContext(serial) { cache[url]?.takeIf { nowMillis() - it.at < CACHE_TTL_MS } }
        if (hit != null) return hit.res
        val res = fetch(url)
        lastCode = "HTTP ${res.status} $url".take(120)
        if (res.status == 200) withContext(serial) {
            cache[url] = Cached(nowMillis(), res)
            if (cache.size > 150) cache.clear()
        }
        return res
    }

    private fun gone(status: Int): Boolean = status == 204 || status == 404 || status == 410

    /** Payload of a ListenBrainz call, or the body itself. Null when there is nothing. */
    private suspend fun getAny(path: String, q: Map<String, String> = emptyMap(), host: String = this.host): JsonElement? {
        val res = getRetry(ApiHttp.url(host, path, q))
        if (gone(res.status)) return null
        if (res.status != 200) throw Exception("${service.label} error\nCode: HTTP ${res.status} $path")
        val body = ApiHttp.decodeJsonAsync(res)
        return body.asObject()?.get("payload") ?: body
    }

    private suspend fun get(path: String, q: Map<String, String> = emptyMap()): JsonObject? {
        val res = getRetry(ApiHttp.url(host, path, q))
        if (gone(res.status)) return null
        if (res.status == 429) {
            throw Exception("${service.label} rate limit reached\nCode: HTTP 429 ${if (res.skipped) "(client limiter)" else "(server)"}")
        }
        if (res.status != 200) throw Exception("${service.label} error\nCode: HTTP ${res.status} $path")
        val body = ApiHttp.decodeJsonAsync(res).asObject() ?: return null
        return body["payload"].asObject() ?: body
    }

    // ── Last.fm shaped pieces ────────────────────────────────────────────────

    private fun img(url: String): JsonArray = buildJsonArray {
        for (size in listOf("small", "medium", "large", "extralarge")) {
            add(buildJsonObject { put("#text", url); put("size", size) })
        }
    }

    private fun cover(caaId: JsonElement?, releaseMbid: JsonElement?): String {
        val id = caaId.text()
        val mbid = releaseMbid.text()
        if (id.isEmpty() || mbid.isEmpty()) return ""
        return "https://coverartarchive.org/release/$mbid/$id-250.jpg"
    }

    private fun i(e: JsonElement?): Int = e.long().toInt()

    private fun attr(user: String, page: Int, perPage: Int, total: Int): JsonObject = buildJsonObject {
        put("user", user)
        put("page", "$page")
        put("perPage", "$perPage")
        put("total", "$total")
        put("totalPages", "${if (total == 0) 0 else (total + perPage - 1) / perPage}")
    }

    private fun rank(n: Int): JsonObject = buildJsonObject { put("rank", "$n") }

    private fun userUrl(name: String) = service.profileUrl(ApiHttp.encode(name))

    private fun date(ts: Long): String {
        val d = Instant.fromEpochSeconds(ts).toLocalDateTime(TimeZone.UTC)
        val m = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
        fun t(v: Int) = v.toString().padStart(2, '0')
        return "${d.dayOfMonth} ${m[d.monthNumber - 1]} ${d.year}, ${t(d.hour)}:${t(d.minute)}"
    }

    private fun trackFrom(l: JsonObject, playing: Boolean = false): JsonObject {
        val tm = l["track_metadata"].asObject() ?: JsonObject(emptyMap())
        val map = tm["mbid_mapping"].asObject()
        val info = tm["additional_info"].asObject()
        val rel = tm["release_name"].text()
        val ts = l["listened_at"].long()
        val artist = tm["artist_name"].text()
        return buildJsonObject {
            put("name", tm["track_name"].text())
            put("mbid", (map?.get("recording_mbid") ?: info?.get("recording_mbid")).text())
            put("url", "")
            put("artist", buildJsonObject { put("#text", artist); put("name", artist); put("mbid", "") })
            put("album", buildJsonObject { put("#text", rel); put("mbid", "") })
            put("image", img(cover(map?.get("caa_id"), map?.get("caa_release_mbid"))))
            if (!playing) put("date", buildJsonObject { put("uts", "$ts"); put("#text", date(ts)) })
            if (playing) put("@attr", buildJsonObject { put("nowplaying", "true") })
        }
    }

    // ── Dispatcher ───────────────────────────────────────────────────────────

    override suspend fun call(params: Map<String, String>, username: String): JsonElement {
        val method = params["method"] ?: ""
        val rawUser = params["user"]?.takeIf { it.isNotEmpty() } ?: username
        val user = withContext(serial) { aliases[rawUser] } ?: rawUser
        val limit = params["limit"]?.toIntOrNull() ?: 50
        val page = params["page"]?.toIntOrNull() ?: 1
        val name = params["artist"] ?: ""
        val mbid = params["mbid"]

        return when (method) {
            "user.getInfo" -> userInfo(user)
            "user.getTopArtists" -> topArtists(user, params["period"], limit, page)
            "user.getTopAlbums" -> topAlbums(user, params["period"], limit, page)
            "user.getTopTracks" -> topTracks(user, params["period"], limit, page)
            "user.getRecentTracks" -> buildJsonObject { put("recenttracks", recent(user, limit, page, params["from"], params["to"])) }
            "user.getLovedTracks" -> loved(user, limit)
            "user.getFriends" -> friends(user, limit)
            "user.search" -> searchUsers(params["user"] ?: "")
            "chart.getTopArtists", "geo.getTopArtists" -> chartArtists(limit)
            "chart.getTopTracks", "geo.getTopTracks", "tag.getTopTracks" -> chartTracks(limit)
            "artist.getInfo" -> artistInfo(name, mbid)
            "artist.getTopTags" -> buildJsonObject { put("toptags", buildJsonObject { put("tag", artistTags(name, mbid)) }) }
            "artist.getSimilar" -> similar(name, mbid, limit)
            "artist.getTopTracks" -> artistTopTracks(name, mbid, limit)
            "artist.getTopAlbums" -> artistTopAlbums(name, mbid, limit)
            "album.getInfo" -> albumInfo(params["album"] ?: "", name, mbid)
            "track.getInfo" -> trackInfo(params["track"] ?: "", name)
            "artist.search" -> mbSearchArtists(name, limit, page)
            "album.search" -> mbSearchAlbums(params["album"] ?: "", limit, page)
            "track.search" -> mbSearchTracks(params["track"] ?: "", limit, page)
            else -> throw Exception("Not available with ${service.label} ($method)")
        }
    }

    /** Love and unlove go through the recording feedback of ListenBrainz. */
    override suspend fun callSigned(params: Map<String, String>, token: String): JsonElement {
        val method = params["method"] ?: ""
        if (method != "track.love" && method != "track.unlove") throw Exception("Not available with ${service.label} ($method)")
        val look = get("/1/metadata/lookup/", mapOf("artist_name" to (params["artist"] ?: ""), "recording_name" to (params["track"] ?: "")))
        val mbid = look?.get("recording_mbid").text()
        if (mbid.isEmpty()) throw Exception("Recording not found")
        val body = buildJsonObject {
            put("recording_mbid", mbid)
            put("score", if (method == "track.love") 1 else 0)
        }
        val res = ApiHttp.postJson(
            ApiHttp.url(host, "/1/feedback/recording-feedback"),
            body.toString(),
            headers = mapOf("Authorization" to "Token $token"),
            timeoutMs = TIMEOUT_MS,
        )
        if (res.status != 200) throw Exception("${service.label} error\nCode: HTTP ${res.status} /1/feedback/recording-feedback")
        return JsonObject(emptyMap())
    }

    // ── User ─────────────────────────────────────────────────────────────────

    /** The saved user name no longer matches the token: ask ListenBrainz who the token belongs to. */
    private suspend fun healUser(stale: String): String? {
        val c = AppContainer.instanceOrNull ?: return null
        return try {
            val token = c.settings.get(tokenPref())
            if (token.isEmpty()) return null
            val res = ApiHttp.get(
                ApiHttp.url(host, "/1/validate-token"),
                headers = mapOf("Authorization" to "Token $token"),
                timeoutMs = TIMEOUT_MS,
            )
            val b = ApiHttp.decodeJsonAsync(res).asObject()
            val name = if (b != null && b["valid"].bool()) b["user_name"].text() else ""
            if (name.isEmpty() || name.equals(stale, ignoreCase = true)) return null
            withContext(serial) { aliases[stale] = name }
            val userPref = if (service == Service.SONO) Prefs.sonoUsername else Prefs.lbUsername
            if (DataSource.main == service) {
                c.settings.putAll {
                    Prefs.username.write(it, name)
                    userPref.write(it, name)
                }
                c.accounts.setSingle(AccountEntry(name, token))
            } else {
                c.settings.put(userPref, name)
            }
            name
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun userInfo(user: String): JsonElement {
        var u = user
        suspend fun count(): JsonObject? = get("/1/user/${ApiHttp.encode(u)}/listen-count")

        var c = count()
        if (c == null) {
            val probe = get("/1/user/${ApiHttp.encode(u)}/listens", mapOf("count" to "1"))
            if (probe != null) c = buildJsonObject { put("count", 0) }
        }
        if (c == null) {
            val healed = healUser(u)
            if (healed != null) {
                u = healed
                c = count()
            }
        }
        if (c == null) throw Exception("User not found\nCode: $lastCode")

        var since = 0
        try {
            since = i(get("/1/user/${ApiHttp.encode(u)}/listens", mapOf("count" to "1", "time_range" to "1"))?.get("oldest_listen_ts"))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }

        suspend fun distinct(entity: String, field: String): Int = try {
            i(get("/1/stats/user/${ApiHttp.encode(u)}/$entity", mapOf("range" to "all_time", "count" to "1"))?.get(field))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            0
        }

        val finalUser = u
        val counts = coroutineScope {
            listOf(
                async { distinct("artists", "total_artist_count") },
                async { distinct("release-groups", "total_release_group_count") },
                async { distinct("recordings", "total_recording_count") },
            ).awaitAll()
        }
        return buildJsonObject {
            put("user", buildJsonObject {
                put("name", finalUser)
                put("realname", finalUser)
                put("url", userUrl(finalUser))
                put("playcount", "${i(c["count"])}")
                put("country", "")
                put("artist_count", "${counts[0]}")
                put("album_count", "${counts[1]}")
                put("track_count", "${counts[2]}")
                put("registered", buildJsonObject { put("unixtime", "$since"); put("#text", "$since") })
                put("image", img(""))
            })
        }
    }

    private suspend fun stats(user: String, entity: String, period: String?, limit: Int, page: Int): JsonObject? {
        suspend fun ask(count: Int, offset: Int) = get(
            "/1/stats/user/${ApiHttp.encode(user)}/$entity",
            mapOf("range" to (ranges[period ?: "overall"] ?: "all_time"), "count" to "$count", "offset" to "$offset"),
        )
        val start = (page - 1) * limit
        if (service != Service.SONO || limit <= SONO_STATS_MAX) return ask(limit, start)
        // A longer list is read in several requests, then put back together
        val key = if (entity == "release-groups") "release_groups" else entity
        var head: JsonObject? = null
        val rows = ArrayList<JsonElement>()
        while (rows.size < limit) {
            val d = ask(minOf(SONO_STATS_MAX, limit - rows.size), start + rows.size) ?: break
            if (head == null) head = d
            val part = d[key].asItems()
            rows.addAll(part)
            if (part.size < SONO_STATS_MAX) break
        }
        return head?.let { JsonObject(it + (key to JsonArray(rows))) }
    }

    private suspend fun topArtists(user: String, period: String?, limit: Int, page: Int): JsonElement {
        val d = stats(user, "artists", period, limit, page)
        val list = d?.get("artists").asArray() ?: JsonArray(emptyList())
        return buildJsonObject {
            put("topartists", buildJsonObject {
                put("artist", buildJsonArray {
                    list.forEachIndexed { n, el ->
                        val a = el.asObject() ?: return@forEachIndexed
                        add(buildJsonObject {
                            put("name", a["artist_name"].text())
                            put("mbid", a["artist_mbid"].text())
                            put("playcount", "${i(a["listen_count"])}")
                            put("url", "")
                            put("image", img(""))
                            put("@attr", rank((page - 1) * limit + n + 1))
                        })
                    }
                })
                put("@attr", attr(user, page, limit, i(d?.get("total_artist_count"))))
            })
        }
    }

    private suspend fun topAlbums(user: String, period: String?, limit: Int, page: Int): JsonElement {
        val d = stats(user, "release-groups", period, limit, page)
        val list = d?.get("release_groups").asArray() ?: JsonArray(emptyList())
        return buildJsonObject {
            put("topalbums", buildJsonObject {
                put("album", buildJsonArray {
                    list.forEachIndexed { n, el ->
                        val a = el.asObject() ?: return@forEachIndexed
                        add(buildJsonObject {
                            put("name", a["release_group_name"].text())
                            put("mbid", a["release_group_mbid"].text())
                            put("playcount", "${i(a["listen_count"])}")
                            put("artist", buildJsonObject { put("name", a["artist_name"].text()); put("mbid", "") })
                            put("url", "")
                            put("image", img(cover(a["caa_id"], a["caa_release_mbid"])))
                            put("@attr", rank((page - 1) * limit + n + 1))
                        })
                    }
                })
                put("@attr", attr(user, page, limit, i(d?.get("total_release_group_count"))))
            })
        }
    }

    private suspend fun topTracks(user: String, period: String?, limit: Int, page: Int): JsonElement {
        val d = stats(user, "recordings", period, limit, page)
        val list = d?.get("recordings").asArray() ?: JsonArray(emptyList())
        return buildJsonObject {
            put("toptracks", buildJsonObject {
                put("track", buildJsonArray {
                    list.forEachIndexed { n, el ->
                        val a = el.asObject() ?: return@forEachIndexed
                        add(buildJsonObject {
                            put("name", a["track_name"].text())
                            put("mbid", a["recording_mbid"].text())
                            put("playcount", "${i(a["listen_count"])}")
                            put("artist", buildJsonObject { put("name", a["artist_name"].text()); put("mbid", "") })
                            put("url", "")
                            put("duration", "0")
                            put("image", img(cover(a["caa_id"], a["caa_release_mbid"])))
                            put("@attr", rank((page - 1) * limit + n + 1))
                        })
                    }
                })
                put("@attr", attr(user, page, limit, i(d?.get("total_recording_count"))))
            })
        }
    }

    // ── History ──────────────────────────────────────────────────────────────

    private suspend fun listenCount(user: String): Int {
        val now = nowMillis()
        val c = withContext(serial) { counts[user] }
        if (c != null && now - c.first < 60_000) return c.second
        val n = i(get("/1/user/${ApiHttp.encode(user)}/listen-count")?.get("count"))
        withContext(serial) { counts[user] = now to n }
        return n
    }

    /** Listens between two timestamps from the yearly activity chart (a cheap estimate for long ranges). */
    private suspend fun countRange(user: String, from: Long, to: Long): Int {
        val now = nowMillis()
        var total = 0
        for (range in listOf("this_year", "year")) {
            val key = "$user|$range"
            var c = withContext(serial) { activity[key] }
            if (c == null || now - c.first > 600_000) {
                val d = get("/1/stats/user/${ApiHttp.encode(user)}/listening-activity", mapOf("range" to range))
                val m = HashMap<Long, Int>()
                for (e in d?.get("listening_activity").asItems()) {
                    val o = e.asObject() ?: continue
                    m[o["from_ts"].long()] = i(o["listen_count"])
                }
                c = now to m
                withContext(serial) { activity[key] = c }
            }
            for ((fromTs, n) in c.second) if (fromTs in from until to) total += n
        }
        return total
    }

    private suspend fun countBetween(user: String, from: Long, to: Long): Int {
        if (to - from <= 100L * 86400) return rangeListens(user, from, to).size
        return countRange(user, from, to)
    }

    private suspend fun recent(user: String, limit: Int, page: Int, from: String?, to: String?): JsonElement {
        val fromT = from?.toLongOrNull()
        val toT = to?.toLongOrNull()
        val ranged = fromT != null || toT != null
        val cap = if (ranged && limit >= 200) 1000 else MAX_LISTENS
        val lim = limit.coerceIn(1, cap)
        val enc = ApiHttp.encode(user)

        if (fromT != null && toT != null && limit == 1) {
            val n = countBetween(user, fromT, toT)
            return buildJsonObject {
                put("track", JsonArray(emptyList()))
                put("@attr", buildJsonObject { put("user", user); put("page", "1"); put("perPage", "1"); put("total", "$n"); put("totalPages", "$n") })
            }
        }

        if (fromT != null && toT != null) {
            val all = rangeListens(user, fromT, toT)
            val start = (page - 1) * lim
            val part = if (start >= all.size) emptyList() else all.subList(start, minOf(start + lim, all.size))
            return buildJsonObject {
                put("track", buildJsonArray { part.forEach { add(trackFrom(it)) } })
                put("@attr", attr(user, page, lim, all.size))
            }
        }

        suspend fun fetchListens(max: Long?): List<JsonObject> {
            val q = mutableMapOf("count" to "$lim")
            if (max != null) q["max_ts"] = "$max"
            return get("/1/user/$enc/listens", q)?.get("listens").asItems().mapNotNull { it.asObject() }
        }

        val ckey = "$user|$fromT|$toT|$lim"
        var maxTs: Long? = toT
        if (page > 1) {
            var p = 1
            var max: Long? = toT
            for (k in page downTo 2) {
                val c = withContext(serial) { cursors["$ckey|$k"] }
                if (c != null) { p = k; max = c.toLong(); break }
            }
            while (p < page) {
                val wl = fetchListens(max)
                if (wl.isEmpty() || (fromT != null && wl.last()["listened_at"].long() < fromT)) {
                    return buildJsonObject { put("track", JsonArray(emptyList())); put("@attr", attr(user, page, lim, 0)) }
                }
                max = wl.last()["listened_at"].long()
                p++
                val saved = max.toInt()
                withContext(serial) { cursors["$ckey|$p"] = saved }
            }
            maxTs = max
        }

        var ls = fetchListens(maxTs)
        var reachedStart = false
        if (ls.isNotEmpty()) {
            val saved = ls.last()["listened_at"].long().toInt()
            withContext(serial) { cursors["$ckey|${page + 1}"] = saved }
        }
        if (fromT != null) {
            if (ls.isNotEmpty() && ls.last()["listened_at"].long() < fromT) reachedStart = true
            ls = ls.filter { it["listened_at"].long() >= fromT }
        }

        val tracks = ArrayList<JsonObject>()
        if (page == 1 && fromT == null && toT == null) {
            try {
                val np = get("/1/user/$enc/playing-now")
                val pl = np?.get("listens").asItems()
                if (np?.get("playing_now").bool() && pl.isNotEmpty()) pl.first().asObject()?.let { tracks.add(trackFrom(it, playing = true)) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
        ls.forEach { tracks.add(trackFrom(it)) }

        val total = if (fromT == null && toT == null) {
            listenCount(user)
        } else if (!reachedStart && ls.isNotEmpty()) {
            page * lim + 1
        } else {
            (page - 1) * lim + ls.size
        }
        return buildJsonObject {
            put("track", buildJsonArray { tracks.forEach { add(it) } })
            put("@attr", attr(user, page, lim, total))
        }
    }

    /** Every listen between [fromTs] and [toTs] (1000 per request, the API maximum). */
    private suspend fun rawRange(user: String, fromTs: Long?, toTs: Long?, onProgress: ((Int) -> Unit)?): List<JsonObject> {
        val name = withContext(serial) { aliases[user] } ?: user
        val enc = ApiHttp.encode(name)
        val out = ArrayList<JsonObject>()
        var max: Long? = toTs
        while (true) {
            val q = mutableMapOf("count" to "1000")
            if (max != null) q["max_ts"] = "$max"
            val res = fetch(ApiHttp.url(host, "/1/user/$enc/listens", q))
            if (res.status == 204 || res.status == 404) break
            if (res.status != 200) throw Exception("${service.label} error\nCode: HTTP ${res.status}")
            val body = ApiHttp.decodeJsonAsync(res).asObject()
            val ls = body?.get("payload").asObject()?.get("listens").asItems().mapNotNull { it.asObject() }
            if (ls.isNullOrEmpty()) break
            var reached = false
            for (l in ls) {
                val ts = l["listened_at"].long()
                if (ts <= 0) continue
                if (fromTs != null && ts < fromTs) { reached = true; continue }
                out.add(l)
            }
            onProgress?.invoke(out.size)
            val last = ls.last()["listened_at"].long()
            if (reached || ls.size < 1000 || last <= 0) break
            max = last
            delay(250)
        }
        return out
    }

    private suspend fun rangeListens(user: String, fromT: Long, toT: Long): List<JsonObject> {
        val key = "$user|$fromT|$toT"
        val now = nowMillis()
        val c = withContext(serial) { rangeCache[key] }
        if (c != null && now - c.first < 45_000) return c.second
        val r = rawRange(user, fromT, toT, null)
        withContext(serial) {
            if (rangeCache.size > 12) rangeCache.clear()
            rangeCache[key] = now to r
        }
        return r
    }

    /** Full history download, used by the history sync. [onProgress] gets the number loaded so far. */
    suspend fun fetchRange(user: String, fromTs: Long? = null, toTs: Long? = null, onProgress: ((Int) -> Unit)? = null): List<LbListenRow> =
        rawRange(user, fromTs, toTs, onProgress).map { l ->
            val tm = l["track_metadata"].asObject()
            LbListenRow(
                ts = l["listened_at"].long(),
                track = tm?.get("track_name").text(),
                artist = tm?.get("artist_name").text(),
                album = tm?.get("release_name").text(),
            )
        }

    private suspend fun loved(user: String, limit: Int): JsonElement {
        val d = get(
            "/1/feedback/user/${ApiHttp.encode(user)}/get-feedback",
            mapOf("score" to "1", "count" to "$limit", "metadata" to "true"),
        )
        val fb = d?.get("feedback").asItems().mapNotNull { it.asObject() }
        return buildJsonObject {
            put("lovedtracks", buildJsonObject {
                put("track", buildJsonArray {
                    for (f in fb) {
                        add(trackFrom(buildJsonObject {
                            put("track_metadata", f["track_metadata"] ?: JsonObject(emptyMap()))
                            put("listened_at", f["created"] ?: JsonPrimitive(0))
                        }))
                    }
                })
                put("@attr", buildJsonObject { put("user", user); put("total", "${i(d?.get("total_count"))}") })
            })
        }
    }

    private suspend fun friends(user: String, limit: Int): JsonElement {
        val d = get("/1/user/${ApiHttp.encode(user)}/following")
        val me = user.trim().lowercase()
        val seen = HashSet<String>()
        val names = d?.get("following").asItems().map { it.text() }
            .filter { it.trim().isNotEmpty() && it.trim().lowercase() != me }
            .filter { seen.add(it.lowercase()) }
        return buildJsonObject {
            put("friends", buildJsonObject {
                put("user", buildJsonArray {
                    for (n in names.take(limit)) {
                        add(buildJsonObject {
                            put("name", n); put("realname", n); put("playcount", "0")
                            put("url", userUrl(n)); put("image", img(""))
                        })
                    }
                })
            })
        }
    }

    private suspend fun searchUsers(q: String): JsonElement {
        val d = get("/1/search/users/", mapOf("search_term" to q))
        val users = d?.get("users").asItems().mapNotNull { it.asObject() }
        return buildJsonObject {
            put("results", buildJsonObject {
                put("usermatches", buildJsonObject {
                    put("user", buildJsonArray {
                        for (u in users) {
                            val n = u["user_name"].text()
                            add(buildJsonObject { put("name", n); put("realname", n); put("url", userUrl(n)); put("image", img("")) })
                        }
                    })
                })
            })
        }
    }

    private suspend fun chartArtists(limit: Int): JsonElement {
        val l = ListenBrainzService.sitewide("artists", "week", limit)
        return buildJsonObject {
            put("artists", buildJsonObject {
                put("artist", buildJsonArray {
                    for (e in l) add(buildJsonObject {
                        put("name", e.name); put("playcount", "${e.listens}"); put("listeners", "${e.listens}")
                        put("url", ""); put("image", img(e.imageUrl))
                    })
                })
            })
        }
    }

    private suspend fun chartTracks(limit: Int): JsonElement {
        val l = ListenBrainzService.sitewide("tracks", "week", limit)
        return buildJsonObject {
            put("tracks", buildJsonObject {
                put("track", buildJsonArray {
                    for (e in l) add(buildJsonObject {
                        put("name", e.name); put("playcount", "${e.listens}"); put("listeners", "${e.listens}")
                        put("artist", buildJsonObject { put("name", e.artist) })
                        put("url", ""); put("image", img(e.imageUrl))
                    })
                })
            })
        }
    }

    // ── MusicBrainz (one request per 1.1 s, as they ask) ─────────────────────

    private suspend fun mb(path: String, q: Map<String, String>): JsonObject? {
        val key = "$path?" + q.entries.joinToString("&") { "${it.key}=${it.value}" }
        withContext(serial) { mbCache[key] }?.let { return it }
        return mbGate.withLock {
            withContext(serial) { mbCache[key] }?.let { return@withLock it }
            for (attempt in 0 until 2) {
                val wait = nowMillis() - mbLast
                if (wait < 1100) delay(1100 - wait)
                mbLast = nowMillis()
                try {
                    val res = ApiHttp.get(
                        ApiHttp.url("musicbrainz.org", "/ws/2/$path", q + ("fmt" to "json")),
                        headers = mapOf("Accept" to "application/json"),
                        timeoutMs = TIMEOUT_MS,
                    )
                    if (res.status == 503 || res.status == 429) {
                        delay(1500)
                        continue
                    }
                    if (res.status != 200) return@withLock null
                    val body = ApiHttp.decodeJsonAsync(res).asObject() ?: return@withLock null
                    withContext(serial) { mbCache[key] = body }
                    return@withLock body
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    if (attempt == 1) return@withLock null
                }
            }
            null
        }
    }

    private val luceneSpecial = Regex("([+\\-!(){}\\[\\]^\"~*?:\\\\/]|&&|\\|\\|)")

    private fun esc(s: String): String = luceneSpecial.replace(s) { "\\" + it.value }

    private fun phrase(s: String): String = s.replace("\\", "\\\\").replace("\"", "\\\"")

    private fun query(q: String, fields: List<String>): String {
        val toks = q.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        val parts = ArrayList<String>()
        for ((n, tok) in toks.withIndex()) {
            var t = esc(tok.lowercase())
            if (n == toks.size - 1 && tok.length >= 3) t = "$t*"
            parts.add("+(" + fields.joinToString(" ") { "$it:$t" } + ")")
        }
        return parts.joinToString(" ")
    }

    private fun credit(ac: JsonElement?): String = ac.asItems().joinToString("") { it.asObject()?.get("name").text() }

    private suspend fun artistId(name: String, mbid: String?): String? {
        if (!mbid.isNullOrEmpty()) return mbid
        if (name.isEmpty()) return null
        val clean = name.replace("\"", "")
        val d = mb("artist", mapOf("query" to "artist:\"$clean\"", "limit" to "1"))
        return d?.get("artists").asItems().firstOrNull()?.asObject()?.get("id")?.text()
    }

    private fun tagList(tags: List<JsonElement>): JsonArray {
        val sorted = tags.mapNotNull { it.asObject() }.sortedByDescending { i(it["count"]) }
        val seen = HashSet<String>()
        return buildJsonArray {
            for (t in sorted) {
                val n = t["name"].text()
                if (seen.add(n.lowercase())) add(buildJsonObject { put("name", n); put("url", "") })
                if (seen.size >= 8) break
            }
        }
    }

    private suspend fun artistTags(name: String, mbid: String?): JsonArray = try {
        val id = artistId(name, mbid)
        if (id == null) JsonArray(emptyList()) else {
            val d = mb("artist/$id", mapOf("inc" to "tags+genres"))
            tagList(d?.get("genres").asItems() + d?.get("tags").asItems())
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        JsonArray(emptyList())
    }

    private suspend fun popularity(kind: String, mbid: String): Pair<String, String> {
        val none = "0" to "0"
        if (mbid.isEmpty()) return none
        val key = "$kind|$mbid"
        withContext(serial) { popularity[key] }?.let { return it }
        return try {
            val field = kind.replace('-', '_')
            val body = buildJsonObject { put("${field}_mbids", buildJsonArray { add(JsonPrimitive(mbid)) }) }
            val res = ApiHttp.postJson(ApiHttp.url(LB_HOST, "/1/popularity/$kind"), body.toString(), timeoutMs = TIMEOUT_MS)
            if (res.status != 200) return none
            val m = ApiHttp.decodeJsonAsync(res).asArray()?.firstOrNull()?.asObject() ?: return none
            val r = "${i(m["total_listen_count"])}" to "${i(m["total_user_count"])}"
            withContext(serial) { popularity[key] = r }
            r
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            none
        }
    }

    private suspend fun artistInfo(name: String, mbid: String?): JsonElement {
        var id = mbid ?: ""
        if (id.isEmpty() && name.isNotEmpty()) {
            try {
                val r = mb("artist", mapOf("query" to "artist:\"${phrase(name)}\"", "limit" to "1"))
                r?.get("artists").asItems().firstOrNull()?.asObject()?.let { id = it["id"].text() }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
        val pop = popularity("artist", id)
        val tags = artistTags(name, mbid)
        return buildJsonObject {
            put("artist", buildJsonObject {
                put("stats", buildJsonObject { put("listeners", pop.second); put("playcount", pop.first) })
                put("name", name)
                put("mbid", id)
                put("url", if (id.isEmpty()) "" else "https://musicbrainz.org/artist/$id")
                put("tags", buildJsonObject { put("tag", tags) })
                put("similar", buildJsonObject { put("artist", JsonArray(emptyList())) })
                put("bio", buildJsonObject { put("summary", ""); put("content", "") })
            })
        }
    }

    private fun matches(key: String, sub: String, items: JsonArray, total: Int): JsonObject = buildJsonObject {
        put("results", buildJsonObject {
            put("${key}matches", buildJsonObject { put(sub, items) })
            put("opensearch:totalResults", "$total")
        })
    }

    private suspend fun mbSearchArtists(q: String, limit: Int, page: Int): JsonElement {
        val query = query(q, listOf("artist", "alias"))
        if (query.isEmpty()) return matches("artist", "artist", JsonArray(emptyList()), 0)
        val d = mb("artist", mapOf("query" to query, "limit" to "$limit", "offset" to "${(page - 1) * limit}"))
        val items = buildJsonArray {
            for (a in d?.get("artists").asItems().mapNotNull { it.asObject() }) add(buildJsonObject {
                put("name", a["name"].text()); put("mbid", a["id"].text()); put("url", "")
                put("listeners", "0"); put("image", img(""))
            })
        }
        return matches("artist", "artist", items, i(d?.get("count")))
    }

    private suspend fun mbSearchAlbums(q: String, limit: Int, page: Int): JsonElement {
        val query = query(q, listOf("releasegroup", "artist"))
        if (query.isEmpty()) return matches("album", "album", JsonArray(emptyList()), 0)
        val d = mb("release-group", mapOf("query" to query, "limit" to "$limit", "offset" to "${(page - 1) * limit}"))
        val items = buildJsonArray {
            for (a in d?.get("release-groups").asItems().mapNotNull { it.asObject() }) add(buildJsonObject {
                put("name", a["title"].text()); put("artist", credit(a["artist-credit"]))
                put("mbid", a["id"].text()); put("url", "")
                put("image", img("https://coverartarchive.org/release-group/${a["id"].text()}/front-250"))
            })
        }
        return matches("album", "album", items, i(d?.get("count")))
    }

    private suspend fun mbSearchTracks(q: String, limit: Int, page: Int): JsonElement {
        val query = query(q, listOf("recording", "artist"))
        if (query.isEmpty()) return matches("track", "track", JsonArray(emptyList()), 0)
        val d = mb("recording", mapOf("query" to query, "limit" to "$limit", "offset" to "${(page - 1) * limit}"))
        val items = buildJsonArray {
            for (t in d?.get("recordings").asItems().mapNotNull { it.asObject() }) add(buildJsonObject {
                put("name", t["title"].text()); put("artist", credit(t["artist-credit"]))
                put("mbid", t["id"].text()); put("url", ""); put("listeners", "0"); put("image", img(""))
            })
        }
        return matches("track", "track", items, i(d?.get("count")))
    }

    private suspend fun similar(name: String, mbid: String?, limit: Int): JsonElement {
        val empty = buildJsonObject { put("similarartists", buildJsonObject { put("artist", JsonArray(emptyList())) }) }
        return try {
            val id = artistId(name, mbid) ?: return empty
            val d = getAny("/similar-artists/json", mapOf("artist_mbids" to id, "algorithm" to SIM_ALGO), "labs.api.listenbrainz.org")
            val list = d.asArray()?.mapNotNull { it.asObject() }?.filter { it["artist_mbid"].text() != id }?.take(limit) ?: emptyList()
            val top = maxOf(1, list.maxOfOrNull { i(it["score"]) } ?: 1)
            buildJsonObject {
                put("similarartists", buildJsonObject {
                    put("artist", buildJsonArray {
                        for (a in list) add(buildJsonObject {
                            put("name", a["name"].text()); put("mbid", a["artist_mbid"].text()); put("url", "")
                            put("image", img(""))
                            val m = i(a["score"]).toDouble() / top
                            put("match", "${(m * 1000).toInt() / 1000.0}")
                        })
                    })
                })
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            empty
        }
    }

    private fun popList(d: JsonElement?, key: String): List<JsonObject> {
        val list = d.asArray() ?: d.asObject()?.get(key).asArray() ?: return emptyList()
        return list.mapNotNull { it.asObject() }
    }

    private suspend fun artistTopTracks(name: String, mbid: String?, limit: Int): JsonElement {
        val empty = buildJsonObject { put("toptracks", buildJsonObject { put("track", JsonArray(emptyList())) }) }
        return try {
            val id = artistId(name, mbid)
            val d = if (id == null) null else getAny("/1/popularity/top-recordings-for-artist/$id", host = LB_HOST)
            buildJsonObject {
                put("toptracks", buildJsonObject {
                    put("track", buildJsonArray {
                        for (t in popList(d, "recordings").take(limit)) add(buildJsonObject {
                            put("name", t["recording_name"].text()); put("mbid", t["recording_mbid"].text())
                            put("playcount", "${i(t["total_listen_count"])}"); put("listeners", "${i(t["total_user_count"])}")
                            put("artist", buildJsonObject { put("name", t["artist_name"].text().ifEmpty { name }); put("mbid", id ?: "") })
                            put("url", ""); put("duration", "0")
                            put("image", img(cover(t["caa_id"], t["caa_release_mbid"])))
                        })
                    })
                })
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            empty
        }
    }

    private suspend fun artistTopAlbums(name: String, mbid: String?, limit: Int): JsonElement {
        val empty = buildJsonObject { put("topalbums", buildJsonObject { put("album", JsonArray(emptyList())) }) }
        return try {
            val id = artistId(name, mbid)
            val d = if (id == null) null else getAny("/1/popularity/top-release-groups-for-artist/$id", host = LB_HOST)
            buildJsonObject {
                put("topalbums", buildJsonObject {
                    put("album", buildJsonArray {
                        for (a in popList(d, "release_groups").take(limit)) add(buildJsonObject {
                            put("name", a["release_group_name"].text()); put("mbid", a["release_group_mbid"].text())
                            put("playcount", "${i(a["total_listen_count"])}")
                            put("artist", buildJsonObject { put("name", a["artist_name"].text().ifEmpty { name }); put("mbid", id ?: "") })
                            put("url", "")
                            put("image", img(cover(a["caa_id"], a["caa_release_mbid"])))
                        })
                    })
                })
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            empty
        }
    }

    private suspend fun albumInfo(album: String, artist: String, mbid: String?): JsonElement {
        fun shell(image: String = ""): JsonObject = buildJsonObject {
            put("album", buildJsonObject {
                put("name", album); put("artist", artist); put("url", ""); put("mbid", mbid ?: "")
                put("image", img(image))
                put("tags", buildJsonObject { put("tag", JsonArray(emptyList())) })
                put("tracks", buildJsonObject { put("track", JsonArray(emptyList())) })
            })
        }
        return try {
            var rg = mbid ?: ""
            if (rg.isEmpty()) {
                if (album.isEmpty()) return shell()
                val q = "releasegroup:\"${phrase(album)}\"" + if (artist.isEmpty()) "" else " AND artist:\"${phrase(artist)}\""
                val s = mb("release-group", mapOf("query" to q, "limit" to "1"))
                rg = s?.get("release-groups").asItems().firstOrNull()?.asObject()?.get("id").text()
                if (rg.isEmpty()) return shell()
            }
            val cover = "https://coverartarchive.org/release-group/$rg/front-500"
            val d = mb("release-group/$rg", mapOf("inc" to "artist-credits+tags+genres+releases")) ?: return shell(cover)
            val by = credit(d["artist-credit"])
            val artistName = by.ifEmpty { artist }

            val rels = d["releases"].asItems().mapNotNull { it.asObject() }.sortedWith(
                compareBy<JsonObject>({ if (it["status"].text() == "Official") 0 else 1 }, { it["date"].text().isEmpty() }, { it["date"].text() }),
            )
            val tracks = ArrayList<JsonObject>()
            if (rels.isNotEmpty()) {
                val r = mb("release/${rels.first()["id"].text()}", mapOf("inc" to "recordings"))
                var n = 0
                for (m in r?.get("media").asItems().mapNotNull { it.asObject() }) {
                    for (t in m["tracks"].asItems().mapNotNull { it.asObject() }) {
                        n++
                        tracks.add(buildJsonObject {
                            put("name", t["title"].text()); put("url", "")
                            put("duration", "${i(t["length"]) / 1000}")
                            put("artist", buildJsonObject { put("name", artistName) })
                            put("@attr", rank(n))
                        })
                    }
                }
            }
            val pop = popularity("release-group", rg)
            buildJsonObject {
                put("album", buildJsonObject {
                    put("name", d["title"].text().ifEmpty { album })
                    put("artist", artistName); put("mbid", rg)
                    put("url", "https://musicbrainz.org/release-group/$rg")
                    put("image", img(cover)); put("listeners", pop.second); put("playcount", pop.first)
                    put("tags", buildJsonObject { put("tag", tagList(d["genres"].asItems() + d["tags"].asItems())) })
                    put("tracks", buildJsonObject { put("track", buildJsonArray { tracks.forEach { add(it) } }) })
                })
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            shell()
        }
    }

    private suspend fun trackInfo(track: String, artist: String): JsonElement {
        fun shell(): JsonObject = buildJsonObject {
            put("track", buildJsonObject {
                put("name", track)
                put("artist", buildJsonObject { put("name", artist) })
                put("toptags", buildJsonObject { put("tag", JsonArray(emptyList())) })
            })
        }
        return try {
            if (track.isEmpty()) return shell()
            val q = "recording:\"${phrase(track)}\"" + if (artist.isEmpty()) "" else " AND artist:\"${phrase(artist)}\""
            val s = mb("recording", mapOf("query" to q, "limit" to "1"))
            val t = s?.get("recordings").asItems().firstOrNull()?.asObject() ?: return shell()
            val by = credit(t["artist-credit"])
            val rels = t["releases"].asItems().mapNotNull { it.asObject() }
            val pop = popularity("recording", t["id"].text())
            buildJsonObject {
                put("track", buildJsonObject {
                    put("name", t["title"].text().ifEmpty { track })
                    put("mbid", t["id"].text())
                    put("url", "https://musicbrainz.org/recording/${t["id"].text()}")
                    put("duration", "${i(t["length"])}")
                    put("listeners", pop.second); put("playcount", pop.first)
                    put("artist", buildJsonObject { put("name", by.ifEmpty { artist }); put("mbid", "") })
                    if (rels.isNotEmpty()) put("album", buildJsonObject {
                        put("title", rels.first()["title"].text()); put("artist", by.ifEmpty { artist })
                        put("image", img("https://coverartarchive.org/release/${rels.first()["id"].text()}/front-250"))
                    })
                    put("toptags", buildJsonObject { put("tag", tagList(t["tags"].asItems())) })
                })
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            shell()
        }
    }
}
