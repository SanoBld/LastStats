package com.sanobld.laststats.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.ui.theme.m3Clickable

/** Checkbox "Use the app's built-in key" with a "?" button that explains the risks. */
@Composable
fun InternalKeyToggle(
    value: Boolean,
    onChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    var help by remember { mutableStateOf(false) }
    Row(
        modifier.m3Clickable(onClick = { onChanged(!value) }, shape = RoundedCornerShape(16.dp)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = value, onCheckedChange = { onChanged(it) })
        Text(
            tx("key_internal_use"),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f),
        )
        val helpLabel = tx("key_internal_help")
        IconButton(onClick = { help = true }, modifier = Modifier.semantics { contentDescription = helpLabel }) {
            Icon(Icons.Rounded.HelpOutline, null, modifier = Modifier.size(18.dp))
        }
    }
    if (help) {
        AlertDialog(
            onDismissRequest = { help = false },
            title = { Text(tx("key_internal_use")) },
            text = { Text(tx("key_internal_help")) },
            confirmButton = { com.sanobld.laststats.ui.components.M3DialogButtons(null, {}, tx("sw_ok"), { help = false }) },
        )
    }
}
