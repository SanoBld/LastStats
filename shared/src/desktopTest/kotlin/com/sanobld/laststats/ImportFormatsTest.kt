package com.sanobld.laststats

import com.sanobld.laststats.domain.ImportFormats
import com.sanobld.laststats.domain.ImportSource
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** Small files shaped like each platform's export. */
class ImportFormatsTest {
    private val tmp = System.getProperty("java.io.tmpdir")

    private fun zip(vararg files: Pair<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { z ->
            for ((name, data) in files) {
                z.putNextEntry(ZipEntry(name))
                z.write(data)
                z.closeEntry()
            }
        }
        return out.toByteArray()
    }

    private val spotify = """[{"ts":"2019-03-02T10:05:00Z","ms_played":200000,"master_metadata_track_name":"Song","master_metadata_album_artist_name":"Band","master_metadata_album_album_name":"LP"},
        {"ts":"2019-03-02T10:06:00Z","ms_played":1000,"master_metadata_track_name":"Skip","master_metadata_album_artist_name":"Band"}]"""

    @Test
    fun spotifyZipInsideZip() {
        val inner = zip("Spotify Extended Streaming History/Streaming_History_Audio_2019.json" to spotify.encodeToByteArray())
        val r = assertNotNull(ImportFormats.read("my_data.zip", zip("export.zip" to inner), tmp))
        assertEquals(ImportSource.Spotify.id, r.source)
        assertEquals(1, r.plays.size)
        assertEquals(1, r.tooShort)
        assertEquals("LP", r.plays[0].album)
    }

    @Test
    fun deezerSheet() {
        val strings = listOf("Song Title", "Artist", "ISRC", "Album Title", "Listening Time", "Date", "One &amp; Two", "Band", "X1", "LP")
        val shared = "<sst>" + strings.joinToString("") { "<si><t>$it</t></si>" } + "</sst>"
        fun s(ref: String, i: Int) = "<c r=\"$ref\" t=\"s\"><v>$i</v></c>"
        fun text(ref: String, v: String) = "<c r=\"$ref\" t=\"inlineStr\"><is><t>$v</t></is></c>"
        val sheet = "<worksheet><sheetData><row r=\"1\">" + s("A1", 0) + s("B1", 1) + s("C1", 2) + s("D1", 3) + s("E1", 4) + s("F1", 5) + "</row>" +
            "<row r=\"2\">" + s("A2", 6) + s("B2", 7) + s("C2", 8) + s("D2", 9) + "<c r=\"E2\"><v>180</v></c>" + text("F2", "2018-05-04 21:00:00") + "</row>" +
            "<row r=\"3\">" + s("A3", 6) + s("B3", 7) + "<c r=\"E3\"><v>5</v></c>" + text("F3", "2018-05-04 21:05:00") + "</row>" +
            "</sheetData></worksheet>"
        val xlsx = zip(
            "xl/workbook.xml" to "<workbook><sheets><sheet name=\"10_listeningHistory\"/></sheets></workbook>".encodeToByteArray(),
            "xl/sharedStrings.xml" to shared.encodeToByteArray(),
            "xl/worksheets/sheet1.xml" to sheet.encodeToByteArray(),
        )
        val r = assertNotNull(ImportFormats.read("deezer-data.xlsx", xlsx, tmp))
        assertEquals(ImportSource.Deezer.id, r.source)
        assertEquals(1, r.plays.size)
        assertEquals(1, r.tooShort)
        assertEquals("One & Two", r.plays[0].track)
        assertEquals(1525467600L, r.plays[0].ts)
    }

    @Test
    fun applePlayActivityAndDailyTracks() {
        val activity = "Artist Name,Song Name,Album Name,Event Type,Event Start Timestamp,Play Duration Milliseconds\n" +
            "Band,Song,LP,PLAY_END,2020-01-02T08:00:00Z,200000\n,Nameless,LP,PLAY_END,2020-01-02T09:00:00Z,200000\n"
        val daily = "Track Description,Date Played,Play Count,Play Duration Milliseconds,Hours\n" +
            "Band - Song,20200102,1,200000,8\nBand - Other,20200103,2,400000,\"9, 10\"\n"
        val r = assertNotNull(
            ImportFormats.read(
                "apple.zip",
                zip("a/Apple Music Play Activity.csv" to activity.encodeToByteArray(), "a/Apple Music - Play History Daily Tracks.csv" to daily.encodeToByteArray()),
                tmp,
            ),
        )
        assertEquals(ImportSource.AppleMusic.id, r.source)
        // Daily Tracks names three plays, the activity log only one
        assertEquals(3, r.plays.size)
        assertEquals("Band", r.plays[0].artist)
    }

    @Test
    fun youTubeMusicWatchHistory() {
        val json = """[{"header":"YouTube Music","title":"Watched Song","titleUrl":"https://music.youtube.com/watch?v=1","subtitles":[{"name":"Band - Topic"}],"time":"2021-06-01T12:00:00.000Z"},
            {"header":"YouTube","title":"Watched A video","titleUrl":"https://www.youtube.com/watch?v=2","subtitles":[{"name":"Someone"}],"time":"2021-06-01T13:00:00.000Z"}]"""
        val r = assertNotNull(ImportFormats.read("watch-history.json", json.encodeToByteArray(), tmp))
        assertEquals(ImportSource.YouTubeMusic.id, r.source)
        assertEquals(1, r.plays.size)
        assertEquals("Band", r.plays[0].artist)
        assertEquals("Song", r.plays[0].track)
    }

    @Test
    fun amazonHistoryWithSavedMusic() {
        val history = "ASIN,Artist ASIN,Date,Listen Duration in Milliseconds,Product Name\n" +
            "T1,A1,2022-02-02T10:00:00Z,120000,Song\nT9,A9,2022-02-02T11:00:00Z,120000,Unknown\n"
        val saved = "ASIN,Artist ASIN,Artist Name,Album Name\nT1,A1,Band,LP\n"
        val r = assertNotNull(
            ImportFormats.read(
                "amazon.zip",
                zip("Listening History.csv" to history.encodeToByteArray(), "Saved Music.csv" to saved.encodeToByteArray()),
                tmp,
            ),
        )
        assertEquals(ImportSource.AmazonMusic.id, r.source)
        assertEquals(1, r.plays.size)
        assertEquals(1, r.noArtist)
        assertEquals("LP", r.plays[0].album)
    }

    @Test
    fun plainCsv() {
        val csv = "\uFEFFartist;track;album;date\n\"Band; the\";\"Say \"\"hi\"\"\";;31/12/2017 23:59\n"
        val r = assertNotNull(ImportFormats.read("plays.csv", csv.encodeToByteArray(), tmp))
        assertEquals(ImportSource.Csv.id, r.source)
        assertEquals("Band; the", r.plays[0].artist)
        assertEquals("Say \"hi\"", r.plays[0].track)
        assertEquals(1514764740L, r.plays[0].ts)
    }

    @Test
    fun otherFilesAreRefused() {
        assertNull(ImportFormats.read("notes.csv", "a,b\n1,2\n".encodeToByteArray(), tmp))
        assertNull(ImportFormats.read("x.json", "{}".encodeToByteArray(), tmp))
        assertNull(ImportFormats.read("broken.zip", byteArrayOf(0x50, 0x4b, 3, 4, 1, 2, 3), tmp))
    }
}
