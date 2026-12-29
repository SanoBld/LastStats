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
        nowArtist: String = "",
        nowTrack: String = "",
        weekArtist: String = "",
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
        val args = mapOf(
            "name" to name, "artist" to nowArtist, "track" to nowTrack, "week" to weekArtist, "count" to formatCount(total),
        )
        val md = today.monthNumber * 100 + today.dayOfMonth
        val sinceEaster = easterSunday(today.year).daysUntil(today)
        if (md == 1224 || md == 1225) return Greeting("gr_christmas$alt", args)
        if (md == 1231 || md == 101) return Greeting("gr_newyear$alt", args)
        if (sinceEaster in 0..1) return Greeting("gr_easter$alt", args)
        if (md == 621) return Greeting("gr_musicday1", args)
        if (md == 1031) return Greeting("gr_halloween1", args)
        if (md == 214) return Greeting("gr_valentine1", args)
        // Close to a round number of scrobbles (the next 10 000, within 1 %): said before anything else of the day
        if (total >= 1_000) {
            val step = if (total < 10_000) 1_000L else 10_000L
            val next = (total / step + 1) * step
            if (next - total <= step / 100) return Greeting("gr_milestone1", args + ("count" to formatCount(next)))
        }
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
        // More of each moment, added after the first ones (the first picks stay the same)
        pool += "gr_${s}3"
        if (s == "winter") pool += "gr_winter4"
        for (i in 4..5) pool += "gr_$part$i"
        if (h in 12..13) pool += "gr_lunch1"
        when (today.dayOfWeek) {
            DayOfWeek.MONDAY -> pool += "gr_monday1"
            DayOfWeek.FRIDAY -> { pool += "gr_friday1"; pool += "gr_friday2" }
            DayOfWeek.SATURDAY, DayOfWeek.SUNDAY -> pool += "gr_weekend3"
            else -> {}
        }
        if (today.dayOfMonth == 1) pool += "gr_newmonth1"
        if (nowPlaying) {
            pool += "gr_playing4"
            pool += "gr_playing5"
        }
        when (today.dayOfWeek) {
            DayOfWeek.TUESDAY -> pool += "gr_tuesday1"
            DayOfWeek.WEDNESDAY -> pool += "gr_wednesday1"
            DayOfWeek.THURSDAY -> pool += "gr_thursday1"
            DayOfWeek.SUNDAY -> pool += "gr_sunday1"
            else -> {}
        }
        // About what the person listens to: twice in the pool, so it comes up more often than one plain line
        repeat(2) {
            if (nowArtist.isNotEmpty()) pool += "gr_nowartist1"
            if (nowTrack.isNotEmpty()) pool += "gr_nowtrack1"
            if (weekArtist.isNotEmpty()) { pool += "gr_weekartist1"; pool += "gr_weekartist2" }
        }
        if (total >= 1_000) pool += "gr_total1"
        if (avgPerDay >= 40) pool += "gr_heavy3"
        if (avgPerDay in 0.1..5.0) pool += "gr_calm1"
        if (registeredAt != null) {
            val days = registeredAt.daysUntil(today)
            val years = days / 365
            if (years >= 5) return Greeting(pool[seed.mod(pool.size)], args).let {
                // One time in four, the long friendship with the app
                if (seed.mod(4) == 3) Greeting("gr_veteran1", args + ("years" to years.toString())) else it
            }
            if (days in 0..30) pool += "gr_newbie1"
        }
        return Greeting(pool[seed.mod(pool.size)], args)
    }

    private fun formatCount(n: Long): String = n.toString().reversed().chunked(3).joinToString(" ").reversed()
}
