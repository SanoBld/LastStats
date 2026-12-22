package com.sanobld.laststats.data.remote

import com.sanobld.laststats.core.MonoPcm
import com.sanobld.laststats.core.parseJson
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PreviewLyricsTest {
    @Test
    fun readsLrcTimesRepeatsAndOffset() {
        val lines = parseLrc("[ar:Someone]\n[offset:500]\n[00:10.50][01:00.5] Chorus\n[00:20.00]\nno time\n[00:30:25]<00:30.25>Word <00:31.00>by word")
        assertEquals(
            listOf(LyricLine(10.0, "Chorus"), LyricLine(19.5, ""), LyricLine(29.75, "Word by word"), LyricLine(60.0, "Chorus")),
            lines,
        )
    }

    @Test
    fun keepsOnlyTheLinesHeardInThePreview() {
        val all = listOf(LyricLine(10.0, "a"), LyricLine(48.0, "b"), LyricLine(55.0, "c"), LyricLine(79.0, "d"), LyricLine(81.0, "e"))
        val shown = linesInPreview(all, 50.0)
        assertEquals(listOf(LyricLine(-2.0, "b"), LyricLine(5.0, "c"), LyricLine(29.0, "d")), shown)
        assertEquals(0, activeLine(shown, 0.0))
        assertEquals(1, activeLine(shown, 5.0))
        assertEquals(-1, activeLine(linesInPreview(all, 0.0), 3.0))
        assertTrue(linesInPreview(listOf(LyricLine(0.0, "a"), LyricLine(20.0, "")), 25.0).isEmpty())
    }

    @Test
    fun twoPiecesMustAgree() {
        val a = SoundMatch(48.9, "X")
        val elsewhere = SoundMatch(32.9, "X")
        val b = SoundMatch(49.06, "")
        assertNull(PreviewLocator.agree(emptyList()))
        assertNull(PreviewLocator.agree(listOf(a)))
        assertNull(PreviewLocator.agree(listOf(a, elsewhere)))
        assertEquals(a to b, PreviewLocator.agree(listOf(a, elsewhere, b)))
    }

    @Test
    fun readsTheOffsetOfAShazamAnswer() {
        val m = PreviewLocator.parseMatch(parseJson("""{"matches":[{"id":"1","offset":45.6}],"track":{"isrc":"USQX91300108"}}""")!!)!!
        assertEquals(45.6, m.offsetSec)
        assertEquals("USQX91300108", m.isrc)
        assertNull(PreviewLocator.parseMatch(parseJson("""{"matches":[]}""")!!))
    }

    @Test
    fun resamplingKeepsLowNotesAndDropsHighOnes() {
        fun level(hz: Double): Double {
            val out = PreviewLocator.to16k(MonoPcm(44_100, ShortArray(44_100) { (10_000 * sin(2 * PI * hz * it / 44_100)).toInt().toShort() }))
            assertTrue(abs(out.size - 16_000) <= 1)
            val mid = out.slice(1_000 until 15_000)
            return sqrt(mid.sumOf { it.toDouble() * it } / mid.size) / (10_000 / sqrt(2.0))
        }
        assertEquals(1.0, level(1_000.0), 0.02)
        assertEquals(1.0, level(5_000.0), 0.05)
        assertTrue(level(12_000.0) < 0.02)
    }

    /** Same input and same result as Metrolist's own test of the generator. */
    @Test
    fun fingerprintMatchesMetrolist() {
        var noise = 12345
        val pcm = ShortArray(16_000 * 12) {
            noise = noise * 1664525 + 1013904223
            (noise ushr 16).toShort()
        }
        val signature = ShazamSignatureGenerator.fromPcm(pcm)
        assertEquals(13241, signature.length)
        assertEquals(-771824122, signature.hashCode())
    }
}
