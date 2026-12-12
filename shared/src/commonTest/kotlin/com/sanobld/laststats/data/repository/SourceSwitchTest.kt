package com.sanobld.laststats.data.repository

import com.sanobld.laststats.data.model.Scrobble
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SourceSwitchTest {

    private val big = 1_700_000_000L

    private fun s(ts: Long, track: String = "Song", artist: String = "Band", album: String = "") =
        Scrobble(ts, track, artist, album)

    @Test
    fun unionKeepsAllLastFmRecords() {
        val out = SourceSwitch.union(listOf(s(10), s(20)), emptyList())
        assertEquals(listOf(10L, 20L), out.map { it.ts })
    }

    @Test
    fun unionSkipsSameTimestamp() {
        val out = SourceSwitch.union(listOf(s(100)), listOf(s(100, track = "Other")))
        assertEquals(1, out.size)
    }

    @Test
    fun unionSkipsSamePlayWithinThirtySeconds() {
        val out = SourceSwitch.union(listOf(s(100)), listOf(s(130, track = "song", artist = "BAND")))
        assertEquals(1, out.size)
        val out2 = SourceSwitch.union(listOf(s(100)), listOf(s(131)))
        assertEquals(2, out2.size)
    }

    @Test
    fun unionAddsDifferentTracksAndSorts() {
        val out = SourceSwitch.union(listOf(s(300)), listOf(s(100, track = "A"), s(200, track = "B")))
        assertEquals(listOf(100L, 200L, 300L), out.map { it.ts })
    }

    @Test
    fun submittableDropsIncompleteAndTooOld() {
        val list = listOf(
            s(big + 5),
            s(big + 1),
            s(1000),
            s(big + 2, track = ""),
            s(big + 3, artist = ""),
            s(big + 4, artist = "{broken}"),
        )
        val out = SourceSwitch.submittable(list)
        assertEquals(listOf(big + 1, big + 5), out.map { it.ts })
    }

    @Test
    fun importBodyHasTypeAndPayload() {
        val body = SourceSwitch.importBody(listOf(s(big, album = "Alb"), s(big + 1)))
        assertTrue(body.contains("\"listen_type\":\"import\""))
        assertTrue(body.contains("\"listened_at\":$big"))
        assertTrue(body.contains("\"release_name\":\"Alb\""))
        assertEquals(1, Regex("release_name").findAll(body).count())
        assertEquals(2, Regex("track_metadata").findAll(body).count())
    }
}
