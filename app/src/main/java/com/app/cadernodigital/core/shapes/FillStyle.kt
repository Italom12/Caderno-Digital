package com.app.cadernodigital.core.shapes

import com.app.cadernodigital.core.geometry.Pt
import com.app.cadernodigital.core.geometry.Rect
import com.app.cadernodigital.core.model.Rgba
import com.app.cadernodigital.core.pal.Pen
import com.app.cadernodigital.core.pal.Renderer
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.max

/**
 * Como o miolo de uma forma fechada é preenchido: cor lisa, degradê (linear de cima para baixo ou
 * radial do centro para a borda, da cor para um tom claro dela) ou um padrão de traços na cor do
 * preenchimento (hachura, xadrez de hachuras, pontos, quadriculado). [id] é a chave salva no arquivo.
 */
enum class FillStyle(val id: String) {
    SOLID("solid"),
    GRADIENT("gradient"),
    RADIAL("radial"),
    HATCH("hatch"),
    CROSS("cross"),
    DOTS("dots"),
    GRID("grid");

    val isPattern: Boolean get() = this == HATCH || this == CROSS || this == DOTS || this == GRID

    companion object {
        fun fromId(id: String?): FillStyle = entries.firstOrNull { it.id == id } ?: SOLID
    }
}

/**
 * Pinta um preenchimento que não é liso, recortado no contorno da forma. Usa só chamadas comuns do
 * [Renderer] (recorte, retângulos, círculos, linhas), então sai igual na tela, nas miniaturas e no
 * PDF exportado. A opacidade do preenchimento vale para o conjunto (uma camada), para as faixas do
 * degradê e os traços que se cruzam não escurecerem onde se sobrepõem.
 */
object FillPainter {
    /** Faixas do degradê linear e anéis do radial. */
    const val GRADIENT_STEPS = 48

    /** O quanto o tom claro do degradê vai em direção ao branco. */
    const val TINT = 0.82

    /** Espaço entre os traços de um padrão, em px da página. */
    const val PATTERN_GAP = 9.0

    /** Opacidade mínima dos traços de um padrão (um preenchimento quase transparente ainda mostra o desenho). */
    const val PATTERN_MIN_ALPHA = 170

    fun paint(r: Renderer, rings: List<List<Pt>>, style: FillStyle, color: Rgba) {
        if (style == FillStyle.SOLID || rings.isEmpty()) return
        val outer = rings.maxByOrNull { abs(area(it)) } ?: return
        val box = Rect.bounding(outer)
        if (box.w <= 0.0 || box.h <= 0.0) return
        val layerAlpha = if (style.isPattern) max(color.a, PATTERN_MIN_ALPHA) / 255.0 else color.a / 255.0
        val solid = color.withAlpha(255)
        r.save()
        r.clipPolygon(outer)
        r.saveLayerAlpha(box.outset(2.0), layerAlpha)
        when (style) {
            FillStyle.GRADIENT -> linear(r, box, solid)
            FillStyle.RADIAL -> radial(r, box, solid)
            FillStyle.HATCH -> hatch(r, box, solid, listOf(1.0))
            FillStyle.CROSS -> hatch(r, box, solid, listOf(1.0, -1.0))
            FillStyle.DOTS -> dots(r, box, solid)
            FillStyle.GRID -> grid(r, box, solid)
            FillStyle.SOLID -> Unit
        }
        r.restore()
        r.restore()
    }

    /** O tom claro de [c] (rumo ao branco), com a mesma opacidade. */
    fun tint(c: Rgba): Rgba = Rgba(
        (c.r + (255 - c.r) * TINT).toInt().coerceIn(0, 255),
        (c.g + (255 - c.g) * TINT).toInt().coerceIn(0, 255),
        (c.b + (255 - c.b) * TINT).toInt().coerceIn(0, 255),
        c.a,
    )

    /** A cor a [t] (0–1) do caminho entre [a] e [b]. */
    fun lerp(a: Rgba, b: Rgba, t: Double): Rgba {
        val k = t.coerceIn(0.0, 1.0)
        return Rgba(
            (a.r + (b.r - a.r) * k).toInt(),
            (a.g + (b.g - a.g) * k).toInt(),
            (a.b + (b.b - a.b) * k).toInt(),
            (a.a + (b.a - a.a) * k).toInt(),
        )
    }

    private fun linear(r: Renderer, box: Rect, c: Rgba) {
        val light = tint(c)
        val step = box.h / GRADIENT_STEPS
        for (i in 0 until GRADIENT_STEPS) {
            // Cada faixa invade um pouco a seguinte: sem frestas entre elas (a camada não deixa escurecer).
            val t = i / (GRADIENT_STEPS - 1.0)
            r.fillRect(Rect(box.x - 1.0, box.y + i * step, box.w + 2.0, step + 1.0), lerp(c, light, t))
        }
    }

    private fun radial(r: Renderer, box: Rect, c: Rgba) {
        val light = tint(c)
        val center = box.center
        val radius = hypot(box.w, box.h) / 2.0
        for (i in 0 until GRADIENT_STEPS) {
            // De fora para dentro: cada círculo menor e mais claro pinta por cima do anterior.
            val t = i / (GRADIENT_STEPS - 1.0)
            r.fillCircle(center, radius * (1.0 - i.toDouble() / GRADIENT_STEPS), lerp(c, light, t))
        }
    }

    /** Traços diagonais (sentido +1 = descendo para a direita, −1 = subindo). */
    private fun hatch(r: Renderer, box: Rect, c: Rgba, senses: List<Double>) {
        val pen = Pen(c, 1.3, cosmetic = false)
        val span = box.w + box.h
        val n = ceil(span / PATTERN_GAP).toInt()
        for (sense in senses) {
            for (i in 0..n) {
                val off = i * PATTERN_GAP
                if (sense > 0) {
                    r.strokePolyline(listOf(Pt(box.x + off - box.h, box.y), Pt(box.x + off, box.bottom)), pen)
                } else {
                    r.strokePolyline(listOf(Pt(box.x + off - box.h, box.bottom), Pt(box.x + off, box.y)), pen)
                }
            }
        }
    }

    private fun dots(r: Renderer, box: Rect, c: Rgba) {
        val radius = 1.6
        var row = 0
        var y = box.y + PATTERN_GAP / 2.0
        while (y <= box.bottom) {
            // Fileiras alternadas, desencontradas.
            var x = box.x + PATTERN_GAP / 2.0 + if (row % 2 == 1) PATTERN_GAP / 2.0 else 0.0
            while (x <= box.right) {
                r.fillCircle(Pt(x, y), radius, c)
                x += PATTERN_GAP
            }
            y += PATTERN_GAP
            row++
        }
    }

    private fun grid(r: Renderer, box: Rect, c: Rgba) {
        val pen = Pen(c, 1.0, cosmetic = false)
        var x = box.x + PATTERN_GAP / 2.0
        while (x <= box.right) {
            r.strokePolyline(listOf(Pt(x, box.y), Pt(x, box.bottom)), pen)
            x += PATTERN_GAP
        }
        var y = box.y + PATTERN_GAP / 2.0
        while (y <= box.bottom) {
            r.strokePolyline(listOf(Pt(box.x, y), Pt(box.right, y)), pen)
            y += PATTERN_GAP
        }
    }

    /** Área com sinal de um anel (fórmula do laço). */
    fun area(ring: List<Pt>): Double {
        var a = 0.0
        for (i in ring.indices) {
            val p = ring[i]
            val q = ring[(i + 1) % ring.size]
            a += p.x * q.y - q.x * p.y
        }
        return a / 2.0
    }
}
