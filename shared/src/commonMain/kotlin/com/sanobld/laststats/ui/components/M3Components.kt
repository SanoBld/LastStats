package com.sanobld.laststats.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.core.M3Haptic
import com.sanobld.laststats.ui.theme.CookieShape

enum class M3ButtonKind { Filled, Tonal, Outlined, Text }

/**
 * One button for the whole app: the Material 3 Expressive button, whose corners morph when pressed.
 * Filled = main action, Tonal = second action, Outlined and Text = quiet actions.
 * While [loading] the icon becomes a loading indicator and the button ignores taps.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun M3LabelButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: M3ButtonKind = M3ButtonKind.Filled,
    icon: ImageVector? = null,
    expand: Boolean = false,
    loading: Boolean = false,
    enabled: Boolean = true,
    height: Dp = 56.dp,
) {
    val buzz = com.sanobld.laststats.core.rememberHaptics()
    val active = enabled && !loading
    val m = modifier
        .then(if (expand) Modifier.fillMaxWidth() else Modifier)
        .heightIn(min = height)
    val nothing = com.sanobld.laststats.ui.theme.LocalNothingUi.current
    // Nothing: pill buttons that do not morph when pressed
    val shapes = if (nothing) {
        androidx.compose.material3.ButtonShapes(androidx.compose.foundation.shape.CircleShape, androidx.compose.foundation.shape.CircleShape)
    } else {
        ButtonDefaults.shapesFor(height)
    }
    val padding = ButtonDefaults.contentPaddingFor(height)
    val click = { buzz(M3Haptic.Light); onClick() }
    val inner: @Composable RowScope.() -> Unit = {
        val iconSize = ButtonDefaults.iconSizeFor(height)
        if (loading) {
            if (nothing) {
                NothingDots(Modifier.size(iconSize + 4.dp), LocalContentColor.current)
            } else {
                androidx.compose.material3.LoadingIndicator(Modifier.size(iconSize + 4.dp), color = LocalContentColor.current)
            }
            Spacer(Modifier.width(ButtonDefaults.iconSpacingFor(height)))
        } else if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(iconSize))
            Spacer(Modifier.width(ButtonDefaults.iconSpacingFor(height)))
        }
        Text(
            text = label,
            style = ButtonDefaults.textStyleFor(height),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
    when (kind) {
        M3ButtonKind.Filled -> Button(onClick = click, shapes = shapes, modifier = m, enabled = active, contentPadding = padding, content = inner)
        M3ButtonKind.Tonal -> FilledTonalButton(onClick = click, shapes = shapes, modifier = m, enabled = active, contentPadding = padding, content = inner)
        M3ButtonKind.Outlined -> OutlinedButton(onClick = click, shapes = shapes, modifier = m, enabled = active, contentPadding = padding, content = inner)
        M3ButtonKind.Text -> TextButton(onClick = click, shapes = shapes, modifier = m, enabled = active, contentPadding = padding, content = inner)
    }
}

/** A card that turns squarer and shrinks a little when pressed. [onClick] null makes it a plain card. */
@Composable
fun M3PressCard(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.surfaceContainer,
    radius: Dp = 28.dp,
    padding: Dp = 16.dp,
    onLongClick: (() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    M3MorphSurface(
        rest = M3Corners.all(radius),
        pressed = M3Corners.all(16.dp),
        color = color,
        pressedScale = 0.97f,
        padding = PaddingValues(padding),
        haptic = M3Haptic.Light,
        contentAlignment = Alignment.TopStart,
        modifier = modifier.fillMaxWidth(),
        onLongClick = onLongClick,
        onClick = onClick,
    ) {
        content()
    }
}

/** A round-lobed "cookie" badge that holds an icon. */
@Composable
fun M3CookieBadge(
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    lobes: Int = 8,
    content: @Composable () -> Unit,
) {
    Box(
        modifier
            .size(size)
            .background(color, CookieShape(lobes = lobes, amplitude = 0.07f)), // a circle in the Nothing style
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}
