package com.sanobld.laststats.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.sanobld.laststats.resources.Res
import com.sanobld.laststats.resources.google_sans_flex
import org.jetbrains.compose.resources.Font

private fun TextStyle.with(family: FontFamily): TextStyle = copy(fontFamily = family)

/**
 * Expressive families cut from the variable Google Sans Flex (same axes as Tomato):
 * [display] wide, black and slightly rounded for big titles and numbers, [headline] a bit
 * narrower for page and section titles.
 */
class ExpressiveFonts(val display: FontFamily, val headline: FontFamily)

@Composable
fun rememberExpressiveFonts(): ExpressiveFonts {
    // Declared at the weight they draw, so a Bold or Black request never adds a fake bold on top.
    val display = Font(
        Res.font.google_sans_flex,
        FontWeight.Black,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(900),
            FontVariation.width(112.5f),
            FontVariation.Setting("ROND", 35f),
        ),
    )
    val headline = Font(
        Res.font.google_sans_flex,
        FontWeight.ExtraBold,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(780),
            FontVariation.width(106f),
            FontVariation.Setting("ROND", 60f),
        ),
    )
    return remember(display, headline) { ExpressiveFonts(FontFamily(display), FontFamily(headline)) }
}

/**
 * Material 3 text styles using the font the person chose. Null keeps the system font.
 * With [expressive] (the default Google Sans Flex), display and headline styles use the
 * wide expressive cuts, as in Material 3 Expressive apps.
 */
fun appTypography(family: FontFamily?, expressive: ExpressiveFonts? = null): Typography {
    // Heavier titles, same weights as Metrolist
    val d = Typography()
    fun TextStyle.bold() = copy(fontWeight = FontWeight.Bold)
    fun TextStyle.semi() = copy(fontWeight = FontWeight.SemiBold)
    val base = d.copy(
        displayLarge = d.displayLarge.bold(),
        displayMedium = d.displayMedium.bold(),
        displaySmall = d.displaySmall.bold(),
        headlineLarge = d.headlineLarge.bold(),
        headlineMedium = d.headlineMedium.bold(),
        headlineSmall = d.headlineSmall.bold(),
        titleLarge = d.titleLarge.semi(),
        titleMedium = d.titleMedium.semi(),
        titleSmall = d.titleSmall.semi(),
    )
    if (family == null) return base
    val withFamily = base.copy(
        displayLarge = base.displayLarge.with(family),
        displayMedium = base.displayMedium.with(family),
        displaySmall = base.displaySmall.with(family),
        headlineLarge = base.headlineLarge.with(family),
        headlineMedium = base.headlineMedium.with(family),
        headlineSmall = base.headlineSmall.with(family),
        titleLarge = base.titleLarge.with(family),
        titleMedium = base.titleMedium.with(family),
        titleSmall = base.titleSmall.with(family),
        bodyLarge = base.bodyLarge.with(family),
        bodyMedium = base.bodyMedium.with(family),
        bodySmall = base.bodySmall.with(family),
        labelLarge = base.labelLarge.with(family),
        labelMedium = base.labelMedium.with(family),
        labelSmall = base.labelSmall.with(family),
    )
    if (expressive == null) return withFamily
    return withFamily.copy(
        displayLarge = withFamily.displayLarge.with(expressive.display),
        displayMedium = withFamily.displayMedium.with(expressive.display),
        displaySmall = withFamily.displaySmall.with(expressive.display),
        headlineLarge = withFamily.headlineLarge.with(expressive.headline),
        headlineMedium = withFamily.headlineMedium.with(expressive.headline),
        headlineSmall = withFamily.headlineSmall.with(expressive.headline),
    )
}
