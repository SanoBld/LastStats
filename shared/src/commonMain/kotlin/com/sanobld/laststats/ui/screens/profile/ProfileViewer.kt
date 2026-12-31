package com.sanobld.laststats.ui.screens.profile

import androidx.compose.foundation.background
import com.sanobld.laststats.ui.theme.m3Clickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sanobld.laststats.core.DataSource
import com.sanobld.laststats.core.Service
import com.sanobld.laststats.core.encodePng
import com.sanobld.laststats.core.fmtCompact
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.core.L
import com.sanobld.laststats.data.remote.QrLinkService
import com.sanobld.laststats.system.AppShare
import com.sanobld.laststats.ui.components.M3Corners
import com.sanobld.laststats.ui.components.M3TonalButton
import com.sanobld.laststats.ui.components.QrCode
import com.sanobld.laststats.ui.components.ShareCardFrame
import com.sanobld.laststats.ui.components.Tilt3DCard
import com.sanobld.laststats.ui.navigation.NavController
import com.sanobld.laststats.ui.screens.detail.FillImage
import com.sanobld.laststats.ui.screens.detail.GradientFallback
import com.sanobld.laststats.ui.theme.softBlur

/**
 * Full screen profile picture on a 3D card (as in the original app).
 * The back shows the name, the scrobbles and a QR code that opens the profile in the app.
 * Share asks whether the picture gets a QR code (to the app, to the web profile, or none).
 */
@Composable
fun ProfileViewerPage(username: String, displayName: String, image: String, scrobbles: Long, nav: NavController) {
    val s = MaterialTheme.colorScheme
    var askQr by remember { mutableStateOf(false) }
    var share by remember { mutableStateOf<String?>(null) } // QR payload ("" = no QR)
    val dark = s.surface.luminance() < 0.5f
    val edge = if (dark) lerp(s.surface, Color.Black, 0.6f) else s.surface
    val source = DataSource.main.label
    BoxWithConstraints(Modifier.fillMaxSize().background(edge)) {
        val w = (maxWidth * 0.8f).coerceAtMost(340.dp)
        val h = (maxHeight * 0.62f).coerceAtMost(w * 1.35f)
        val density = androidx.compose.ui.platform.LocalDensity.current.density
        FillImage(image, 48, Modifier.fillMaxSize().graphicsLayer { softBlur(50f * density) }) { Box(Modifier.fillMaxSize().background(edge)) }
        Box(
            Modifier.fillMaxSize().background(
                Brush.radialGradient(0f to Color.Transparent, 1f to edge.copy(alpha = 0.93f), radius = 1.2f * maxOf(constraints.maxWidth, constraints.maxHeight) / 2f),
            ).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { nav.pop() },
        )
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Box(Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}) {
                Tilt3DCard(
                    front = { FillImage(image, 1600, Modifier.fillMaxSize()) { GradientFallback(Modifier.fillMaxSize()) } },
                    back = {
                        Column(Modifier.fillMaxSize().background(s.primaryContainer).padding(24.dp)) {
                            Spacer(Modifier.weight(1f))
                            Text(displayName, color = s.onPrimaryContainer, fontWeight = FontWeight.Black, fontSize = 24.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text("@$username", color = s.onPrimaryContainer.copy(alpha = 0.75f), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(10.dp))
                            Text("${fmtCompact(scrobbles)} scrobbles", color = s.primary, fontWeight = FontWeight.Black, fontSize = 22.sp)
                            Spacer(Modifier.weight(1f))
                            Row(verticalAlignment = Alignment.Bottom) {
                                Column(Modifier.weight(1f)) {
                                    Text("LastStats", color = s.onPrimaryContainer.copy(alpha = 0.5f), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    Text(tx("ui_source", mapOf("source" to source)), color = s.onPrimaryContainer.copy(alpha = 0.5f), fontSize = 11.sp)
                                }
                                // Scan it with the app's QR scanner to open this profile
                                QrCode(QrLinkService.appLink(username), s.onPrimaryContainer, Modifier.size(84.dp))
                            }
                        }
                    },
                    width = w, height = h, showTierChip = false,
                )
            }
        }
        com.sanobld.laststats.ui.components.M3PressRow(
            Modifier.statusBarsPadding().padding(top = 8.dp, start = 16.dp).align(Alignment.TopStart), fill = false, spacing = 3.dp, expandedRatio = 0.3f, minGrowth = 14.dp,
        ) {
            M3TonalButton(
                onClick = { nav.pop() }, width = 52.dp, height = 48.dp, modifier = Modifier.ownWidth(), radius = M3Corners(24.dp, 8.dp, 8.dp, 24.dp),
                padding = androidx.compose.foundation.layout.PaddingValues(0.dp), color = s.secondaryContainer,
            ) { Icon(Icons.Rounded.Close, tx("svc_back"), tint = s.onSecondaryContainer, modifier = Modifier.align(Alignment.Center).size(24.dp)) }
            M3TonalButton(
                onClick = { if (share == null) askQr = true }, width = 52.dp, height = 48.dp, modifier = Modifier.ownWidth(), radius = M3Corners(8.dp, 24.dp, 24.dp, 8.dp),
                padding = androidx.compose.foundation.layout.PaddingValues(0.dp), color = s.secondaryContainer,
            ) { Icon(Icons.Rounded.Share, null, tint = s.onSecondaryContainer, modifier = Modifier.align(Alignment.Center).size(23.dp)) }
        }
    }
    if (askQr) {
        AlertDialog(
            onDismissRequest = { askQr = false },
            title = { Text(tx("ui_qr_code")) },
            text = {
                // One choice per line: the app, the Last.fm page or the ListenBrainz page (both services), or no code
                Column {
                    Text(tx("ui_add_a_qr_code_to_the_s"), Modifier.padding(bottom = 12.dp))
                    val main = DataSource.main
                    val options = buildList {
                        add(Triple(tx("ui_to_the_app"), "laststats", QrLinkService.appLink(username)))
                        add(Triple(main.label, main.icon, QrLinkService.webLink(username)))
                        // Last.fm and ListenBrainz names are often the same: the other page stays offered
                        if (main == Service.LFM) add(Triple("ListenBrainz", "listenbrainz", QrLinkService.listenBrainzLink(username)))
                        if (main == Service.LB) add(Triple("Last.fm", "lastfm", QrLinkService.lastfmLink(username)))
                        add(Triple(tx("ui_no_qr"), "", ""))
                    }
                    options.forEachIndexed { i, (label, brand, link) ->
                        val shape = RoundedCornerShape(
                            topStart = if (i == 0) 20.dp else 6.dp, topEnd = if (i == 0) 20.dp else 6.dp,
                            bottomStart = if (i == options.lastIndex) 20.dp else 6.dp, bottomEnd = if (i == options.lastIndex) 20.dp else 6.dp,
                        )
                        Row(
                            Modifier.fillMaxWidth().padding(bottom = 3.dp).m3Clickable(onClick = { askQr = false; share = link }).clip(shape).background(s.surfaceContainerHigh).padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            when {
                                brand == "laststats" -> com.sanobld.laststats.ui.components.AppMark(22.dp)
                                brand.isNotEmpty() -> com.sanobld.laststats.ui.components.BrandIcon(brand, Icons.Rounded.Share, size = 22.dp, color = s.primary)
                                else -> Icon(Icons.Rounded.Close, null, tint = s.onSurfaceVariant, modifier = Modifier.size(22.dp))
                            }
                            Spacer(Modifier.size(14.dp))
                            Text(label, fontWeight = FontWeight.SemiBold, color = s.onSurface)
                        }
                    }
                }
            },
            confirmButton = { com.sanobld.laststats.ui.components.M3DialogButtons(L.commonCancel, { askQr = false }, null, {}) },
        )
    }
    share?.let { qr -> ProfileShare(username, displayName, image, scrobbles, source, qr) { share = null } }
}

