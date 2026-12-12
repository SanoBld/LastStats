package com.sanobld.laststats.domain

import com.sanobld.laststats.data.model.AchievementInput
import com.sanobld.laststats.data.model.AchvCategory
import com.sanobld.laststats.data.model.CardTier
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AchievementsTest {

    private val day = 86400L

    @Test
    fun levelStartsAtOne() {
        assertEquals(1, AchievementsEngine.accountLevel(0))
        assertEquals(1, AchievementsEngine.accountLevel(-5))
        assertEquals(1, AchievementsEngine.accountLevel(24))
    }

    @Test
    fun levelGrowsQuadratically() {
        assertEquals(2, AchievementsEngine.accountLevel(25))
        assertEquals(3, AchievementsEngine.accountLevel(100))
        assertEquals(11, AchievementsEngine.accountLevel(2500))
    }

    @Test
    fun thresholdMatchesLevel() {
        assertEquals(0, AchievementsEngine.levelThreshold(1))
        assertEquals(25, AchievementsEngine.levelThreshold(2))
        assertEquals(100, AchievementsEngine.levelThreshold(3))
        for (l in 1..40) {
            val need = AchievementsEngine.levelThreshold(l)
            assertEquals(l, AchievementsEngine.accountLevel(need))
        }
    }

    @Test
    fun streakOfEmptyHistoryIsZero() {
        val r = AchievementsEngine.computeStreakAndMarathon(emptySequence())
        assertEquals(0, r.bestStreakDays)
        assertEquals(0, r.bestDayScrobbles)
    }

    @Test
    fun streakCountsConsecutiveDays() {
        val ts = listOf(0L, day, 2 * day, 5 * day, 6 * day)
        val r = AchievementsEngine.computeStreakAndMarathon(ts.asSequence())
        assertEquals(3, r.bestStreakDays)
    }

    @Test
    fun marathonIsBusiestDay() {
        val ts = listOf(10L, 20L, 30L, day + 5, 3 * day)
        val r = AchievementsEngine.computeStreakAndMarathon(ts.asSequence())
        assertEquals(3, r.bestDayScrobbles)
        assertEquals(2, r.bestStreakDays)
    }

    @Test
    fun streakReadsYearsInOrder() {
        val byYear = mapOf(2023 to listOf(0L, day), 2024 to listOf(2 * day))
        val r = AchievementsEngine.computeStreakAndMarathon(listOf(2023, 2024)) { byYear.getValue(it) }
        assertEquals(3, r.bestStreakDays)
    }

    @Test
    fun playTiersFollowThresholds() {
        assertEquals(CardTier.None, AchievementsEngine.tierForPlays(9))
        assertEquals(CardTier.Bronze, AchievementsEngine.tierForPlays(10))
        assertEquals(CardTier.Gold, AchievementsEngine.tierForPlays(50))
        assertEquals(CardTier.Iridescent, AchievementsEngine.tierForPlays(99999))
    }

    @Test
    fun nextThresholdEndsAtTop() {
        assertEquals(10, AchievementsEngine.nextPlayThreshold(0))
        assertEquals(25, AchievementsEngine.nextPlayThreshold(10))
        assertNull(AchievementsEngine.nextPlayThreshold(5000))
    }

    @Test
    fun profileTierFollowsUnlockedCount() {
        assertEquals(CardTier.None, AchievementsEngine.profileTier(1))
        assertEquals(CardTier.Bronze, AchievementsEngine.profileTier(2))
        assertEquals(CardTier.Iridescent, AchievementsEngine.profileTier(40))
    }

    @Test
    fun emptyInputUnlocksNothing() {
        val all = AchievementsEngine.computeAchievements(AchievementInput(0, 0, 0, 0, 0, 0))
        assertTrue(all.none { it.unlocked })
    }

    @Test
    fun scrobblesUnlockListening() {
        val all = AchievementsEngine.computeAchievements(AchievementInput(1000, 0, 0, 0, 0, 0))
        val listening = all.filter { it.def.category == AchvCategory.Listening }
        assertEquals(3, listening.count { it.unlocked })
        assertTrue(all.filter { it.def.category == AchvCategory.Artists }.none { it.unlocked })
    }

    @Test
    fun socialUsesFriendsAndComparisons() {
        val input = AchievementInput(0, 0, 0, 0, 0, 0, friendsCount = 3, comparisonsCount = 2)
        val all = AchievementsEngine.computeAchievements(input)
        assertTrue(all.filter { it.def.category == AchvCategory.Social }.any { it.unlocked })
        assertTrue(all.filter { it.def.category == AchvCategory.Comparisons }.all { it.current == 2 })
    }

    @Test
    fun summaryFindsTierAndNext() {
        val all = AchievementsEngine.computeAchievements(AchievementInput(600, 0, 0, 0, 0, 0))
        val s = AchievementsEngine.summarizeCategory(all.filter { it.def.category == AchvCategory.Listening })
        assertEquals(600, s.current)
        assertEquals(CardTier.Silver, s.tier)
        assertNotNull(s.next)
        assertEquals(1000, s.next!!.def.threshold)
    }

    @Test
    fun summaryOfEmptyListIsNeutral() {
        val s = AchievementsEngine.summarizeCategory(emptyList())
        assertEquals(0, s.current)
        assertEquals(CardTier.None, s.tier)
        assertNull(s.next)
    }

    @Test
    fun byCategoryHasEveryCategory() {
        val all = AchievementsEngine.computeAchievements(AchievementInput(0, 0, 0, 0, 0, 0))
        val map = AchievementsEngine.byCategory(all)
        assertEquals(AchvCategory.entries.size, map.size)
        assertEquals(all.size, map.values.sumOf { it.size })
    }

    @Test
    fun weeklyAverageHasOneWeekMinimum() {
        assertEquals(70, AchievementsEngine.weeklyAverage(70, 1000L, 1000L + day))
        assertEquals(10, AchievementsEngine.weeklyAverage(100, 0L + 1, 1L + 10 * 7 * day))
        assertEquals(0, AchievementsEngine.weeklyAverage(100, 0L, 5L * day))
    }

    @Test
    fun yearsRegisteredRoundsDown() {
        assertEquals(0, AchievementsEngine.yearsRegistered(0L, 100L))
        assertEquals(2, AchievementsEngine.yearsRegistered(1L, 1L + (2.5 * 365.25 * day).toLong()))
    }
}
