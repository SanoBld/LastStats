package com.sanobld.laststats.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ChartLabelsTest {
    @Test
    fun validLabels() {
        assertTrue(ChartLabels.isValid("Muse"))
        assertTrue(ChartLabels.isValid("[Live] Show"))
        assertFalse(ChartLabels.isValid(""))
        assertFalse(ChartLabels.isValid("[x]"))
        assertFalse(ChartLabels.isValid("{a:1}"))
        assertFalse(ChartLabels.isValid("Instance of 'Foo'"))
        assertFalse(ChartLabels.isValid("123e4567-e89b-12d3-a456-426614174000"))
    }

    @Test
    fun exactFormat() {
        assertEquals("999999", ChartLabels.fmtExact(999_999))
        assertEquals("1.0M", ChartLabels.fmtExact(1_000_000))
        assertEquals("2.5M", ChartLabels.fmtExact(2_500_000))
    }
}
