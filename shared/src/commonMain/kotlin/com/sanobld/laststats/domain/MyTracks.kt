package com.sanobld.laststats.domain

import com.sanobld.laststats.data.model.Scrobble

/** A song of an artist or an album and how many times the person played it. */
data class MyTrack(val name: String, val album: String, val plays: Int)

/** The songs the person played of one artist or album, most played first. */
object MyTracks {
    private fun key(s: String) = s.trim().lowercase()

    private fun trackKey(title: String) = if (LibraryMerge.mergeOn) key(LibraryMerge.cleanTrack(title)) else key(title)

    private fun sameArtist(a: String, b: String) =
        key(a) == key(b) || (LibraryMerge.mergeOn && LibraryMerge.artistKey(a) == LibraryMerge.artistKey(b))

    /**
     * Counts the plays of [records] by [artist], and of [album] only when it is given. A play without an
     * album name (some imported files) counts for the album when its title is in [tracklist].
     */
    fun of(records: List<Scrobble>, artist: String, album: String? = null, tracklist: Collection<String> = emptyList()): List<MyTrack> {
        val listed = tracklist.mapTo(HashSet()) { trackKey(it) }
        val counts = LinkedHashMap<String, Int>()
        val shown = HashMap<String, Scrobble>()
        // A long history repeats the same artists: each spelling is compared once
        val artists = HashMap<String, Boolean>()
        for (r in records) {
            if (!artists.getOrPut(r.artist) { sameArtist(r.artist, artist) }) continue
            val k = trackKey(r.track)
            if (album != null && key(r.album) != key(album) && !(r.album.isBlank() && k in listed)) continue
            counts[k] = (counts[k] ?: 0) + 1
            val kept = shown[k]
            if (kept == null || (kept.album.isBlank() && r.album.isNotBlank())) shown[k] = r
        }
        return counts.entries.sortedByDescending { it.value }
            .map { (k, n) -> shown.getValue(k).let { MyTrack(it.track, it.album, n) } }
    }

    /**
     * [local] completed by the counts of the service ([others], name to plays), for a history that is not fully
     * on the device yet: each song keeps the larger count.
     */
    fun merged(local: List<MyTrack>, others: List<Pair<String, Int>>): List<MyTrack> {
        val out = LinkedHashMap<String, MyTrack>()
        for (t in local) out[trackKey(t.name)] = t
        for ((name, plays) in others) {
            val k = trackKey(name)
            val mine = out[k]
            if (mine == null) out[k] = MyTrack(name, "", plays) else if (plays > mine.plays) out[k] = mine.copy(plays = plays)
        }
        return out.values.sortedByDescending { it.plays }
    }
}
