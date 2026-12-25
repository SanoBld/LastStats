package com.sanobld.laststats

import com.sanobld.laststats.core.HapticHit
import com.sanobld.laststats.core.HitCursor
import com.sanobld.laststats.core.HitKind
import com.sanobld.laststats.core.MonoPcm
import com.sanobld.laststats.core.buildHapticScore
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HapticScoreTest {
    private val rate = 44100

    /** 30 s with a 60 Hz kick every half second (120 BPM). */
    private fun kicks() = MonoPcm(rate, ShortArray(rate * 30) { i ->
        val t = (i % (rate / 2)).toDouble() / rate
        (sin(2 * PI * 60 * t) * exp(-t / 0.08) * 24000).toInt().toShort()
    })

    @Test
    fun followsTheKick() {
        val hits = buildHapticScore(kicks(), 120.0, 0.0).hits
        assertTrue(hits.size in 55..61, "${hits.size} hits")
        // Every hit on a kick (but the first one, at the very start, has nothing before it)
        assertTrue(hits.all { val off = it.time % 0.5; minOf(off, abs(0.5 - off)) < 0.05 })
    }

    @Test
    fun silenceGivesNothing() {
        assertEquals(0, buildHapticScore(MonoPcm(rate, ShortArray(rate * 30)), 0.0, 0.0).hits.size)
        assertEquals(0, buildHapticScore(MonoPcm(rate, ShortArray(0)), 120.0, 0.0).hits.size)
    }

    @Test
    fun cursorPlaysEachHitOnceAndSleepsBetween() {
        val hits = listOf(0.5, 1.0, 1.5).map { HapticHit(it, 1f, HitKind.Bass) }
        val cursor = HitCursor(hits)
        fun play(from: Double, to: Double): Pair<List<Double>, Int> {
            var p = from
            var wakes = 0
            val played = ArrayList<Double>()
            while (p < to) {
                cursor.due(p)?.let { played.add(it.time) }
                p += cursor.waitMs(p) / 1000.0
                wakes++
            }
            return played to wakes
        }
        val (first, wakes) = play(0.0, 2.0)
        assertEquals(listOf(0.5, 1.0, 1.5), first)
        assertTrue(wakes < 60, "$wakes wake-ups in 2 s")
        // Loop back, then a seek forward past a hit: no burst of the ones skipped
        assertEquals(listOf(0.5, 1.0, 1.5), play(0.0, 2.0).first)
        cursor.reset()
        assertNull(cursor.due(1.2))
    }
}
