package com.sanobld.laststats.data.remote

import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.Service
import com.sanobld.laststats.core.nowMillis
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.TealSaved
import com.sanobld.laststats.data.local.TealStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Lets the whole app work with teal.fm. The plays are downloaded once, then only the new ones, and
 * every total and top list is counted on the device. Facts about artists, albums and songs come from
 * the same open sources as with ListenBrainz.
 */
object TealAdapter : LbHandler {
    private const val TTL_MS = 60_000L
    /** The unfinished download is saved every so many pages, so it can resume. */
    private const val SAVE_EVERY = 25

    fun install() = LbRouting.register(Service.TEAL, this)

    private val lock = Mutex()
    private val accounts = HashMap<String, TealAccount>()
    private var loadedDid = ""
    private var saved = TealSaved()
    private var fetchedAt = 0L
    private var profile: Pair<String, TealProfile?>? = null

    /** Forgets the plays kept on the device: the next read downloads everything again. */
    suspend fun reset() = lock.withLock {
        TealStore.clearAll()
        saved = TealSaved()
        loadedDid = ""
        fetchedAt = 0L
    }

    /** The saved account when [user] is it (no request), else looked up on the network. */
    private suspend fun account(user: String): TealAccount {
        val s = AppContainer.instanceOrNull?.settings
        val handle = s?.get(Prefs.tealHandle).orEmpty()
        val did = s?.get(Prefs.tealDid).orEmpty()
        val pds = s?.get(Prefs.tealPds).orEmpty()
        if (did.isNotEmpty() && pds.isNotEmpty() && (user.isEmpty() || user.equals(handle, ignoreCase = true) || user == did)) {
            return TealAccount(handle, did, pds)
        }
        accounts[user.lowercase()]?.let { return it }
        return TealRepo.resolve(user).also { accounts[user.lowercase()] = it }
    }

    private fun keyOf(p: TealPlay) = "${p.ts}|${p.track.lowercase()}|${p.artist.lowercase()}"

    /**
     * Every play of [acc], newest first. [onProgress] gets the number loaded so far. When the network
     * fails the plays already on the device are returned, unless there are none yet.
     */
    private suspend fun plays(acc: TealAccount, onProgress: ((Int) -> Unit)? = null, force: Boolean = false): List<TealPlay> =
        lock.withLock {
            withContext(Dispatchers.Default) {
                if (loadedDid != acc.did) {
                    saved = TealStore.load(acc.did)
                    loadedDid = acc.did
                    fetchedAt = 0L
                }
                if (!force && nowMillis() - fetchedAt < TTL_MS) return@withContext saved.plays

                val known = HashMap<String, TealPlay>(saved.plays.size * 2)
                for (p in saved.plays) known[keyOf(p)] = p
                val complete = saved.complete.toMutableList()
                val cursors = saved.cursors.toMutableMap()
                fun keep(syncedAt: Long) {
                    saved = TealSaved(known.values.sortedByDescending { it.ts }, complete.toList(), cursors.toMap(), syncedAt)
                    TealStore.save(acc.did, saved)
                }
                try {
                    for (collection in TealRepo.PLAY_COLLECTIONS) {
                        val done = collection in complete
                        var cursor = if (done) null else cursors[collection]
                        var pages = 0
                        while (true) {
                            val (rows, next) = TealRepo.page(acc, collection, cursor)
                            var added = 0
                            for (p in rows) if (known.put(keyOf(p), p) == null) added++
                            onProgress?.invoke(known.size)
                            // Already downloaded once: stop at the first page with nothing new
                            if (next == null || (done && added == 0)) break
                            cursor = next
                            if (!done) {
                                cursors[collection] = next
                                if (++pages % SAVE_EVERY == 0) keep(saved.syncedAt)
                            }
                        }
                        if (!done) {
                            complete.add(collection)
                            cursors.remove(collection)
                        }
                    }
                    keep(nowMillis())
                    fetchedAt = nowMillis()
                    NetStatus.clear()
                } catch (e: CancellationException) {
                    keep(saved.syncedAt)
                    throw e
                } catch (e: Exception) {
                    keep(saved.syncedAt)
                    if (saved.complete.size < TealRepo.PLAY_COLLECTIONS.size) {
                        throw Exception("${tx("teal_err_net")}\nCode: ${e.message.orEmpty().take(100)}")
                    }
                    NetStatus.report(tx("teal_err_net"))
                }
                saved.plays
            }
        }