/** Share picture of a profile (yours or a friend's): the photo, the name, the scrobbles, and the QR code if asked. */
@Composable
private fun ProfileShare(username: String, displayName: String, image: String, scrobbles: Long, source: String, qr: String, onDone: () -> Unit) {
    com.sanobld.laststats.ui.components.ShareCaptureDialog("laststats_${username.take(24)}.png", onDone) {
        val s = MaterialTheme.colorScheme
        com.sanobld.laststats.ui.components.ShareCardFrame(
            title = tx("yr_share_profile"), kicker = displayName, footer = "", cover = image,
            sources = tx("ui_source", mapOf("source" to source)),
            fillContent = true,
        ) {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                // The photo with the name on a dark fade, like the profile card of the year recap: it takes the room left
                Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(30.dp)).background(s.primaryContainer)) {
                    FillImage(image, 1000, Modifier.fillMaxSize()) { GradientFallback(Modifier.fillMaxSize()) }
                    Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color(0xB3000000))))
                    Column(Modifier.align(Alignment.BottomStart).padding(16.dp)) {
                        Text(displayName, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis, lineHeight = 28.sp)
                        Text("@$username", color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    com.sanobld.laststats.ui.components.ShareStat("scrobbles", fmtCompact(scrobbles), Modifier.weight(1f).height(96.dp))
                    if (qr.isNotEmpty()) {
                        // Discreet, in the card colours (like on the back of the profile card), still easy to scan
                        Box(
                            Modifier.size(96.dp).clip(RoundedCornerShape(18.dp)).background(s.primaryContainer.copy(alpha = 0.55f)).padding(12.dp),
                            contentAlignment = Alignment.Center,
                        ) { QrCode(qr, s.onPrimaryContainer, Modifier.fillMaxSize()) }
                    }
                }
            }
        }
    }
}
