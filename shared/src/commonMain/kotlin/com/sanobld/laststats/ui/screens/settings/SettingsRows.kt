package com.sanobld.laststats.ui.screens.settings

import com.sanobld.laststats.ui.components.ExpressiveSwitch
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Splitscreen
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.M3Haptic
import com.sanobld.laststats.core.rememberHaptics
import com.sanobld.laststats.ui.components.BrandIcon
import com.sanobld.laststats.ui.components.M3Corners
import com.sanobld.laststats.ui.components.M3CookieBadge
import com.sanobld.laststats.ui.components.M3MenuAnchor
import com.sanobld.laststats.ui.components.M3MenuItem
import com.sanobld.laststats.ui.components.M3ShapeMorph
import com.sanobld.laststats.ui.components.m3MenuAnchor
import com.sanobld.laststats.ui.components.showM3Menu
import com.sanobld.laststats.ui.theme.LocalReducedMotion
import com.sanobld.laststats.ui.theme.m3Clickable

// ── Base tile ────────────────────────────────────────────────────────────────

/** Base row of every settings page. */
@Composable
fun SettingTile(
    title: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    leading: (@Composable () -> Unit)? = null,
    subtitle: String? = null,
    subtitleContent: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    danger: Boolean = false,
    /** What a tap on the row says (a switch row says on or off). */
    tapHaptic: M3Haptic = M3Haptic.Light,
    /** Something under the texts (a value too long to sit beside them on a phone). */
    below: (@Composable () -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = rememberHaptics()
    val iconTint = if (danger) scheme.error else scheme.onSurfaceVariant
    val click = if (enabled && onClick != null) ({ haptic(tapHaptic); onClick() }) else null
    val longClick = if (enabled && onLongClick != null) ({ haptic(M3Haptic.Medium); onLongClick() }) else null
    val base = modifier
        .fillMaxWidth()
        .alpha(if (enabled) 1f else 0.45f)
    val clickable = if (click != null) {
        base.m3Clickable(onClick = click, onLongClick = longClick, shape = RoundedCornerShape(20.dp))
    } else base
    Row(
        clickable
            .heightIn(min = 72.dp)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(16.dp))
        } else if (icon != null) {
            // Plain icon without badge, like Metrolist
            Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = iconTint, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.width(16.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (danger) scheme.error else scheme.onSurface,
            )
            if (subtitleContent != null) {
                Spacer(Modifier.size(2.dp))
                subtitleContent()
            } else if (!subtitle.isNullOrEmpty()) {
                Spacer(Modifier.size(2.dp))
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                )
            }
            if (below != null) {
                Spacer(Modifier.size(8.dp))
                below()
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}


/** Small tonal pill with the current value of a row. */
@Composable
fun ValuePill(label: String, modifier: Modifier = Modifier, maxWidth: androidx.compose.ui.unit.Dp = 148.dp) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier
            .widthIn(max = maxWidth)
            .clip(RoundedCornerShape(20.dp))
            .background(scheme.secondaryContainer)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelLarge,
            color = scheme.onSecondaryContainer,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f, fill = false),
        )
        Spacer(Modifier.width(4.dp))
        Icon(Icons.Rounded.UnfoldMore, null, tint = scheme.onSecondaryContainer, modifier = Modifier.size(16.dp))
    }
}

// ── Rows ─────────────────────────────────────────────────────────────────────

/** On / off row. A null [onChanged] shows it disabled. */
@Composable
fun SettingSwitchRow(
    icon: ImageVector,
    title: String,
    value: Boolean,
    onChanged: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
) {
    val haptic = rememberHaptics()
    SettingTile(
        title = title,
        modifier = modifier,
        icon = icon,
        subtitle = subtitle,
        enabled = onChanged != null,
        trailing = {
            ExpressiveSwitch(
                checked = value,
                onCheckedChange = onChanged,
                enabled = onChanged != null,
            )
        },
        onClick = if (onChanged == null) null else ({ onChanged(!value) }),
        tapHaptic = if (value) M3Haptic.ToggleOff else M3Haptic.ToggleOn,
    )
}

/** Row that opens something. */
@Composable
fun SettingActionRow(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    danger: Boolean = false,
    enabled: Boolean = true,
) {
    SettingTile(
        title = title,
        modifier = modifier,
        icon = icon,
        subtitle = subtitle,
        danger = danger,
        enabled = enabled,
        trailing = trailing ?: {
            Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        },
        onClick = onClick,
    )
}

