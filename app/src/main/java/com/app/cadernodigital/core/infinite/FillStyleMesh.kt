package com.app.cadernodigital.core.infinite

import com.app.cadernodigital.core.geometry.Pt
import com.app.cadernodigital.core.geometry.Rect
import com.app.cadernodigital.core.model.Rgba
import com.app.cadernodigital.core.pal.FillRule
import com.app.cadernodigital.core.shapes.FillPainter
import com.app.cadernodigital.core.shapes.FillStyle
import com.app.cadernodigital.core.vector.Triangulator
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Degradê e padrões de preenchimento na tela infinita, em triângulos para o GL, com o mesmo desenho
 * do [FillPainter] das notas de páginas. O degradê usa cor por vértice: o linear é exato (a cor varia
 * linearmente com y, e o GL interpola linearmente); o radial subdivide os triângulos até a rampa ficar
 * lisa. Os padrões são traços (ou pontos) recortados no contorno de fora, como no pintor de páginas.
 * Kotlin puro, testado na JVM.
 */
object FillStyleMesh {

    /** Em quantos pedaços o raio do degradê radial é resolvido (lado máximo de um triângulo). */
    const val RADIAL_STEPS = 24.0

    /** Teto de traços de um padrão: numa forma enorme, os traços se espaçam mais. */
    const val MAX_PATTERN_LINES = 3000

    /** As partes do preenchimento [style] de [rings] em [color]; null para liso ou quando não dá (fica o liso). */
    fun parts(rings: List<List<Pt>>, style: FillStyle, color: Rgba, tolerance: Double): List<MeshPart>? {
        if (style == FillStyle.SOLID || rings.isEmpty()) return null
        val outer = rings.maxByOrNull { abs(FillPainter.area(it)) } ?: return null
        val box = Rect.bounding(outer)
        if (box.w <= 0.0 || box.h <= 0.0) return null
        return when (style) {
            FillStyle.GRADIENT, FillStyle.RADIAL -> gradient(rings, box, style, color)?.let { listOf(it) }
            else -> pattern(outer, box, style, color, tolerance)?.let { listOf(it) } ?: emptyList()
        }
    }

    private fun gradient(rings: List<List<Pt>>, box: Rect, style: FillStyle, color: Rgba): MeshPart? {
        val mesh = Triangulator.triangulate(rings, FillRule.NONZERO) ?: return null
        if (mesh.points.isEmpty() || mesh.indices.isEmpty()) return null
        val solid = color.withAlpha(255)
        val light = FillPainter.tint(solid)
        val alpha = color.a
        var points: List<Pt> = mesh.points
        var indices: IntArray = mesh.indices
        val center = box.center
        val radius = hypot(box.w, box.h) / 2.0
        if (style == FillStyle.RADIAL) {
            val sub = subdivide(points, indices, radius / RADIAL_STEPS)
            points = sub.first
            indices = sub.second
        }
        val b = MeshBuilder(points.size, indices.size)
        for (p in points) b.vertex(p.x, p.y)
        var i = 0
        while (i < indices.size) {
            b.triangle(indices[i], indices[i + 1], indices[i + 2])
            i += 3
        }
        val built = b.build()
        val colors = IntArray(points.size) { k ->
            val p = points[k]
            val t = if (style == FillStyle.GRADIENT) (p.y - box.y) / box.h else 1.0 - hypot(p.x - center.x, p.y - center.y) / radius
            argb(FillPainter.lerp(solid, light, t).withAlpha(alpha))
        }
        return MeshPart(MeshData(built.positions, built.offsets, built.indices, colors), color, InkPass.OPAQUE)
    }

    /** Divide cada triângulo em quatro até nenhum lado passar de [maxEdge]; os vértices novos ficam nos meios. */
    fun subdivide(points: List<Pt>, indices: IntArray, maxEdge: Double): Pair<List<Pt>, IntArray> {
        if (maxEdge <= 0.0) return points to indices
        val pts = ArrayList(points)
        val mids = HashMap<Long, Int>()
        fun mid(a: Int, b: Int): Int {
            val key = if (a < b) (a.toLong() shl 32) or b.toLong() else (b.toLong() shl 32) or a.toLong()
            return mids.getOrPut(key) {
                pts += Pt((pts[a].x + pts[b].x) / 2.0, (pts[a].y + pts[b].y) / 2.0)
                pts.size - 1
            }
        }
        var tris = indices.toMutableList()
        // Um teto de rodadas segura um triângulo degenerado (lado enorme e área nula).
        for (round in 0 until 12) {
            val next = ArrayList<Int>(tris.size * 2)
            var split = false
            var i = 0
            while (i < tris.size) {
                val a = tris[i]; val b = tris[i + 1]; val c = tris[i + 2]
                val long = max(dist(pts[a], pts[b]), max(dist(pts[b], pts[c]), dist(pts[c], pts[a])))
                if (long > maxEdge && next.size < 400_000) {
                    val ab = mid(a, b); val bc = mid(b, c); val ca = mid(c, a)
                    next += listOf(a, ab, ca, ab, b, bc, ca, bc, c, ab, bc, ca)
                    split = true
                } else {
                    next += listOf(a, b, c)
                }
                i += 3
            }
            tris = next
            if (!split) break
        }
        return pts to tris.toIntArray()
    }

