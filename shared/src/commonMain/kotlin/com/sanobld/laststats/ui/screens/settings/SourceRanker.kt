package com.sanobld.laststats.ui.screens.settings

// settings-search: api (reached from that page: its texts are found by the settings search)

import com.sanobld.laststats.ui.components.ExpressiveSwitch
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.ui.components.BrandIcon

/** One source that can be switched on and sorted. */
class RankItem(val id: String, val label: String, val icon: ImageVector, val asset: String? = null)

/**
 * Switch to enable and arrows to sort: used for image and video sources.
 * At least one source always stays on. [onChanged] gets the enabled ids in order.
 * [embedded] true = no outer card and no title (used inside a FoldCard).
 */
@Composable
fun SourceRanker(
    title: String,
    subtitle: String,
    items: List<RankItem>,
    enabled: List<String>,
    onChanged: (List<String>) -> Unit,
    modifier: Modifier = Modifier,
    embedded: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val ids = remember(items) { items.map { it.id } }
    val on = remember(items) { mutableStateListOf<String>().apply { addAll(enabled.filter { it in ids }) } }
    val all = remember(items) {
        mutableStateListOf<String>().apply {
            addAll(on)
            addAll(ids.filter { it !in on })
        }
    }

    fun emit() = onChanged(all.filter { it in on })

    val body: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth()) {
            if (!embedded) {
                Column(Modifier.padding(horizontal = 12.dp)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.height(4.dp))
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(8.dp))
            }
            var rank = 0
            all.forEachIndexed { i, id ->
                val item = items.firstOrNull { it.id == id } ?: return@forEachIndexed
                val isOn = id in on
                val n = if (isOn) ++rank else 0
                val rowBg by animateColorAsState(
                    if (isOn) scheme.surfaceContainerHigh else scheme.surfaceContainerLow,
                    tween(250),
                    label = "rowBg",
                )
                val badgeBg by animateColorAsState(
                    if (isOn) scheme.primary else scheme.surfaceContainerHighest,
                    tween(250),
                    label = "badgeBg",
                )
                Row(
                    Modifier
                        .padding(vertical = 3.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(rowBg)
                        .padding(start = 12.dp, top = 8.dp, end = 4.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(28.dp).clip(CircleShape).background(badgeBg), contentAlignment = Alignment.Center) {
                        Text(
                            if (isOn) "$n" else "–",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isOn) scheme.onPrimary else scheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Box(
                        Modifier.size(40.dp).clip(RoundedCornerShape(20.dp)).background(scheme.secondaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (item.asset != null) {
                            BrandIcon(item.asset, item.icon, size = 22.dp, color = scheme.onSecondaryContainer)
                        } else {
                            Icon(item.icon, null, tint = scheme.onSecondaryContainer, modifier = Modifier.size(22.dp))
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        item.label,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isOn) scheme.onSurface else scheme.onSurfaceVariant,
                    )
                    ExpressiveSwitch(
                        checked = isOn,
                        onCheckedChange = { v ->
                            if (!v && on.size <= 1) return@ExpressiveSwitch
                            if (v) on.add(id) else on.remove(id)
                            emit()
                        },
                    )
                    Column {
                        IconButton(
                            onClick = {
                                if (i > 0) {
                                    all.add(i - 1, all.removeAt(i))
                                    emit()
                                }
                            },
                            enabled = i > 0,
                            modifier = Modifier.size(28.dp),
                        ) { Icon(Icons.Rounded.KeyboardArrowUp, null, modifier = Modifier.size(20.dp)) }
                        IconButton(
                            onClick = {
                                if (i < all.size - 1) {
                                    all.add(i + 1, all.removeAt(i))
                                    emit()
                                }
                            },
                            enabled = i < all.size - 1,
                            modifier = Modifier.size(28.dp),
                        ) { Icon(Icons.Rounded.KeyboardArrowDown, null, modifier = Modifier.size(20.dp)) }
                    }
                }
            }
        }
    }

    if (embedded) {
        Box(modifier) { body() }
    } else {
        Box(
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(scheme.surfaceContainer)
                .padding(start = 8.dp, top = 16.dp, end = 8.dp, bottom = 8.dp),
        ) { body() }
    }
}
