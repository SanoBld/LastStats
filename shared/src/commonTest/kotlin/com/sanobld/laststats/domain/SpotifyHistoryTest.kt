package com.sanobld.laststats.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SpotifyHistoryTest {
    @Test
    fun extendedHistoryIsDatedWhenThePlayStarted() {
        val json = """
            [
              {"ts":"2024-01-01T00:03:00Z","ms_played":180000,"master_metadata_track_name":"Song","master_metadata_album_artist_name":"Band","master_metadata_album_album_name":"Album","episode_name":null},
              {"ts":"2024-01-01T00:04:00Z","ms_played":5000,"master_metadata_track_name":"Skipped","master_metadata_album_artist_name":"Band","master_metadata_album_album_name":"Album"},
              {"ts":"2024-01-01T01:00:00Z","ms_played":900000,"master_metadata_track_name":null,"master_metadata_album_artist_name":null,"episode_name":"A podcast"}
            ]
        """.trimIndent()
        val r = SpotifyHistory.parse(json)!!
        assertEquals(1, r.plays.size)
        val p = r.plays.first()
        // 2024-01-01T00:00:00Z: the end time minus the 3 minutes played
        assertEquals(1704067200L, p.ts)
        assertEquals("Song", p.track)
        assertEquals("Band", p.artist)
        assertEquals("Album", p.album)
        assertEquals(1, r.tooShort)
        assertEquals(1, r.podcasts)
    }

    @Test
    fun accountDataHistoryIsReadToo() {
        val json = """[{"endTime":"2024-01-01 00:03","artistName":"Band","trackName":"Song","msPlayed":180000}]"""
        val p = SpotifyHistory.parse(json)!!.plays.single()
        assertEquals(1704067200L, p.ts)
        assertEquals("", p.album)
    }

    @Test
    fun otherFilesAreNotSpotifyHistories() {
        assertNull(SpotifyHistory.parse("""[{"name":"x"}]"""))
        assertNull(SpotifyHistory.parse("""{"ts":1}"""))
        assertNull(SpotifyHistory.parse("not json"))
    }

    @Test
    fun parseAllSkipsForeignFilesAndSorts() {
        val a = """[{"endTime":"2024-01-02 00:03","artistName":"B","trackName":"Two","msPlayed":180000}]"""
        val b = """[{"endTime":"2024-01-01 00:03","artistName":"A","trackName":"One","msPlayed":180000}]"""
        val r = SpotifyHistory.parseAll(listOf(a, """{"other":true}""", b))
        assertEquals(2, r.files)
        assertEquals(listOf("One", "Two"), r.plays.map { it.track })
    }

    @Test
    fun onlyMusicFilesOfTheExportAreRead() {
        assertTrue(SpotifyHistory.isHistoryFile("Spotify Extended Streaming History/Streaming_History_Audio_2019-2021_0.json"))
        assertTrue(SpotifyHistory.isHistoryFile("MyData/StreamingHistory_music_0.json"))
        assertFalse(SpotifyHistory.isHistoryFile("Spotify Extended Streaming History/Streaming_History_Video_2020-2023.json"))
        assertFalse(SpotifyHistory.isHistoryFile("MyData/StreamingHistory_podcast_0.json"))
        assertFalse(SpotifyHistory.isHistoryFile("MyData/Userdata.json"))
    }
}
