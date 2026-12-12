package com.sanobld.laststats.domain

import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.model.AchievementInput
import com.sanobld.laststats.data.model.AchievementProgress
import com.sanobld.laststats.data.model.AchvCategory
import com.sanobld.laststats.data.model.Achievements
import com.sanobld.laststats.data.model.CardTier
import com.sanobld.laststats.data.model.CategorySummary
import com.sanobld.laststats.data.model.PlayTierOrder
import com.sanobld.laststats.data.model.PlayTierThresholds
import com.sanobld.laststats.data.model.ProfileTierThresholds
import kotlin.math.sqrt

/** Pure achievement rules. Nothing here touches the network or the disk. */
object AchievementsEngine {

    /** Infinite account level from total scrobbles. Each level needs more than the last. */
    fun accountLevel(totalScrobbles: Int): Int {
        if (totalScrobbles <= 0) return 1
        return sqrt(totalScrobbles / 25.0).toInt() + 1
    }

    /** Total scrobbles needed to reach [level]. */
    fun levelThreshold(level: Int): Int {
        val l = (level - 1).coerceAtLeast(0)
        return 25 * l * l
    }

    /** Best streak in days and best single day, from unix second timestamps. */
    data class StreakResult(val bestStreakDays: Int, val bestDayScrobbles: Int)

    fun computeStreakAndMarathon(timestamps: Sequence<Long>): StreakResult {
        val dayCounts = HashMap<Long, Int>()
        for (ts in timestamps) {
            val day = ts.floorDiv(86400L)
            dayCounts[day] = (dayCounts[day] ?: 0) + 1
        }
        if (dayCounts.isEmpty()) return StreakResult(0, 0)
        val days = dayCounts.keys.sorted()
        var best = 1
        var cur = 1
        for (i in 1 until days.size) {
            if (days[i] == days[i - 1] + 1) {
                cur++
                if (cur > best) best = cur
            } else {
                cur = 1
            }
        }
        return StreakResult(best, dayCounts.values.max())
    }

    /** Same as above but reads years one by one, so a big history is never held twice. */
    fun computeStreakAndMarathon(years: List<Int>, timestampsForYear: (Int) -> List<Long>): StreakResult =
        computeStreakAndMarathon(years.asSequence().flatMap { timestampsForYear(it).asSequence() })

    fun tierForPlays(n: Int): CardTier {
        var best = CardTier.None
        for (i in PlayTierThresholds.indices) if (n >= PlayTierThresholds[i]) best = PlayTierOrder[i]
        return best
    }

    /** Next threshold above [n], or null once the top tier is reached. */
    fun nextPlayThreshold(n: Int): Int? = PlayTierThresholds.firstOrNull { n < it }

    fun profileTier(unlockedCount: Int): CardTier {
        var best = CardTier.None
        for (i in ProfileTierThresholds.indices) if (unlockedCount >= ProfileTierThresholds[i]) best = PlayTierOrder[i]
        return best
    }

    fun computeAchievements(input: AchievementInput): List<AchievementProgress> {
        fun currentFor(c: AchvCategory): Int = when (c) {
            AchvCategory.Listening -> input.totalScrobbles
            AchvCategory.Artists -> input.artistCount
            AchvCategory.Albums -> input.albumCount
            AchvCategory.Tracks -> input.trackCount
            AchvCategory.Loyalty -> input.yearsRegistered
            AchvCategory.Pace -> input.weeklyAvg
            AchvCategory.Streak -> input.bestStreakDays
            AchvCategory.Marathon -> input.bestDayScrobbles
            AchvCategory.Social -> input.friendsCount
            AchvCategory.Comparisons -> input.comparisonsCount
        }
        return Achievements.map { d ->
            val cur = currentFor(d.category)
            AchievementProgress(d, cur, cur >= d.threshold)
        }
    }

    fun summarizeCategory(items: List<AchievementProgress>): CategorySummary {
        val current = items.firstOrNull()?.current ?: 0
        var tier = CardTier.None
        var next: AchievementProgress? = null
        for (a in items) {
            if (a.unlocked) tier = a.def.tier else if (next == null) next = a
        }
        return CategorySummary(current, tier, next)
    }

    fun byCategory(all: List<AchievementProgress>): Map<AchvCategory, List<AchievementProgress>> {
        val out = LinkedHashMap<AchvCategory, List<AchievementProgress>>()
        for (c in AchvCategory.entries) out[c] = all.filter { it.def.category == c }
        return out
    }

    /** Weekly average over the account lifetime, at least one week. */
    fun weeklyAverage(totalScrobbles: Int, registeredAtSeconds: Long, nowSeconds: Long): Int {
        if (registeredAtSeconds <= 0L) return 0
        val weeks = ((nowSeconds - registeredAtSeconds) / (7 * 86400L)).coerceAtLeast(1L)
        return (totalScrobbles / weeks).toInt()
    }

    /** Whole years since the account was created. */
    fun yearsRegistered(registeredAtSeconds: Long, nowSeconds: Long): Int {
        if (registeredAtSeconds <= 0L) return 0
        return ((nowSeconds - registeredAtSeconds) / (365.25 * 86400.0)).toInt().coerceAtLeast(0)
    }
}

/** Social counters kept in the settings, read by the achievements screen. */
object AchievementsExtras {
    fun friendsCount(): Int = AppContainer.instance.settings.get(Prefs.favProfiles).size

    fun comparisonsCount(): Int = AppContainer.instance.settings.get(Prefs.comparisonsCount)

    /** Called once per finished comparison with another user. Re-comparing the same friend still counts. */
    fun recordComparison() {
        val s = AppContainer.instance.settings
        s.put(Prefs.comparisonsCount, s.get(Prefs.comparisonsCount) + 1)
    }
}
