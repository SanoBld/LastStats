package com.sanobld.laststats.data.repository

import com.sanobld.laststats.data.model.Album
import com.sanobld.laststats.data.model.Artist
import com.sanobld.laststats.data.model.Scrobble
import com.sanobld.laststats.data.model.Track
import com.sanobld.laststats.domain.LibraryMerge

/**
 * Top lists counted from the history saved on the device.
 * Used when Last.fm and ListenBrainz are joined: a service only counts its own plays, the saved history has both.
 * Same name with another spelling or case (the two services do not write it the same way) is one entry,
 * shown with the spelling that appears most.
 */
object LocalTops {
    private class Acc {
        var count = 0L
        val first = HashMap<String, Int>()
        val second = HashMap<String, Int>()

        fun add(a: String, b: String) {
            count++
            first[a] = (first[a] ?: 0) + 1
            if (b.isNotEmpty()) second[b] = (second[b] ?: 0) + 1
        }

        // Asked again for every comparison of the ranking: found once
        val name: String by lazy { first.maxByOrNull { it.value }?.key.orEmpty() }
        val sortName: String by lazy { name.lowercase() }

        fun other(): String = second.maxByOrNull { it.value }?.key.orEmpty()
    }

    private fun key(s: String): String = LibraryMerge.alnum(s).ifEmpty { s.trim().lowercase() }

    /** [key], computed once for each spelling: a long history repeats the same names. */
    private fun keys(): (String) -> String {
        val done = HashMap<String, String>()
        return { s -> done.getOrPut(s) { key(s) } }
    }

    private fun ranked(map: Map<String, Acc>): List<Acc> =
        map.values.sortedWith(compareByDescending<Acc> { it.count }.thenBy { it.sortName })

    fun artists(records: List<Scrobble>): List<Artist> {
        val map = HashMap<String, Acc>()
        val key = keys()
        for (r in records) {
            val a = r.artist.trim()
            if (a.isEmpty()) continue
            map.getOrPut(key(a)) { Acc() }.add(a, "")
        }
        return ranked(map).mapIndexed { i, a -> Artist(name = a.name, playCount = a.count, rank = i + 1) }
    }

    fun albums(records: List<Scrobble>): List<Album> {
        val map = HashMap<String, Acc>()
        val key = keys()
        for (r in records) {
            val al = r.album.trim()
            val a = r.artist.trim()
            if (al.isEmpty() || a.isEmpty()) continue
            map.getOrPut(key(al) + "\u0001" + key(a)) { Acc() }.add(al, a)
        }
        return ranked(map).mapIndexed { i, a -> Album(name = a.name, artist = a.other(), playCount = a.count, rank = i + 1) }
    }

    fun tracks(records: List<Scrobble>): List<Track> {
        val map = HashMap<String, Acc>()
        val key = keys()
        for (r in records) {
            val t = r.track.trim()
            val a = r.artist.trim()
            if (t.isEmpty() || a.isEmpty()) continue
            map.getOrPut(key(t) + "\u0001" + key(a)) { Acc() }.add(t, a)
        }
        return ranked(map).mapIndexed { i, a -> Track(name = a.name, artist = a.other(), playCount = a.count, rank = i + 1) }
    }

    /** Lookup key shared by the pictures of a service list and the local list. */
    fun albumKey(name: String, artist: String): String = key(name) + "\u0001" + key(artist)

    fun trackKey(name: String, artist: String): String = key(name) + "\u0001" + key(artist)

    fun artistKey(name: String): String = key(name)
}
