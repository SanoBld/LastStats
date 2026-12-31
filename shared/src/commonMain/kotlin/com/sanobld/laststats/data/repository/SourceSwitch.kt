package com.sanobld.laststats.data.repository

import com.sanobld.laststats.core.Service
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.DataCache
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.ScrobblesStore
import com.sanobld.laststats.data.local.SettingsStore
import com.sanobld.laststats.data.local.hasMetadata
import com.sanobld.laststats.data.model.Scrobble
import com.sanobld.laststats.data.remote.ApiHttp
import com.sanobld.laststats.data.remote.LastFmService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.math.abs

/** What to do with the saved history when the person changes the main service. */
enum class SwitchChoice { Transfer, Merge, Fresh }

/**
 * Changing the main service while a history is saved on the device.
 * Transfer: send it to ListenBrainz or Sonosphere and keep it. Merge: keep it and add the new service (Last.fm wins on conflict).
 * Fresh: delete it. Nothing is deleted unless the person picks Fresh. The screen that asks is in the UI layer.
 */
object SourceSwitch {
    private const val LB_MIN_TS = 1_033_430_400L
    private const val BATCH = 500
    private const val MAX_RETRIES = 6
    private const val SAME_PLAY_SECONDS = 30L

    /** The services that accept a history sent to them. */
    private fun submitUrl(service: Service): String? = when (service) {
        Service.LB -> "https://api.listenbrainz.org/1/submit-listens"
        Service.SONO -> "https://sonosphere.fm/1/submit-listens"
        Service.LFM, Service.TEAL -> null
    }

    fun accepts(service: Service): Boolean = submitUrl(service) != null

    /** Which service the saved history came from. */
    private fun cacheService(settings: SettingsStore, from: Service): Service {
        val marker = settings.get(Prefs.cacheSource)
        return Service.entries.firstOrNull { it.id == marker } ?: from
    }

    fun mark(settings: SettingsStore, service: Service) {
        settings.put(Prefs.cacheSource, service.id)
    }

    /**
     * Call after a successful sign in, once the credentials are saved and [com.sanobld.laststats.core.DataSource] switched.
     * [from] is the service that was active before. Returns how many saved scrobbles need a decision,
     * or 0 when nothing has to be asked (the marker is already updated in that case).
     */
    suspend fun begin(settings: SettingsStore, from: Service, to: Service): Int {
        ScrobblesStore.init()
        val count = ScrobblesStore.getTotalScrobbleCount()
        if (count == 0 || cacheService(settings, from) == to) {
            mark(settings, to)
            return 0
        }
        return count
    }

    /**
     * Carries out the choice. [apiKey] is the Last.fm key, the token or the DID of the new service.
     * [onStatus] gets the text of the busy dialog. Returns false when a transfer failed (the local data is kept).
     */
    suspend fun complete(
        settings: SettingsStore,
        choice: SwitchChoice,
        from: Service,
        to: Service,
        username: String,
        apiKey: String,
        onStatus: (String) -> Unit,
    ): Boolean {
        val old = cacheService(settings, from)
        var ok = true
        when (choice) {
            SwitchChoice.Fresh -> ScrobblesStore.clear()
            SwitchChoice.Transfer -> ok = submitUrl(to)?.let { transfer(it, apiKey, onStatus) } ?: false
            SwitchChoice.Merge -> merge(oldIsLfm = old == Service.LFM, to = to, username = username, apiKey = apiKey, onStatus = onStatus)
        }
        // Data of the old service must not be shown any more.
        DataCache.clear()
        settings.put(Prefs.cacheOwner, username.trim().lowercase())
        mark(settings, to)
        return ok
    }

    // ── Transfer ─────────────────────────────────────────────

