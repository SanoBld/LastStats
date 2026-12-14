package com.sanobld.laststats.system.widgets

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build

data class WidgetPalette(
    /** Card colour (tinted by the accent). */
    val surface: Int,
    /** Small icon chips. */
    val chip: Int,
    val text: Int,
    val muted: Int,
    val accent: Int,
    val onChip: Int = text,
    /** Poster blobs, like the share images. */
    val tertiary: Int = accent,
    val secondary: Int = accent,
    /** How much of the container colour the poster card gets. */
    val posterMix: Float = 0.45f,
    val dark: Boolean = false,
)

/**
 * Turns the theme of the app (light or dark, accent, colour scheme) into colours for the widgets,
 * including a card tinted with the accent like Material You does.
 */
object WidgetTheme {
    /** Material You: follows the system mode and, on Android 12 and later, the wallpaper colours. */
    private fun materialYou(context: Context, dark: Boolean): WidgetPalette {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            fun c(id: Int) = context.getColor(id)
            if (dark) {
                WidgetPalette(
                    c(android.R.color.system_neutral1_900), c(android.R.color.system_accent1_700),
                    c(android.R.color.system_neutral1_100), c(android.R.color.system_neutral2_200),
                    c(android.R.color.system_accent1_200), c(android.R.color.system_accent1_100),
                    c(android.R.color.system_accent3_200), c(android.R.color.system_accent2_200),
                )
            } else {
                WidgetPalette(
                    c(android.R.color.system_neutral1_10), c(android.R.color.system_accent1_100),
                    c(android.R.color.system_neutral1_900), c(android.R.color.system_neutral2_700),
                    c(android.R.color.system_accent1_600), c(android.R.color.system_accent1_900),
                    c(android.R.color.system_accent3_600), c(android.R.color.system_accent2_600),
                )
            }
        } else if (dark) {
            WidgetPalette(
                Color.parseColor("#141218"), Color.parseColor("#4F378B"),
                Color.parseColor("#E6E0E9"), Color.parseColor("#CAC4D0"), Color.parseColor("#D0BCFF"),
                Color.parseColor("#EADDFF"), Color.parseColor("#EFB8C8"), Color.parseColor("#CCC2DC"),
            )
        } else {
            WidgetPalette(
                Color.parseColor("#FEF7FF"), Color.parseColor("#EADDFF"),
                Color.parseColor("#1D1B20"), Color.parseColor("#49454F"), Color.parseColor("#6750A4"),
                Color.parseColor("#21005D"), Color.parseColor("#7D5260"), Color.parseColor("#625B71"),
            )
        }
    }

    /** Colours from the accent alone (used when the exact scheme was not saved yet). */
    private fun accentPalette(data: SharedPreferences, dark: Boolean): WidgetPalette {
        val accent = parseAccent(data.getString(if (dark) "accent_dark" else "accent_light", ""))
        val tint = data.getBoolean("widget_tint", false)
        val base = if (dark) Color.parseColor("#1C1B1F") else Color.parseColor("#FFFBFE")
        val surface = blend(base, accent, if (tint) (if (dark) 0.16f else 0.10f) else 0.03f)
        val chip = blend(base, accent, if (tint) (if (dark) 0.50f else 0.28f) else (if (dark) 0.40f else 0.20f))
        val onChip = blend(if (dark) Color.WHITE else Color.BLACK, accent, if (dark) 0.25f else 0.35f)
        val text = blend(if (dark) Color.parseColor("#E6E1E5") else Color.parseColor("#1C1B1F"), accent, 0.06f)
        val muted = blend(if (dark) Color.parseColor("#CAC4D0") else Color.parseColor("#49454F"), accent, 0.12f)
        // Tertiary: the accent hue turned by 60 degrees. Secondary: a softer accent (like the Material schemes).
        val hsv = FloatArray(3)
        Color.colorToHSV(accent, hsv)
        val t = floatArrayOf((hsv[0] + 60f) % 360f, hsv[1], hsv[2])
        val sec = floatArrayOf(hsv[0], hsv[1] * 0.4f, hsv[2])
        return WidgetPalette(surface, chip, text, muted, accent, onChip, Color.HSVToColor(t), Color.HSVToColor(sec))
    }

    /** The exact colours of the app's own scheme, saved by the shared code, so the widgets match the app. */
    private fun schemePalette(data: SharedPreferences, dark: Boolean): WidgetPalette? {
        val pre = if (dark) "sc_d_" else "sc_l_"
        fun col(k: String): Int? = data.getString(pre + k, null)?.toLongOrNull()?.toInt()
        val surface = col("surface") ?: return null
        val container = col("container") ?: return null
        val text = col("on_surface") ?: return null
        val muted = col("on_variant") ?: return null
        val primary = col("primary") ?: return null
        val onContainer = col("on_container") ?: return null
        return WidgetPalette(
            surface, container, text, muted, primary, onContainer,
            col("tertiary") ?: primary, col("secondary") ?: primary,
        )
    }

    fun resolve(context: Context, data: SharedPreferences): WidgetPalette {
        // Background chosen in the settings (poster, plain or none), used by every card widget
        WidgetLook.load(data)
        val mode = data.getString("theme_mode", "system") ?: "system"
        val isDark = when (mode) {
            "dark" -> true
            "light" -> false
            else -> {
                val night = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
                night == Configuration.UI_MODE_NIGHT_YES
            }
        }
        val dynamic = data.getBoolean("use_dynamic_color", false)
        val tint = data.getBoolean("widget_tint", false)
        // Nothing style: black, white and greys, the red only for small details
        if (WidgetLook.nothing) return nothing(isDark)
        val base = if (dynamic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            materialYou(context, isDark)
        } else {
            schemePalette(data, isDark) ?: accentPalette(data, isDark)
        }
        return base.copy(posterMix = if (tint) 0.45f else 0.18f, dark = isDark)
    }

    private fun nothing(dark: Boolean): WidgetPalette = if (dark) {
        WidgetPalette(
            // Nothing OS widgets: black card, dark grey tiles, one red tile for the main value
            surface = Color.BLACK, chip = Color.rgb(28, 28, 28), text = Color.WHITE, muted = Color.rgb(177, 179, 179),
            accent = Color.rgb(215, 25, 33), onChip = Color.WHITE,
            tertiary = Color.rgb(42, 42, 42), secondary = Color.rgb(28, 28, 28), dark = true,
        )
    } else {
        WidgetPalette(
            // Light: white and black tiles, the red one for the main value
            surface = Color.WHITE, chip = Color.rgb(242, 242, 242), text = Color.BLACK, muted = Color.rgb(94, 94, 94),
            accent = Color.rgb(215, 25, 33), onChip = Color.BLACK,
            tertiary = Color.BLACK, secondary = Color.WHITE, dark = false,
        )
    }

    /** Mixes [overlay] into [base] by [ratio] (0 = only base, 1 = only overlay). */
    private fun blend(base: Int, overlay: Int, ratio: Float): Int {
        val r = (Color.red(base) * (1 - ratio) + Color.red(overlay) * ratio).toInt()
        val g = (Color.green(base) * (1 - ratio) + Color.green(overlay) * ratio).toInt()
        val b = (Color.blue(base) * (1 - ratio) + Color.blue(overlay) * ratio).toInt()
        return Color.rgb(r, g, b)
    }

    /** A named accent or "#RRGGBB". */
    private fun parseAccent(raw: String?): Int {
        val fallback = Color.parseColor("#7C3AED")
        if (raw.isNullOrEmpty()) return fallback
        if (raw.startsWith("#") && raw.length == 7) {
            return try {
                Color.parseColor(raw)
            } catch (_: Exception) {
                fallback
            }
        }
        return when (raw) {
            "blue" -> Color.parseColor("#1D4ED8")
            "green" -> Color.parseColor("#059669")
            "red" -> Color.parseColor("#DC2626")
            "orange" -> Color.parseColor("#D97706")
            "pink" -> Color.parseColor("#DB2777")
            "teal" -> Color.parseColor("#0F766E")
            "neutral" -> Color.parseColor("#607D8B")
            else -> fallback
        }
    }
}
