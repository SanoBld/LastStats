package com.sanobld.laststats.data.remote

import com.sanobld.laststats.core.asItems
import com.sanobld.laststats.core.asObject
import com.sanobld.laststats.core.get
import com.sanobld.laststats.core.long
import com.sanobld.laststats.core.text
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.datetime.Instant
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/** One play read from teal.fm. [releaseMbid] gives the cover, empty when the scrobbler sent none. */
@Serializable
data class TealPlay(
    val ts: Long,
    val track: String,
    val artist: String,
    val album: String = "",
    val duration: Int = 0,
    val releaseMbid: String = "",
)

/** An AT Protocol account: its handle, its permanent id and the server that keeps its records. */
data class TealAccount(val handle: String, val did: String, val pds: String)

/** Name and picture of the account, from its Bluesky profile. */
data class TealProfile(val displayName: String, val avatar: String, val handle: String)

enum class TealError { Empty, NotFound, Network }

class TealException(val reason: TealError, detail: String = "") : Exception(detail.ifEmpty { reason.name })

/**
 * Reads the teal.fm records of an AT Protocol account. Plays are public: no password is asked
 * and nothing is ever written. Lexicons: github.com/teal-fm/teal.
 */
object TealRepo {
    /** The released collection first, then the older one most existing histories are still in. */
    val PLAY_COLLECTIONS = listOf("fm.teal.feed.play", "fm.teal.alpha.feed.play")
    private val STATUS_COLLECTIONS = listOf("fm.teal.actor.status", "fm.teal.alpha.actor.status")

    private const val PUBLIC_API = "public.api.bsky.app"
    private const val PLC = "plc.directory"
    private const val TIMEOUT_MS = 20_000L
    const val PAGE = 100

    /** What the person typed (handle, @handle, profile link or DID) in the form the network knows. */
    fun clean(input: String): String {
        var t = input.trim().removeSuffix("/")
        if (t.contains("/profile/")) t = t.substringAfter("/profile/").substringBefore('/')
        t = t.removePrefix("at://").removePrefix("@").trim()
        if (t.startsWith("did:")) return t
        t = t.lowercase()
        return if (t.isNotEmpty() && !t.contains('.')) "$t.bsky.social" else t
    }

    private suspend fun json(url: String): Pair<Int, JsonObject?> {
        var last: Exception? = null
        for (attempt in 0 until 3) {
            try {
                val res = ApiHttp.get(url, mapOf("Accept" to "application/json"), timeoutMs = TIMEOUT_MS)
                if ((res.status == 429 || res.status >= 500) && attempt < 2) {
                    delay(1_500L * (attempt + 1))
                    continue
                }
                return res.status to ApiHttp.decodeJsonAsync(res).asObject()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                last = e
                if (attempt < 2) delay(800L * (attempt + 1))
            }
        }
        throw TealException(TealError.Network, last?.message.orEmpty())
    }

    /** Finds the account behind [input]. Throws [TealException] when there is none. */
    suspend fun resolve(input: String): TealAccount {
        val name = clean(input)
        if (name.isEmpty()) throw TealException(TealError.Empty)
        val did = if (name.startsWith("did:")) {
            name
        } else {
            val (status, body) = json(ApiHttp.url(PUBLIC_API, "/xrpc/com.atproto.identity.resolveHandle", mapOf("handle" to name)))
            if (status >= 500 || status == 429) throw TealException(TealError.Network, "HTTP $status")
            body?.get("did").text().ifEmpty { throw TealException(TealError.NotFound) }
        }
        val docUrl = when {
            did.startsWith("did:plc:") -> "https://$PLC/$did"
            did.startsWith("did:web:") -> "https://${did.removePrefix("did:web:")}/.well-known/did.json"
            else -> throw TealException(TealError.NotFound)
        }
        val (status, doc) = json(docUrl)
        if (status != 200 || doc == null) throw TealException(if (status == 404) TealError.NotFound else TealError.Network, "HTTP $status")
        val pds = doc["service"].asItems()
            .firstOrNull { it["id"].text().endsWith("#atproto_pds") }
            ?.get("serviceEndpoint").text().trimEnd('/')
        if (!pds.startsWith("https://")) throw TealException(TealError.NotFound)
        val handle = doc["alsoKnownAs"].asItems().firstOrNull()?.text()?.removePrefix("at://").orEmpty()
        return TealAccount(handle.ifEmpty { name }, did, pds)
    }

    suspend fun profile(did: String): TealProfile? = try {
        val (status, p) = json(ApiHttp.url(PUBLIC_API, "/xrpc/app.bsky.actor.getProfile", mapOf("actor" to did)))
        if (status != 200 || p == null) null
        else TealProfile(p["displayName"].text(), p["avatar"].text(), p["handle"].text())
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    /** One page of plays, newest record first, and the cursor of the next page (null at the end). */
    suspend fun page(account: TealAccount, collection: String, cursor: String?): Pair<List<TealPlay>, String?> {
        val q = mutableMapOf("repo" to account.did, "collection" to collection, "limit" to "$PAGE")
        if (cursor != null) q["cursor"] = cursor
        val (status, body) = json(ApiHttp.url(account.pds.removePrefix("https://"), "/xrpc/com.atproto.repo.listRecords", q))
        if (status != 200 || body == null) throw TealException(TealError.Network, "HTTP $status")
        val records = body["records"].asItems()
        val plays = records.mapNotNull { parse(it["value"]) }
        val next = body["cursor"].text().takeIf { it.isNotEmpty() && records.isNotEmpty() }
        return plays to next
    }

    /** The song being played right now, null when there is none or the status ran out. */
    suspend fun nowPlaying(account: TealAccount, nowSeconds: Long): TealPlay? {
        for (collection in STATUS_COLLECTIONS) {
            val (status, body) = json(
                ApiHttp.url(
                    account.pds.removePrefix("https://"), "/xrpc/com.atproto.repo.getRecord",
                    mapOf("repo" to account.did, "collection" to collection, "rkey" to "self"),
                ),
            )
            if (status != 200) continue
            val value = body?.get("value") ?: continue
            if (seconds(value["expiry"].text()) <= nowSeconds) continue
            parse(value["item"], fallbackTime = nowSeconds)?.let { return it }
        }
        return null
    }

    private fun seconds(iso: String): Long =
        if (iso.isEmpty()) 0L else runCatching { Instant.parse(iso).epochSeconds }.getOrDefault(0L)

    /** Reads one record of either lexicon. Null when it has no title or no date. */
    fun parse(value: JsonElement?, fallbackTime: Long = 0L): TealPlay? {
        val v = value.asObject() ?: return null
        val track = v["trackName"].text().trim()
        val ts = seconds(v["playedTime"].text()).takeIf { it > 0L } ?: fallbackTime
        if (track.isEmpty() || ts <= 0L) return null
        val artists = v["artists"].asItems().map { it["artistName"].text().trim() }.filter { it.isNotEmpty() }
            .ifEmpty { v["artistNames"].asItems().map { it.text().trim() }.filter { it.isNotEmpty() } }
        return TealPlay(
            ts = ts,
            track = track,
            artist = artists.joinToString(", "),
            album = v["releaseName"].text().trim(),
            duration = v["duration"].long().toInt(),
            releaseMbid = v["releaseMbId"].text().removePrefix("mbid:"),
        )
    }
}
