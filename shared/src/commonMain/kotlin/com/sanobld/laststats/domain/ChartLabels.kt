package com.sanobld.laststats.domain

/** Checks for names that come from the cache or the API. */
object ChartLabels {
    private val uuid = Regex("^[0-9a-fA-F\\-]{36}$")

    /** False for empty text, JSON-like text, debug strings and ids. */
    fun isValid(s: String): Boolean {
        if (s.isEmpty()) return false
        if (s.startsWith("[") && s.endsWith("]")) return false
        if (s.startsWith("{") && s.endsWith("}")) return false
        if (s.startsWith("Instance of")) return false
        if (uuid.matches(s)) return false
        return true
    }

    /** 1.2M for millions, plain number below. */
    fun fmtExact(n: Int): String {
        if (n < 1_000_000) return n.toString()
        val tenths = (n / 100_000.0).let { kotlin.math.round(it).toInt() }
        return "${tenths / 10}.${tenths % 10}M"
    }
}
