package com.sanobld.laststats.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.M3Haptic
import com.sanobld.laststats.core.rememberHaptics
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.collectAsState
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.ui.theme.FontCatalog
import com.sanobld.laststats.ui.theme.NothingUi
import com.sanobld.laststats.ui.theme.m3Clickable

/** Material You or Nothing: two cards with a small preview of each look. */
@Composable
fun UiStylePicker(modifier: Modifier = Modifier) {
    val settings = AppContainer.instance.settings
    val style by settings.collectAsState(Prefs.uiStyle)
    Column(modifier) {
        UiStyleCards()
        // Nothing style: the colour sources of Nothing OS 5.0
        if (style == NothingUi.KEY) {
            Spacer(Modifier.height(12.dp))
            NothingColorPicker()
        }
    }
}

/** Classic (monochrome + red), Dynamic (system colours) or Adaptive (colour of the cover playing). */
@Composable
fun NothingColorPicker(modifier: Modifier = Modifier) {
    val settings = AppContainer.instance.settings
    val color by settings.collectAsState(Prefs.nothingColor)
    val keys = listOf(NothingUi.COLOR_CLASSIC, NothingUi.COLOR_DYNAMIC, NothingUi.COLOR_ADAPTIVE)
    Column(modifier.fillMaxWidth()) {
        Text(
            tx("nothing_color_t").uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
        SegmentedToggle(
            selectedIndex = keys.indexOf(color).coerceAtLeast(0),
            labels = listOf(tx("nothing_color_classic"), tx("nothing_color_dynamic"), tx("nothing_color_adaptive")),
            onSelected = { settings.put(Prefs.nothingColor, keys[it]) },
        )
        Text(
            tx("nothing_color_s"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp, top = 8.dp),
        )
    }
}

@Composable
private fun UiStyleCards(modifier: Modifier = Modifier) {
    val settings = AppContainer.instance.settings
    val style by settings.collectAsState(Prefs.uiStyle)
    val haptic = rememberHaptics()
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        for (key in listOf("material", NothingUi.KEY)) {
            val on = style == key
            StyleCard(
                title = if (key == NothingUi.KEY) "Nothing" else "Material You",
                selected = on,
                modifier = Modifier.weight(1f),
                onClick = {
                    if (!on) {
                        haptic(M3Haptic.Selection)
                        settings.put(Prefs.uiStyle, key)
                    }
                },
            ) { if (key == NothingUi.KEY) NothingPreview() else MaterialPreview() }
        }
    }
}

@Composable
private fun StyleCard(
    title: String,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
    preview: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val ring by animateColorAsState(if (selected) scheme.primary else scheme.outlineVariant, label = "styleRing")
    val width by animateDpAsState(if (selected) 2.dp else 1.dp, label = "styleRingW")
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier
            .clip(shape)
            .background(if (selected) scheme.secondaryContainer else scheme.surfaceContainerLow)
            .border(width, ring, shape)
            .semantics {
                this.selected = selected
                role = Role.RadioButton
            }
            .m3Clickable(onClick = onClick)
            .padding(10.dp),
    ) {
        Box(Modifier.fillMaxWidth().height(96.dp).clip(RoundedCornerShape(16.dp))) { preview() }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                contentDescription = null,
                tint = if (selected) scheme.primary else scheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (selected) scheme.onSecondaryContainer else scheme.onSurface,
                maxLines = 1,
            )
        }
    }
}

/** Soft tonal colours, big rounded and organic shapes. */
@Composable
private fun MaterialPreview() {
    Box(Modifier.fillMaxWidth().height(96.dp).background(Color(0xFFEADDFF))) {
        Box(
            Modifier.padding(start = 12.dp, top = 12.dp).size(44.dp)
                .clip(com.sanobld.laststats.ui.theme.ImageShape(1)).background(Color(0xFF6750A4)),
        )
        Column(Modifier.align(Alignment.TopEnd).padding(top = 16.dp, end = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.width(56.dp).height(10.dp).clip(CircleShape).background(Color(0xFF6750A4)))
            Box(Modifier.width(40.dp).height(10.dp).clip(CircleShape).background(Color(0xFFB69DF8)))
        }
        Box(
            Modifier.align(Alignment.BottomStart).padding(12.dp).fillMaxWidth().height(22.dp)
                .clip(CircleShape).background(Color(0xFFD0BCFF)),
        )
    }
}

/** Black, white, one red dot and the dot-matrix font. */
@Composable
private fun NothingPreview() {
    val dot = FontCatalog.familyFor("Ndot55", null)
    val mono = FontCatalog.familyFor("SpaceMono", null)
    Box(Modifier.fillMaxWidth().height(96.dp).background(Color.Black)) {
        Text(
            "09:41",
            color = Color.White,
            fontFamily = dot,
            fontSize = 30.sp,
            modifier = Modifier.align(Alignment.CenterStart).padding(start = 12.dp, bottom = 14.dp),
        )
        Text(
            tx("ui_style_preview").uppercase(),
            color = Color(0xFFA6A6A6),
            fontFamily = mono,
            fontSize = 9.sp,
            letterSpacing = 1.sp,
            maxLines = 1,
            modifier = Modifier.align(Alignment.BottomStart).padding(start = 12.dp, bottom = 10.dp),
        )
        Box(Modifier.align(Alignment.TopEnd).padding(12.dp).size(10.dp).clip(CircleShape).background(NothingUi.Red))
    }
}
