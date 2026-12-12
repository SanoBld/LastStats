package com.sanobld.laststats.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import com.sanobld.laststats.data.remote.ImageService
import kotlinx.coroutines.CancellationException

/** Picture url for an artist, album or track ([type] is "artists", "albums" or "tracks"). Starts with [hint]. */
@Composable
fun rememberResolvedImage(type: String, name: String, artist: String, hint: String = ""): State<String> {
    val wait = LocalShareWait.current
    return produceState(hint, type, name, artist, hint) {
        wait?.begin()
        value = try {
            val h = hint.ifEmpty { null }
            when (type) {
                "tracks" -> ImageService.resolveTrack(name, artist, lastfmUrl = h)
                "albums" -> ImageService.resolveAlbum(name, artist, lastfmUrl = h)
                else -> ImageService.resolveArtist(name, lastfmUrl = h)
            }.ifEmpty { hint }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            hint
        } finally {
            wait?.end()
        }
    }
}

/** Like [rememberResolvedImage], with whether the lookup is over (tells "still looking" from "no picture"). */
@Composable
fun rememberResolvedImageStatus(type: String, name: String, artist: String, hint: String = ""): State<Pair<String, Boolean>> {
    val wait = LocalShareWait.current
    return produceState(hint to false, type, name, artist, hint) {
        wait?.begin()
        value = try {
            val h = hint.ifEmpty { null }
            when (type) {
                "tracks" -> ImageService.resolveTrack(name, artist, lastfmUrl = h)
                "albums" -> ImageService.resolveAlbum(name, artist, lastfmUrl = h)
                else -> ImageService.resolveArtist(name, lastfmUrl = h)
            }.ifEmpty { hint } to true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            hint to true
        } finally {
            wait?.end()
        }
    }
}
