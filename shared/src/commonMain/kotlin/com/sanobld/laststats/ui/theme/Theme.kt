package com.sanobld.laststats.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.DatePickerColors
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.AppConstants
import com.sanobld.laststats.core.currentHour
import com.sanobld.laststats.data.local.CustomFontStore
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.collectAsState
import androidx.compose.runtime.collectAsState as collectFlowAsState
import androidx.compose.foundation.layout.fillMaxSize

/** Theme mode saved in settings: "system", "light" or "dark". */
fun isDarkFor(mode: String, systemDark: Boolean): Boolean = when (mode) {
    "light" -> false
    "dark" -> true
    else -> systemDark
}

/**
 * The colour scheme the person asked for: accent (with day and night variants),
 * system colours, harmony and OLED black.
 */
@Composable
private fun resolveColorScheme(dark: Boolean): ColorScheme {
    val container = AppContainer.instance
    val settings = container.settings
    val state = container.state
    val accentKey by settings.collectAsState(Prefs.accent)
    val accentDarkKey by settings.collectAsState(Prefs.accentDark)
    val useDayNight by settings.collectAsState(Prefs.useDayNightAccent)
    val useHours by settings.collectAsState(Prefs.dayNightUseHours)
    val dayStart by settings.collectAsState(Prefs.dayStartHour)
    val nightStart by settings.collectAsState(Prefs.nightStartHour)
    val useDynamic by settings.collectAsState(Prefs.useDynamicColor)
    val useNowPlaying by settings.collectAsState(Prefs.useNowPlayingColor)
    val oled by settings.collectAsState(Prefs.oledMode)
    val harmony by settings.collectAsState(Prefs.colorHarmony)
    val override by state.accentOverride.collectFlowAsState()
    val tick by state.minuteTick.collectFlowAsState()
    val system = if (useDynamic) systemColorScheme(dark) else null

    return remember(
        dark, system, accentKey, accentDarkKey, useDayNight, useHours, dayStart, nightStart,
        useDynamic, useNowPlaying, oled, harmony, override, if (useHours) tick else 0,
    ) {
        val accent = (if (useNowPlaying) override else null) ?: accentFromString(accentKey)
        val accentNight = if (accentDarkKey.isNotEmpty()) accentFromString(accentDarkKey) else accentFromString(accentKey)
        val nightNow = useHours && isNightByHour(dayStart, nightStart, currentHour())
        val music = useNowPlaying && !useDynamic
        val seed = when {
            !useDayNight || music -> accent
            useHours -> if (nightNow) accentNight else accent
            else -> if (dark) accentNight else accent
        }
        val base = if (system != null) {
            buildSystemScheme(system, harmony, dark)
        } else {
            // A colour read off the cover keeps its own hue, whatever the style (see buildAppScheme)
            buildAppScheme(seed, dark, harmony, fromImage = music && override != null)
        }
        if (dark && oled) applyOled(base, harmony) else base
    }
}

