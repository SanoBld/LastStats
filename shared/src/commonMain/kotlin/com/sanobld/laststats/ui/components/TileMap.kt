package com.sanobld.laststats.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.data.remote.MapTile
import com.sanobld.laststats.data.remote.MapTiles
import com.sanobld.laststats.ui.theme.m3Clickable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.tan

/** A marker of the map. */
data class MapPin(val id: String, val lat: Double, val lon: Double)

/** Web Mercator, the whole world from 0 to 1. */
private fun worldX(lon: Double): Double = (lon + 180.0) / 360.0
private fun worldY(lat: Double): Double {
    val r = lat.coerceIn(-85.0, 85.0) * PI / 180.0
    return (1.0 - ln(tan(PI / 4 + r / 2)) / PI) / 2.0
}

private fun latOf(y: Double): Double = (2 * atan(exp((1 - 2 * y) * PI)) - PI / 2) * 180.0 / PI

private const val MIN_ZOOM = 1f
private const val TOP_ZOOM = 17f

/**
 * A map drawn in the app's own colours (so it follows the light and dark themes), with markers.
 * Drag to move, pinch or wheel to zoom. It starts again from [lat] / [lon] / [zoom] when they change.
 */
@Composable
fun TileMap(
    lat: Double,
    lon: Double,
    zoom: Float,
    pins: List<MapPin>,
    modifier: Modifier = Modifier,
    selected: String? = null,
    onPin: (String) -> Unit = {},
) {
    val s = MaterialTheme.colorScheme
    val density = LocalDensity.current
    var cx by remember(lat, lon) { mutableStateOf(worldX(lon)) }
    var cy by remember(lat, lon) { mutableStateOf(worldY(lat)) }
    var z by remember(lat, lon, zoom) { mutableFloatStateOf(zoom) }
    var arrived by remember { mutableIntStateOf(0) }
    val measurer = rememberTextMeasurer()
    val tileDp = with(density) { 512.dp.toPx() }

    // Colours of the map, all taken from the theme
    val land = s.surfaceContainerLow
    val water = lerp(s.primaryContainer, s.primary, 0.15f)
    val green = lerp(land, s.tertiaryContainer, 0.6f)
    val building = s.surfaceContainerHighest
    val street = lerp(s.outlineVariant, land, 0.2f)
    val mainRoad = lerp(s.outlineVariant, s.outline, 0.45f)
    val motorway = lerp(s.secondary, s.secondaryContainer, 0.35f)
    val labelStyle = MaterialTheme.typography.labelMedium.copy(color = s.onSurfaceVariant, fontWeight = FontWeight.Bold)

    val currentPins by rememberUpdatedState(pins)
    val currentOnPin by rememberUpdatedState(onPin)

    BoxWithConstraints(modifier.clip(RoundedCornerShape(28.dp)).background(land).clipToBounds()) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        val tz = floor(z).toInt().coerceIn(0, MapTiles.MAX_ZOOM)
        val n = 1 shl tz
        // On screen size of one tile
        val side = tileDp * 2f.pow(z - tz)
        val left = cx * n * side - w / 2
        val top = cy * n * side - h / 2
        val columns = floor(left / side).toInt()..floor((left + w) / side).toInt()
        val rows = floor(top / side).toInt().coerceAtLeast(0)..floor((top + h) / side).toInt().coerceAtMost(n - 1)

        LaunchedEffect(tz, columns, rows) {
            coroutineScope {
                for (x in columns) for (y in rows) async {
                    if (MapTiles.load(tz, x.mod(n), y) != null) arrived++
                }
            }
        }

        fun screen(pin: MapPin): Offset {
            val world = tileDp * 2.0.pow(z.toDouble())
            return Offset(((worldX(pin.lon) - cx) * world + w / 2).toFloat(), ((worldY(pin.lat) - cy) * world + h / 2).toFloat())
        }

        fun move(dx: Float, dy: Float) {
            val world = tileDp * 2.0.pow(z.toDouble())
            cx = (cx - dx / world).mod(1.0)
            cy = (cy - dy / world).coerceIn(0.0, 1.0)
        }

        fun zoomBy(delta: Float) {
            z = (z + delta).coerceIn(MIN_ZOOM, TOP_ZOOM)
        }

        Canvas(
            Modifier.fillMaxSize()
                .pointerInput(lat, lon, zoom) {
                    detectTransformGestures { _, pan, factor, _ ->
                        if (factor != 1f) zoomBy(log2(factor))
                        move(pan.x, pan.y)
                    }
                }
                .pointerInput(lat, lon, zoom) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.type == PointerEventType.Scroll) {
                                val dy = event.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                                zoomBy(-dy * 0.25f)
                                event.changes.forEach { it.consume() }
                            }
                        }
                    }
                }
                .pointerInput(lat, lon, zoom) {
                    detectTapGestures { tap ->
                        val reach = 24.dp.toPx()
                        currentPins.minByOrNull { (screen(it) - tap).getDistanceSquared() }
                            ?.takeIf { (screen(it) - tap).getDistance() <= reach }
                            ?.let { currentOnPin(it.id) }
                    }
                },
        ) {
            arrived // redraw when a tile arrives
            val labels = ArrayList<Pair<Offset, String>>()
            for (x in columns) for (y in rows) {
                val ox = (x * side - left).toFloat()
                val oy = (y * side - top).toFloat()
                // Until the tile is there, a wider one already loaded stands in
                var up = 0
                var tile: MapTile? = MapTiles.cached(tz, x.mod(n), y)
                while (tile == null && up < tz && up < 6) {
                    up++
                    tile = MapTiles.cached(tz - up, x.mod(n) shr up, y shr up)
                }
                if (tile == null) continue
                val grow = (1 shl up).toFloat()
                val k = side.toFloat() * grow / MapTile.EXTENT
                val shiftX = ox - (x.mod(n) and ((1 shl up) - 1)) * side.toFloat()
                val shiftY = oy - (y and ((1 shl up) - 1)) * side.toFloat()
                fun line(dp: Float) = Stroke(dp.dp.toPx() / k, cap = StrokeCap.Round, join = StrokeJoin.Round)
                val wide = max(1f, (z - 11f))
                clipRect(ox, oy, ox + side.toFloat() + 1f, oy + side.toFloat() + 1f) {
                    withTransform({
                        translate(shiftX, shiftY)
                        scale(k, k, Offset.Zero)
                    }) {
                        drawPath(tile.green, green)
                        drawPath(tile.water, water)
                        drawPath(tile.rivers, water, style = line(1.5f))
                        if (z >= 14f) drawPath(tile.buildings, building)
                        if (z >= 13f) drawPath(tile.paths, street, style = line(0.8f))
                        if (z >= 12f) drawPath(tile.streets, street, style = line(1.2f * wide))
                        drawPath(tile.rails, street, style = line(1f))
                        drawPath(tile.mainRoads, mainRoad, style = line(1.4f * wide))
                        drawPath(tile.motorways, motorway, style = line(1.8f * wide))
                    }
                }
                if (up == 0) for (l in tile.labels) {
                    val big = l.kind == "city" || l.kind == "country"
                    if (big || (l.kind == "town" && z >= 8f) || z >= 11f) labels.add(Offset(ox + l.x * k, oy + l.y * k) to l.name)
                }
            }
            // Names, the first ones keeping their place
            val used = ArrayList<androidx.compose.ui.geometry.Rect>()
            for ((at, name) in labels) {
                val text = measurer.measure(name, labelStyle, maxLines = 1)
                val corner = Offset(at.x - text.size.width / 2f, at.y - text.size.height / 2f)
                val box = androidx.compose.ui.geometry.Rect(corner, Size(text.size.width.toFloat(), text.size.height.toFloat())).inflate(6f)
                if (used.any { it.overlaps(box) }) continue
                used.add(box)
                drawText(text, topLeft = corner)
            }
            for (pin in pins.sortedBy { it.id == selected }) {
                val at = screen(pin)
                val big = pin.id == selected
                val radius = (if (big) 13f else 9f).dp.toPx()
                drawCircle(s.surface, radius + 3.dp.toPx(), at)
                drawCircle(if (big) s.tertiary else s.primary, radius, at)
                drawCircle(if (big) s.onTertiary else s.onPrimary, radius / 3f, at)
            }
        }

        // Zoom and back to the start, one glued column
        Column(Modifier.align(Alignment.CenterEnd).padding(8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            val buttons = listOf(
                Icons.Rounded.Add to { zoomBy(1f) },
                Icons.Rounded.Remove to { zoomBy(-1f) },
                Icons.Rounded.MyLocation to {
                    cx = worldX(lon)
                    cy = worldY(lat)
                    z = zoom
                },
            )
            buttons.forEachIndexed { i, (icon, action) ->
                val outer = 20.dp
                val inner = 6.dp
                Box(
                    Modifier.size(40.dp)
                        .m3Clickable(
                            onClick = action,
                            shape = RoundedCornerShape(
                                topStart = if (i == 0) outer else inner, topEnd = if (i == 0) outer else inner,
                                bottomStart = if (i == buttons.lastIndex) outer else inner, bottomEnd = if (i == buttons.lastIndex) outer else inner,
                            ),
                        )
                        .background(
                            s.secondaryContainer,
                            RoundedCornerShape(
                                topStart = if (i == 0) outer else inner, topEnd = if (i == 0) outer else inner,
                                bottomStart = if (i == buttons.lastIndex) outer else inner, bottomEnd = if (i == buttons.lastIndex) outer else inner,
                            ),
                        ),
                    contentAlignment = Alignment.Center,
                ) { Icon(icon, null, tint = s.onSecondaryContainer, modifier = Modifier.size(20.dp)) }
            }
        }
        Text(
            MapTiles.ATTRIBUTION,
            Modifier.align(Alignment.BottomStart).padding(8.dp).background(s.surface.copy(alpha = 0.8f), RoundedCornerShape(8.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall, color = s.onSurfaceVariant,
        )
    }
}
