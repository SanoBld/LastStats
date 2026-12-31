package com.sanobld.laststats.ui.screens.setup

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.MergeType
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.LocaleManager
import com.sanobld.laststats.core.SupportedLocales
import com.sanobld.laststats.core.supportedLocaleFor
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.ui.components.M3CookieBadge
import com.sanobld.laststats.ui.components.M3PressCard
import com.sanobld.laststats.ui.theme.M3Motion
import com.sanobld.laststats.ui.theme.m3Clickable

/** Text field used on the sign-in screens: filled look, no border until it has focus. */
@Composable
internal fun SetupField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    hint: String? = null,
    obscure: Boolean = false,
    secret: Boolean = false,
    imeAction: ImeAction = ImeAction.Next,
    onGo: () -> Unit = {},
    trailing: (@Composable () -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val focusManager = LocalFocusManager.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        singleLine = true,
        label = { Text(label) },
        placeholder = if (hint != null) {
            { Text(hint) }
        } else {
            null
        },
        leadingIcon = { Icon(icon, contentDescription = null) },
        trailingIcon = trailing,
        shape = RoundedCornerShape(24.dp),
        visualTransformation = if (obscure) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(
            autoCorrectEnabled = false,
            keyboardType = if (secret) KeyboardType.Password else KeyboardType.Text,
            imeAction = imeAction,
        ),
        keyboardActions = KeyboardActions(
            onNext = { focusManager.moveFocus(FocusDirection.Next) },
            onGo = { onGo() },
            onDone = { onGo() },
        ),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = scheme.surfaceContainerHighest,
            unfocusedContainerColor = scheme.surfaceContainerHighest,
            focusedBorderColor = scheme.primary,
            unfocusedBorderColor = Color.Transparent,
        ),
    )
}

/** Box that opens and closes smoothly, used for the error line and the optional fields. */
@Composable
internal fun Reveal(visible: Boolean, content: @Composable () -> Unit) {
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(M3Motion.spatialFast(), expandFrom = Alignment.Top) + fadeIn(tween(200)),
        exit = shrinkVertically(M3Motion.spatialFast(), shrinkTowards = Alignment.Top) + fadeOut(tween(120)),
    ) { content() }
}

