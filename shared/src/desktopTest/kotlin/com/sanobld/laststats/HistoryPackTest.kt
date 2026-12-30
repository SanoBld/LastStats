package com.sanobld.laststats

import com.sanobld.laststats.data.model.Scrobble
import com.sanobld.laststats.system.devices.HistoryPack
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HistoryPackTest {
    private fun plays(n: Int, from: Long) = List(n) {
        Scrobble(from + it * 200L, "Titre n° ${(it * 7) % 30_000} 🎵", "Artiste ${(it * 3) % 4_000}", if (it % 9 == 0) "" else "Album \"${it % 6_000}\"")
    }

    private fun year(list: List<Scrobble>, ok: Boolean) =
        """{"v":2,"ok":$ok,"data":[${list.joinToString(",") { it.toJsonArray().toString() }}]}"""

    private fun list(l: List<Scrobble>) = "[${l.joinToString(",") { it.toJsonArray().toString() }}]"

    @Test
    fun comesBackExactly() {
        val a = plays(500, 1_500_000_000)
        val b = plays(300, 1_600_000_000)
        val raw = linkedMapOf(
            "year_2017" to year(a, true), "year_2020" to year(b, false), "meta" to """{"ts":1,"data":{"loaded_years":[2017]}}""",
            "imported_2017" to list(a), "imported_dz-2020" to list(b),
        )
        val files = listOf(HistoryPack.File("endsong.zip", "sp", 3, 2, 1, a), HistoryPack.File("deezer.xlsx", "dz", 0, 0, 0, b.reversed()))
        val back = HistoryPack.decode(HistoryPack.encode(HistoryPack.Content(raw, files)))!!
        assertEquals(raw, back.raw)
        assertEquals(files.map { it.name to it.plays }, back.files.map { it.name to it.plays })
        assertEquals(listOf(3, 2, 1), back.files[0].let { listOf(it.tooShort, it.podcasts, it.noArtist) })
    }

    /** Ten years at 40 plays a day, half of them imported: a few files of the relay, far under its 18 MB. */
    @Test
    fun yearsOfListeningFitTheRelay() {
        val raw = LinkedHashMap<String, String>()
        val files = ArrayList<HistoryPack.File>()
        for (y in 0 until 10) {
            val l = plays(15_000, 1_400_000_000L + y * 31_536_000L)
            raw["year_${2014 + y}"] = year(l, true)
            if (y < 5) {
                raw["imported_${2014 + y}"] = list(l)
                files.add(HistoryPack.File("f$y.json", "sp", 0, 0, 0, l))
            }
        }
        val size = HistoryPack.encode(HistoryPack.Content(raw, files)).length
        println("150 000 plays packed: $size")
        assertTrue(size < 12 * 1024 * 1024, "$size")
    }
}
