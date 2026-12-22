package com.sanobld.laststats.ui.screens.detail

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.ui.theme.M3Reveal

/** Rows a list of a detail page shows before "show more". */
internal const val TOP_ROWS = 3

/** The first [TOP_ROWS] items, then a button that unrolls the others under them (and rolls them back up). */
@Composable
internal fun <T> TopList(items: List<T>, modifier: Modifier = Modifier, row: @Composable (index: Int, item: T) -> Unit) {
    // One row more than the limit is shown at once: a button that reveals a single row is not worth the tap
    val first = if (items.size <= TOP_ROWS + 1) items.size else TOP_ROWS
    val rest = items.drop(first)
    var open by remember { mutableStateOf(false) }
    Column(modifier) {
        for (i in 0 until first) M3Reveal(delayMs = i * 35) { row(i, items[i]) }
        if (rest.isNotEmpty()) {
            AnimatedVisibility(
                open,
                enter = expandVertically(spring(dampingRatio = 0.9f, stiffness = 260f)) + fadeIn(),
                exit = shrinkVertically(spring(dampingRatio = 1f, stiffness = 320f)) + fadeOut(),
            ) {
                Column { rest.forEachIndexed { i, item -> row(first + i, item) } }
            }
            Box(Modifier.fillMaxWidth().padding(top = 2.dp)) {
                SmallPill(
                    if (open) L.detailBioReadLess else tx("dt_more_n", mapOf("n" to "${rest.size}")),
                    if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                ) { open = !open }
            }
        }
    }
}
