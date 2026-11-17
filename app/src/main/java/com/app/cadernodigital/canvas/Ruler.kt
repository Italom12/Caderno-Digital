package com.app.cadernodigital.canvas

import com.app.cadernodigital.core.geometry.Geometry
import com.app.cadernodigital.core.geometry.Pt
import com.app.cadernodigital.core.model.PageSize
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.tan

/** Which on-ruler control a tap landed on. */
enum class RulerButton { LOCK_POS, LOCK_ANGLE, KIND }

/**
 * Which drafting tool the on-screen guide is: the infinite straightedge, a 45° or 30/60° set square
 * (esquadro) or a half-circle protractor (transferidor). The KIND button cycles through them.
 */
enum class RulerKind {
    STRAIGHT, SQUARE_45, SQUARE_60, PROTRACTOR;

    val finite: Boolean get() = this != STRAIGHT

    fun next(): RulerKind = entries[(ordinal + 1) % entries.size]
}

/** One edge of a finite drafting tool that the pen can ride: a straight side or the protractor's arc. */
sealed class RulerEdge {
    /** A straight side from [a] to [b]; [outward] is the unit normal pointing out of the body. */
    data class Line(val a: Pt, val b: Pt, val outward: Pt, val graduated: Boolean) : RulerEdge()

    /** The protractor's arc about [center] with [radius], over the half-plane on the [up] side. */
    data class Arc(val center: Pt, val radius: Double, val up: Pt) : RulerEdge()
}

/**
 * The on-screen straightedge: an **infinite band** fixed in screen space. It spans
 * the whole viewport along its length (so it has no ends), has a finite [thicknessPx],
 * and does not scroll or scale with the page; its graduations are scaled by the live
 * zoom at draw time so they always measure true content distance.
 *
 * All geometry is in **viewport pixels / radians**. Because the band is infinite,
 * hit-testing and snapping depend only on the perpendicular offset from the centre
 * line (the "across"), never on a length. Pure Kotlin (no Android, no rendering) so
 * the geometry is unit-tested on the JVM, like [ResizeMath].
 */
class Ruler {
    var visible = false
    var center = Pt(0.0, 0.0)   // a point on the centre line; the graduation origin
    var angleRad = 0.0          // 0 = horizontal, +x along the length
    var thicknessPx = 0.0
    var lockPosition = false
    var lockAngle = false
    var initialized = false     // false until first placed in a viewport
    var kind = RulerKind.STRAIGHT
    var sizePx = 0.0            // leg length (set squares) or radius (protractor), viewport px

    /** Unit vector along the length. */
    fun direction(): Pt = Pt(cos(angleRad), sin(angleRad))

    /** Unit vector across the thickness (the [direction] normal). */
    fun normal(): Pt = direction().perp()

    /** Signed perpendicular offset of [v] from the centre line (+ on the [normal] side). */
    fun signedAcross(v: Pt): Double = Geometry.dot(v - center, normal())

    /** Signed distance of [v] along the band from [center] (the graduation coordinate). */
    fun along(v: Pt): Double = Geometry.dot(v - center, direction())

    /** True if [v] lies on the band body. The band is infinitely long, so only the across matters. */
    fun bodyContains(v: Pt): Boolean = abs(signedAcross(v)) <= thicknessPx / 2.0

    /**
     * Clamp [v] onto one long edge ([topSide] = the +normal edge), keeping its position
     * along the band — i.e. project perpendicularly onto that edge's infinite line.
     */
    fun projectToEdge(v: Pt, topSide: Boolean): Pt {
        val target = if (topSide) thicknessPx / 2.0 else -thicknessPx / 2.0
        return v - normal() * (signedAcross(v) - target)
    }

    /** The body quad covering the along-range [sMin]..[sMax] (distance from [center] along [direction]). */
    fun bodyQuad(sMin: Double, sMax: Double): List<Pt> {
        val d = direction()
        val n = normal() * (thicknessPx / 2.0)
        val a = center + d * sMin
        val b = center + d * sMax
        return listOf(a + n, b + n, b - n, a - n)
    }

    /** Visual radius of a control button (sized to sit within the body thickness). */
    fun buttonRadiusPx(): Double = thicknessPx * 0.17

    /** Centres of the control buttons, in order, straddling [buttonAnchor] along the length. */
    fun buttonCenters(): List<Pair<RulerButton, Pt>> {
        val step = buttonRadiusPx() * 2.6
        val order = listOf(RulerButton.LOCK_POS, RulerButton.LOCK_ANGLE, RulerButton.KIND)
        val mid = (order.size - 1) / 2.0
        val d = direction()
        val anchor = buttonAnchor()
        return order.mapIndexed { i, b -> b to (anchor + d * ((i - mid) * step)) }
    }