    private fun pattern(outer: List<Pt>, box: Rect, style: FillStyle, color: Rgba, tolerance: Double): MeshPart? {
        val alpha = max(color.a, FillPainter.PATTERN_MIN_ALPHA)
        val ink = color.withAlpha(alpha)
        val span = box.w + box.h
        val gap = max(FillPainter.PATTERN_GAP, span / MAX_PATTERN_LINES)
        val b = MeshBuilder(256, 384)
        when (style) {
            FillStyle.HATCH, FillStyle.CROSS -> {
                val n = ceil(span / gap).toInt()
                val senses = if (style == FillStyle.CROSS) listOf(1.0, -1.0) else listOf(1.0)
                for (sense in senses) for (i in 0..n) {
                    val off = i * gap
                    val a = if (sense > 0) Pt(box.x + off - box.h, box.y) else Pt(box.x + off - box.h, box.bottom)
                    val c = if (sense > 0) Pt(box.x + off, box.bottom) else Pt(box.x + off, box.y)
                    for ((p, q) in clipSegment(a, c, outer)) b.polylineRibbon(listOf(p, q), 0.65, false, tolerance)
                }
            }
            FillStyle.GRID -> {
                var x = box.x + gap / 2.0
                while (x <= box.right) {
                    for ((p, q) in clipSegment(Pt(x, box.y), Pt(x, box.bottom), outer)) b.polylineRibbon(listOf(p, q), 0.5, false, tolerance)
                    x += gap
                }
                var y = box.y + gap / 2.0
                while (y <= box.bottom) {
                    for ((p, q) in clipSegment(Pt(box.x, y), Pt(box.right, y), outer)) b.polylineRibbon(listOf(p, q), 0.5, false, tolerance)
                    y += gap
                }
            }
            FillStyle.DOTS -> {
                var row = 0
                var y = box.y + gap / 2.0
                while (y <= box.bottom) {
                    var x = box.x + gap / 2.0 + if (row % 2 == 1) gap / 2.0 else 0.0
                    while (x <= box.right) {
                        if (inside(Pt(x, y), outer)) b.circle(x, y, 1.6, tolerance.coerceAtLeast(0.05))
                        x += gap
                    }
                    y += gap
                    row++
                }
            }
            else -> return null
        }
        if (b.isEmpty) return null
        // Os traços do xadrez se cruzam: translúcidos, vão cobertos de uma vez para o cruzamento não escurecer.
        val pass = if (ink.a < 255) InkPass.TRANSLUCENT else InkPass.OPAQUE
        return MeshPart(b.build(), ink, pass)
    }

    /** Os pedaços do segmento [a]–[b] que ficam dentro do anel [ring] (regra par-ímpar). */
    fun clipSegment(a: Pt, b: Pt, ring: List<Pt>): List<Pair<Pt, Pt>> {
        val ts = ArrayList<Double>()
        val dx = b.x - a.x
        val dy = b.y - a.y
        for (i in ring.indices) {
            val p = ring[i]
            val q = ring[(i + 1) % ring.size]
            val ex = q.x - p.x
            val ey = q.y - p.y
            val den = dx * ey - dy * ex
            if (abs(den) < 1e-12) continue
            val t = ((p.x - a.x) * ey - (p.y - a.y) * ex) / den
            val u = ((p.x - a.x) * dy - (p.y - a.y) * dx) / den
            if (u >= 0.0 && u < 1.0 && t > 0.0 && t < 1.0) ts += t
        }
        val out = ArrayList<Pair<Pt, Pt>>()
        val all = (listOf(0.0) + ts.sorted() + listOf(1.0))
        for (k in 0 until all.size - 1) {
            val t0 = all[k]
            val t1 = all[k + 1]
            if (t1 - t0 < 1e-9) continue
            val m = (t0 + t1) / 2.0
            if (inside(Pt(a.x + dx * m, a.y + dy * m), ring)) out += Pt(a.x + dx * t0, a.y + dy * t0) to Pt(a.x + dx * t1, a.y + dy * t1)
        }
        return out
    }

    /** Se [p] fica dentro de [ring] (par-ímpar). */
    fun inside(p: Pt, ring: List<Pt>): Boolean {
        var c = false
        var j = ring.size - 1
        for (i in ring.indices) {
            val a = ring[i]
            val b = ring[j]
            if ((a.y > p.y) != (b.y > p.y) && p.x < (b.x - a.x) * (p.y - a.y) / (b.y - a.y) + a.x) c = !c
            j = i
        }
        return c
    }

    private fun dist(a: Pt, b: Pt) = sqrt((a.x - b.x) * (a.x - b.x) + (a.y - b.y) * (a.y - b.y))

    private fun argb(c: Rgba): Int = (c.a shl 24) or (c.r shl 16) or (c.g shl 8) or c.b
}
