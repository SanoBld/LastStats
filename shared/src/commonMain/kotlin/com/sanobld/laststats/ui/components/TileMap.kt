package com.sanobld.laststats.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.data.remote.MapTile
import com.sanobld.laststats.data.remote.MapTiles
import com.sanobld.laststats.ui.theme.m3Clickable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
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

/** Side of the picture a tile is painted into, and how many of them are kept. */
// A quarter of the memory on modest phones (4 MB instead of 16 for each of the tiles kept)
private val PICTURE = if (com.sanobld.laststats.core.PlatformCaps.lowEnd) 512 else 1024
private const val PICTURES = 16

/** Where the map looks. Only read while drawing, so that moving it does not rebuild the screen. */
@Stable
class MapCamera(lat: Double, lon: Double, zoom: Float) {
    internal var x by mutableDoubleStateOf(worldX(lon))
    internal var y by mutableDoubleStateOf(worldY(lat))
    var zoom by mutableFloatStateOf(zoom)
        internal set

    /** Turns true once the person moved the map themselves. */
    var moved by mutableStateOf(false)
        internal set

    /** Size of the map on screen in pixels, and pixels per dp. */
    internal var size by mutableStateOf(IntSize.Zero)
    internal var density = 1f

    val latitude: Double get() = latOf(y)
    val longitude: Double get() = x * 360.0 - 180.0

    /** Distance from the middle of the map to its nearest side. */
    fun radiusKm(): Int {
        if (size == IntSize.Zero) return 50
        val world = 512.0 * density * 2.0.pow(zoom.toDouble())
        val around = 40_075.0 * cos(latitude * PI / 180.0)
        return (min(size.width, size.height) / 2.0 / world * around).roundToInt().coerceAtLeast(2)
    }

    fun goTo(lat: Double, lon: Double, zoom: Float = this.zoom) {
        x = worldX(lon)
        y = worldY(lat)
        this.zoom = zoom.coerceIn(MIN_ZOOM, TOP_ZOOM)
        moved = false
    }

    /** Shows all of [points] (latitude, longitude). */
    fun fit(points: List<Pair<Double, Double>>) {
        if (points.isEmpty()) return
        val xs = points.map { worldX(it.second) }
        val ys = points.map { worldY(it.first) }
        val w = max(size.width, 1) * 0.75 / (512.0 * density)
        val h = max(size.height, 1) * 0.6 / (512.0 * density)
        val spanX = xs.max() - xs.min()
        val spanY = ys.max() - ys.min()
        val best = log2(min(w / max(spanX, 1e-9), h / max(spanY, 1e-9)))
        x = (xs.max() + xs.min()) / 2
        y = (ys.max() + ys.min()) / 2
        zoom = best.toFloat().coerceIn(MIN_ZOOM, 12f)
        moved = false
    }
}

private class MapColors(
    val land: Color, val water: Color, val green: Color, val building: Color,
    val street: Color, val mainRoad: Color, val motorway: Color,
)

/** Paints a tile once; moving the map then only moves pictures. Line widths are in dp of a 512 dp tile. */
private fun paint(tile: MapTile, z: Int, c: MapColors): ImageBitmap {
    val picture = ImageBitmap(PICTURE, PICTURE)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(picture), Size(PICTURE.toFloat(), PICTURE.toFloat())) {
        drawRect(c.land)
        val k = PICTURE / MapTile.EXTENT
        fun line(dp: Float) = Stroke(dp * MapTile.EXTENT / 512f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val wide = max(1f, z - 11f)
        scale(k, k, Offset.Zero) {
            drawPath(tile.green, c.green)
            drawPath(tile.water, c.water)
            drawPath(tile.rivers, c.water, style = line(1.5f))
            if (z >= 14) drawPath(tile.buildings, c.building)
            if (z >= 13) drawPath(tile.paths, c.street, style = line(0.8f))
            if (z >= 12) drawPath(tile.streets, c.street, style = line(1.2f * wide))
            if (z >= 9) drawPath(tile.rails, c.street, style = line(1f))
            // Seen from far, only the motorways, thinner, or the roads would hide the land
            if (z >= 7) drawPath(tile.mainRoads, c.mainRoad, style = line(1.4f * wide))
            drawPath(tile.motorways, c.motorway, style = line(if (z >= 7) 1.8f * wide else 0.9f))
        }
    }
    return picture
}