    /** Where the button row sits: the centre line of the band, or inside a finite body near its base. */
    fun buttonAnchor(): Pt {
        val inset = buttonRadiusPx() * 1.8
        return when (kind) {
            RulerKind.STRAIGHT -> center
            RulerKind.PROTRACTOR -> local(0.0, -sizePx * 0.30)
            RulerKind.SQUARE_45, RulerKind.SQUARE_60 -> {
                val s = sizePx
                val h = squareHeight()
                // The row runs just above the base leg, centred on the body's width at that height.
                val right = 2.0 * s / 3.0 - s * inset / h
                local((-s / 3.0 + right) / 2.0, h / 3.0 - inset)
            }
        }
    }

    /** A point in the tool's own frame: [lx] along the length, [ly] across (+ = the [normal] side, down at 0°). */
    fun local(lx: Double, ly: Double): Pt = center + direction() * lx + normal() * ly

    /** Height of a set square (its short leg): the base itself for 45°, base·tan 30° for 30/60°. */
    fun squareHeight(): Double = if (kind == RulerKind.SQUARE_60) sizePx * tan(Math.PI / 6.0) else sizePx

    /**
     * The outline of a finite tool in viewport px: the set square's three corners (right angle first,
     * then the base's far end, then the apex), or the protractor's half disc sampled along its arc.
     */
    fun outline(): List<Pt> = when (kind) {
        RulerKind.STRAIGHT -> emptyList()
        RulerKind.SQUARE_45, RulerKind.SQUARE_60 -> {
            val s = sizePx
            val h = squareHeight()
            listOf(local(-s / 3.0, h / 3.0), local(2.0 * s / 3.0, h / 3.0), local(-s / 3.0, -2.0 * h / 3.0))
        }
        RulerKind.PROTRACTOR -> (0..ARC_SEGMENTS).map { i ->
            val t = Math.PI * i / ARC_SEGMENTS
            local(sizePx * cos(t), -sizePx * sin(t))
        }
    }

    /** The edges a pen can ride on a finite tool (none for the straightedge, whose two edges are infinite). */
    fun edges(): List<RulerEdge> = when (kind) {
        RulerKind.STRAIGHT -> emptyList()
        RulerKind.SQUARE_45, RulerKind.SQUARE_60 -> {
            val o = outline()
            val c = (o[0] + o[1] + o[2]) / 3.0
            (0 until 3).map { i ->
                val a = o[i]
                val b = o[(i + 1) % 3]
                var out = (b - a).normalized().perp()
                if (Geometry.dot(out, a - c) < 0.0) out = out * -1.0
                // The two legs carry graduations; the hypotenuse (edge 1) is plain.
                RulerEdge.Line(a, b, out, graduated = i != 1)
            }
        }
        RulerKind.PROTRACTOR -> listOf(
            RulerEdge.Arc(center, sizePx, normal() * -1.0),
            RulerEdge.Line(local(-sizePx, 0.0), local(sizePx, 0.0), normal(), graduated = true),
        )
    }

    /** True if [v] lies inside a finite tool's body (never for the straightedge; see [bodyContains]). */
    fun finiteContains(v: Pt): Boolean = when (kind) {
        RulerKind.STRAIGHT -> false
        RulerKind.SQUARE_45, RulerKind.SQUARE_60 -> Geometry.pointInPolygon(outline(), v)
        RulerKind.PROTRACTOR -> signedAcross(v) <= 0.0 && v.distanceTo(center) <= sizePx
    }

    /** Signed distance of [v] from edge [e]'s line or circle: + outside the body, − inside. */
    fun outwardOffset(e: RulerEdge, v: Pt): Double = when (e) {
        is RulerEdge.Line -> Geometry.dot(v - e.a, e.outward)
        is RulerEdge.Arc -> v.distanceTo(e.center) - e.radius
    }

    /**
     * How far [v] lies past the ends of edge [e], measured along it (0 while beside the edge): a pen
     * sliding off the end of a side, or round under the protractor's base, leaves that edge.
     */
    fun beyondEnds(e: RulerEdge, v: Pt): Double = when (e) {
        is RulerEdge.Line -> {
            val len = e.a.distanceTo(e.b)
            val t = Geometry.dot(v - e.a, (e.b - e.a).normalized())
            when {
                t < 0.0 -> -t
                t > len -> t - len
                else -> 0.0
            }
        }
        is RulerEdge.Arc -> (-Geometry.dot(v - e.center, e.up)).coerceAtLeast(0.0)
    }

