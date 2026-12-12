package com.sanobld.laststats.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.LocaleManager
import com.sanobld.laststats.core.SupportedLocales
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.collectAsState
import com.sanobld.laststats.ui.navigation.NavController
import com.sanobld.laststats.ui.theme.m3Clickable

/** Pick the language of the app. */
@Composable
fun LanguagePage(nav: NavController) {
    val scheme = MaterialTheme.colorScheme
    val settings = AppContainer.instance.settings
    val saved by settings.collectAsState(Prefs.locale)
    val current = SupportedLocales.firstOrNull { it.code == saved }?.code ?: SupportedLocales.first().code
    SettingsPageFrame(nav, L.settingsLanguage) {
        SettingsSection(L.settingsLanguage) {
            for (lang in SupportedLocales) {
                row {
                    val sel = current == lang.code
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .m3Clickable(
                                onClick = {
                                    settings.put(Prefs.locale, lang.code)
                                    LocaleManager.apply(lang.code)
                                },
                                shape = RoundedCornerShape(28.dp),
                            )
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(lang.flag, style = MaterialTheme.typography.headlineSmall)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                lang.nativeName,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                            )
                            Text(lang.englishName, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                        }
                        if (sel) {
                            Box(Modifier.size(24.dp).background(scheme.primary, CircleShape), contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Check, null, tint = scheme.onPrimary, modifier = Modifier.size(16.dp))
                            }
                        } else {
                            Box(Modifier.size(24.dp).border(1.5.dp, scheme.outlineVariant, CircleShape))
                        }
                    }
                }
            }
        }
        SettingsNote(Icons.Rounded.Translate, L.languageChangeNote, tone = 0)
        SettingsNote(Icons.Rounded.AutoAwesome, L.languageAiNote, tone = 1)
    }
}
