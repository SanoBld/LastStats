package com.sanobld.laststats.ui.components

import com.sanobld.laststats.ui.theme.leaveOnOutsideTouch
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.ui.theme.m3TopBarColor

/**
 * Top bar of every sub page: tonal back button, bold title and an optional line under it.
 * It keeps its own space for the status bar.
 */
@Composable
fun M3AppBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    /** How many buttons [actions] holds: they are glued to the back button in one group. */
    actionCount: Int = 0,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    val hasSub = !subtitle.isNullOrEmpty()
    Row(
        modifier
            .fillMaxWidth()
            .background(m3TopBarColor(scheme))
            .statusBarsPadding()
            .height(if (hasSub) 76.dp else 68.dp)
            .padding(start = 12.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Back and the page's own buttons side by side on the left (same place on every page)
        M3BackButton(onBack, groupSize = actionCount + 1)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.padding(start = 3.dp)) { actions() }
        Spacer(Modifier.width(12.dp))
        if (leading != null) {
            leading()
            Spacer(Modifier.width(8.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            Text(
                title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                color = scheme.primary,
            )
            if (hasSub) {
                Text(
                    subtitle.orEmpty(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Same look as [M3AppBar] but as a plain row inside the page (no status bar space). */
@Composable
fun M3PageHeader(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    /** How many buttons [actions] holds: they are glued to the back button in one group. */
    actionCount: Int = 0,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier
            .fillMaxWidth()
            .padding(start = 12.dp, top = 12.dp, end = 16.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Back and the page's own buttons side by side on the left (same place on every page)
        M3BackButton(onBack, groupSize = actionCount + 1)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.padding(start = 3.dp)) { actions() }
        Spacer(Modifier.width(12.dp))
        if (leading != null) {
            leading()
            Spacer(Modifier.width(8.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                color = scheme.primary,
            )
            if (!subtitle.isNullOrEmpty()) {
                Text(
                    subtitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Pill shaped search field with a clear button. */
@Composable
fun M3SearchField(
    hint: String,
    onChanged: (String) -> Unit,
    modifier: Modifier = Modifier,
    initial: String = "",
    padding: PaddingValues = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 8.dp),
    onSearch: ((String) -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    var text by rememberSaveable { mutableStateOf(initial) }
    TextField(
        value = text,
        onValueChange = {
            text = it
            onChanged(it)
        },
        modifier = modifier.fillMaxWidth().padding(padding).then(Modifier.leaveOnOutsideTouch()),
        singleLine = true,
        placeholder = { Text(hint) },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
        trailingIcon = {
            if (text.isNotEmpty()) {
                IconButton(onClick = {
                    text = ""
                    onChanged("")
                }) {
                    Icon(Icons.Rounded.Close, contentDescription = null)
                }
            }
        },
        shape = CircleShape,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch?.invoke(text) }),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = scheme.surfaceContainerHigh,
            unfocusedContainerColor = scheme.surfaceContainerHigh,
            disabledContainerColor = scheme.surfaceContainerHigh,
            focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
            unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
            disabledIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
        ),
    )
}

/** Big cookie icon with a short message. For empty lists. */
@Composable
fun M3EmptyState(
    icon: ImageVector,
    message: String,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Box(modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 24.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            M3CookieBadge(color = scheme.secondaryContainer, size = 88.dp) {
                Icon(icon, contentDescription = null, tint = scheme.onSecondaryContainer, modifier = Modifier.size(36.dp))
            }
            Spacer(Modifier.height(16.dp))
            Text(message, textAlign = TextAlign.Center, color = scheme.onSurfaceVariant)
        }
    }
}


/**
 * The app's one back button: a tonal round button that squares off when pressed (Material 3
 * Expressive shapes) with a light tick, used by every page header so "go back" always looks the same.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun M3BackButton(onClick: () -> Unit, modifier: Modifier = Modifier, groupSize: Int = 1) {
    val haptic = com.sanobld.laststats.core.rememberHaptics()
    // In a one-button group: the button widens when pressed (Material 3 Expressive), its corners morph.
    // With buttons after it ([groupSize] > 1), it is the round start of a connected group.
    M3PressRow(modifier, fill = false, expandedRatio = 0.35f, minGrowth = 14.dp) {
        val click = { haptic(com.sanobld.laststats.core.M3Haptic.Light); onClick() }
        if (groupSize > 1) FilledTonalIconButton(
            onClick = click,
            modifier = Modifier.ownWidth().size(48.dp, 40.dp),
            shape = m3GroupShape(0, groupSize),
        ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = tx("svc_back"))
        } else FilledTonalIconButton(
            onClick = click,
            modifier = Modifier.ownWidth(),
            shapes = androidx.compose.material3.IconButtonDefaults.shapes(),
        ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = tx("svc_back"))
        }
    }
}

/**
 * A top bar action in the same style as [M3BackButton]: tonal, widens when pressed, corners morph.
 * Several of them side by side can share one group with [M3BarActions].
 */
@Composable
fun M3BarAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    /** Place in the group started by the back button (back is 0) and size of that group. */
    index: Int = 1,
    groupSize: Int = 2,
    /** Switched on (for example "translate"): filled with the primary colour. */
    selected: Boolean = false,
    busy: Boolean = false,
) {
    val haptic = com.sanobld.laststats.core.rememberHaptics()
    val s = MaterialTheme.colorScheme
    M3PressRow(modifier, fill = false, expandedRatio = 0.35f, minGrowth = 14.dp) {
        FilledTonalIconButton(
            // Busy keeps its colour (a greyed button looks broken): the tap is just ignored
            onClick = { if (!busy) { haptic(com.sanobld.laststats.core.M3Haptic.Light); onClick() } },
            enabled = enabled,
            modifier = Modifier.ownWidth().size(48.dp, 40.dp),
            shape = m3GroupShape(index, groupSize),
            colors = if (selected) androidx.compose.material3.IconButtonDefaults.filledTonalIconButtonColors(containerColor = s.primary, contentColor = s.onPrimary)
            else androidx.compose.material3.IconButtonDefaults.filledTonalIconButtonColors(),
        ) {
            if (busy) M3Spinner(Modifier.size(20.dp), color = if (selected) s.onPrimary else s.onSecondaryContainer) else Icon(icon, contentDescription = description)
        }
    }
}
