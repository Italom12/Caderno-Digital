package com.app.cadernodigital.core.model

import com.app.cadernodigital.core.geometry.Pt
import com.app.cadernodigital.core.geometry.Rect
import com.app.cadernodigital.core.history.Command
import java.util.UUID

/**
 * Uma nota adesiva solta na página (seção 6): um ícone de nota preso a um ponto [at] (espaço da página,
 * canto superior esquerdo do ícone) que abre o texto ao ser tocado. Não depende do texto do PDF, por
 * isso vale em qualquer página. Imutável, como as ligações: uma edição troca a lista da página.
 */
class PageSticky(
    val uuid: String,
    val at: Pt,
    val text: String,
    val color: Rgba,
    val lastModifiedAt: Long,
) {
    fun copy(at: Pt = this.at, text: String = this.text, color: Rgba = this.color, lastModifiedAt: Long = this.lastModifiedAt) =
        PageSticky(uuid, at, text, color, lastModifiedAt)

    companion object {
        fun newId(): String = UUID.randomUUID().toString()
    }
}

/** Regras puras das notas adesivas soltas (sem Android). */
object Stickies {

    /** Amarelo de nota adesiva, a cor padrão. */
    val DEFAULT_COLOR = Rgba(250, 204, 72)

    /** As cores oferecidas. */
    val COLORS = listOf(DEFAULT_COLOR, Rgba(255, 150, 120), Rgba(140, 206, 120), Rgba(120, 186, 245), Rgba(206, 160, 240), Rgba(200, 200, 200))

    /** O lado do ícone na tela, em dp (o mesmo em qualquer zoom). */
    const val ICON_DP = 24.0

    /** O lado mínimo da área de toque do ícone, em dp. */
    const val TOUCH_DP = 40.0

    /** Uma nota nova com o ícone centrado em [at] (espaço da página). */
    fun create(at: Pt, now: Long, color: Rgba = DEFAULT_COLOR): PageSticky = PageSticky(PageSticky.newId(), at, "", color, now)

    /** A área do ícone centrado em [center] com [side] de lado (na mesma unidade). */
    fun box(center: Pt, side: Double): Rect = Rect(center.x - side / 2, center.y - side / 2, side, side)

    /** A nota de cima cujo ícone, na tela em [centerOf], fica a [side] de lado de [p]; ou null. */
    fun hit(list: List<PageSticky>, p: Pt, side: Double, centerOf: (PageSticky) -> Pt): PageSticky? =
        list.lastOrNull { box(centerOf(it), side).contains(p) }

    /**
     * O contorno do ícone (um quadrado com o canto de baixo à direita dobrado) e a dobra, centrado em
     * [c] com [side] de lado, para desenhar na tela.
     */
    fun outline(c: Pt, side: Double): Pair<List<Pt>, List<Pt>> {
        val h = side / 2
        val fold = side * 0.32
        val l = c.x - h; val t = c.y - h; val r = c.x + h; val b = c.y + h
        val body = listOf(Pt(l, t), Pt(r, t), Pt(r, b - fold), Pt(r - fold, b), Pt(l, b))
        val flap = listOf(Pt(r, b - fold), Pt(r - fold, b - fold), Pt(r - fold, b))
        return body to flap
    }

    /** [list] com [s] no lugar da de mesmo uuid (ou no fim, se for nova). */
    fun put(list: List<PageSticky>, s: PageSticky): List<PageSticky> =
        if (list.any { it.uuid == s.uuid }) list.map { if (it.uuid == s.uuid) s else it } else list + s

    /** [list] sem a nota [uuid]. */
    fun without(list: List<PageSticky>, uuid: String): List<PageSticky> = list.filter { it.uuid != uuid }

    /** A primeira linha do texto, curta, para a prévia. */
    fun preview(s: PageSticky, max: Int = 40): String {
        val line = s.text.lineSequence().firstOrNull { it.isNotBlank() }?.trim().orEmpty()
        return if (line.length <= max) line else line.take(max - 1).trimEnd() + "…"
    }
}

/** Troca a lista de notas adesivas de uma página, desfazível; montada antes e aplicada com redo(). */
class EditStickies(private val page: Page, private val before: List<PageSticky>, private val after: List<PageSticky>) : Command {
    override fun redo() { page.stickies = after }
    override fun undo() { page.stickies = before }
    override fun touched(locate: (CanvasItem) -> Page?): List<Pair<Page, CanvasItem>> = emptyList()

    companion object {
        fun of(page: Page, after: List<PageSticky>) = EditStickies(page, page.stickies, after)
    }
}
