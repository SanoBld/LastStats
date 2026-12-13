package com.sanobld.laststats.ui.components

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * A number in a small round badge (the rank on a podium picture), centred in it.
 * Plain Text keeps the tall line height of the body style, and puts most of the extra space
 * above the digits, so they sat low in the circle: here the line is exactly as tall as the text.
 */
@Composable
fun BadgeNumber(text: String, color: Color, fontSize: TextUnit = 11.sp) {
    Text(
        text,
        color = color,
        maxLines = 1,
        style = LocalTextStyle.current.copy(
            fontSize = fontSize,
            fontWeight = FontWeight.ExtraBold,
            lineHeight = fontSize,
            lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both),
        ),
    )
}
