package com.sanobld.laststats.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class EcoModeControllerTest {

    private fun d(
        manual: Boolean = false,
        follow: Boolean = false,
        saver: Boolean = false,
        auto: Boolean = false,
        level: Int = 80,
        threshold: Int = 20,
    ) = EcoModeController.decide(manual, follow, saver, auto, level, threshold)

    @Test
    fun offByDefault() {
        assertEquals("", d())
    }

    @Test
    fun manualWinsOverEverything() {
        assertEquals("manual", d(manual = true, follow = true, saver = true, auto = true, level = 5))
    }

    @Test
    fun systemSaverNeedsTheFollowSwitch() {
        assertEquals("", d(saver = true))
        assertEquals("system", d(follow = true, saver = true))
        assertEquals("", d(follow = true, saver = false))
    }

    @Test
    fun systemBeatsBattery() {
        assertEquals("system", d(follow = true, saver = true, auto = true, level = 5))
    }

    @Test
    fun batteryNeedsTheAutoSwitch() {
        assertEquals("", d(level = 5))
        assertEquals("battery", d(auto = true, level = 5))
    }

    @Test
    fun batteryThresholdIsInclusive() {
        assertEquals("battery", d(auto = true, level = 20, threshold = 20))
        assertEquals("", d(auto = true, level = 21, threshold = 20))
    }

    @Test
    fun unknownLevelNeverTriggers() {
        assertEquals("", d(auto = true, level = -1, threshold = 50))
    }

    @Test
    fun emptyBatteryTriggersAtZero() {
        assertEquals("battery", d(auto = true, level = 0, threshold = 0))
    }

    @Test
    fun pollIntervals() {
        assertEquals(EcoModeController.FAST_POLL_MS, EcoModeController.pollInterval(followSystem = true, supported = true))
        assertEquals(EcoModeController.SLOW_POLL_MS, EcoModeController.pollInterval(followSystem = true, supported = false))
        assertEquals(EcoModeController.SLOW_POLL_MS, EcoModeController.pollInterval(followSystem = false, supported = true))
    }
}
