package com.sanobld.laststats.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import com.materialkolor.hct.Hct
import com.sanobld.laststats.ui.theme.ColorHarmonyKeys
import com.sanobld.laststats.ui.theme.applyOled
import com.sanobld.laststats.ui.theme.buildAppScheme
import com.sanobld.laststats.ui.theme.isOneHueHarmony
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.test.Test
import kotlin.test.assertTrue

class ColorStylesTest {
    private val seeds = listOf(
        Color(0xFF2E7D32), // green
        Color(0xFF1565C0), // blue
        Color(0xFFD81B60), // pink
        Color(0xFFFFEB3B), // yellow (very light)
        Color(0xFF4A148C), // deep purple (very dark)
        Color(0xFFFF6F00), // orange
        Color(0xFF00BCD4), // cyan
    )

    private fun contrast(a: Color, b: Color): Float {
        val la = a.luminance() + 0.05f
        val lb = b.luminance() + 0.05f
        return max(la, lb) / min(la, lb)
    }

    /** Every text role over the background it is made for. */
    private fun pairs(s: ColorScheme) = listOf(
        "onPrimary/primary" to (s.onPrimary to s.primary),
        "onPrimaryContainer/primaryContainer" to (s.onPrimaryContainer to s.primaryContainer),
        "onSecondary/secondary" to (s.onSecondary to s.secondary),
        "onSecondaryContainer/secondaryContainer" to (s.onSecondaryContainer to s.secondaryContainer),
        "onTertiary/tertiary" to (s.onTertiary to s.tertiary),
        "onTertiaryContainer/tertiaryContainer" to (s.onTertiaryContainer to s.tertiaryContainer),
        "onSurface/surface" to (s.onSurface to s.surface),
        "onSurface/surfaceContainerHighest" to (s.onSurface to s.surfaceContainerHighest),
        "onSurfaceVariant/surface" to (s.onSurfaceVariant to s.surface),
        "onSurfaceVariant/surfaceContainer" to (s.onSurfaceVariant to s.surfaceContainer),
        "primary/surface" to (s.primary to s.surface),
        "primary/surfaceContainerHigh" to (s.primary to s.surfaceContainerHigh),
    )

    @Test
    fun everyStyleIsReadableInLightDarkAndBlack() {
        val bad = ArrayList<String>()
        for (seed in seeds) for (h in ColorHarmonyKeys) for (mode in listOf("light", "dark", "oled")) {
            val dark = mode != "light"
            val s0 = buildAppScheme(seed, dark, h)
            val s = if (mode == "oled") applyOled(s0, h) else s0
            for ((name, p) in pairs(s)) {
                val c = contrast(p.first, p.second)
                // 4.5 for text; accent text on a surface (titles, icons) at least 3
                val need = if (name.startsWith("primary/")) 3f else 4.5f
                if (c < need) bad += "${seed.toArgb().toUInt().toString(16)} $h $mode $name = ${(c * 100).toInt() / 100f}"
            }
        }
        assertTrue(bad.isEmpty(), "Low contrast:\n" + bad.joinToString("\n"))
    }

    @Test
    fun oneHueStylesNeverShowAnotherHue() {
        val bad = ArrayList<String>()
        for (seed in seeds) for (h in ColorHarmonyKeys.filter(::isOneHueHarmony)) for (dark in listOf(false, true)) {
            val s = buildAppScheme(seed, dark, h)
            val ref = Hct.fromInt(s.primary.toArgb()).hue
            val roles = listOf(
                "secondary" to s.secondary, "secondaryContainer" to s.secondaryContainer,
                "tertiary" to s.tertiary, "tertiaryContainer" to s.tertiaryContainer,
                "inversePrimary" to s.inversePrimary,
            )
            for ((n, c) in roles) {
                val hc = Hct.fromInt(c.toArgb())
                if (hc.chroma < 6.0) continue // grey-ish: no visible hue
                val d = abs(((hc.hue - ref + 540.0) % 360.0) - 180.0)
                if (d > 20.0) bad += "${seed.toArgb().toUInt().toString(16)} $h dark=$dark $n hue off by ${d.toInt()}°"
            }
        }
        assertTrue(bad.isEmpty(), "Other hue in a one-hue style:\n" + bad.joinToString("\n"))
    }

    @Test
    fun stylesLookDifferentFromEachOther() {
        val seed = Color(0xFF2E7D32)
        val same = ArrayList<String>()
        val schemes = ColorHarmonyKeys.filter { it != "dynamic" }.associateWith { buildAppScheme(seed, false, it) }
        val keys = schemes.keys.toList()
        for (i in keys.indices) for (j in i + 1 until keys.size) {
            val a = schemes.getValue(keys[i])
            val b = schemes.getValue(keys[j])
            val roles = listOf(a.primary to b.primary, a.secondaryContainer to b.secondaryContainer, a.tertiary to b.tertiary, a.surfaceContainer to b.surfaceContainer)
            val diff = roles.sumOf { (x, y) -> abs(x.toArgb() - y.toArgb()).toLong() }
            if (diff == 0L) same += "${keys[i]} = ${keys[j]}"
        }
        assertTrue(same.isEmpty(), "Identical styles:\n" + same.joinToString("\n"))
    }
}
