/*
 * The logo lookup (Apple Music editorial artwork) is adapted from Metrolist
 * (api/artwork/AnimatedArtworkService.kt), Copyright (C) 2026 Metrolist Project, GPL-3.0.
 * https://github.com/MetrolistGroup/Metrolist
 */
package com.sanobld.laststats.data.remote

import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.asArray
import com.sanobld.laststats.core.asObject
import com.sanobld.laststats.core.long
import com.sanobld.laststats.core.parseJson
import com.sanobld.laststats.core.text
import com.sanobld.laststats.data.local.DataCache
import com.sanobld.laststats.data.local.Prefs
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonObject

/** The logo an artist writes their name with, as Apple Music shows it: a transparent picture. */
object ArtistLogoService {
    private const val MAX_WIDTH = 1000L

    private val keys = listOf("musicContentColorLogoTrimmed", "musicContentColorLogo", "artistLogo")

    /** Address of the logo, or "" when the artist has none, the setting is off or the lookup failed. */
    suspend fun find(artist: String): String {
        if (artist.isBlank() || !AppContainer.instance.settings.get(Prefs.artistLogos)) return ""
        val key = "artist_logo|${artist.trim().lowercase()}"
        DataCache.get(key)?.let { return it.text() }
        return try {
            val url = lookUp(artist) ?: return ""
            DataCache.setText(key, url)
            url
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            ""
        }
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
