package com.app.cadernodigital.core.ai

import com.app.cadernodigital.core.model.Stroke
import com.app.cadernodigital.core.tools.Tool
import kotlin.math.abs
import kotlin.math.hypot

/** Um ponto da escrita à mão no formato que o reconhecedor recebe: posição na página e tempo em ms. */
data class InkPoint(val x: Float, val y: Float, val t: Long)

/** Um traço pronto para o reconhecedor, com a caixa que ele ocupa. */
class InkTrace(val points: List<InkPoint>) {
    val left = points.minOf { it.x }
    val right = points.maxOf { it.x }
    val top = points.minOf { it.y }
    val bottom = points.maxOf { it.y }
    val height get() = bottom - top
    val centerY get() = (top + bottom) / 2f
}

/** Uma linha de escrita: os traços dela, na ordem em que foram escritos, e a área que ocupam. */
class InkLine(val traces: List<InkTrace>) {
    val width get() = traces.maxOf { it.right } - traces.minOf { it.left }
    val height get() = traces.maxOf { it.bottom } - traces.minOf { it.top }
}

/**
 * Prepara os traços de uma página (ou de uma seleção do laço) para o reconhecimento de escrita.
 *
 * O reconhecedor do ML Kit lê melhor uma linha por vez, então os traços são separados em linhas
 * pela altura em que estão; dentro da linha ficam na ordem em que foram escritos (o reconhecedor
 * usa essa ordem). Os pontos muito juntos são descartados e cada traço ganha um tempo crescente,
 * para que os traços nunca pareçam escritos ao mesmo tempo.
 */
object InkLines {
    /** Distância mínima (px da página) entre dois pontos guardados de um traço. */
    const val MIN_STEP = 1.0f

    /** Pausa artificial entre um traço e o próximo, em ms. */
    private const val GAP_MS = 120L

    /** Os traços de [strokes] que são escrita (sem marca-texto nem traços vazios), já convertidos. */
    fun fromStrokes(strokes: List<Stroke>): List<InkTrace> {
        val xs = ArrayList<FloatArray>()
        val ys = ArrayList<FloatArray>()
        val ts = ArrayList<LongArray>()
        for (s in strokes) {
            if (s.tool == Tool.HIGHLIGHTER || s.sampleCount == 0) continue
            val n = s.sampleCount
            xs += FloatArray(n) { s.xAt(it).toFloat() }
            ys += FloatArray(n) { s.yAt(it).toFloat() }
            ts += LongArray(n) { s.tAt(it).toLong() }
        }
        return fromArrays(xs, ys, ts)
    }

    /**
     * O mesmo que [fromStrokes] a partir de coordenadas soltas: [xs], [ys] e [ts] (tempo desde o
     * começo de cada traço, em ms) andam juntos, um vetor por traço.
     */
    fun fromArrays(xs: List<FloatArray>, ys: List<FloatArray>, ts: List<LongArray>?): List<InkTrace> {
        val out = ArrayList<InkTrace>()
        var clock = 0L
        for (i in xs.indices) {
            val x = xs[i]
            val y = ys[i]
            val t = ts?.getOrNull(i)
            if (x.isEmpty()) continue
            val pts = ArrayList<InkPoint>(x.size)
            var last = 0L
            for (k in x.indices) {
                val rel = (t?.getOrNull(k) ?: k.toLong()).coerceAtLeast(last)
                last = rel
                val p = InkPoint(x[k], y[k], clock + rel)
                val prev = pts.lastOrNull()
                if (prev != null && k != x.lastIndex && hypot(p.x - prev.x, p.y - prev.y) < MIN_STEP) continue
                pts += p
            }
            out += InkTrace(pts)
            clock += last + GAP_MS
        }
        return out
    }

    /**
     * Separa [traces] em linhas, de cima para baixo. Um traço entra na linha cujo centro está a menos
     * de ~0,6 da altura típica de um traço do centro dele; senão começa uma linha nova. Traços muito
     * altos (um sublinhado longo, um parêntese) não mudam a altura típica, que é a mediana.
     */
    fun group(traces: List<InkTrace>): List<InkLine> {
        if (traces.isEmpty()) return emptyList()
        val heights = traces.map { it.height }.sorted()
        val typical = heights[heights.size / 2].coerceAtLeast(8f)
        val reach = typical * 0.6f
        // Cada linha guarda o centro médio dos traços dela e os índices deles.
        class Band(var center: Float, val members: MutableList<Int>)
        val bands = ArrayList<Band>()
        val order = traces.indices.sortedBy { traces[it].centerY }
        for (i in order) {
            val c = traces[i].centerY
            val band = bands.minByOrNull { abs(it.center - c) }?.takeIf { abs(it.center - c) <= reach }
            if (band == null) {
                bands += Band(c, mutableListOf(i))
            } else {
                band.members += i
                band.center = band.members.map { traces[it].centerY }.average().toFloat()
            }
        }
        return bands.sortedBy { it.center }.map { b -> InkLine(b.members.sorted().map { traces[it] }) }
    }

    /** Junta o texto de cada linha reconhecida, uma por linha, sem linhas vazias. */
    fun joinLines(lines: List<String>): String = lines.map { it.trim() }.filter { it.isNotEmpty() }.joinToString("\n")
}
