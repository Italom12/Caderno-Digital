package com.app.cadernodigital.canvas

import com.app.cadernodigital.core.geometry.Rect

/**
 * A geometria da lupa de escrita: a janela da página (em coordenadas de conteúdo) que a caixa
 * ampliada do rodapé mostra. Escreve-se grande na caixa e a tinta entra pequena nessa janela;
 * quando a escrita chega perto do fim da caixa, a janela anda para a direita e, no fim da linha,
 * desce para a próxima, voltando à margem esquerda — como numa máquina de escrever.
 * Kotlin puro (sem Android), testado na JVM.
 */
object WritingLensMath {
    /** Margem lateral e de topo/base da página, como fração da largura da página. */
    const val MARGIN_FRAC = 0.06

    /** A escrita que passa desta fração da largura da caixa faz a janela avançar. */
    const val ADVANCE_AT = 0.72

    /** Quanto a janela anda a cada avanço, como fração da sua largura (o fim do que se escreveu fica à vista). */
    const val ADVANCE_BY = 0.55

    /** Faixa de larguras da janela, como fração da largura da página (mais estreita = mais ampliada). */
    const val MIN_WIDTH_FRAC = 0.18
    const val MAX_WIDTH_FRAC = 0.6
    const val DEFAULT_WIDTH_FRAC = 0.32

    private fun margin(page: Rect) = page.w * MARGIN_FRAC

    /** Largura e altura da janela para a fração [widthFrac] da página e a proporção [aspect] (altura/largura) da caixa. */
    fun windowSize(page: Rect, widthFrac: Double, aspect: Double): Pair<Double, Double> {
        val w = page.w * widthFrac.coerceIn(MIN_WIDTH_FRAC, MAX_WIDTH_FRAC)
        return w to (w * aspect).coerceAtMost(page.h - 2 * margin(page)).coerceAtLeast(1.0)
    }

    /** A janela inicial: na margem esquerda, na primeira linha visível ([visibleTop]) da página. */
    fun start(page: Rect, visibleTop: Double, w: Double, h: Double): Rect {
        val m = margin(page)
        val y = maxOf(page.y + m, visibleTop + m)
        return clampInto(page, Rect(page.x + m, y, w, h))
    }

    /** Avança meia janela; passando da margem direita, vai para a linha seguinte. */
    fun advance(page: Rect, win: Rect): Rect {
        val m = margin(page)
        val limit = page.right - m
        if (win.right >= limit - 0.5) return newLine(page, win)
        return Rect(minOf(win.x + win.w * ADVANCE_BY, limit - win.w), win.y, win.w, win.h)
    }

    /** Volta meia janela; antes da margem esquerda, sobe para o fim da linha anterior. */
    fun back(page: Rect, win: Rect): Rect {
        val m = margin(page)
        val left = page.x + m
        if (win.x <= left + 0.5) {
            val up = Rect(page.right - m - win.w, win.y - win.h, win.w, win.h)
            return clampInto(page, up)
        }
        return Rect(maxOf(win.x - win.w * ADVANCE_BY, left), win.y, win.w, win.h)
    }

    /** Nova linha: margem esquerda, uma altura de janela abaixo (sem sair da página). */
    fun newLine(page: Rect, win: Rect): Rect =
        clampInto(page, Rect(page.x + margin(page), win.y + win.h, win.w, win.h))

    /** True quando o traço que terminou em [maxXFrac] (0–1 da largura da caixa) pede avanço. */
    fun shouldAdvance(maxXFrac: Double): Boolean = maxXFrac >= ADVANCE_AT

    /** True quando a janela já está na última linha da página (o avanço não tem mais para onde descer). */
    fun atLastLine(page: Rect, win: Rect): Boolean = win.bottom >= page.bottom - margin(page) - 0.5

    /** [win] com novo tamanho, mantendo o canto de cima à esquerda, dentro da página. */
    fun resize(page: Rect, win: Rect, w: Double, h: Double): Rect = clampInto(page, Rect(win.x, win.y, w, h))

    /** Mantém a janela dentro da área útil da página (entre as margens). */
    fun clampInto(page: Rect, win: Rect): Rect {
        val m = margin(page)
        val w = minOf(win.w, page.w - 2 * m)
        val h = minOf(win.h, page.h - 2 * m)
        val x = win.x.coerceIn(page.x + m, maxOf(page.x + m, page.right - m - w))
        val y = win.y.coerceIn(page.y + m, maxOf(page.y + m, page.bottom - m - h))
        return Rect(x, y, w, h)
    }
}
