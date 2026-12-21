package com.sanobld.laststats.ui.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * The two answers of a dialog (cancel / confirm) glued in one Material 3 Expressive button group:
 * outer corners round, inner corners small, the pressed one widens and squares its corners.
 * Goes in the dialog's `confirmButton` slot, with no `dismissButton`.
 */
@Composable
fun M3DialogButtons(
    dismissLabel: String,
    onDismiss: () -> Unit,
    confirmLabel: String,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    confirmEnabled: Boolean = true,
    dismissEnabled: Boolean = true,
    /** Red confirm button, for answers that delete or sign out. */
    destructive: Boolean = false,
    /** Work in progress: a spinner takes the place of the confirm label. */
    busy: Boolean = false,
) {
    val s = MaterialTheme.colorScheme
    val confirmBg = when {
        !confirmEnabled -> s.onSurface.copy(alpha = 0.12f)
        destructive -> s.error
        else -> s.primary
    }
    val confirmFg = when {
        !confirmEnabled -> s.onSurface.copy(alpha = 0.38f)
        destructive -> s.onError
        else -> s.onPrimary
    }
    M3PressRow(modifier.fillMaxWidth().widthIn(min = 220.dp), spacing = 3.dp, expandedRatio = 0.18f, minGrowth = 12.dp) {
        M3MorphSurface(
            rest = M3Corners(24.dp, 8.dp, 8.dp, 24.dp),
            pressed = M3Corners(16.dp, 6.dp, 6.dp, 16.dp),
            color = s.secondaryContainer,
            modifier = Modifier.weight(1f),
            height = 48.dp,
            padding = PaddingValues(horizontal = 12.dp),
            enabled = dismissEnabled,
            onClick = if (dismissEnabled) onDismiss else null,
        ) {
            Text(
                dismissLabel, color = s.onSecondaryContainer, fontWeight = FontWeight.SemiBold,
                maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelLarge,
            )
        }
        M3MorphSurface(
            rest = M3Corners(8.dp, 24.dp, 24.dp, 8.dp),
            pressed = M3Corners(6.dp, 16.dp, 16.dp, 6.dp),
            color = confirmBg,
            modifier = Modifier.weight(1f),
            height = 48.dp,
            padding = PaddingValues(horizontal = 12.dp),
            enabled = confirmEnabled,
            onClick = if (confirmEnabled) onConfirm else null,
        ) {
            if (busy) {
                androidx.compose.material3.CircularProgressIndicator(Modifier.size(20.dp), color = s.primary, strokeWidth = 2.5.dp)
            } else Text(
                confirmLabel, color = confirmFg, fontWeight = FontWeight.Bold,
                maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}
