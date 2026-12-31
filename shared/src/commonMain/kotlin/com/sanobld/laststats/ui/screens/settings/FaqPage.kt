package com.sanobld.laststats.ui.screens.settings

import androidx.compose.material.icons.rounded.Flip
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DevicesOther
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.HelpCenter
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.HideImage
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.core.DataSource
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.ui.navigation.NavController

private class FaqItem(val icon: ImageVector, val question: String, val answer: String)

/** Questions and answers. */
@Composable
fun FaqPage(nav: NavController) {
    val scheme = MaterialTheme.colorScheme
    val items = listOf(
        FaqItem(Icons.Rounded.Repeat, L.faqQ7, L.faqA7),
        FaqItem(Icons.Rounded.Sync, L.faqQ1, L.faqA1),
        FaqItem(Icons.Rounded.SwapHoriz, L.faqQ12, L.faqA12),
        FaqItem(Icons.Rounded.Key, tx("faq_q15"), tx("faq_a15")),
        FaqItem(Icons.Rounded.FavoriteBorder, L.faqQ6, L.faqA6),
        FaqItem(Icons.Rounded.LockOpen, L.faqQ5, L.faqA5),
        FaqItem(Icons.Rounded.WifiOff, L.faqQ11, L.faqA11),
        FaqItem(Icons.Rounded.Backup, L.faqQ10, L.faqA10),
        FaqItem(Icons.Rounded.HideImage, L.faqQ14, L.faqA14),
        FaqItem(Icons.Rounded.MilitaryTech, L.faqQ8, L.faqA8),
        FaqItem(Icons.Rounded.Celebration, tx("faq_q16"), tx("faq_a16")),
        FaqItem(Icons.Rounded.Palette, tx("faq_q17"), tx("faq_a17")),
        FaqItem(Icons.Rounded.Flip, tx("faq_q18"), tx("faq_a18")),
        FaqItem(Icons.Rounded.BatterySaver, L.faqQ9, L.faqA9),
        FaqItem(Icons.Rounded.NotificationsNone, L.faqQ13, L.faqA13),
        FaqItem(Icons.Rounded.DevicesOther, L.faqQ3, L.faqA3),
        FaqItem(Icons.Rounded.Code, L.faqQ4, L.faqA4),
    )
    // The main service first
    val services = listOf(DataSource.main.id) + com.sanobld.laststats.core.Service.entries.map { it.id }.filter { it != DataSource.main.id }

    SettingsPageFrame(nav, L.settingsFaq) {
        FaqHeader(L.faqSectionLabel)
        for (it in items) FaqEntry(it.icon, it.question, it.answer)
        for (svc in services) {
            FaqHeader(tx("faq_${svc}_h"))
            // Last.fm: no questions 2 and 3 (paid API notes), as in the original app.
            val questions = when (svc) {
                "lfm" -> listOf(1, 4, 5)
                "lb" -> (1..5).toList()
                else -> listOf(1, 2, 3)
            }
            for (i in questions) {
                FaqEntry(
                    if (svc == "lfm") Icons.Rounded.HelpOutline else Icons.Rounded.HelpCenter,
                    tx("faq_${svc}_q$i"),
                    tx("faq_${svc}_a$i"),
                )
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(scheme.primaryContainer.copy(alpha = 0.45f))
                .border(1.dp, scheme.outlineVariant.copy(alpha = 0.4f), RoundedCornerShape(28.dp))
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Favorite, null, tint = scheme.primary, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(10.dp))
            Text(L.faqOpenSourceBadge, style = MaterialTheme.typography.bodySmall, color = scheme.onPrimaryContainer)
        }
    }
}

@Composable
private fun FaqHeader(label: String) {
    Text(
        label,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = 0.4.sp,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp),
    )
}

@Composable
private fun FaqEntry(icon: ImageVector, question: String, answer: String) {
    SettingExpandable(icon = icon, title = question, boxed = true) {
        Text(
            answer,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            lineHeight = 21.sp,
        )
    }
}
