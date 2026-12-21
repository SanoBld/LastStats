package com.sanobld.laststats.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * A long task under way (import, restore, clean-up): Material 3 Expressive wavy circle, with the share done
 * in its middle when it is known ([progress] 0 to 1), and what is happening next to it.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun M3BusyCard(title: String, progress: Float? = null, modifier: Modifier = Modifier, subtitle: String? = null) {
    val s = MaterialTheme.colorScheme
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(s.primaryContainer)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
            if (progress == null) {
                CircularWavyProgressIndicator(Modifier.size(64.dp), color = s.primary, trackColor = s.surfaceContainerHighest)
            } else {
                val shown by androidx.compose.animation.core.animateFloatAsState(progress.coerceIn(0f, 1f), label = "busy")
                CircularWavyProgressIndicator(progress = { shown }, modifier = Modifier.size(64.dp), color = s.primary, trackColor = s.surfaceContainerHighest)
                Text("${(shown * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = s.onPrimaryContainer)
            }
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = s.onPrimaryContainer)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = s.onPrimaryContainer.copy(alpha = 0.8f), modifier = Modifier.padding(top = 2.dp))
            }
        }
    }
}
