package com.sanobld.laststats.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val brandCache = HashMap<String, ImageVector?>()

/** Name of a logo from a path like "assets/icons/lastfm.svg" or from a plain name. */
private fun brandKey(asset: String): String =
    asset.substringAfterLast('/').substringBeforeLast('.').lowercase()

/** The logo as a vector, or null when the app has no logo with that name. */
internal fun brandVector(asset: String): ImageVector? {
    val key = brandKey(asset)
    if (brandCache.containsKey(key)) return brandCache[key]
    val svg = BrandPaths.all[key]
    val vector = if (svg == null) null else {
        val b = ImageVector.Builder(
            name = key,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = svg.width,
            viewportHeight = svg.height,
        )
        b.addGroup(translationX = -svg.minX, translationY = -svg.minY)
        for (layer in svg.layers) {
            val nodes = PathParser().parsePathString(layer.d).toNodes()
            if (layer.stroke == null) {
                b.addPath(
                    pathData = nodes,
                    pathFillType = if (layer.evenOdd) PathFillType.EvenOdd else PathFillType.NonZero,
                    fill = SolidColor(Color.Black),
                )
            } else {
                b.addPath(
                    pathData = nodes,
                    pathFillType = PathFillType.NonZero,
                    stroke = SolidColor(Color.Black),
                    strokeLineWidth = layer.stroke,
                    strokeLineJoin = StrokeJoin.Round,
                )
            }
        }
        b.clearGroup()
        b.build()
    }
    brandCache[key] = vector
    return vector
}

/**
 * Brand logo (lastfm, spotify, ytmusic, applemusic, deezer, musicbrainz, listenbrainz, github…).
 * [asset] can be the old file path or just the name. When the logo does not exist, [fallback] is drawn.
 */
@Composable
fun BrandIcon(
    asset: String,
    fallback: ImageVector,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    color: Color? = null,
) {
    val tint = color ?: MaterialTheme.colorScheme.onSurfaceVariant
    val vector = remember(asset) { brandVector(asset) } ?: fallback
    Icon(vector, contentDescription = null, tint = tint, modifier = modifier.size(size))
}
