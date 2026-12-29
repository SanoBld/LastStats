package com.sanobld.laststats.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The answers of a dialog (cancel / confirm) glued in one Material 3 Expressive button group:
 * outer corners round, inner corners small, the pressed one widens and squares its corners.
 * Goes in the dialog's `confirmButton` slot, with no `dismissButton`.
 * A null label leaves that button out (a lone "Cancel" or "OK" keeps the same bubble);
 * [middleLabel] adds a third answer between the two.
 */
@Composable
fun M3DialogButtons(
    dismissLabel: String?,
    onDismiss: () -> Unit,
    confirmLabel: String?,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    confirmEnabled: Boolean = true,
    dismissEnabled: Boolean = true,
    /** Red confirm button, for answers that delete or sign out. */
    destructive: Boolean = false,
    /** Work in progress: a spinner takes the place of the confirm label. */
    busy: Boolean = false,
    middleLabel: String? = null,
    onMiddle: () -> Unit = {},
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
    // Round on the outside of the group, small where two buttons touch
    val hasStart = dismissLabel != null || middleLabel != null
    val hasEnd = confirmLabel != null || middleLabel != null
    fun corners(left: Boolean, right: Boolean, outer: Dp, inner: Dp) =
        M3Corners(if (left) inner else outer, if (right) inner else outer, if (right) inner else outer, if (left) inner else outer)
    // Three answers do not fit side by side without being cut: the same glued group, stacked.
    if (dismissLabel != null && middleLabel != null && confirmLabel != null) {
        Column(modifier.fillMaxWidth().widthIn(min = 220.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            val top = M3Corners(24.dp, 24.dp, 8.dp, 8.dp)
            val bottom = M3Corners(8.dp, 8.dp, 24.dp, 24.dp)
            M3MorphSurface(
                rest = top, pressed = M3Corners.all(12.dp), color = confirmBg, modifier = Modifier.fillMaxWidth(),
                height = 48.dp, padding = PaddingValues(horizontal = 12.dp), enabled = confirmEnabled,
                onClick = if (confirmEnabled) onConfirm else null,
            ) { DialogLabel(confirmLabel, confirmFg, FontWeight.Bold) }
            M3MorphSurface(
                rest = M3Corners.all(8.dp), pressed = M3Corners.all(12.dp), color = s.secondaryContainer, modifier = Modifier.fillMaxWidth(),
                height = 48.dp, padding = PaddingValues(horizontal = 12.dp), onClick = onMiddle,
            ) { DialogLabel(middleLabel, s.onSecondaryContainer, FontWeight.SemiBold) }
            M3MorphSurface(
                rest = bottom, pressed = M3Corners.all(12.dp), color = s.secondaryContainer, modifier = Modifier.fillMaxWidth(),
                height = 48.dp, padding = PaddingValues(horizontal = 12.dp), enabled = dismissEnabled,
                onClick = if (dismissEnabled) onDismiss else null,
            ) { DialogLabel(dismissLabel, s.onSecondaryContainer, FontWeight.SemiBold) }
        }
        return
    }
    M3PressRow(modifier.fillMaxWidth().widthIn(min = 220.dp), spacing = 3.dp, expandedRatio = 0.18f, minGrowth = 12.dp) {
        if (dismissLabel != null) {
            val right = hasEnd
            M3MorphSurface(
                rest = corners(false, right, 24.dp, 8.dp),
                pressed = corners(false, right, 16.dp, 6.dp),
                color = s.secondaryContainer,
                modifier = Modifier.weight(1f),
                height = 48.dp,
                padding = PaddingValues(horizontal = 12.dp),
                enabled = dismissEnabled,
                onClick = if (dismissEnabled) onDismiss else null,
            ) { DialogLabel(dismissLabel, s.onSecondaryContainer, FontWeight.SemiBold) }
        }
        if (middleLabel != null) {
            M3MorphSurface(
                rest = corners(dismissLabel != null, confirmLabel != null, 24.dp, 8.dp),
                pressed = corners(dismissLabel != null, confirmLabel != null, 16.dp, 6.dp),
                color = s.secondaryContainer,
                modifier = Modifier.weight(1f),
                height = 48.dp,
                padding = PaddingValues(horizontal = 8.dp),
                onClick = onMiddle,
            ) { DialogLabel(middleLabel, s.onSecondaryContainer, FontWeight.SemiBold) }
        }
        if (confirmLabel != null) {
            M3MorphSurface(
                rest = corners(hasStart, false, 24.dp, 8.dp),
                pressed = corners(hasStart, false, 16.dp, 6.dp),
                color = confirmBg,
                modifier = Modifier.weight(1f),
                height = 48.dp,
                padding = PaddingValues(horizontal = 12.dp),
                enabled = confirmEnabled,
                onClick = if (confirmEnabled) onConfirm else null,
            ) {
                if (busy) {
                    androidx.compose.material3.CircularProgressIndicator(Modifier.size(20.dp), color = s.primary, strokeWidth = 2.5.dp)
                } else DialogLabel(confirmLabel, confirmFg, FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun DialogLabel(text: String, color: Color, weight: FontWeight) {
    Text(
        text, color = color, fontWeight = weight,
        maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
        style = MaterialTheme.typography.labelLarge,
    )
}
