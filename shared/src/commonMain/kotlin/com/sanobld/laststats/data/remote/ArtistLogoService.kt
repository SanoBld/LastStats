/*
 * The logo lookup (Apple Music editorial artwork) is adapted from Metrolist
 * (api/artwork/AnimatedArtworkService.kt), Copyright (C) 2026 Metrolist Project, GPL-3.0.
 * https://github.com/MetrolistGroup/Metrolist
 */
package com.sanobld.laststats.data.remote

import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.AppJson
import com.sanobld.laststats.core.IoDispatcher
import com.sanobld.laststats.core.appDataDirectory
import com.sanobld.laststats.core.nowMillis
import com.sanobld.laststats.core.asArray
import com.sanobld.laststats.core.asObject
import com.sanobld.laststats.core.long
import com.sanobld.laststats.core.parseJson
import com.sanobld.laststats.core.text
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.StorageIo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.JsonObject

/** The logo an artist writes their name with, as Apple Music shows it: a transparent picture. */
object ArtistLogoService {
    private const val MAX_WIDTH = 1000L

    private val keys = listOf("musicContentColorLogoTrimmed", "musicContentColorLogo", "artistLogo")

    /** [u] is "" for an artist without a logo, [t] when it was asked. */
    @Serializable
    private data class Saved(val u: String, val t: Long)

    // Kept in a file of its own, not in the short-lived cache: a logo found once shows at once next time.
    private val file by lazy { StorageIo.path(appDataDirectory(), "artist_logos.json") }
    private val mapSerializer = MapSerializer(String.serializer(), Saved.serializer())
    private val saved by lazy {
        MutableStateFlow(
            try {
                StorageIo.readText(file)?.let { AppJson.decodeFromString(mapSerializer, it) } ?: emptyMap()
            } catch (_: Exception) {
                emptyMap()
            },
        )
    }
    private val writing = Mutex()

    private const val FOUND_DAYS = 30
    private const val MISSING_DAYS = 7

    private fun enabled() = AppContainer.instance.settings.get(Prefs.artistLogos)

    private fun keyOf(artist: String) = artist.trim().lowercase()

    /** What is already known, without waiting: the address, "" for no logo, null if never asked. */
    fun known(artist: String): String? =
        if (artist.isBlank() || !enabled()) "" else saved.value[keyOf(artist)]?.u

    /** Address of the logo, or "" when the artist has none, the setting is off or the lookup failed. */
    suspend fun find(artist: String): String {
        if (artist.isBlank() || !enabled()) return ""
        val old = saved.value[keyOf(artist)]
        val days = if (old?.u.isNullOrEmpty()) MISSING_DAYS else FOUND_DAYS
        if (old != null && nowMillis() - old.t < days * 86_400_000L) return old.u
        return try {
            val url = lookUp(artist)
            if (url == null) return old?.u ?: ""
            save(keyOf(artist), Saved(url, nowMillis()))
            url
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            old?.u ?: ""
        }
    }

    private suspend fun save(key: String, value: Saved) = writing.withLock {
        saved.value = saved.value + (key to value)
        withContext(IoDispatcher) { StorageIo.writeText(file, AppJson.encodeToString(mapSerializer, saved.value)) }
    }

    suspend fun clear() = writing.withLock {
        saved.value = emptyMap()
        withContext(IoDispatcher) { StorageIo.delete(file) }
    }

    /** null = could not ask (try again next time), "" = asked, no logo. */
    private suspend fun lookUp(artist: String): String? {
        val token = MotionArtworkService.getToken() ?: return null
        val res = ApiHttp.get(
            ApiHttp.url(
                "amp-api.music.apple.com", "/v1/catalog/us/search",
                mapOf("term" to artist, "types" to "artists", "limit" to "5", "extend[artists]" to "editorialArtwork"),
            ),
            mapOf("Authorization" to "Bearer $token", "Origin" to "https://music.apple.com"),
            timeoutMs = 8_000,
        )
        if (res.status != 200) return null
        val found = parseJson(res.text).asObject()?.get("results").asObject()?.get("artists").asObject()?.get("data").asArray()
            ?: return ""
        // Only the artist of that exact name (the most popular one comes first): a wrong logo is worse than none.
        val wanted = plain(artist)
        val attributes = found.mapNotNull { it.asObject()?.get("attributes").asObject() }
            .firstOrNull { plain(it["name"].text()) == wanted } ?: return ""
        val artwork = attributes["editorialArtwork"].asObject() ?: return ""
        return keys.firstNotNullOfOrNull { k -> artwork[k].asObject()?.let(::pngOf) } ?: ""
    }

    /** The template ends in "{w}x{h}bb.jpg"; asked as PNG, the logo keeps its transparent background. */
    private fun pngOf(artwork: JsonObject): String? {
        val template = artwork["url"].text()
        val width = artwork["width"].long()
        val height = artwork["height"].long()
        if (!template.startsWith("https://") || width <= 0 || height <= 0) return null
        val w = minOf(width, MAX_WIDTH)
        val h = maxOf(1L, height * w / width)
        val url = template.replace("{w}", "$w").replace("{h}", "$h").replace("{c}", "bb").replace("{f}", "png")
        return url.substringBeforeLast('.') + ".png"
    }

    private const val FROM = "àáâãäåçèéêëìíîïñòóôõöùúûüýÿ"
    private const val TO = "aaaaaaceeeeiiiinooooouuuuyy"

    /** Lower case, without accents, spaces or punctuation. Other alphabets are kept. */
    private fun plain(s: String): String = buildString {
        for (c in s.lowercase()) {
            val i = FROM.indexOf(c)
            val d = if (i >= 0) TO[i] else c
            if (d.isLetterOrDigit()) append(d)
        }
    }.ifEmpty { s.trim().lowercase() }
}
