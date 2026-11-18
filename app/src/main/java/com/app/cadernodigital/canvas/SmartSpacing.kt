package com.app.cadernodigital.canvas

import com.app.cadernodigital.core.geometry.Pt
import com.app.cadernodigital.core.geometry.Rect
import kotlin.math.abs

/**
 * Um vão medido entre duas caixas: de [from] até [to] no eixo do vão ([horizontal] = ao longo de x),
 * desenhado na posição [at] do outro eixo. Coordenadas de conteúdo.
 */
data class GuideGap(val horizontal: Boolean, val from: Double, val to: Double, val at: Double) {
    val length: Double get() = to - from
}

/** O ímã de espaçamento num eixo: o deslocamento a somar e os vãos iguais que acenderam. */
data class SpacingSnap(val delta: Double, val gaps: List<GuideGap>)

/** O ímã de mesmo tamanho: a correção da alça e as caixas cuja largura/altura foi igualada. */
data class SizeSnap(val dx: Double, val dy: Double, val sameW: Rect?, val sameH: Rect?)

/**
 * Guias inteligentes de espaçamento igual e de mesmo tamanho (Kotlin puro, testado na JVM).
 * Espaçamento: ao mover, a caixa encosta numa posição em que o vão até o vizinho fica igual a um vão
 * que já existe entre dois outros elementos da mesma fileira, ou fica no meio exato entre os dois
 * vizinhos. Mesmo tamanho: ao redimensionar, a largura/altura encosta na de outro elemento.
 */
object SmartSpacing {

    /** Ímã de espaçamento ao longo de x para [box] entre os [others]; null quando nada fica a [tol]. */
    fun snapX(box: Rect, others: List<Rect>, tol: Double): SpacingSnap? = snap(box, others, tol, horizontal = true)

    /** O mesmo ao longo de y (as caixas de uma mesma coluna). */
    fun snapY(box: Rect, others: List<Rect>, tol: Double): SpacingSnap? = snap(box, others, tol, horizontal = false)

    private fun t(r: Rect, horizontal: Boolean) = if (horizontal) r else Rect(r.y, r.x, r.h, r.w)

    private fun snap(box0: Rect, others0: List<Rect>, tol: Double, horizontal: Boolean): SpacingSnap? {
        val box = t(box0, horizontal)
        // A fileira: os que se sobrepõem à caixa no outro eixo.
        val row = others0.map { t(it, horizontal) }.filter { it.y < box.bottom && it.bottom > box.y && it.w > 0 }
        if (row.isEmpty()) return null
        val sorted = row.sortedBy { it.x }
        // Os vãos que já existem entre vizinhos da fileira (sem sobreposição).
        val pairs = ArrayList<Pair<Rect, Rect>>()
        for (i in 0 until sorted.size - 1) {
            val a = sorted[i]
            val b = sorted.subList(i + 1, sorted.size).firstOrNull { it.x >= a.right } ?: continue
            if (b.x - a.right > 0) pairs += a to b
        }
        val mid = box.x + box.w / 2.0
        val left = sorted.filter { it.right <= mid }.maxByOrNull { it.right }
        val right = sorted.filter { it.x >= mid }.minByOrNull { it.x }

        var bestDelta = Double.NaN
        var bestGaps: List<GuideGap> = emptyList()
        fun offer(delta: Double, gaps: (Double) -> List<GuideGap>) {
            if (abs(delta) <= tol && (bestDelta.isNaN() || abs(delta) < abs(bestDelta))) {
                bestDelta = delta
                bestGaps = gaps(delta)
            }
        }
        fun gapOf(a: Rect, b: Rect): GuideGap {
            val top = maxOf(a.y, b.y)
            val bottom = minOf(a.bottom, b.bottom)
            return GuideGap(horizontal, a.right, b.x, (top + bottom) / 2.0)
        }
        for ((a, b) in pairs) {
            val g = b.x - a.right
            if (left != null && left !== a) offer(left.right + g - box.x) { d -> listOf(gapOf(left, box.translate(d, 0.0)), gapOf(a, b)) }
            if (right != null && right !== b) offer(right.x - g - box.right) { d -> listOf(gapOf(box.translate(d, 0.0), right), gapOf(a, b)) }
        }
        // No meio exato entre os dois vizinhos.
        if (left != null && right != null && right.x - left.right > box.w) {
            val target = (left.right + right.x - box.w) / 2.0
            offer(target - box.x) { d ->
                val moved = box.translate(d, 0.0)
                listOf(gapOf(left, moved), gapOf(moved, right))
            }
        }
        if (bestDelta.isNaN()) return null
        val gaps = if (horizontal) bestGaps else bestGaps.map { GuideGap(false, it.from, it.to, it.at) }
        return SpacingSnap(bestDelta, gaps)
    }

    /**
     * Ímã de mesmo tamanho para a alça [p] de um redimensionamento da caixa que começou em [start]:
     * o lado mais longe da alça fica parado, e a largura (ou altura) encosta na de alguma de [others].
     */
    fun snapSize(p: Pt, start: Rect, others: List<Rect>, tol: Double): SizeSnap {
        var dx = 0.0
        var dy = 0.0
        var sameW: Rect? = null
        var sameH: Rect? = null
        val anchorX = if (abs(p.x - start.x) >= abs(p.x - start.right)) start.x else start.right
        val anchorY = if (abs(p.y - start.y) >= abs(p.y - start.bottom)) start.y else start.bottom
        var bx = tol
        var by = tol
        for (o in others) {
            if (o.w > 0) {
                val target = if (anchorX == start.x) anchorX + o.w else anchorX - o.w
                val d = target - p.x
                if (abs(d) <= bx) { bx = abs(d); dx = d; sameW = o }
            }
            if (o.h > 0) {
                val target = if (anchorY == start.y) anchorY + o.h else anchorY - o.h
                val d = target - p.y
                if (abs(d) <= by) { by = abs(d); dy = d; sameH = o }
            }
        }
        return SizeSnap(dx, dy, sameW, sameH)
    }

    /**
     * As guias de margens iguais: para cada caixa, a linha que deixa do outro lado da página a mesma
     * distância que ela tem da sua borda (em x e em y).
     */
    fun mirrorMargins(page: Rect, others: List<Rect>): Pair<List<Double>, List<Double>> {
        val xs = ArrayList<Double>()
        val ys = ArrayList<Double>()
        for (o in others) {
            xs += page.x + (page.right - o.right)
            xs += page.right - (o.x - page.x)
            ys += page.y + (page.bottom - o.bottom)
            ys += page.bottom - (o.y - page.y)
        }
        return xs to ys
    }
}
