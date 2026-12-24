package com.sanobld.laststats.domain

/** The "year" of the recap over the whole history. */
const val YEAR_ALL = 0

/** Colour of the "All years" recap (gold). */
private const val ALL_ARGB = 0xFFE0A100L

/** Twelve well separated colours: two years in a row never look alike. */
private val YearArgb = longArrayOf(
    0xFF7C5CE0L, // violet
    0xFFD6409FL, // pink
    0xFFE5484DL, // red
    0xFF9C6B4AL, // brown
    0xFF12A594L, // teal
    0xFF3E63DDL, // blue
    0xFF46A758L, // green
    0xFF8E4EC6L, // purple
    0xFFF76B15L, // orange
    0xFF00A2C7L, // cyan
    0xFF5C9E31L, // leaf
    0xFFE54666L, // crimson
)

/** The colour of a year: fixed, so it is the same on every device. */
fun yearArgb(year: Int): Long =
    if (year == YEAR_ALL) ALL_ARGB else YearArgb[(year - 2002).mod(YearArgb.size)]
