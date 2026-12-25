package com.sanobld.laststats

import com.sanobld.laststats.data.model.Scrobble
import com.sanobld.laststats.domain.MyTrack
import com.sanobld.laststats.domain.MyTracks
import kotlin.test.Test
import kotlin.test.assertEquals

class MyTracksTest {
    private val plays = listOf(
        Scrobble(1, "One", "Band", "First"),
        Scrobble(2, "one", "band", "First"),
        Scrobble(3, "Two", "Band", "Second"),
        // An imported play without an album name
        Scrobble(4, "One", "Band", ""),
        Scrobble(5, "One", "Other", "First"),
    )

    @Test
    fun songsOfAnArtist() {
        assertEquals(listOf("One" to 3, "Two" to 1), MyTracks.of(plays, "Band").map { it.name to it.plays })
    }

    @Test
    fun songsOfAnAlbum() {
        assertEquals(listOf(3), MyTracks.of(plays, "Band", "First", listOf("One")).map { it.plays })
        assertEquals(listOf(2), MyTracks.of(plays, "Band", "First").map { it.plays })
    }

    @Test
    fun serviceCountsFillTheGaps() {
        val merged = MyTracks.merged(listOf(MyTrack("One", "First", 3)), listOf("one" to 2, "Three" to 5))
        assertEquals(listOf("Three" to 5, "One" to 3), merged.map { it.name to it.plays })
    }
}
