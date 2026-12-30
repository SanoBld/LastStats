package com.sanobld.laststats.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** One button of [GluedButtons]. [main]: filled with the theme colour. */
class Glued(val label: String, val icon: ImageVector, val main: Boolean = false, val onClick: () -> Unit)

/** A Material You connected button group, [perRow] buttons on each line. */
@Composable
fun GluedButtons(buttons: List<Glued>, modifier: Modifier = Modifier, perRow: Int = 2) {
    if (buttons.isEmpty()) return
    val s = MaterialTheme.colorScheme
    val lines = buttons.chunked(perRow)
    val outer = 24.dp
    val inner = 8.dp
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        lines.forEachIndexed { row, line ->
            val top = row == 0
            val bottom = row == lines.lastIndex
            M3PressRow(spacing = 3.dp) {
                line.forEachIndexed { i, b ->
                    val first = i == 0
                    val last = i == line.lastIndex
                    val color = if (b.main) s.onPrimary else s.onSecondaryContainer
                    M3MorphSurface(
                        rest = M3Corners(
                            if (top && first) outer else inner, if (top && last) outer else inner,
                            if (bottom && last) outer else inner, if (bottom && first) outer else inner,
                        ),
                        pressed = M3Corners.all(12.dp),
                        color = if (b.main) s.primary else s.secondaryContainer,
                        modifier = Modifier.weight(1f),
                        height = 48.dp,
                        padding = PaddingValues(horizontal = 12.dp),
                        onClick = b.onClick,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(b.icon, null, tint = color, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                b.label, color = color, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}