    /** Full history download, used by the history sync. */
    suspend fun fetchRange(user: String, fromTs: Long? = null, toTs: Long? = null, onProgress: ((Int) -> Unit)? = null): List<LbListenRow> =
        plays(account(user), onProgress)
            .filter { (fromTs == null || it.ts >= fromTs) && (toTs == null || it.ts <= toTs) }
            .map { LbListenRow(it.ts, it.track, it.artist, it.album) }

    // ── Last.fm shaped answers ───────────────────────────────────────────────

    override suspend fun call(params: Map<String, String>, username: String): JsonElement {
        val method = params["method"].orEmpty()
        val user = params["user"]?.takeIf { it.isNotEmpty() } ?: username
        val limit = params["limit"]?.toIntOrNull() ?: 50
        val page = (params["page"]?.toIntOrNull() ?: 1).coerceAtLeast(1)
        return when (method) {
            "user.getInfo" -> userInfo(account(user))
            "user.getTopArtists" -> top(account(user), Kind.Artists, params["period"], limit, page)
            "user.getTopAlbums" -> top(account(user), Kind.Albums, params["period"], limit, page)
            "user.getTopTracks" -> top(account(user), Kind.Tracks, params["period"], limit, page)
            "user.getRecentTracks" -> recent(account(user), limit, page, params["from"]?.toLongOrNull(), params["to"]?.toLongOrNull())
            "user.getLovedTracks" -> buildJsonObject {
                put("lovedtracks", buildJsonObject {
                    put("track", JsonArray(emptyList()))
                    put("@attr", buildJsonObject { put("user", user); put("total", "0") })
                })
            }
            "user.getFriends" -> buildJsonObject { put("friends", buildJsonObject { put("user", JsonArray(emptyList())) }) }
            // No search by name on teal.fm: a full handle finds its account
            "user.search" -> search(params["user"].orEmpty())
            // Nothing here is about the person: the open sources answer, as for ListenBrainz
            else -> LbAdapter.lb.call(params, username)
        }
    }

    override suspend fun callSigned(params: Map<String, String>, token: String): JsonElement =
        throw Exception(tx("svc_no_love", mapOf("s" to Service.TEAL.label)))