/** One option of a [SettingChoiceRow]. */
data class ChoiceOption(val id: String, val label: String, val icon: ImageVector? = null)

/** Pick one value. Short lists open a bubble menu, long lists and font previews open a sheet. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingChoiceRow(
    icon: ImageVector,
    title: String,
    options: List<ChoiceOption>,
    value: String,
    onChanged: (String) -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
    fontFamilyFor: ((String) -> FontFamily?)? = null,
) {
    var sheet by remember { mutableStateOf(false) }
    var bubble by remember { mutableStateOf(false) }
    val current = options.firstOrNull { it.id == value }?.label
    // Short lists open in a bubble menu that pops out with a bounce (Metrolist style).
    // It sits in the same Box as the value pill, so it opens right under the pill.
    val menu: @Composable () -> Unit = {
        com.sanobld.laststats.ui.components.M3BubbleMenu(
            expanded = bubble,
            onDismiss = { bubble = false },
            options = options,
            selected = options.firstOrNull { it.id == value },
            onSelect = { o -> if (o.id != value) onChanged(o.id) },
            label = { it.label },
            icon = if (options.any { it.icon != null }) ({ o -> o.icon?.let { ic -> Icon(ic, null) } }) else null,
        )
    }
    // On a phone a long value goes under the title: beside it, both were cut
    val phone = with(androidx.compose.ui.platform.LocalDensity.current) {
        androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.width.toDp() < 420.dp
    }
    val under = phone && (current?.length ?: 0) > 8
    val pill: (@Composable () -> Unit)? = if (current == null) null else ({
        Box {
            ValuePill(current, maxWidth = if (under) 260.dp else 148.dp)
            menu()
        }
    })
    Box(contentAlignment = Alignment.CenterEnd) {
        SettingTile(
            title = title,
            modifier = modifier,
            icon = icon,
            subtitle = description,
            trailing = if (under) null else pill,
            below = if (under) pill else null,
            onClick = { if (fontFamilyFor == null && options.size <= 14) bubble = true else sheet = true },
        )
        // No pill to hang the menu on: open it at the end of the row
        if (current == null) Box { menu() }
    }
    if (sheet) {
        ChoiceSheet(
            title = title,
            options = options,
            value = value,
            fontFamilyFor = fontFamilyFor,
            onPick = { id -> sheet = false; if (id != value) onChanged(id) },
            onDismiss = { sheet = false },
        )
    }
}

/** A number picked with a slider. [onChangeEnd] is called when the finger is lifted. */
@Composable
fun SettingSliderRow(
    icon: ImageVector,
    title: String,
    valueLabel: String,
    value: Float,
    min: Float,
    max: Float,
    divisions: Int,
    onChanged: (Float) -> Unit,
    onChangeEnd: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = rememberHaptics()
    var latest by remember { mutableStateOf(value) }
    latest = value
    Column(
        modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.45f)
            .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            M3CookieBadge(color = scheme.primaryContainer, size = 40.dp) {
                Icon(icon, null, tint = scheme.onPrimaryContainer, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(16.dp))
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Text(
                valueLabel,
                style = MaterialTheme.typography.labelLarge,
                color = scheme.onSecondaryContainer,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(scheme.secondaryContainer)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
        Slider(
            value = value.coerceIn(min, max),
            onValueChange = { v ->
                // Each step ticks, reaching an end of the slider knocks
                if (v != latest) haptic(if (v <= min || v >= max) M3Haptic.Light else M3Haptic.Selection)
                latest = v
                onChanged(v)
            },
            onValueChangeFinished = { onChangeEnd(latest) },
            valueRange = min..max,
            steps = (divisions - 1).coerceAtLeast(0),
            enabled = enabled,
            colors = SliderDefaults.colors(),
        )
    }
}

/** A text or URL value edited in a dialog. */
@Composable
fun SettingTextRow(
    icon: ImageVector,
    title: String,
    hint: String,
    value: String,
    onChanged: (String) -> Unit,
    modifier: Modifier = Modifier,
    numeric: Boolean = false,
) {
    var open by remember { mutableStateOf(false) }
    SettingActionRow(
        icon = icon,
        title = title,
        modifier = modifier,
        subtitle = value.ifEmpty { hint },
        trailing = { Icon(Icons.Rounded.Edit, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp)) },
        onClick = { open = true },
    )
    if (open) {
        var text by remember(value) { mutableStateOf(value) }
        AlertDialog(
            onDismissRequest = { open = false },
            icon = { Icon(icon, null) },
            title = { Text(title) },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = { Text(hint) },
                    singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = if (numeric) androidx.compose.ui.text.input.KeyboardType.Number
                        else androidx.compose.ui.text.input.KeyboardType.Text,
                    ),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                com.sanobld.laststats.ui.components.M3DialogButtons(
                    dismissLabel = L.commonCancel,
                    onDismiss = { open = false },
                    confirmLabel = L.commonSave,
                    onConfirm = {
                        open = false
                        val r = text.trim()
                        if (r != value) onChanged(r)
                    },
                )
            },
        )
    }
}

