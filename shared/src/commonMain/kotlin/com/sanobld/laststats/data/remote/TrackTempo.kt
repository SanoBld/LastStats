package com.sanobld.laststats.data.remote

import com.sanobld.laststats.core.parseJson
import com.sanobld.laststats.core.path
import com.sanobld.laststats.core.text
import com.sanobld.laststats.data.local.DataCache
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * Tempo (BPM) of a song, from Deezer's public catalogue (`/track/{id}`, no key).
 *
 * Deezer only knows it for about one song in two (0 otherwise): the app then keeps the tempo it reads
 * from the 30 s preview itself (see analyzeMp3Pulse). Answers stay on the device 90 days ("track_bpm"
 * in DataCache), "0" included, so a song is asked once; a network failure is not kept.
 */
object TrackTempo {
    private const val KEY = "track_bpm_v1"
    private val lock = Mutex()
    private val mem = HashMap<String, Double>()
    private var loaded = false

    /** BPM of the Deezer track [deezerId], or null when Deezer does not know it (or cannot be reached). */
    suspend fun bpm(deezerId: String): Double? {
        if (deezerId.isEmpty() || deezerId == "0") return null
        lock.withLock {
            if (!loaded) {
                loaded = true
                (DataCache.get(KEY) as? JsonObject)?.forEach { (k, v) ->
                    v.jsonPrimitive.contentOrNull?.toDoubleOrNull()?.let { mem[k] = it }
                }
            }
            mem[deezerId]?.let { return it.takeIf { b -> b > 0 } }
        }
        val found = try {
            val r = ApiHttp.get(ApiHttp.url("api.deezer.com", "/track/$deezerId", emptyMap()), timeoutMs = 6_000)
            if (r.status != 200) return null
            val json = parseJson(r.text)
            // Deezer answers 200 with an "error" object when the quota is used up: not kept
            if (json.path("error").path("code").text().isNotEmpty()) return null
            json.path("bpm").text().toDoubleOrNull() ?: 0.0
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return null
        }
        lock.withLock {
            mem[deezerId] = found
            DataCache.set(KEY, buildJsonObject { for ((k, v) in mem) put(k, JsonPrimitive(v)) })
        }
        return found.takeIf { it > 0 }
    }
}