    /** Distance from [v] to edge [e] proper (its segment or its arc). */
    fun distanceTo(e: RulerEdge, v: Pt): Double = hypot(outwardOffset(e, v), beyondEnds(e, v))

    /** The edge nearest [v], or null for the straightedge. */
    fun nearestEdge(v: Pt): RulerEdge? = edges().minByOrNull { distanceTo(it, v) }

    /** Clamp [v] onto edge [e]: perpendicularly onto a side's line, radially onto the arc. */
    fun projectOnEdge(e: RulerEdge, v: Pt): Pt = when (e) {
        is RulerEdge.Line -> v - e.outward * Geometry.dot(v - e.a, e.outward)
        is RulerEdge.Arc -> {
            val r = v - e.center
            if (r.length() < 1e-9) e.center + e.up * e.radius else e.center + r.normalized() * e.radius
        }
    }

    /** Angle in degrees (0–180) of [v] about the protractor's centre, counted from its base's +length end. */
    fun protractorAngleDeg(v: Pt): Double {
        val r = v - center
        val along = Geometry.dot(r, direction())
        val a = Math.toDegrees(atan2(-Geometry.dot(r, normal()) + 0.0, along))
        // Abaixo da base, o ângulo encosta na ponta da base do mesmo lado.
        return if (a < 0.0) (if (along < 0.0) 180.0 else 0.0) else a
    }

    /** How far a finite tool reaches from [center] along its length, to keep the rotation handles clear of it. */
    fun reachPx(): Double = when (kind) {
        RulerKind.STRAIGHT -> 0.0
        RulerKind.PROTRACTOR -> sizePx
        RulerKind.SQUARE_45, RulerKind.SQUARE_60 -> sizePx * 2.0 / 3.0
    }

    /** The control button within [tolerancePx] of [v], or null. */
    fun hitButton(v: Pt, tolerancePx: Double): RulerButton? =
        buttonCenters().firstOrNull { it.second.distanceTo(v) <= tolerancePx }?.first

    /** Visual radius of a rotation handle. */
    fun handleRadiusPx(): Double = thicknessPx * 0.20

    /** The two rotation handles, [distPx] along the band each side of [center] (+direction first). */
    fun handleCenters(distPx: Double): List<Pt> {
        val d = direction() * distPx
        return listOf(center + d, center - d)
    }

    /** Index (0 = +direction, 1 = −direction) of the handle within [tolerancePx] of [v], or null. */
    fun hitHandle(v: Pt, distPx: Double, tolerancePx: Double): Int? {
        val hs = handleCenters(distPx)
        for (i in hs.indices) if (hs[i].distanceTo(v) <= tolerancePx) return i
        return null
    }

    /** Place a sensible default ruler the first time it is shown. */
    fun placeDefault(viewportW: Double, viewportH: Double, density: Double) {
        center = Pt(viewportW / 2.0, viewportH * 0.45)
        thicknessPx = 112.0 * density
        angleRad = 0.0
        sizePx = 260.0 * density
        initialized = true
    }

    companion object {
        /** Magnetic pull of the horizontal/vertical orientations, in degrees. */
        const val AXIS_SNAP_DEG = 4.0

        /** Segments sampling the protractor's half disc. */
        const val ARC_SEGMENTS = 90

        /**
         * Snap [raw] (radians, any winding) to the nearest horizontal/vertical orientation
         * (0/90/180/270) when within [AXIS_SNAP_DEG]; otherwise return it unchanged.
         */
        fun snapToAxes(raw: Double): Double {
            val quarter = Math.PI / 2.0
            val nearest = Math.round(raw / quarter) * quarter
            return if (abs(raw - nearest) <= Math.toRadians(AXIS_SNAP_DEG)) nearest else raw
        }
    }
}

/** Pure unit conversions for the ruler's graduations and length readout. */
object RulerMath {
    /** Content-space pixels per centimetre at [dpi]. */
    fun contentPxPerCm(dpi: Int): Double = PageSize.mmToPx(10.0, dpi)

    /** Content-space pixel length to centimetres at [dpi]. */
    fun contentPxToCm(px: Double, dpi: Int): Double = PageSize.pxToMm(px, dpi) / 10.0

    /**
     * Centimetres spanned by a screen-fixed [viewportPx] length at [zoom]: the ruler
     * stays a constant size on screen, so the same screen span covers fewer page
     * centimetres the further you zoom in.
     */
    fun viewportLenToCm(viewportPx: Double, zoom: Double, dpi: Int): Double =
        contentPxToCm(viewportPx / zoom, dpi)
}
