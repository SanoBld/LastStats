package com.sanobld.laststats.ui.screens.recap

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

class PulseTempoTest {
    // 76.5 granules a second (44.1 kHz), 30 s, a clear onset every 0.5 s (120 BPM) starting at 0.2 s
    private val rate = 44100 / 576.0
    private fun track(bpm: Double): PulseTrack {
        val n = (rate * 30).toInt()
        val onset = FloatArray(n)
        var t = 0.2
        while (t * rate < n) {
            onset[(t * rate).toInt()] = 1f
            t += 0.5
        }
        return PulseTrack(FloatArray(n) { 0.5f }, onset, rate, bpm, 0.0)
    }

    @Test
    fun catalogTempoIsFoldedToTheSpeedHeard() {
        // Deezer gives half time (60): the beat grid stays at the 120 BPM heard
        val t = track(118.5).withCatalogTempo(60.0)
        assertEquals(120.0, t.bpm, 0.001)
        assertEquals(60.0, t.catalogBpm, 0.001)
        // The beats are placed again on the onsets (0.2 s, one granule of tolerance)
        assertTrue(kotlin.math.abs(t.phase - 0.2) < 1.5 / rate, "phase ${t.phase}")
    }

    @Test
    fun shownBpmIsTheCatalogue() {
        assertEquals(60, track(118.5).withCatalogTempo(60.0).shownBpm)
        assertEquals(119, track(118.6).shownBpm)
    }

    @Test
    fun unknownCatalogueKeepsTheTrack() {
        val t = track(120.0)
        assertSame(t, t.withCatalogTempo(0.0))
    }
}
