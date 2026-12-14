package com.sanobld.laststats.ui.theme

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.Cubic
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.TransformResult
import androidx.graphics.shapes.circle
import androidx.graphics.shapes.rectangle
import androidx.graphics.shapes.star
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * The Material 3 Expressive shapes, taken directly from Google's library
 * (androidx.compose.material3.MaterialShapes), so every shape in the app is a real
 * Material You shape. The names stay those used across the app.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
object MaterialShapes {
    private val g = androidx.compose.material3.MaterialShapes

    val Circle: RoundedPolygon get() = g.Circle
    val Square: RoundedPolygon get() = g.Square
    val Slanted: RoundedPolygon get() = g.Slanted
    val Arch: RoundedPolygon get() = g.Arch
    val Oval: RoundedPolygon get() = g.Oval
    val Pill: RoundedPolygon get() = g.Pill
    val Diamond: RoundedPolygon get() = g.Diamond
    val Pentagon: RoundedPolygon get() = g.Pentagon
    val Gem: RoundedPolygon get() = g.Gem
    val Sunny: RoundedPolygon get() = g.Sunny
    val VerySunny: RoundedPolygon get() = g.VerySunny
    val Cookie4: RoundedPolygon get() = g.Cookie4Sided
    val Cookie6: RoundedPolygon get() = g.Cookie6Sided
    val Cookie7: RoundedPolygon get() = g.Cookie7Sided
    val Cookie9: RoundedPolygon get() = g.Cookie9Sided
    val Cookie12: RoundedPolygon get() = g.Cookie12Sided
    val Clover4: RoundedPolygon get() = g.Clover4Leaf
    val Clover8: RoundedPolygon get() = g.Clover8Leaf
    val SoftBurst: RoundedPolygon get() = g.SoftBurst
    val Flower: RoundedPolygon get() = g.Flower
    val PuffyDiamond: RoundedPolygon get() = g.PuffyDiamond
    val Ghostish: RoundedPolygon get() = g.Ghostish

    /** The shapes the Material 3 loading indicator goes through, in order. */
    val LoaderSequence: List<RoundedPolygon> get() = listOf(SoftBurst, Cookie9, Pentagon, Pill, Sunny, Cookie4, Oval)

    /**
     * The official cookie closest to [lobes] (4, 6, 7, 9 or 12 sides). [innerRadius] near 1 gives
     * the circle; Material has no in-between cookies, so they are not invented any more.
     */
    fun cookie(lobes: Int, innerRadius: Float): RoundedPolygon {
        if (innerRadius >= 0.985f) return Circle
        return when {
            lobes <= 5 -> Cookie4
            lobes == 6 -> Cookie6
            lobes <= 8 -> Cookie7
            lobes <= 10 -> Cookie9
            else -> Cookie12
        }
    }
}

fun RoundedPolygon.rotated(degrees: Float): RoundedPolygon {
    val a = degrees * PI.toFloat() / 180f
    val c = cos(a)
    val s = sin(a)
    return transformed { x, y -> TransformResult(x * c - y * s, x * s + y * c) }
}

fun RoundedPolygon.scaled(sx: Float, sy: Float): RoundedPolygon = transformed { x, y -> TransformResult(x * sx, y * sy) }

// ── Drawing ──────────────────────────────────────────────────────────────────

/** Adds [cubics] (in the 0..1 square) to [path], scaled to [size] and turned by [rotation] degrees around the centre. */
fun appendCubics(path: Path, cubics: List<Cubic>, size: Size, rotation: Float = 0f, offset: Offset = Offset.Zero) {
    if (cubics.isEmpty()) return
    val w = size.width
    val h = size.height
    val a = rotation * PI.toFloat() / 180f
    val c = cos(a)
    val s = sin(a)
    fun px(x: Float, y: Float): Float = offset.x + ((x - 0.5f) * c - (y - 0.5f) * s + 0.5f) * w
    fun py(x: Float, y: Float): Float = offset.y + ((x - 0.5f) * s + (y - 0.5f) * c + 0.5f) * h
    val first = cubics[0]
    path.moveTo(px(first.anchor0X, first.anchor0Y), py(first.anchor0X, first.anchor0Y))
    for (cu in cubics) {
        path.cubicTo(
            px(cu.control0X, cu.control0Y), py(cu.control0X, cu.control0Y),
            px(cu.control1X, cu.control1Y), py(cu.control1X, cu.control1Y),
            px(cu.anchor1X, cu.anchor1Y), py(cu.anchor1X, cu.anchor1Y),
        )
    }
    path.close()
}

/** A polygon of [MaterialShapes] as a Compose shape, stretched to the box. */
class PolygonShape(private val polygon: RoundedPolygon, private val rotation: Float = 0f) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        if (NothingUi.active) return nothingOutline(size, layoutDirection, density)
        val path = Path()
        appendCubics(path, polygon.cubics, size, rotation)
        return Outline.Generic(path)
    }

    override fun equals(other: Any?): Boolean =
        other is PolygonShape && other.polygon === polygon && other.rotation == rotation

    override fun hashCode(): Int = polygon.hashCode() * 31 + rotation.hashCode()
}

/** The in-between shape of [morph] at [progress] (0 = start polygon, 1 = end polygon). */
class MorphShape(private val morph: Morph, private val progress: Float, private val rotation: Float = 0f) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        if (NothingUi.active) return nothingOutline(size, layoutDirection, density)
        val path = Path()
        appendCubics(path, morph.asCubics(progress), size, rotation)
        return Outline.Generic(path)
    }
}

fun RoundedPolygon.toShape(rotation: Float = 0f): Shape = PolygonShape(this, rotation)