    private suspend fun search(query: String): JsonElement {
        val found = if (!query.trim().removePrefix("@").contains('.')) null else try {
            TealRepo.resolve(query)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
        val p = found?.let { TealRepo.profile(it.did) }
        return buildJsonObject {
            put("results", buildJsonObject {
                put("usermatches", buildJsonObject {
                    put("user", buildJsonArray {
                        if (found != null) add(buildJsonObject {
                            put("name", found.handle)
                            put("realname", p?.displayName?.takeIf { it.isNotBlank() } ?: found.handle)
                            put("url", Service.TEAL.profileUrl(found.handle))
                            put("image", img(p?.avatar.orEmpty()))
                        })
                    })
                })
            })
        }
    }

    private fun img(url: String): JsonArray = buildJsonArray {
        for (size in listOf("small", "medium", "large", "extralarge")) {
            add(buildJsonObject { put("#text", url); put("size", size) })
        }
    }

    private fun cover(mbid: String) = if (mbid.isEmpty()) "" else "https://coverartarchive.org/release/$mbid/front-250"

    private suspend fun userInfo(acc: TealAccount): JsonElement {
        val all = plays(acc)
        val p = profile?.takeIf { it.first == acc.did }?.second
            ?: TealRepo.profile(acc.did).also { profile = acc.did to it }
        return withContext(Dispatchers.Default) {
            val artists = HashSet<String>()
            val albums = HashSet<String>()
            val tracks = HashSet<String>()
            var first = 0L
            for (r in all) {
                val a = r.artist.lowercase()
                artists.add(a)
                tracks.add("$a|${r.track.lowercase()}")
                if (r.album.isNotEmpty()) albums.add("$a|${r.album.lowercase()}")
                if (first == 0L || r.ts < first) first = r.ts
            }
            buildJsonObject {
                put("user", buildJsonObject {
                    put("name", acc.handle)
                    put("realname", p?.displayName?.takeIf { it.isNotBlank() } ?: acc.handle)
                    put("url", Service.TEAL.profileUrl(acc.handle))
                    put("playcount", "${all.size}")
                    put("country", "")
                    put("artist_count", "${artists.size}")
                    put("album_count", "${albums.size}")
                    put("track_count", "${tracks.size}")
                    put("registered", buildJsonObject { put("unixtime", "$first"); put("#text", "$first") })
                    put("image", img(p?.avatar.orEmpty()))
                })
            }
        }
    }

    private enum class Kind { Artists, Albums, Tracks }

    private class Count(var name: String, var artist: String) {
        var n = 0
        var mbid = ""
        var duration = 0
    }

    private fun cutoff(period: String?): Long {
        val days = when (period) {
            "7day" -> 7
            "1month" -> 30
            "3month" -> 91
            "6month" -> 182
            "12month" -> 365
            else -> return 0L
        }
        return nowMillis() / 1000 - days * 86_400L
    }

    private fun paged(user: String, page: Int, perPage: Int, total: Int): JsonObject = buildJsonObject {
        put("user", user)
        put("page", "$page")
        put("perPage", "$perPage")
        put("total", "$total")
        put("totalPages", "${if (total == 0 || perPage <= 0) 0 else (total + perPage - 1) / perPage}")
    }

    private suspend fun top(acc: TealAccount, kind: Kind, period: String?, limit: Int, page: Int): JsonElement {
        val all = plays(acc)
        return withContext(Dispatchers.Default) {
            val from = cutoff(period)
            val counts = HashMap<String, Count>()
            for (r in all) {
                if (r.ts < from) continue
                val name = when (kind) {
                    Kind.Artists -> r.artist
                    Kind.Albums -> r.album
                    Kind.Tracks -> r.track
                }
                if (name.isEmpty()) continue
                val key = if (kind == Kind.Artists) name.lowercase() else "${r.artist.lowercase()}|${name.lowercase()}"
                val c = counts.getOrPut(key) { Count(name, r.artist) }
                c.n++
                if (c.mbid.isEmpty()) c.mbid = r.releaseMbid
                if (c.duration == 0) c.duration = r.duration
            }
            val sorted = counts.values.sortedWith(compareByDescending<Count> { it.n }.thenBy { it.name.lowercase() })
            val part = sorted.drop((page - 1) * limit).take(limit)
            val (root, item) = when (kind) {
                Kind.Artists -> "topartists" to "artist"
                Kind.Albums -> "topalbums" to "album"
                Kind.Tracks -> "toptracks" to "track"
            }
            buildJsonObject {
                put(root, buildJsonObject {
                    put(item, buildJsonArray {
                        part.forEachIndexed { i, c ->
                            add(buildJsonObject {
                                put("name", c.name)
                                put("mbid", "")
                                put("playcount", "${c.n}")
                                put("url", "")
                                if (kind != Kind.Artists) put("artist", buildJsonObject { put("name", c.artist); put("mbid", "") })
                                if (kind == Kind.Tracks) put("duration", "${c.duration}")
                                put("image", img(if (kind == Kind.Artists) "" else cover(c.mbid)))
                                put("@attr", buildJsonObject { put("rank", "${(page - 1) * limit + i + 1}") })
                            })
                        }
                    })
                    put("@attr", paged(acc.handle, page, limit, sorted.size))
                })
            }
        }
    }

    private val months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

    private fun date(ts: Long): String {
        val d = Instant.fromEpochSeconds(ts).toLocalDateTime(TimeZone.UTC)
        fun two(v: Int) = v.toString().padStart(2, '0')
        return "${d.dayOfMonth} ${months[d.monthNumber - 1]} ${d.year}, ${two(d.hour)}:${two(d.minute)}"
    }

    private fun trackJson(p: TealPlay, playing: Boolean = false): JsonObject = buildJsonObject {
        put("name", p.track)
        put("mbid", "")
        put("url", "")
        put("artist", buildJsonObject { put("#text", p.artist); put("name", p.artist); put("mbid", "") })
        put("album", buildJsonObject { put("#text", p.album); put("mbid", "") })
        put("image", img(cover(p.releaseMbid)))
        if (playing) put("@attr", buildJsonObject { put("nowplaying", "true") })
        else put("date", buildJsonObject { put("uts", "${p.ts}"); put("#text", date(p.ts)) })
    }

    private suspend fun recent(acc: TealAccount, limit: Int, page: Int, from: Long?, to: Long?): JsonElement {
        val all = plays(acc)
        val list = if (from == null && to == null) all
        else all.filter { (from == null || it.ts >= from) && (to == null || it.ts <= to) }
        val part = list.drop((page - 1) * limit).take(limit)
        var now: TealPlay? = null
        if (page == 1 && from == null && to == null) {
            try {
                now = TealRepo.nowPlaying(acc, nowMillis() / 1000)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
        return buildJsonObject {
            put("recenttracks", buildJsonObject {
                put("track", buildJsonArray {
                    // A count request (one row over a range) reads only the total
                    if (!(from != null && to != null && limit == 1)) {
                        now?.let { add(trackJson(it, playing = true)) }
                        part.forEach { add(trackJson(it)) }
                    }
                })
                put("@attr", paged(acc.handle, page, limit, list.size))
            })
        }
    }
}
