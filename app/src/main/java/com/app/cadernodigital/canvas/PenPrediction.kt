package com.app.cadernodigital.canvas

import android.view.MotionEvent
import android.view.View
import androidx.input.motionprediction.MotionEventPredictor
import com.app.cadernodigital.core.geometry.Pt
import com.app.cadernodigital.core.infinite.InkPass
import com.app.cadernodigital.core.infinite.MeshBuilder
import com.app.cadernodigital.core.infinite.MeshPart
import com.app.cadernodigital.core.model.Rgba
import kotlin.math.hypot

/**
 * Previsão do traço (experimental, opção "Previsão do traço" nas Configurações, desligada por padrão).
 * Usa o `MotionEventPredictor` do AndroidX para adivinhar onde a ponta da caneta vai estar no próximo
 * quadro e desenha só essa ponta no front buffer, ligada ao fim do traço de verdade. Os pontos
 * previstos nunca entram no traço: a cada evento real a ponta é refeita, e some ao levantar a caneta.
 * Sem esta classe (opção desligada), o caminho da tinta é exatamente o de antes.
 */
class PenPrediction(view: View) {
    private val predictor: MotionEventPredictor? = runCatching { MotionEventPredictor.newInstance(view) }.getOrNull()

    /** Passa cada evento do gesto ao previsor (ele precisa do gesto inteiro, desde o toque). */
    fun record(e: MotionEvent) {
        runCatching { predictor?.record(e) }
    }

    /** Os pontos previstos do ponteiro [pointerId], em px da tela, ou vazio. */
    fun predicted(pointerId: Int): List<Pt> {
        val ev = runCatching { predictor?.predict() }.getOrNull() ?: return emptyList()
        try {
            val idx = ev.findPointerIndex(pointerId).takeIf { it >= 0 } ?: 0
            if (idx >= ev.pointerCount) return emptyList()
            val out = ArrayList<Pt>(ev.historySize + 1)
            for (h in 0 until ev.historySize) out += Pt(ev.getHistoricalX(idx, h).toDouble(), ev.getHistoricalY(idx, h).toDouble())
            out += Pt(ev.getX(idx).toDouble(), ev.getY(idx).toDouble())
            return out
        } finally {
            ev.recycle()
        }
    }

    companion object {
        /** Quantos pontos previstos entram na ponta, no máximo. */
        const val MAX_POINTS = 6

        /**
         * A ponta prevista como triângulos: do último ponto real ([from], meia largura [halfWidth])
         * passando pelos [points] previstos (espaço da página), cortada em [maxLen] de comprimento,
         * na cor [color]. Null quando não há o que desenhar. Kotlin puro.
         */
        fun tip(from: Pt, halfWidth: Double, points: List<Pt>, maxLen: Double, color: Rgba, tolerance: Double): MeshPart? {
            if (points.isEmpty() || halfWidth <= 0.0) return null
            val path = ArrayList<Pt>(MAX_POINTS + 1)
            path += from
            var len = 0.0
            for (p in points.take(MAX_POINTS)) {
                val last = path.last()
                val d = hypot(p.x - last.x, p.y - last.y)
                if (d <= 0.0) continue
                if (len + d > maxLen) {
                    val t = (maxLen - len) / d
                    path += Pt(last.x + (p.x - last.x) * t, last.y + (p.y - last.y) * t)
                    break
                }
                len += d
                path += p
            }
            if (path.size < 2) return null
            val b = MeshBuilder(32, 48)
            b.polylineRibbon(path, halfWidth, false, tolerance)
            if (b.isEmpty) return null
            return MeshPart(b.build(), color, InkPass.OPAQUE)
        }
    }
}
