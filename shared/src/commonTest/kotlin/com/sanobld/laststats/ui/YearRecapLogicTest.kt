package com.sanobld.laststats.ui

import com.sanobld.laststats.ui.screens.recap.YrBg
import com.sanobld.laststats.ui.screens.recap.yrHours
import kotlin.test.Test
import kotlin.test.assertEquals

class YearRecapLogicTest {
    @Test
    fun hoursUseThreeAndAHalfMinutesPerTrack() {
        assertEquals(0, yrHours(0))
        assertEquals(58, yrHours(1000))
        assertEquals(583, yrHours(10_000))
    }

    @Test
    fun coverModeIsReadFromItsSavedName() {
        assertEquals(YrBg.Full, YrBg.from("full", YrBg.Band))
        assertEquals(YrBg.Band, YrBg.from("band", YrBg.Full))
        assertEquals(YrBg.None, YrBg.from("none", YrBg.Full))
        assertEquals(YrBg.Band, YrBg.from("", YrBg.Band))
        assertEquals("band", YrBg.Band.key)
    }
}
