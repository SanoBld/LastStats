package com.sanobld.laststats.data.remote

import com.sanobld.laststats.core.MonoPcm
import com.sanobld.laststats.core.asItems
import com.sanobld.laststats.core.decodePreview
import com.sanobld.laststats.core.parseJson
import com.sanobld.laststats.core.path
import com.sanobld.laststats.core.text
import com.sanobld.laststats.data.local.DataCache
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/** The song a preview was cut from, as Deezer describes it. */
class PreviewSong(val url: String, val isrc: String, val durationSec: Int)

/** Where Shazam places one piece of sound: [offsetSec] in the recording [isrc]. */
internal class SoundMatch(val offsetSec: Double, val isrc: String)

/**
 * Finds where in the song a 30 second preview starts. No catalogue publishes it, so the preview is
 * fingerprinted on the device and Shazam says which second of the song it hears.
 *
 * Two separate pieces of the preview are looked up, and a third one when they disagree (a repeated
 * chorus is sometimes placed at another of its repeats). Two of them must agree on the start, and the
 * recording must be the one Deezer plays; otherwise the answer is null and no synced lyrics are shown.
 */
object PreviewLocator {
    private const val KEY = "preview_start_v1"
    private const val RATE = 16_000
    private const val PIECE_SEC = 12

    /** Where the pieces start in the preview, in the order they are asked. */
    private val PIECES = listOf(0, 17, 9)

    /** The two pieces may differ by this much, in seconds. */
    private const val MAX_GAP = 0.35

    /** Two editions of a song with lengths this close, in seconds, are the same recording. */
    private const val SAME_LENGTH = 2
    private const val NONE = -1.0

    private val lock = Mutex()
    private val mem = HashMap<String, Double>()
    private var loaded = false

    /** The link carries a signature that changes; the file name does not. */
    private fun keyOf(url: String): String = url.substringBefore('?').substringAfterLast('/')

    private suspend fun cached(key: String): Double? = lock.withLock {
        if (!loaded) {
            loaded = true
            (DataCache.get(KEY) as? JsonObject)?.forEach { (k, v) ->
                v.jsonPrimitive.contentOrNull?.toDoubleOrNull()?.let { mem[k] = it }
            }
        }
        mem[key]
    }

    private suspend fun keep(key: String, start: Double) = lock.withLock {
        mem[key] = start
        DataCache.set(KEY, buildJsonObject { for ((k, v) in mem) put(k, v) })
    }

    /**
     * Second of the song where the preview starts, or null when it is not known for sure.
     * With no [mp3], only an answer already kept on the device is given.
     */
    suspend fun startOf(song: PreviewSong, mp3: ByteArray?): Double? {
        val key = keyOf(song.url)
        cached(key)?.let { return it.takeIf { s -> s != NONE } }
        if (mp3 == null) return null
        return try {
            val signatures = withContext(Dispatchers.Default) {
                val pcm = decodePreview(mp3)?.let { to16k(it) } ?: return@withContext null
                PIECES.mapNotNull { sec ->
                    val from = sec * RATE
                    if (from + PIECE_SEC * RATE > pcm.size) return@mapNotNull null
                    sec to ShazamSignatureGenerator.fromPcm(pcm.copyOfRange(from, from + PIECE_SEC * RATE))
                }
            } ?: return null
            // Each answer brought back to the start of the preview
            val heard = ArrayList<SoundMatch>()
            var pair: Pair<SoundMatch, SoundMatch>? = null
            for ((sec, signature) in signatures) {
                val m = lookup(signature) ?: continue
                heard.add(SoundMatch(m.offsetSec - sec, m.isrc))
                pair = agree(heard)
                if (pair != null) break
            }
            // Shazam leaves the code out now and then: one is enough, as both pieces agree on the start
            val codes = setOfNotNull(pair?.first?.isrc, pair?.second?.isrc) - ""
            val sure = codes.isNotEmpty() && codes.all { sameRecording(song, it) }
            val start = pair?.takeIf { sure }?.let { ((it.first.offsetSec + it.second.offsetSec) / 2).coerceAtLeast(0.0) }
            keep(key, start ?: NONE)
            start
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Network trouble: asked again next time
            null
        }
    }

