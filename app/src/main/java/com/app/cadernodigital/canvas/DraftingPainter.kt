package com.app.cadernodigital.canvas

import com.app.cadernodigital.core.geometry.Pt
import com.app.cadernodigital.core.geometry.Rect
import com.app.cadernodigital.core.pal.FontSpec
import com.app.cadernodigital.core.pal.Pen
import com.app.cadernodigital.core.pal.Renderer
import com.app.cadernodigital.ui.theme.Palette
import kotlin.math.cos
import kotlin.math.sin

/**
 * Pinta os instrumentos de desenho finitos — esquadros de 45° e 30/60° e o transferidor — em
 * coordenadas da tela, no mesmo estilo da régua: corpo fosco neutro, bordas finas, graduações em
 * cm/mm que acompanham o zoom (os esquadros) e em graus (o transferidor).
 */
internal object DraftingPainter {

    /** Corpo, bordas e graduações; os botões e alças ficam com quem chama (são os mesmos da régua). */
    fun paintBody(r: Renderer, ruler: Ruler, pal: Palette, density: Double, zoom: Double, dpi: Int) {
        val outline = ruler.outline()
        if (outline.size < 3) return
        r.fillPolygon(outline, pal.panel.scaleAlpha(if (pal.isDark) 0.6 else 0.5))
        val edgePen = Pen(pal.textDim, 1.2, cosmetic = true)
        r.strokePolyline(outline + outline.first(), edgePen)
        val cmPx = RulerMath.contentPxPerCm(dpi) * zoom
        for (e in ruler.edges()) {
            when (e) {
                is RulerEdge.Line -> if (e.graduated && cmPx > 0.0) lineTicks(r, ruler, e, cmPx, pal, density)
                is RulerEdge.Arc -> arcTicks(r, ruler, e, pal, density)
            }
        }
        if (ruler.kind == RulerKind.PROTRACTOR) {
            // A marca do centro, de onde se medem os ângulos.
            val c = ruler.center
            val s = 6.0 * density
            val n = ruler.normal()
            r.strokePolyline(listOf(c, c - n * (s * 2.0)), Pen(pal.text, 1.2, cosmetic = true))
            r.strokeEllipse(c, s * 0.5, s * 0.5, Pen(pal.text, 1.2, cosmetic = true))
        }
    }

    /** Graduações em cm/mm ao longo de um lado, a partir do primeiro vértice, viradas para dentro. */
    private fun lineTicks(r: Renderer, ruler: Ruler, e: RulerEdge.Line, cmPx: Double, pal: Palette, density: Double) {
        val len = e.a.distanceTo(e.b)
        if (len <= 0.0) return
        val d = (e.b - e.a) / len
        val inward = e.outward * -1.0
        val tickPen = Pen(pal.text, 1.0, cosmetic = true)
        val showMinor = cmPx >= 46.0
        val showLabels = cmPx >= 26.0
        val unitPx = if (showMinor) cmPx / 10.0 else cmPx
        val perLabel = if (showMinor) 10 else 1
        val base = 22.0 * density
        val font = FontSpec(5.0 * density)
        // O transferidor gradua a base a partir do centro, para os dois lados; os esquadros, do canto.
        val origin = if (ruler.kind == RulerKind.PROTRACTOR) len / 2.0 else 0.0
        var j = Math.ceil(-origin / unitPx).toInt()
        val jMax = Math.floor((len - origin) / unitPx).toInt()
        while (j <= jMax) {
            val at = e.a + d * (origin + j * unitPx)
            val tick = when {
                !showMinor || j % 10 == 0 -> base * 0.46
                j % 5 == 0 -> base * 0.30
                else -> base * 0.18
            }
            r.strokePolyline(listOf(at, at + inward * tick), tickPen)
            if (showLabels && j % perLabel == 0 && j != 0) {
                label(r, kotlin.math.abs(j / perLabel).toString(), at + inward * (tick + 7.0 * density), font, pal)
            }
            j++
        }
    }

    /** Graduações de grau em grau no arco do transferidor (5° e 10° maiores), com números a cada 10°. */
    private fun arcTicks(r: Renderer, ruler: Ruler, e: RulerEdge.Arc, pal: Palette, density: Double) {
        val tickPen = Pen(pal.text, 1.0, cosmetic = true)
        val font = FontSpec(4.6 * density)
        val dir = ruler.direction()
        for (deg in 0..180) {
            val t = Math.toRadians(deg.toDouble())
            val radial = dir * cos(t) + e.up * sin(t)
            val outer = e.center + radial * e.radius
            val len = when {
                deg % 10 == 0 -> 16.0 * density
                deg % 5 == 0 -> 11.0 * density
                else -> 6.0 * density
            }
            r.strokePolyline(listOf(outer, outer - radial * len), tickPen)
            if (deg % 10 == 0) label(r, deg.toString(), outer - radial * (len + 9.0 * density), font, pal)
        }
    }

    private fun label(r: Renderer, s: String, center: Pt, font: FontSpec, pal: Palette) {
        val w = s.length * font.pointSize * 1.25 + 2.0
        val h = font.pointSize * 2.1
        r.drawText(s, Rect(center.x - w / 2.0, center.y - h / 2.0, w, h), font, pal.textDim)
    }

    /** O ícone do botão que troca de instrumento: um esquadro pequeno com um arco. */
    fun paintKindGlyph(r: Renderer, c: Pt, radius: Double, pen: Pen) {
        val s = radius * 0.5
        val a = Pt(c.x - s, c.y + s)
        r.strokePolyline(listOf(a, Pt(c.x + s, c.y + s), Pt(c.x - s, c.y - s), a), pen)
        val pts = (0..6).map { i ->
            val t = Math.toRadians(-90.0 * i / 6)
            Pt(a.x + s * 0.8 * cos(t), a.y + s * 0.8 * sin(t))
        }
        r.strokePolyline(pts, pen)
    }
}