private class Cluster(var at: Offset, val pins: MutableList<MapPin>)

/**
 * A map drawn in the app's own colours (so it follows the light and dark themes), with markers that are
 * gathered when they are too close. Drag to move, pinch or wheel to zoom.
 * [inScroll]: the map sits in a page that scrolls, so one finger scrolls the page and two move the map.
 */
@Composable
fun TileMap(
    camera: MapCamera,
    pins: List<MapPin>,
    modifier: Modifier = Modifier,
    selected: String? = null,
    onPin: (String) -> Unit = {},
    onHome: (() -> Unit)? = null,
    inScroll: Boolean = false,
) {
    val s = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val tileDp = 512f * density.density
    camera.density = density.density

    // Colours of the map, all taken from the theme
    val land = s.surfaceContainerLow
    val colors = remember(s) {
        MapColors(
            land = land,
            water = lerp(s.primaryContainer, s.primary, 0.15f),
            green = lerp(land, s.tertiaryContainer, 0.6f),
            building = s.surfaceContainerHighest,
            street = lerp(s.outlineVariant, land, 0.2f),
            mainRoad = lerp(s.outlineVariant, s.outline, 0.45f),
            motorway = lerp(s.secondary, s.secondaryContainer, 0.35f),
        )
    }
    val labelStyle = MaterialTheme.typography.labelMedium.copy(color = s.onSurfaceVariant, fontWeight = FontWeight.Bold)
    val countStyle = MaterialTheme.typography.labelMedium.copy(color = s.onPrimary, fontWeight = FontWeight.Bold)

    val pictures = remember(colors) { LinkedHashMap<String, ImageBitmap>() }
    val names = remember(labelStyle) { HashMap<String, TextLayoutResult>() }
    var arrived by remember { mutableIntStateOf(0) }

    val currentPins by rememberUpdatedState(pins)
    val currentOnPin by rememberUpdatedState(onPin)

    fun worldPx(): Double = tileDp * 2.0.pow(camera.zoom.toDouble())
    fun screen(lat: Double, lon: Double): Offset {
        val world = worldPx()
        return Offset(
            ((worldX(lon) - camera.x) * world + camera.size.width / 2.0).toFloat(),
            ((worldY(lat) - camera.y) * world + camera.size.height / 2.0).toFloat(),
        )
    }

    fun move(pan: Offset) {
        val world = worldPx()
        camera.x = (camera.x - pan.x / world).mod(1.0)
        camera.y = (camera.y - pan.y / world).coerceIn(0.0, 1.0)
    }

    /** Zooms keeping the point under the fingers or the mouse where it is. */
    fun zoomBy(delta: Float, around: Offset) {
        val from = Offset(camera.size.width / 2f, camera.size.height / 2f)
        val to = (camera.zoom + delta).coerceIn(MIN_ZOOM, TOP_ZOOM)
        val factor = 2f.pow(to - camera.zoom)
        camera.zoom = to
        move((around - from) * (1f - factor))
    }

    fun clusters(): List<Cluster> {
        val reach = 30f * density.density
        val out = ArrayList<Cluster>()
        for (pin in currentPins) {
            val at = screen(pin.lat, pin.lon)
            val near = out.firstOrNull { (it.at - at).getDistanceSquared() < reach * reach }
            if (near != null) near.pins.add(pin) else out.add(Cluster(at, mutableListOf(pin)))
        }
        return out
    }

    /** Level of the tiles, their side on screen and the columns and rows in sight. */
    fun sight(): Triple<Int, IntRange, IntRange> {
        val tz = floor(camera.zoom).toInt().coerceIn(0, MapTiles.MAX_ZOOM)
        val n = 1 shl tz
        val side = tileDp * 2.0.pow((camera.zoom - tz).toDouble())
        val left = camera.x * n * side - camera.size.width / 2.0
        val top = camera.y * n * side - camera.size.height / 2.0
        return Triple(
            tz,
            floor(left / side).toInt()..floor((left + camera.size.width) / side).toInt(),
            floor(top / side).toInt().coerceAtLeast(0)..floor((top + camera.size.height) / side).toInt().coerceAtMost(n - 1),
        )
    }

    // Loads and paints what comes into sight; a new move drops what is no longer wanted
    LaunchedEffect(camera, colors) {
        snapshotFlow { if (camera.size == IntSize.Zero) null else sight() }.distinctUntilChanged().collectLatest { seen ->
            if (seen == null) return@collectLatest
            val (tz, columns, rows) = seen
            coroutineScope {
                for (column in columns) for (y in rows) {
                    val x = column.mod(1 shl tz)
                    val key = "$tz/$x/$y"
                    if (key in pictures) continue
                    launch {
                        val tile = MapTiles.load(tz, x, y) ?: return@launch
                        val picture = withContext(Dispatchers.Default) { paint(tile, tz, colors) }
                        pictures[key] = picture
                        while (pictures.size > PICTURES) pictures.remove(pictures.keys.first())
                        arrived++
                    }
                }
            }
        }
    }

    Box(modifier.clip(RoundedCornerShape(28.dp)).background(land).clipToBounds()) {
        Canvas(
            Modifier.fillMaxSize()
                .onSizeChanged { camera.size = it }
                .pointerInput(camera, inScroll) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var travelled = Offset.Zero
                        var dragging = false
                        while (true) {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.count { it.pressed }
                            if (pressed == 0) break
                            // A single finger on a map inside a page scrolls the page
                            if (inScroll && pressed < 2 && down.type == PointerType.Touch) continue
                            val pan = event.calculatePan()
                            val factor = event.calculateZoom()
                            travelled += pan
                            if (!dragging && (pressed > 1 || travelled.getDistance() > viewConfiguration.touchSlop)) {
                                dragging = true
                                move(travelled - pan)
                            }
                            if (!dragging) continue
                            if (factor != 1f) zoomBy(log2(factor), event.calculateCentroid(useCurrent = true))
                            move(pan)
                            camera.moved = true
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    }
                }
                .pointerInput(camera) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.type == PointerEventType.Scroll) {
                                val change = event.changes.firstOrNull() ?: continue
                                zoomBy(-change.scrollDelta.y * 0.25f, change.position)
                                camera.moved = true
                                event.changes.forEach { it.consume() }
                            }
                        }
                    }
                }
                .pointerInput(camera) {
                    detectTapGestures { tap ->
                        val reach = 28.dp.toPx()
                        val hit = clusters().minByOrNull { (it.at - tap).getDistanceSquared() }
                            ?.takeIf { (it.at - tap).getDistance() <= reach } ?: return@detectTapGestures
                        val spread = hit.pins.any { it.lat != hit.pins.first().lat || it.lon != hit.pins.first().lon }
                        if (spread && camera.zoom < 15f) {
                            camera.fit(hit.pins.map { it.lat to it.lon })
                            camera.moved = true
                        } else {
                            currentOnPin(hit.pins.first().id)
                        }
                    }
                },
        ) {
            arrived // redraw when a tile arrives
            if (camera.size == IntSize.Zero) return@Canvas
            val (tz, columns, rows) = sight()
            val n = 1 shl tz
            val side = tileDp * 2.0.pow((camera.zoom - tz).toDouble())
            val left = camera.x * n * side - size.width / 2.0
            val top = camera.y * n * side - size.height / 2.0
            val labels = ArrayList<Pair<Offset, String>>()
            for (column in columns) for (y in rows) {
                val x = column.mod(n)
                val ox = (column * side - left).roundToInt()
                val oy = (y * side - top).roundToInt()
                val wide = ceil((column + 1) * side - left).toInt() - ox
                val high = ceil((y + 1) * side - top).toInt() - oy
                // Until the tile is there, a wider one already painted stands in
                var up = 0
                var picture = pictures["$tz/$x/$y"]
                while (picture == null && up < tz && up < 5) {
                    up++
                    picture = pictures["${tz - up}/${x shr up}/${y shr up}"]
                }
                if (picture == null) continue
                val part = PICTURE shr up
                drawImage(
                    picture,
                    srcOffset = IntOffset((x and ((1 shl up) - 1)) * part, (y and ((1 shl up) - 1)) * part),
                    srcSize = IntSize(part, part),
                    dstOffset = IntOffset(ox, oy),
                    dstSize = IntSize(wide, high),
                    filterQuality = FilterQuality.Low,
                )
                if (up == 0) MapTiles.cached(tz, x, y)?.let { tile ->
                    val k = (side / MapTile.EXTENT).toFloat()
                    for (l in tile.labels) {
                        val big = l.kind == "city" || l.kind == "country"
                        if (big || (l.kind == "town" && camera.zoom >= 8f) || camera.zoom >= 11f) {
                            labels.add(Offset(ox + l.x * k, oy + l.y * k) to l.name)
                        }
                    }
                }
            }
            // Names, the first ones keeping their place
            val used = ArrayList<Rect>()
            for ((at, name) in labels) {
                val text = names.getOrPut(name) { measurer.measure(name, labelStyle, maxLines = 1) }
                val corner = Offset(at.x - text.size.width / 2f, at.y - text.size.height / 2f)
                val box = Rect(corner, Size(text.size.width.toFloat(), text.size.height.toFloat())).inflate(6f)
                if (used.any { it.overlaps(box) }) continue
                used.add(box)
                drawText(text, topLeft = corner)
            }
            val found = clusters().sortedBy { c -> c.pins.any { it.id == selected } }
            for (cluster in found) {
                val big = cluster.pins.any { it.id == selected }
                val many = cluster.pins.size > 1
                val radius = (if (big || many) 13f else 9f).dp.toPx()
                drawCircle(s.surface, radius + 3.dp.toPx(), cluster.at)
                drawCircle(if (big) s.tertiary else s.primary, radius, cluster.at)
                if (many) {
                    val count = names.getOrPut("#${cluster.pins.size}/$big") {
                        measurer.measure("${cluster.pins.size}", if (big) countStyle.copy(color = s.onTertiary) else countStyle)
                    }
                    drawText(count, topLeft = cluster.at - Offset(count.size.width / 2f, count.size.height / 2f))
                } else {
                    drawCircle(if (big) s.onTertiary else s.onPrimary, radius / 3f, cluster.at)
                }
            }
        }

        // Zoom and back to the start, one glued column
        Column(Modifier.align(Alignment.CenterEnd).padding(8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            val middle = { Offset(camera.size.width / 2f, camera.size.height / 2f) }
            val buttons = listOfNotNull(
                Icons.Rounded.Add to { zoomBy(1f, middle()); camera.moved = true },
                Icons.Rounded.Remove to { zoomBy(-1f, middle()); camera.moved = true },
                onHome?.let { Icons.Rounded.MyLocation to it },
            )
            buttons.forEachIndexed { i, (icon, action) ->
                val outer = 20.dp
                val inner = 6.dp
                val shape = RoundedCornerShape(
                    topStart = if (i == 0) outer else inner, topEnd = if (i == 0) outer else inner,
                    bottomStart = if (i == buttons.lastIndex) outer else inner, bottomEnd = if (i == buttons.lastIndex) outer else inner,
                )
                Box(
                    Modifier.size(44.dp).m3Clickable(onClick = action, shape = shape).background(s.secondaryContainer, shape),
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