    private suspend fun transfer(url: String, token: String, onStatus: (String) -> Unit): Boolean {
        onStatus(tx("sw_sending", mapOf("done" to "0", "total" to "…")))
        return try {
            submit(url, ScrobblesStore.allRecords(), token) { done, total ->
                onStatus(tx("sw_sending", mapOf("done" to "$done", "total" to "$total")))
            }
            true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    /** The listens ListenBrainz accepts: complete ones, not older than its minimum, oldest first. */
    fun submittable(records: List<Scrobble>): List<Scrobble> =
        records.filter { it.hasMetadata && it.ts >= LB_MIN_TS }.sortedBy { it.ts }

    /** JSON body of one import batch. */
    fun importBody(chunk: List<Scrobble>): String {
        val payload: JsonArray = buildJsonArray {
            for (r in chunk) {
                add(
                    buildJsonObject {
                        put("listened_at", r.ts)
                        put(
                            "track_metadata",
                            buildJsonObject {
                                put("artist_name", r.artist)
                                put("track_name", r.track)
                                if (r.album.isNotEmpty()) put("release_name", r.album)
                            },
                        )
                    },
                )
            }
        }
        val body: JsonObject = buildJsonObject {
            put("listen_type", JsonPrimitive("import"))
            put("payload", payload)
        }
        return body.toString()
    }

    private suspend fun submit(url: String, records: List<Scrobble>, token: String, onProgress: (done: Int, total: Int) -> Unit) {
        val list = submittable(records)
        var done = 0
        for (from in list.indices step BATCH) {
            val chunk = list.subList(from, minOf(from + BATCH, list.size))
            val body = importBody(chunk)
            var attempts = 0
            while (true) {
                val res = ApiHttp.postJson(
                    url,
                    body,
                    headers = mapOf("Authorization" to "Token $token"),
                    timeoutMs = 60_000L,
                )
                if (res.status == 200) break
                if (res.status == 429 && attempts < MAX_RETRIES) {
                    val wait = (res.header("x-ratelimit-reset-in")?.toIntOrNull() ?: 10).coerceIn(1, 60)
                    delay(wait * 1000L)
                    attempts++
                    continue
                }
                throw Exception("HTTP ${res.status}")
            }
            done += chunk.size
            onProgress(done, list.size)
        }
    }

    // ── Merge ────────────────────────────────────────────────────────────────

    private fun yearOf(ts: Long): Int = Instant.fromEpochSeconds(ts).toLocalDateTime(TimeZone.currentSystemDefault()).year

    private suspend fun merge(oldIsLfm: Boolean, to: Service, username: String, apiKey: String, onStatus: (String) -> Unit) {
        onStatus(tx("sw_merging", mapOf("year" to "…")))
        try {
            val old = HashMap<Int, List<Scrobble>>()
            for (y in ScrobblesStore.getCachedYears()) old[y] = ScrobblesStore.getRecords(y).orEmpty().toList()
            val service = LastFmService(apiKey = apiKey, username = username, route = to.id)
            val nowYear = yearOf(Clock.System.now().epochSeconds)
            var start = old.keys.minOrNull() ?: nowYear
            try {
                val reg = service.getUserInfo()?.registeredAt ?: 0L
                if (reg > 0L) start = minOf(start, yearOf(reg))
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // The start year of the saved data is used.
            }
            for (y in start..nowYear) {
                onStatus(tx("sw_merging", mapOf("year" to "$y")))
                ScrobblesRepository.loadYear(y, service, force = true)
                val prev = old[y].orEmpty()
                if (prev.isEmpty()) continue
                val fresh = ScrobblesStore.getRecords(y).orEmpty()
                // Last.fm entries go first so they win conflicts.
                val merged = if (oldIsLfm) union(prev, fresh) else union(fresh, prev)
                ScrobblesStore.setYear(y, merged, complete = ScrobblesStore.isYearComplete(y))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // The saved data stays (the union above is done year by year).
        }
    }

    private fun keyOf(r: Scrobble) = "${r.artist.trim().lowercase()}|${r.track.trim().lowercase()}"

    /** All of [lfm] plus the records of [lb] that are not duplicates, oldest first. */
    fun union(lfm: List<Scrobble>, lb: List<Scrobble>): List<Scrobble> {
        val out = ArrayList<Scrobble>(lfm)
        val times = HashSet<Long>()
        val byKey = HashMap<String, MutableList<Long>>()
        for (r in lfm) {
            times.add(r.ts)
            byKey.getOrPut(keyOf(r)) { ArrayList() }.add(r.ts)
        }
        for (r in lb) {
            if (times.contains(r.ts)) continue
            val same = byKey[keyOf(r)]
            if (same != null && same.any { abs(it - r.ts) <= SAME_PLAY_SECONDS }) continue
            out.add(r)
        }
        out.sortBy { it.ts }
        return out
    }
}
