package com.sanobld.laststats.data.remote

import androidx.compose.ui.graphics.Path
import com.sanobld.laststats.core.asArray
import com.sanobld.laststats.core.asObject
import com.sanobld.laststats.core.parseJsonAsync
import com.sanobld.laststats.core.text
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A town or district name, in tile units (0 to [MapTile.EXTENT]). */
class MapLabel(val x: Float, val y: Float, val name: String, val kind: String)

/** One square of the map, ready to draw: its shapes are sorted by the colour they take. */
class MapTile {
    val water = Path()
    val rivers = Path()
    val green = Path()
    val buildings = Path()
    val paths = Path()
    val streets = Path()
    val mainRoads = Path()
    val motorways = Path()
    val rails = Path()
    val labels = ArrayList<MapLabel>()

    companion object {
        const val EXTENT = 4096f
    }
}

/**
 * Vector tiles of OpenStreetMap served by OpenFreeMap (free, no key), so that the app draws the map
 * itself in its own colours. Tile format: Mapbox Vector Tile (protocol buffers).
 */
object MapTiles {
    const val ATTRIBUTION = "© OpenStreetMap · OpenMapTiles · OpenFreeMap"
    const val MAX_ZOOM = 14
    private const val TIMEOUT_MS = 10_000L
    private const val KEPT = 80

    private var template = ""
    private val cache = LinkedHashMap<String, MapTile>()

    fun cached(z: Int, x: Int, y: Int): MapTile? = cache["$z/$x/$y"]

    /** Null on network trouble. */
    suspend fun load(z: Int, x: Int, y: Int): MapTile? {
        val key = "$z/$x/$y"
        cache[key]?.let { return it }
        return try {
            if (template.isEmpty()) {
                val res = ApiHttp.get("https://tiles.openfreemap.org/planet", timeoutMs = TIMEOUT_MS)
                if (res.status != 200) return null
                template = parseJsonAsync(res.text).asObject()?.get("tiles").asArray()?.firstOrNull().text()
            }
            val url = template.replace("{z}", "$z").replace("{x}", "$x").replace("{y}", "$y")
            if (!url.startsWith("https://")) return null
            val res = ApiHttp.get(url, timeoutMs = TIMEOUT_MS)
            if (res.status != 200) return null
            val tile = withContext(Dispatchers.Default) { decode(res.bytes) }
            cache[key] = tile
            while (cache.size > KEPT) cache.remove(cache.keys.first())
            tile
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    /** A reader over one protocol buffers message. */
    private class Proto(val b: ByteArray, var pos: Int = 0, val end: Int = b.size) {
        val more: Boolean get() = pos < end

        fun varint(): Long {
            var shift = 0
            var out = 0L
            while (pos < end) {
                val c = b[pos++].toInt()
                out = out or ((c and 0x7F).toLong() shl shift)
                if (c and 0x80 == 0) break
                shift += 7
            }
            return out
        }

        fun message(): Proto {
            val n = varint().toInt()
            val start = pos
            pos = (pos + n).coerceAtMost(end)
            return Proto(b, start, pos)
        }

        fun string(): String = message().let { b.decodeToString(it.pos, it.end) }

        fun skip(wire: Int) {
            when (wire) {
                0 -> varint()
                1 -> pos += 8
                2 -> message()
                5 -> pos += 4
                else -> pos = end
            }
        }

        fun packed(): IntArray {
            val m = message()
            var out = IntArray(16)
            var n = 0
            while (m.more) {
                if (n == out.size) out = out.copyOf(n * 2)
                out[n++] = m.varint().toInt()
            }
            return out.copyOf(n)
        }
    }

    private class Feature(val tags: IntArray, val type: Int, val geometry: IntArray)

    private val wanted = setOf("water", "waterway", "landcover", "park", "landuse", "transportation", "building", "place")

    internal fun decode(bytes: ByteArray): MapTile {
        val tile = MapTile()
        val root = Proto(bytes)
        while (root.more) {
            val head = root.varint().toInt()
            if (head shr 3 == 3 && head and 7 == 2) layer(root.message(), tile) else root.skip(head and 7)
        }
        return tile
    }

    private fun layer(m: Proto, tile: MapTile) {
        var name = ""
        var extent = MapTile.EXTENT
        val keys = ArrayList<String>()
        val values = ArrayList<String>()
        val features = ArrayList<Proto>()
        while (m.more) {
            val head = m.varint().toInt()
            when (head shr 3) {
                1 -> name = m.string()
                2 -> features.add(m.message())
                3 -> keys.add(m.string())
                4 -> {
                    val v = m.message()
                    var s = ""
                    while (v.more) {
                        val h = v.varint().toInt()
                        if (h shr 3 == 1) s = v.string() else v.skip(h and 7)
                    }
                    values.add(s)
                }
                5 -> extent = m.varint().toFloat()
                else -> m.skip(head and 7)
            }
        }
        if (name !in wanted || extent <= 0f) return
        val scale = MapTile.EXTENT / extent
        for (raw in features) {
            var tags = IntArray(0)
            var type = 0
            var geometry = IntArray(0)
            while (raw.more) {
                val head = raw.varint().toInt()
                when (head shr 3) {
                    2 -> tags = raw.packed()
                    3 -> type = raw.varint().toInt()
                    4 -> geometry = raw.packed()
                    else -> raw.skip(head and 7)
                }
            }
            val f = Feature(tags, type, geometry)
            fun tag(key: String): String {
                var i = 0
                while (i + 1 < f.tags.size) {
                    if (keys.getOrNull(f.tags[i]) == key) return values.getOrNull(f.tags[i + 1]).orEmpty()
                    i += 2
                }
                return ""
            }
            when (name) {
                "water" -> draw(f, tile.water, scale)
                "waterway" -> draw(f, tile.rivers, scale)
                "park" -> draw(f, tile.green, scale)
                "landcover" -> if (tag("class") in setOf("wood", "grass")) draw(f, tile.green, scale)
                "landuse" -> if (tag("class") in setOf("cemetery", "stadium", "pitch")) draw(f, tile.green, scale)
                "building" -> draw(f, tile.buildings, scale)
                "transportation" -> {
                    val target = when (tag("class")) {
                        "motorway", "trunk" -> tile.motorways
                        "primary", "secondary", "tertiary" -> tile.mainRoads
                        "minor", "service" -> tile.streets
                        "path", "track" -> tile.paths
                        "rail", "transit" -> tile.rails
                        else -> null
                    }
                    // Areas (squares, piers) would draw as odd outlines
                    if (target != null && f.type == 2) draw(f, target, scale)
                }
                "place" -> {
                    val label = tag("name:latin").ifEmpty { tag("name") }
                    if (label.isNotEmpty() && f.geometry.size >= 3) {
                        tile.labels.add(MapLabel(zigzag(f.geometry[1]) * scale, zigzag(f.geometry[2]) * scale, label, tag("class")))
                    }
                }
            }
        }
    }

    private fun zigzag(n: Int): Int = (n ushr 1) xor -(n and 1)

    private fun draw(f: Feature, path: Path, scale: Float) {
        if (f.type != 2 && f.type != 3) return
        val g = f.geometry
        var x = 0
        var y = 0
        var i = 0
        while (i < g.size) {
            val command = g[i] and 7
            var count = g[i] ushr 3
            i++
            if (command == 7) {
                path.close()
                continue
            }
            while (count-- > 0 && i + 1 < g.size) {
                x += zigzag(g[i])
                y += zigzag(g[i + 1])
                i += 2
                if (command == 1) path.moveTo(x * scale, y * scale) else path.lineTo(x * scale, y * scale)
            }
        }
    }
}