/** Colours change with the motion scheme's effects spring (as in Metrolist). */
@Composable
private fun animatedScheme(target: ColorScheme, spec: androidx.compose.animation.core.FiniteAnimationSpec<Float>): ColorScheme {
    var from by remember { mutableStateOf(target) }
    var to by remember { mutableStateOf(target) }
    val progress = remember { Animatable(1f) }
    LaunchedEffect(target) {
        if (target == to) return@LaunchedEffect
        from = lerpScheme(from, to, progress.value)
        to = target
        progress.snapTo(0f)
        progress.animateTo(1f, spec)
    }
    return lerpScheme(from, to, progress.value)
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LastStatsTheme(content: @Composable () -> Unit) {
    val container = AppContainer.instance
    val settings = container.settings
    val state = container.state

    val mode by settings.collectAsState(Prefs.theme)
    val uiStyle by settings.collectAsState(Prefs.uiStyle)
    val nothing = uiStyle == NothingUi.KEY
    // Read by shapes and brushes, which have no composition: set before the content is composed
    NothingUi.active = nothing
    val fontKey by settings.collectAsState(Prefs.appFont)
    val textScale by settings.collectAsState(Prefs.textScale)
    val blurSetting by settings.collectAsState(Prefs.motionBlur)
    val eco by state.ecoModeActive.collectFlowAsState()
    val customFamily by CustomFontStore.family.collectFlowAsState()
    val animLevel by settings.collectAsState(Prefs.animLevel)
    val systemAnimsOff by rememberSystemAnimationsDisabled()
    val lite = com.sanobld.laststats.core.rememberLiteMode()

    val dark = isDarkFor(mode, isSystemInDarkTheme())
    // Nothing: calm standard motion, no Material Expressive springs that bounce
    val motionScheme = remember(nothing) {
        if (nothing) androidx.compose.material3.MotionScheme.standard() else androidx.compose.material3.MotionScheme.expressive()
    }
    val noAnims = animLevel >= 2
    val materialTarget = resolveColorScheme(dark)
    // Nothing style: its own monochrome scheme; the accent follows the Nothing colour choice
    // (Classic = red, Dynamic = system colours, Adaptive = colour of the cover playing)
    val nothingColor by settings.collectAsState(Prefs.nothingColor)
    val coverColor by state.accentOverride.collectFlowAsState()
    val systemScheme = if (nothing && nothingColor == NothingUi.COLOR_DYNAMIC) systemColorScheme(dark) else null
    val nothingSeed = when (nothingColor) {
        NothingUi.COLOR_DYNAMIC -> (systemScheme ?: materialTarget).primary
        NothingUi.COLOR_ADAPTIVE -> coverColor ?: materialTarget.primary
        else -> null
    }
    val target = if (nothing) {
        remember(dark, nothingSeed) { if (nothingSeed == null) NothingUi.scheme(dark) else NothingUi.tinted(dark, nothingSeed) }
    } else {
        materialTarget
    }
    // No animations: the colours change at once (no tween of the whole scheme on every change)
    val animated = animatedScheme(target, motionScheme.defaultEffectsSpec())
    val scheme = if (noAnims) target else animated
    val expressiveFonts = rememberExpressiveFonts()
    val typography = remember(fontKey, customFamily, expressiveFonts, nothing) {
        if (nothing) {
            NothingUi.typography()
        } else {
            appTypography(
                FontCatalog.familyFor(fontKey, customFamily),
                if (fontKey == FontCatalog.DEFAULT_KEY) expressiveFonts else null,
            )
        }
    }
    // Text drawn on canvases (charts, rings) is measured outside the theme: it reads the app font here
    androidx.compose.runtime.SideEffect { CanvasFont.family = typography.labelMedium.fontFamily }
    val reduced = systemAnimsOff || eco || lite || animLevel >= 1
    // Nothing: no blur (flat, sharp surfaces)
    val blurOn = blurSetting && !eco && !lite && animLevel == 0 && !nothing

    // Material 3 Expressive, as Metrolist: expressive motion scheme (springs) for every component.
    androidx.compose.material3.MaterialExpressiveTheme(
        colorScheme = scheme,
        typography = typography,
        shapes = if (nothing) NothingUi.shapes else AppShapes,
        motionScheme = motionScheme,
    ) {
        val indication = androidx.compose.material3.ripple()
        // Nothing: a press is a light dim, not a visible Material ripple wave
        @OptIn(ExperimentalMaterial3Api::class)
        val rippleConfig = remember(nothing) {
            if (nothing) {
                androidx.compose.material3.RippleConfiguration(
                    rippleAlpha = androidx.compose.material.ripple.RippleAlpha(0.06f, 0.08f, 0.04f, 0.08f),
                )
            } else {
                androidx.compose.material3.RippleConfiguration()
            }
        }
        @OptIn(ExperimentalMaterial3Api::class)
        CompositionLocalProvider(
            androidx.compose.material3.LocalRippleConfiguration provides rippleConfig,
            LocalIsDarkTheme provides dark,
            LocalReducedMotion provides reduced,
            com.sanobld.laststats.ui.theme.LocalNoAnimations provides noAnims,
            LocalBlurEnabled provides blurOn,
            LocalNothingUi provides nothing,
            LocalIndication provides indication,
        ) {
            AppTextScale(
                scale = textScale.toFloat().coerceIn(AppConstants.TEXT_SCALE_MIN.toFloat(), AppConstants.TEXT_SCALE_MAX.toFloat()),
                dark = dark,
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxSize()
                        .onSizeChanged {
                            M3Origin.rootWidth = it.width.toFloat()
                            M3Origin.rootHeight = it.height.toFloat()
                        }
                        // Watches (never consumes) every press, so the next page can grow from it.
                        .pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    val e = awaitPointerEvent(PointerEventPass.Initial)
                                    if (e.type == PointerEventType.Press) {
                                        e.changes.firstOrNull()?.let { M3Origin.notePress(it.position.x, it.position.y) }
                                    }
                                }
                            }
                        },
                    color = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    content = content,
                )
            }
        }
    }
}

/** Component colours that follow the accent. */
object AppComponentColors {
    /** Calendar dialogs: tonal surface, tinted header, round selected day. */
    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    fun datePicker(): DatePickerColors {
        val cs = MaterialTheme.colorScheme
        return DatePickerDefaults.colors(
            containerColor = cs.surfaceContainerHigh,
            headlineContentColor = cs.onPrimaryContainer,
            selectedDayContainerColor = cs.primary,
            selectedDayContentColor = cs.onPrimary,
            todayContentColor = cs.primary,
            todayDateBorderColor = cs.primary,
            selectedYearContainerColor = cs.primary,
            selectedYearContentColor = cs.onPrimary,
            dayInSelectionRangeContainerColor = cs.primaryContainer,
            dividerColor = Color.Transparent,
        )
    }
}


/** The app font for text drawn straight on a canvas, where no TextStyle of the theme reaches. */
object CanvasFont {
    var family: androidx.compose.ui.text.font.FontFamily? = null
}
