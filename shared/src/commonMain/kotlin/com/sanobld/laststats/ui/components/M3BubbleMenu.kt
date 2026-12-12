package com.sanobld.laststats.ui.components

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.MenuItemShapes
import androidx.compose.material3.SelectableDropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.core.M3Haptic
import com.sanobld.laststats.core.rememberHaptics

// Bubble menu that pops out of its button with a little bounce: the Material 3 Expressive menu,
// as Metrolist uses it for its choices (ExpressiveSelectionMenu, GPL-3.0, adapted).

/** Item shapes of a grouped menu, with the outer corners of the group on the first and last item. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun groupedItemShapes(index: Int, count: Int): MenuItemShapes {
    val shapes = MenuDefaults.itemShape(index, count)
    val group = MenuDefaults.groupShape(0, 1).shape
    return shapes.copy(shape = matchCorners(shapes.shape, group, index, count))
}

private fun matchCorners(item: Shape, group: Shape, index: Int, count: Int): Shape {
    if (item !is CornerBasedShape || group !is CornerBasedShape) return item
    return item.copy(
        topStart = if (index == 0) group.topStart else item.topStart,
        topEnd = if (index == 0) group.topEnd else item.topEnd,
        bottomStart = if (index == count - 1) group.bottomStart else item.bottomStart,
        bottomEnd = if (index == count - 1) group.bottomEnd else item.bottomEnd,
    )
}

/**
 * Pick one of [options] in a bubble menu. Put it in the same Box as the button that opens it.
 * [icon] can draw a small preview in front of each choice (colours of a palette, a shape…).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun <T> M3BubbleMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    options: List<T>,
    selected: T?,
    onSelect: (T) -> Unit,
    label: (T) -> String,
    icon: (@Composable (T) -> Unit)? = null,
    supporting: ((T) -> String?)? = null,
) {
    val haptic = rememberHaptics()
    DropdownMenuPopup(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuGroup(
            shapes = MenuDefaults.groupShape(0, 1),
            modifier = Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
        ) {
            options.forEachIndexed { index, option ->
                val shapes = groupedItemShapes(index, options.size)
                val click = {
                    haptic(M3Haptic.Selection)
                    onSelect(option)
                    onDismiss()
                }
                val text: @Composable () -> Unit = { Text(label(option)) }
                val lead: (@Composable () -> Unit)? = icon?.let { { it(option) } }
                val sub: (@Composable () -> Unit)? = supporting?.invoke(option)?.let { t -> { Text(t) } }
                if (selected == null) {
                    DropdownMenuItem(onClick = click, text = text, shape = shapes.shape, leadingIcon = lead, supportingText = sub)
                } else {
                    SelectableDropdownMenuItem(
                        selected = option == selected,
                        onClick = click,
                        text = text,
                        shapes = shapes,
                        leadingIcon = lead,
                        supportingText = sub,
                        selectedLeadingIcon = {
                            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(MenuDefaults.LeadingIconSize))
                        },
                    )
                }
            }
        }
    }
}