@Composable
internal fun ErrorBox(message: String?) {
    // Keeps the last text while the box closes, so it does not collapse to an empty box.
    var last by remember { mutableStateOf("") }
    if (message != null) last = message
    Reveal(message != null) {
        val scheme = MaterialTheme.colorScheme
        Row(
            Modifier
                .padding(top = 14.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(scheme.errorContainer)
                .padding(12.dp),
        ) {
            Icon(Icons.Rounded.WarningAmber, null, tint = scheme.onErrorContainer, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(last, style = MaterialTheme.typography.bodySmall, color = scheme.onErrorContainer)
        }
    }
}

/** One choice of service on the first step. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ServiceTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badge: String,
    warn: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    M3PressCard(color = scheme.surfaceContainerHigh, padding = 14.dp, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            M3CookieBadge(color = scheme.secondaryContainer, size = 48.dp) {
                Icon(icon, null, tint = scheme.onSecondaryContainer, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.align(Alignment.CenterVertically),
                    )
                    if (badge.isNotBlank()) Box(
                        Modifier
                            .align(Alignment.CenterVertically)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (warn) scheme.errorContainer else scheme.primaryContainer)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            badge,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (warn) scheme.onErrorContainer else scheme.onPrimaryContainer,
                        )
                    }
                }
                Spacer(Modifier.size(4.dp))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(8.dp))
            Icon(Icons.Rounded.ChevronRight, null, tint = scheme.onSurfaceVariant)
        }
    }
}

/** Numbered step card. The number turns into a check mark when the step is done. */
@Composable
internal fun StepBlock(
    n: Int,
    title: String,
    subtitle: String,
    done: Boolean,
    content: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val dot by animateColorAsState(
        targetValue = if (done) scheme.primary else scheme.secondaryContainer,
        animationSpec = tween(250),
        label = "stepDot",
    )
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(scheme.surfaceContainerHigh)
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(28.dp).background(dot, CircleShape), contentAlignment = Alignment.Center) {
                if (done) {
                    Icon(Icons.Rounded.Check, null, tint = scheme.onPrimary, modifier = Modifier.size(18.dp))
                } else {
                    Text(
                        "$n",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = scheme.onSecondaryContainer,
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
        }
        if (subtitle.isNotEmpty()) {
            Spacer(Modifier.size(6.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }
        Spacer(Modifier.size(12.dp))
        content()
    }
}

/** Small rounded button of the top row (language, news). */
@Composable
internal fun HeaderPill(
    label: String,
    onClick: () -> Unit,
    leading: @Composable BoxScope.() -> Unit,
    showArrow: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier
            .heightIn(min = 44.dp)
            .m3Clickable(onClick = onClick, shape = CircleShape, role = Role.Button)
            .background(scheme.surfaceContainerHigh, CircleShape)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(contentAlignment = Alignment.Center) { leading() }
        Spacer(Modifier.width(8.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
        if (showArrow) {
            Spacer(Modifier.width(4.dp))
            Icon(Icons.Rounded.ExpandMore, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        }
    }
}

/** Language choice. The whole app changes language as soon as one is picked. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LanguageSheet(onDismiss: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val current by LocaleManager.code.collectAsState()
    val settings = AppContainer.instance.settings
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = scheme.surfaceContainer,
    ) {
        LazyColumn(Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
            items(SupportedLocales, key = { it.code }) { loc ->
                val selected = loc.code == current
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 2.dp)
                        .m3Clickable(
                            onClick = {
                                settings.put(Prefs.locale, loc.code)
                                LocaleManager.apply(loc.code)
                                onDismiss()
                            },
                            shape = RoundedCornerShape(24.dp),
                            role = Role.RadioButton,
                        )
                        .background(
                            if (selected) scheme.secondaryContainer else Color.Transparent,
                            RoundedCornerShape(24.dp),
                        )
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(loc.flag, style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(loc.nativeName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            loc.englishName,
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                    if (selected) Icon(Icons.Rounded.Check, null, tint = scheme.onSecondaryContainer)
                }
            }
        }
    }
}

/** Asks the person to confirm after they approved the app in the browser. */
@Composable
fun ConnectFavoritesDialog(onResult: (Boolean) -> Unit) {
    AlertDialog(
        onDismissRequest = { onResult(false) },
        title = { Text(L.favConnectDialogTitle) },
        text = { Text(L.favConnectDialogBody) },
        confirmButton = {
            com.sanobld.laststats.ui.components.M3DialogButtons(
                dismissLabel = L.commonCancel,
                onDismiss = { onResult(false) },
                confirmLabel = L.favConnectDialogConfirm,
                onConfirm = { onResult(true) },
            )
        },
    )
}

/** The flag and name of the current language, for the top pill. */
internal fun currentLanguageLabel(code: String): Pair<String, String> {
    val loc = supportedLocaleFor(code)
    return loc.flag to loc.nativeName
}

/**
 * Asked when the main service changes while a history is saved: send it to the new one (only
 * ListenBrainz and Sonosphere accept it), merge it, or start from scratch. Null when closed.
 */
@Composable
fun SourceSwitchDialog(count: Int, to: com.sanobld.laststats.core.Service, onResult: (com.sanobld.laststats.data.repository.SwitchChoice?) -> Unit) {
    val s = MaterialTheme.colorScheme
    val options = buildList {
        if (com.sanobld.laststats.data.repository.SourceSwitch.accepts(to)) add(Triple(com.sanobld.laststats.data.repository.SwitchChoice.Transfer, Icons.Rounded.Upload, "sw_transfer"))
        add(Triple(com.sanobld.laststats.data.repository.SwitchChoice.Merge, Icons.Rounded.MergeType, "sw_merge"))
        add(Triple(com.sanobld.laststats.data.repository.SwitchChoice.Fresh, Icons.Rounded.DeleteSweep, "sw_fresh"))
    }
    AlertDialog(
        onDismissRequest = { onResult(null) },
        title = { Text(com.sanobld.laststats.core.tx("sw_title")) },
        text = {
            Column {
                Text(com.sanobld.laststats.core.tx("sw_body", mapOf("n" to "$count")), style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.size(12.dp))
                options.forEachIndexed { i, (choice, icon, key) ->
                    val shape = RoundedCornerShape(
                        topStart = if (i == 0) 20.dp else 6.dp, topEnd = if (i == 0) 20.dp else 6.dp,
                        bottomStart = if (i == options.lastIndex) 20.dp else 6.dp, bottomEnd = if (i == options.lastIndex) 20.dp else 6.dp,
                    )
                    val danger = choice == com.sanobld.laststats.data.repository.SwitchChoice.Fresh
                    Row(
                        Modifier.fillMaxWidth().padding(bottom = 2.dp).m3Clickable({ onResult(choice) }, shape = shape).clip(shape)
                            .background(if (danger) s.errorContainer else s.surfaceContainerHighest)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(icon, null, tint = if (danger) s.onErrorContainer else s.primary)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                com.sanobld.laststats.core.tx(key), style = MaterialTheme.typography.titleSmall,
                                color = if (danger) s.onErrorContainer else s.onSurface,
                            )
                            Text(
                                com.sanobld.laststats.core.tx(key + "_s"), style = MaterialTheme.typography.bodySmall,
                                color = if (danger) s.onErrorContainer.copy(alpha = 0.8f) else s.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { com.sanobld.laststats.ui.components.M3DialogButtons(L.commonCancel, { onResult(null) }, null, {}) },
    )
}

/** Blocking progress while the history is sent or merged. */
@Composable
fun SourceSwitchBusy(text: String) {
    androidx.compose.ui.window.Dialog(
        onDismissRequest = {},
        properties = androidx.compose.ui.window.DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
    ) {
        Column(
            Modifier.clip(RoundedCornerShape(28.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            com.sanobld.laststats.ui.components.M3Spinner(Modifier.size(48.dp))
            if (text.isNotEmpty()) {
                Spacer(Modifier.size(16.dp))
                Text(text, style = MaterialTheme.typography.bodyMedium, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
    }
}
