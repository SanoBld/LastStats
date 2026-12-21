package com.sanobld.laststats.ui.screens.settings

/** Plain logic of the settings pages. No screen code here, so it can be tested. */
object SettingsLogic {
    /** The blocks under "now playing" that can be hidden and sorted. */
    val DefaultSectionOrder = listOf("stats", "discover", "recent", "friends", "chart")

    private const val FROM = "àáâãäåçèéêëìíîïñòóôõöùúûüýÿœ"
    private const val TO = "aaaaaaceeeeiiiinooooouuuuyyo"

    /** Lower case without accents, so "Éco" finds "eco". */
    fun fold(s: String): String {
        val b = StringBuilder()
        for (c in s.lowercase()) {
            when (c) {
                // Ligatures fold to two letters ("cœur" -> "coeur").
                'œ' -> b.append("oe")
                'æ' -> b.append("ae")
                'ß' -> b.append("ss")
                else -> {
                    val i = FROM.indexOf(c)
                    b.append(if (i >= 0) TO[i] else c)
                }
            }
        }
        return b.toString()
    }

    /** True when every word of [query] is somewhere in [haystack], or a long entry is inside the query. */
    fun matches(query: String, haystack: Iterable<String>): Boolean {
        val q = fold(query.trim())
        if (q.isEmpty()) return true
        val hay = haystack.map { fold(it) }
        val joined = hay.joinToString(" | ")
        if (q.split(Regex("\\s+")).all { joined.contains(it) }) return true
        // A keyword typed inside a longer query ("theme sombre"): whole words only, so "rapide" never finds "api"
        val padded = " $q "
        return hay.any { it.length >= 3 && padded.contains(" $it ") }
    }

    /** True when every word of [query] is in [text] (accents and case ignored). */
    fun matchesText(query: String, text: String): Boolean {
        val q = fold(query.trim())
        if (q.length < 2) return false
        val t = fold(text)
        return q.split(spacesRx).all { t.contains(it) }
    }

    /** A string of the app as shown in a search result: placeholders and line breaks out. */
    fun cleanLabel(s: String): String =
        s.replace(placeholderRx, "").replace(spacesRx, " ").trim().trim(':', '·', '-', ' ')

    // "}" escaped: Android (ICU) rejects a bare "}" where Java accepts it, and that closed the app at start
    private val placeholderRx = Regex("\\{[^\\}]*\\}")
    private val spacesRx = Regex("\\s+")

    /** Drops unknown ids and adds the missing ones at the end. */
    fun migrateSectionOrder(saved: List<String>?): List<String> {
        if (saved.isNullOrEmpty()) return DefaultSectionOrder.toList()
        val out = saved.filter { it in DefaultSectionOrder }.distinct().toMutableList()
        for (id in DefaultSectionOrder) if (id !in out) out.add(id)
        return out
    }

    /** Moves one item of a list to a new place. Out of range moves return the same list. */
    fun <T> move(list: List<T>, from: Int, to: Int): List<T> {
        if (from !in list.indices || to !in list.indices || from == to) return list
        val m = list.toMutableList()
        val x = m.removeAt(from)
        m.add(to, x)
        return m
    }

    /** "system" | "dark" | "light" for the theme row. Unknown values count as system. */
    fun themeKey(v: String): String = if (v == "dark" || v == "light") v else "system"

    /** Short label of the music platform value: all, a name, or the number of platforms. */
    fun platformCount(v: String): Int = if (v.isEmpty() || v == "all") 0 else v.split(',').count { it.isNotBlank() }

    /** "5 Mar 2026". [months] has an empty first item, like the app strings. */
    fun longDate(year: Int, month: Int, day: Int, months: List<String>): String =
        "$day ${months.getOrElse(month) { "" }} $year"

    /** Release filter of the version history: "all", "official" or "beta". */
    fun releaseVisible(filter: String, isBeta: Boolean, version: String, notes: String, query: String): Boolean {
        if (filter == "beta" && !isBeta) return false
        if (filter == "official" && isBeta) return false
        if (query.isEmpty()) return true
        val q = query.lowercase()
        return version.lowercase().contains(q) || notes.lowercase().contains(q)
    }
}
