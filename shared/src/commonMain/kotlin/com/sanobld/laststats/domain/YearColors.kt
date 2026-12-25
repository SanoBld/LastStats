package com.sanobld.laststats.domain

/** The "year" of the recap over the whole history. */
const val YEAR_ALL = 0

/** Seed of the "All years" recap (amber). */
private const val ALL_ARGB = 0xFFFFC107L

/**
 * Twelve hues of the Material palette, two years in a row far apart. They are seeds only: what is shown are
 * the soft Material 3 tones built from them.
 */
private val YearArgb = longArrayOf(
    0xFF673AB7L, // deep purple
    0xFF4CAF50L, // green
    0xFFE91E63L, // pink
    0xFF00BCD4L, // cyan
    0xFFFF9800L, // orange
    0xFF3F51B5L, // indigo
    0xFFCDDC39L, // lime
    0xFF9C27B0L, // purple
    0xFF009688L, // teal
    0xFFF44336L, // red
    0xFF2196F3L, // blue
    0xFF8BC34AL, // light green
)

/** The seed colour of a year: fixed, so it is the same on every device. */
fun yearArgb(year: Int): Long =
    if (year == YEAR_ALL) ALL_ARGB else YearArgb[(year - 2002).mod(YearArgb.size)]
