package com.sanobld.laststats.domain

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.daysUntil

/** Picks the greeting key shown in the dashboard header. Pure, no clock access. */
object GreetingEngine {

    /** The chosen string key plus its arguments. */
    data class Greeting(val key: String, val args: Map<String, String>)

    /** A friend who is close to our scrobble count. */
    data class FriendCount(val username: String, val playcount: Long)

    private val southCountries = setOf(
        "AU", "NZ", "AR", "CL", "UY", "PY", "BO", "PE", "ZA", "BR", "MG", "MZ", "ZW", "NA", "BW", "FJ",
    )

    /** Easter Sunday of [year] (Gregorian). */
    fun easterSunday(year: Int): LocalDate {
        val a = year % 19
        val b = year / 100
        val c = year % 100
        val d = b / 4
        val e = b % 4
        val f = (b + 8) / 25
        val g = (b - f + 1) / 3
        val h = (19 * a + b - d - g + 15) % 30
        val i = c / 4
        val k = c % 4
        val l = (32 + 2 * e + 2 * i - h - k) % 7
        val m = (a + 11 * h + 22 * l) / 451
        val month = (h + l - 7 * m + 114) / 31
        val day = (h + l - 7 * m + 114) % 31 + 1
        return LocalDate(year, month, day)
    }

    /** Season name for [month], flipped for southern countries. */
    fun season(month: Int, countryCode: String): String {
        val m = if (southCountries.contains(countryCode.uppercase())) (month + 5) % 12 + 1 else month
        return when (m) {
            in 3..5 -> "spring"
            in 6..8 -> "summer"
            in 9..11 -> "autumn"
            else -> "winter"
        }
    }

    /**
     * [registeredUnix] is the account creation time in seconds, 0 if unknown.
     * [seed] picks one entry in the pool, so the greeting stays stable per screen.
     */
    fun choose(
        name: String,
        now: LocalDateTime,
        registeredUnix: Long,
        registeredAt: LocalDate?,
        total: Long,
        avgPerDay: Double,
        nowPlaying: Boolean,
        friends: List<FriendCount>,
        countryCode: String,
        seed: Int,
    ): Greeting {
        val today = now.date
        val alt = seed % 2 + 1
        if (registeredUnix > 0 && registeredAt != null) {
            val years = today.year - registeredAt.year
            if (years >= 1 && registeredAt.monthNumber == today.monthNumber && registeredAt.dayOfMonth == today.dayOfMonth) {
                return Greeting("gr_birthday$alt", mapOf("name" to name, "years" to years.toString()))
            }
        }
        if (total > 0) {
            for (f in friends) {
                if (f.playcount < total && f.playcount >= total * 0.93) {
                    return Greeting("gr_catchup$alt", mapOf("name" to name, "friend" to f.username))
                }
            }
        }
        val args = mapOf("name" to name)
        val md = today.monthNumber * 100 + today.dayOfMonth
        val sinceEaster = easterSunday(today.year).daysUntil(today)
        if (md == 1224 || md == 1225) return Greeting("gr_christmas$alt", args)
        if (md == 1231 || md == 101) return Greeting("gr_newyear$alt", args)
        if (sinceEaster in 0..1) return Greeting("gr_easter$alt", args)
        val pool = ArrayList<String>()
        val s = season(today.monthNumber, countryCode)
        pool += "gr_${s}1"
        pool += "gr_${s}2"
        val h = now.hour
        val part = if (h < 5) "night" else if (h < 12) "morning" else if (h < 18) "afternoon" else "evening"
        for (i in 1..3) pool += "gr_$part$i"
        if (today.dayOfWeek == DayOfWeek.SATURDAY || today.dayOfWeek == DayOfWeek.SUNDAY) {
            pool += "gr_weekend1"
            pool += "gr_weekend2"
        }
        if (nowPlaying) {
            pool += "gr_playing1"
            pool += "gr_playing2"
            pool += "gr_playing3"
        }
        if (avgPerDay >= 40) {
            pool += "gr_heavy1"
            pool += "gr_heavy2"
        }
        return Greeting(pool[seed.mod(pool.size)], args)
    }
}