    /** The last answer of [heard] with an earlier one that gives the same start, or null. */
    internal fun agree(heard: List<SoundMatch>): Pair<SoundMatch, SoundMatch>? {
        val last = heard.lastOrNull() ?: return null
        val same = heard.dropLast(1).firstOrNull { abs(it.offsetSec - last.offsetSec) <= MAX_GAP } ?: return null
        return same to last
    }

    /** Null when Shazam does not know the sound. Throws when it could not be asked. */
    private suspend fun lookup(signature: String): SoundMatch? {
        val now = com.sanobld.laststats.core.nowMillis()
        val body = buildJsonObject {
            put("timezone", "Europe/Paris")
            put("timestamp", now)
            put("signature", buildJsonObject {
                put("uri", signature)
                put("samplems", PIECE_SEC * 1000)
                put("timestamp", now)
            })
            put("geolocation", buildJsonObject { })
        }.toString()
        @OptIn(ExperimentalUuidApi::class)
        val url = "https://amp.shazam.com/discovery/v5/en/US/android/-/tag/" +
            "${Uuid.random().toString().uppercase()}/${Uuid.random()}" +
            "?sync=true&webv3=true&sampling=true&connected=&shazamapiversion=v3&sharehub=true&video=v3"
        val res = ApiHttp.postJson(url, body, headers = mapOf("Content-Language" to "en_US"), timeoutMs = 12_000)
        if (res.status != 200) throw ApiBadResponse(res.status, res.host)
        return parseMatch(ApiHttp.decodeJson(res))
    }

    internal fun parseMatch(json: JsonElement): SoundMatch? {
        val offset = json.path("matches").asItems().firstOrNull()?.path("offset").text().toDoubleOrNull() ?: return null
        return SoundMatch(offset, json.path("track", "isrc").text())
    }

    /** Same ISRC, or another edition of the same length (a radio edit or a live take has another one). */
    private suspend fun sameRecording(song: PreviewSong, isrc: String): Boolean {
        if (isrc.equals(song.isrc, ignoreCase = true)) return true
        val res = ApiHttp.get(ApiHttp.url("api.deezer.com", "/track/isrc:$isrc"), timeoutMs = 6_000)
        if (res.status != 200) throw ApiBadResponse(res.status, res.host)
        val seconds = parseJson(res.text).path("duration").text().toIntOrNull() ?: return false
        return abs(seconds - song.durationSec) <= SAME_LENGTH
    }

    /** Down to 16 kHz with a low-pass filter, so high notes do not fold into the range Shazam reads. */
    internal fun to16k(pcm: MonoPcm): ShortArray {
        if (pcm.rate == RATE) return pcm.samples
        val step = pcm.rate.toDouble() / RATE
        val cut = min(1.0, 1.0 / step) * 0.92
        val half = 16
        val input = pcm.samples
        val out = ShortArray((input.size / step).toInt())
        // The filter is computed once for 64 positions between two samples
        val phases = 64
        val table = Array(phases) { p ->
            val frac = p.toDouble() / phases
            val taps = DoubleArray(half * 2) { k ->
                val x = k - half + 1 - frac
                val sinc = if (abs(x) < 1e-9) cut else sin(PI * cut * x) / (PI * x)
                sinc * (0.5 + 0.5 * cos(PI * x / half))
            }
            val sum = taps.sum()
            DoubleArray(taps.size) { taps[it] / sum }
        }
        for (i in out.indices) {
            val pos = i * step
            val base = floor(pos).toInt()
            val taps = table[((pos - base) * phases).toInt().coerceAtMost(phases - 1)]
            var v = 0.0
            for (k in taps.indices) {
                val at = base + k - half + 1
                if (at in input.indices) v += input[at] * taps[k]
            }
            out[i] = v.toInt().coerceIn(-32768, 32767).toShort()
        }
        return out
    }
}