/** A time of day. The page opens its own picker in [onClick]. */
@Composable
fun SettingTimeRow(
    icon: ImageVector,
    title: String,
    hour: Int,
    minute: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingTile(
        title = title,
        modifier = modifier,
        icon = icon,
        trailing = { ValuePill(formatClock(hour, minute)) },
        onClick = onClick,
    )
}

/** "07:05". */
fun formatClock(hour: Int, minute: Int): String =
    hour.toString().padStart(2, '0') + ":" + minute.toString().padStart(2, '0')

// ── Sheets ───────────────────────────────────────────────────────────────────

@Composable
private fun OptionCard(
    selected: Boolean,
    leading: @Composable () -> Unit,
    title: @Composable () -> Unit,
    onClick: () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    M3ShapeMorph(
        radius = M3Corners.all(if (selected) 28.dp else 16.dp),
        color = if (selected) scheme.primaryContainer else scheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .m3Clickable(onClick = onClick, shape = RoundedCornerShape(if (selected) 28.dp else 16.dp))
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .heightIn(min = 40.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            leading()
            Spacer(Modifier.width(16.dp))
            Box(Modifier.weight(1f)) { title() }
            if (trailing != null) trailing()
        }
    }
}

@Composable
private fun OptionBadge(icon: ImageVector?, selected: Boolean, asset: String? = null) {
    val scheme = MaterialTheme.colorScheme
    val fg = if (selected) scheme.onPrimary else scheme.onSecondaryContainer
    M3CookieBadge(color = if (selected) scheme.primary else scheme.secondaryContainer, size = 40.dp) {
        if (asset != null) {
            BrandIcon(asset, icon ?: Icons.Rounded.RadioButtonUnchecked, size = 20.dp, color = fg)
        } else if (icon != null) {
            Icon(icon, null, tint = fg, modifier = Modifier.size(20.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChoiceSheet(
    title: String,
    options: List<ChoiceOption>,
    value: String,
    fontFamilyFor: ((String) -> FontFamily?)?,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = rememberHaptics()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = scheme.surfaceContainerLow,
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 16.dp),
        )
        LazyColumn(
            Modifier.fillMaxWidth().navigationBarsPadding(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        ) {
            items(options, key = { it.id }) { o ->
                val sel = o.id == value
                OptionCard(
                    selected = sel,
                    leading = { OptionBadge(o.icon, sel) },
                    title = {
                        Text(
                            o.label,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                            color = if (sel) scheme.onPrimaryContainer else scheme.onSurface,
                            fontFamily = if (fontFamilyFor != null && o.id.isNotEmpty()) fontFamilyFor(o.id) else null,
                        )
                    },
                    trailing = if (sel) ({ Icon(Icons.Rounded.CheckCircle, null, tint = scheme.primary) }) else null,
                    onClick = { haptic(M3Haptic.Selection); onPick(o.id) },
                )
            }
        }
    }
}

/** One entry of a [PickSortSheet]. */
data class PickItem(
    val id: String,
    val label: String,
    val emoji: String? = null,
    val icon: ImageVector? = null,
    val asset: String? = null,
    val hint: Boolean = false,
)

/** What a [PickSortSheet] returns: enabled ids in order, and the ids shown on their own row. */
data class PickSortResult(val selected: List<String>, val solo: Set<String>)

/** Choose items and sort them. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PickSortSheet(
    title: String,
    items: List<PickItem>,
    selected: List<String>,
    onSave: (PickSortResult) -> Unit,
    onDismiss: () -> Unit,
    solo: Set<String> = emptySet(),
    allowSolo: Boolean = false,
    note: String? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val ids = remember(items) { items.map { it.id } }
    val enabled = remember { mutableStateListOf<String>().apply { addAll(selected.filter { it in ids }) } }
    val disabled = remember { mutableStateListOf<String>().apply { addAll(ids.filter { it !in enabled }) } }
    val soloSet = remember { mutableStateListOf<String>().apply { addAll(solo.filter { it in enabled }) } }
    var sorting by remember { mutableStateOf(false) }
    val haptic = rememberHaptics()

    fun item(id: String): PickItem = items.first { it.id == id }
    fun toggle(id: String, on: Boolean) {
        if (on) {
            disabled.remove(id)
            enabled.add(id)
        } else {
            enabled.remove(id)
            soloSet.remove(id)
            disabled.add(0, id)
        }
    }

    @Composable
    fun lead(it: PickItem, on: Boolean) {
        if (it.emoji != null) {
            M3CookieBadge(color = if (on) scheme.primaryContainer else scheme.surfaceContainerHighest, size = 40.dp) {
                Text(it.emoji, fontSize = 20.sp)
            }
        } else {
            OptionBadge(it.icon, on, it.asset)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = scheme.surfaceContainerLow,
    ) {
        Column(Modifier.padding(start = 24.dp, end = 16.dp, bottom = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.weight(1f),
                )
                com.sanobld.laststats.ui.components.M3LabelButton(
                    label = if (sorting) L.dashSortDone else L.dashSortButton,
                    onClick = { sorting = !sorting },
                    kind = com.sanobld.laststats.ui.components.M3ButtonKind.Tonal,
                    icon = if (sorting) Icons.Rounded.Check else Icons.Rounded.SwapVert,
                    enabled = enabled.size >= 2 || sorting,
                    height = 40.dp,
                )
                Spacer(Modifier.width(8.dp))
                com.sanobld.laststats.ui.components.M3LabelButton(
                    label = L.commonSave,
                    onClick = { onSave(PickSortResult(enabled.toList(), soloSet.toSet())) },
                    height = 40.dp,
                )
            }
            if (sorting || note != null) {
                Spacer(Modifier.size(8.dp))
                Text(
                    if (sorting) L.dashSortHint else (note ?: ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp)
                .navigationBarsPadding(),
        ) {
            if (sorting) {
                enabled.toList().forEachIndexed { index, id ->
                    val it = item(id)
                    M3ShapeMorph(
                        radius = M3Corners.all(16.dp),
                        color = scheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            lead(it, true)
                            Spacer(Modifier.width(16.dp))
                            Text(
                                it.label,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                            )
                            com.sanobld.laststats.ui.components.M3PressRow(fill = false, spacing = 0.dp) {
                            IconButton(
                                modifier = Modifier.ownWidth(),
                                enabled = index > 0,
                                onClick = {
                                    haptic(M3Haptic.Selection)
                                    val x = enabled.removeAt(index)
                                    enabled.add(index - 1, x)
                                },
                            ) { Icon(Icons.Rounded.ArrowUpward, null) }
                            IconButton(
                                modifier = Modifier.ownWidth(),
                                enabled = index < enabled.size - 1,
                                onClick = {
                                    haptic(M3Haptic.Selection)
                                    val x = enabled.removeAt(index)
                                    enabled.add(index + 1, x)
                                },
                            ) { Icon(Icons.Rounded.ArrowDownward, null) }
                            }
                        }
                    }
                }
            } else {
                (enabled.toList() + disabled.toList()).forEach { id ->
                    val it = item(id)
                    val on = id in enabled
                    OptionCard(
                        selected = on,
                        leading = { lead(it, on) },
                        title = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    it.label,
                                    modifier = Modifier.weight(1f, fill = false),
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                                    color = if (on) scheme.onPrimaryContainer else scheme.onSurface,
                                )
                                if (it.hint) {
                                    Spacer(Modifier.width(8.dp))
                                    Icon(
                                        Icons.Rounded.TouchApp,
                                        null,
                                        tint = scheme.onSurfaceVariant.copy(alpha = 0.7f),
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        },
                        trailing = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (allowSolo && on) {
                                    IconButton(onClick = {
                                        if (id in soloSet) soloSet.remove(id) else soloSet.add(id)
                                    }) {
                                        Icon(
                                            Icons.Rounded.Splitscreen,
                                            L.dashSeparateRow,
                                            tint = if (id in soloSet) scheme.primary
                                            else scheme.onPrimaryContainer.copy(alpha = 0.4f),
                                        )
                                    }
                                }
                                Icon(
                                    if (on) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    null,
                                    tint = if (on) scheme.primary else scheme.outline,
                                )
                            }
                        },
                        onClick = { haptic(M3Haptic.Selection); toggle(id, !on) },
                    )
                }
            }
        }
    }
}

// ── Button group and expandable row ──────────────────────────────────────────

/** One button of a [SettingActionGroup]. */
data class ActionGroupItem(
    val label: String,
    val icon: ImageVector? = null,
    val onClick: (() -> Unit)? = null,
    val primary: Boolean = false,
    val danger: Boolean = false,
)

/** Buttons side by side, joined with small gaps. */
@Composable
fun SettingActionGroup(items: List<ActionGroupItem>, modifier: Modifier = Modifier) {
    // The pressed button widens, its neighbours give way (Material 3 Expressive button group)
    com.sanobld.laststats.ui.components.M3PressRow(modifier.fillMaxWidth(), spacing = 2.dp) {
        items.forEachIndexed { i, it ->
            GroupButton(it, i, items.size, Modifier.weight(1f))
        }
    }
}

@Composable
private fun GroupButton(item: ActionGroupItem, index: Int, count: Int, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val haptic = rememberHaptics()
    val outer = 20.dp
    val inner = 6.dp
    val first = index == 0
    val last = index == count - 1
    val corners = M3Corners.horizontal(if (first) outer else inner, if (last) outer else inner)
    val bg = when {
        item.danger -> scheme.errorContainer
        item.primary -> scheme.primary
        else -> scheme.secondaryContainer
    }
    val fg = when {
        item.danger -> scheme.onErrorContainer
        item.primary -> scheme.onPrimary
        else -> scheme.onSecondaryContainer
    }
    val enabled = item.onClick != null
    M3ShapeMorph(
        radius = corners,
        color = bg,
        modifier = modifier.alpha(if (enabled) 1f else 0.45f),
    ) {
        val shape = RoundedCornerShape(
            topStart = corners.topStart, topEnd = corners.topEnd,
            bottomEnd = corners.bottomEnd, bottomStart = corners.bottomStart,
        )
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .m3Clickable(
                    onClick = { haptic(M3Haptic.Light); item.onClick?.invoke() },
                    enabled = enabled,
                    shape = shape,
                )
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (item.icon != null) {
                Icon(item.icon, null, tint = fg, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(
                item.label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelLarge,
                color = fg,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
    }
}

/** A row that opens to show more rows under it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingExpandable(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    boxed: Boolean = false,
    initiallyExpanded: Boolean = false,
    leadingWidget: (@Composable () -> Unit)? = null,
    body: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    var open by remember { mutableStateOf(initiallyExpanded) }
    val reduce = LocalReducedMotion.current
    val turn by animateFloatAsState(if (open) 180f else 0f, label = "turn")
    val content: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth().animateContentSize()) {
            SettingTile(
                title = title,
                icon = icon,
                leading = leadingWidget,
                trailing = {
                    Icon(
                        Icons.Rounded.KeyboardArrowDown,
                        null,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.rotate(if (reduce) (if (open) 180f else 0f) else turn),
                    )
                },
                onClick = { open = !open },
            )
            if (open) {
                Box(Modifier.fillMaxWidth().padding(start = 64.dp, end = 16.dp, bottom = 16.dp)) { body() }
            }
        }
    }
    if (!boxed) {
        Box(modifier) { content() }
    } else {
        M3ShapeMorph(
            radius = M3Corners.all(if (open) 28.dp else 20.dp),
            color = if (open) scheme.surfaceContainerHigh else scheme.surfaceContainerLow,
            modifier = modifier.fillMaxWidth(),
        ) { content() }
    }
}
