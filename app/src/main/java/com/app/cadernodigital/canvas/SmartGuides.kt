package com.app.cadernodigital.canvas

import com.app.cadernodigital.core.geometry.Pt
import com.app.cadernodigital.core.geometry.Rect
import kotlin.math.abs

/**
 * As linhas a que um elemento sendo movido ou redimensionado pode se alinhar: as bordas e os
 * centros dos outros elementos da página e as bordas e o centro da própria página, em [xs]
 * (verticais) e [ys] (horizontais). [extent] é a área em que as guias se desenham (a página).
 */
class GuideSet(val xs: DoubleArray, val ys: DoubleArray, val extent: Rect, val boxes: List<Rect> = emptyList())

/** O ímã aplicado: o deslocamento a somar e as guias que acenderam (null = nenhuma naquele eixo). */
data class GuideSnap(val dx: Double, val dy: Double, val x: Double?, val y: Double?)

/**
 * Guias inteligentes (ímã de alinhamento) ao mover, redimensionar e girar. Kotlin puro, testado na JVM.
 */
object SmartGuides {
    /** Distância, em dp da tela, em que o ímã puxa. */
    const val SNAP_DP = 7.0

    /** Passo e alcance do ímã de ângulo ao girar: 0°, 45°, 90°... dentro de 4°. */
    const val ANGLE_STEP_DEG = 45.0
    const val ANGLE_SNAP_DEG = 4.0

    /** Monta as guias da página [page] e das caixas [others] (todas em coordenadas de conteúdo). */
    fun build(page: Rect, others: List<Rect>): GuideSet {
        val xs = ArrayList<Double>(others.size * 3 + 3)
        val ys = ArrayList<Double>(others.size * 3 + 3)
        xs += page.x; xs += page.x + page.w / 2.0; xs += page.right
        ys += page.y; ys += page.y + page.h / 2.0; ys += page.bottom
        for (o in others) {
            xs += o.x; xs += o.x + o.w / 2.0; xs += o.right
            ys += o.y; ys += o.y + o.h / 2.0; ys += o.bottom
        }
        // Margens iguais: a mesma distância da borda que os outros elementos têm, do outro lado da página.
        val (mx, my) = SmartSpacing.mirrorMargins(page, others)
        xs += mx
        ys += my
        return GuideSet(xs.toDoubleArray(), ys.toDoubleArray(), page, others)
    }

    /** O valor de [lines] mais perto de algum dos [probes], dentro de [tol]: (correção, guia) ou null. */
    private fun nearest(probes: DoubleArray, lines: DoubleArray, tol: Double): Pair<Double, Double>? {
        var best: Pair<Double, Double>? = null
        var bestD = tol
        for (p in probes) for (l in lines) {
            val d = abs(l - p)
            if (d <= bestD) {
                bestD = d
                best = (l - p) to l
            }
        }
        return best
    }

    /** Ímã de uma caixa sendo movida: esquerda, centro ou direita (e topo, meio ou base) encostam na guia mais próxima. */
    fun snapBox(box: Rect, g: GuideSet, tol: Double): GuideSnap {
        val hx = nearest(doubleArrayOf(box.x, box.x + box.w / 2.0, box.right), g.xs, tol)
        val hy = nearest(doubleArrayOf(box.y, box.y + box.h / 2.0, box.bottom), g.ys, tol)
        return GuideSnap(hx?.first ?: 0.0, hy?.first ?: 0.0, hx?.second, hy?.second)
    }

    /** Ímã de um ponto (a alça sendo arrastada num redimensionamento). */
    fun snapPoint(p: Pt, g: GuideSet, tol: Double): GuideSnap {
        val hx = nearest(doubleArrayOf(p.x), g.xs, tol)
        val hy = nearest(doubleArrayOf(p.y), g.ys, tol)
        return GuideSnap(hx?.first ?: 0.0, hy?.first ?: 0.0, hx?.second, hy?.second)
    }

    /** Ângulo [rad] puxado para o múltiplo de 45° mais próximo quando está a até 4° dele. */
    fun snapAngle(rad: Double): Double {
        val step = Math.toRadians(ANGLE_STEP_DEG)
        val nearest = Math.round(rad / step) * step
        return if (abs(rad - nearest) <= Math.toRadians(ANGLE_SNAP_DEG)) nearest else rad
    }
}
