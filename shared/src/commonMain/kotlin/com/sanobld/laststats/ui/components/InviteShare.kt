package com.sanobld.laststats.ui.components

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.materialkolor.hct.Hct
import com.sanobld.laststats.core.AppConstants
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.ui.theme.ColorHarmonyKeys
import com.sanobld.laststats.ui.theme.buildAppScheme
import kotlin.random.Random

/** The text that travels with the picture: the app, its line and the address of the website. */
fun inviteShareText(): String = "LastStats · " + L.setupTagline + "\n" + AppConstants.SITE_URL

/** Website address without its scheme, for the small line under the QR code. */
private fun siteLabel(): String = AppConstants.SITE_URL.removePrefix("https://").trimEnd('/')

/**
 * Colours of one invite card: a hue drawn at random, in one of the app's own colour styles, light
 * or dark. Every share therefore looks different, and the scheme is built by the same code as the
 * app's themes, so the texts stay readable on it.
 */
private fun randomInviteScheme(): androidx.compose.material3.ColorScheme {
    val hue = Random.nextDouble(0.0, 360.0)
    val seed = Color(Hct.from(hue, Random.nextDouble(52.0, 84.0), 50.0).toInt())
    // The lively styles only: no grey or "classic" card for an invitation
    val styles = ColorHarmonyKeys.filter { it != "gray" && it != "classic" && it != "dynamic" }
    return buildAppScheme(seed, Random.nextBoolean(), styles.random())
}

/**
 * Shares LastStats as a picture: the logo, what the app does and a QR code of the website, with
 * the address in the shared text as well. Call it when the button is pressed; [onDone] when the
 * picture has left (or failed).
 */
@Composable
fun InviteShareDialog(onDone: () -> Unit) {
    val scheme = remember { randomInviteScheme() }
    ShareCaptureDialog("laststats.png", onDone = onDone, text = inviteShareText()) {
        MaterialTheme(colorScheme = scheme, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes) {
            InviteCard()
        }
    }
}

@Composable
private fun InviteCard() {
    val s = MaterialTheme.colorScheme
    ShareCardFrame(
        title = "LastStats",
        footer = L.setupTagline,
        badge = tx("inv_badge"),
        fillContent = true,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
        ) {
            AppMark(96.dp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (word in listOf(L.navCharts, L.navRankings, L.navHistory)) {
                    Box(
                        Modifier.clip(RoundedCornerShape(50)).background(s.secondaryContainer)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text(word, color = s.onSecondaryContainer, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
            // QR code in the colours of the card: a pale tint of the accent behind, a deep one for
            // the dots. Far enough apart (about 10:1) that it still scans.
            val hue = Hct.fromInt(s.primary.toArgb())
            val tile = Color(Hct.from(hue.hue, minOf(hue.chroma, 14.0), 96.0).toInt())
            val dots = Color(Hct.from(hue.hue, minOf(hue.chroma, 48.0), 26.0).toInt())
            Box(
                Modifier.clip(RoundedCornerShape(24.dp)).background(tile).padding(12.dp),
                contentAlignment = Alignment.Center,
            ) {
                QrCode(AppConstants.SITE_URL, dots, Modifier.size(124.dp))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    tx("inv_scan"), color = shareSoft(s), fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center, maxLines = 1,
                )
                Spacer(Modifier.height(3.dp))
                ShareFitLine(siteLabel(), s.onSurface, 14f, FontWeight.Black, Modifier.fillMaxWidth().height(18.dp), center = true)
            }
        }
    }
}
