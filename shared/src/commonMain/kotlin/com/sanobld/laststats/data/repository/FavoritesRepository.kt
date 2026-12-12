package com.sanobld.laststats.data.repository

import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.lovedKey
import com.sanobld.laststats.data.local.DataCache
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.model.Track
import com.sanobld.laststats.data.remote.LastFmService
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer

/** Loved tracks: the list, the count and the love / unlove action, with the saved copy kept in step. */
object FavoritesRepository {
    private const val PAGE_LIMIT = 300

    /** A service that can sign requests (love, unlove), with the secret and session of the person. */
    fun signed(base: LastFmService): LastFmService {
        val s = AppContainer.instance.settings
        return LastFmService(
            apiKey = base.apiKey,
            username = base.username,
            secret = s.get(Prefs.secretKey),
            sessionKey = s.get(Prefs.sessionKey),
        )
    }

    /** Saved list, even when it is old. Null when nothing is saved. */
    fun cached(): List<Track>? =
        DataCache.getStaleAs(DataCache.keyLovedTracks(), ListSerializer(Track.serializer()))?.takeIf { it.isNotEmpty() }

    /** Keys ("artist|track" lower case) of a list of tracks. */
    fun keysOf(tracks: List<Track>): Set<String> = tracks.mapTo(HashSet()) { lovedKey(it.artist, it.name) }

    /** Loads up to 300 loved tracks, saves them and refreshes the loved keys used by the heart buttons. */
    suspend fun load(service: LastFmService): List<Track> {
        val tracks = service.getLovedTracks(limit = PAGE_LIMIT)
        DataCache.setAs(DataCache.keyLovedTracks(), ListSerializer(Track.serializer()), tracks)
        AppContainer.instance.state.setLovedTracks(keysOf(tracks))
        return tracks
    }

    /** Fills the loved keys from the saved list, then from the network. A network failure keeps the saved keys. */
    suspend fun refreshKeys(service: LastFmService) {
        cached()?.let { AppContainer.instance.state.setLovedTracks(keysOf(it)) }
        try {
            load(service)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Keeps what the saved list gave.
        }
    }

    /** Number of loved tracks, saved for the dashboard. Falls back to the saved number when the network fails. */
    suspend fun count(service: LastFmService): Int = try {
        val n = service.getLovedTracksCount()
        DataCache.setAs(DataCache.keyLovedCount(), Int.serializer(), n)
        n
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        DataCache.getStaleAs(DataCache.keyLovedCount(), Int.serializer()) ?: 0
    }

    /**
     * Loves or unloves a track. The heart changes at once and goes back when the request fails.
     * Returns true when Last.fm (or ListenBrainz) accepted it.
     */
    suspend fun setLoved(service: LastFmService, artist: String, track: String, loved: Boolean): Boolean {
        val state = AppContainer.instance.state
        if (loved) state.addLoved(artist, track) else state.removeLoved(artist, track)
        return try {
            val svc = signed(service)
            if (loved) svc.loveTrack(track, artist) else svc.unloveTrack(track, artist)
            DataCache.invalidate(DataCache.keyLovedTracks())
            DataCache.invalidate(DataCache.keyLovedCount())
            true
        } catch (e: CancellationException) {
            if (loved) state.removeLoved(artist, track) else state.addLoved(artist, track)
            throw e
        } catch (_: Exception) {
            if (loved) state.removeLoved(artist, track) else state.addLoved(artist, track)
            false
        }
    }
}
