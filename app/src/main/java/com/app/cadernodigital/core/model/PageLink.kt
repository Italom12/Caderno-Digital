package com.app.cadernodigital.core.model

import com.app.cadernodigital.core.geometry.Pt
import com.app.cadernodigital.core.geometry.Rect
import java.util.UUID

/** Para onde um ponto de ligação leva. */
sealed interface LinkTarget {
    /** Uma página desta mesma nota, pela identidade dela ([Page.linkId]), que sobrevive a reordenar. */
    data class Here(val pageId: String) : LinkTarget

    /**
     * Uma página de outra nota. [noteUri] é onde a nota estava quando a ligação foi feita; [pageId] acha a
     * página mesmo que ela tenha mudado de lugar, e [pageIndex] é a reserva quando o id não é achado.
     */
    data class Note(
        val noteUuid: String,
        val noteUri: String,
        val noteTitle: String,
        val pageId: String?,
        val pageIndex: Int,
    ) : LinkTarget

    /** Um site. */
    data class Site(val url: String) : LinkTarget
}

/**
 * Um ponto de ligação numa página: uma área (em espaço da página) que leva a outro lugar ao ser tocada.
 * A volta de uma ligação entre páginas ([back]) não tem área: aparece como um marcador ● na margem da
 * página de destino. [pair] liga as duas pontas de uma ligação bidirecional (o [uuid] da outra ponta).
 * Imutável, como as marcações do PDF: uma edição troca a lista inteira da página.
 */
class PageLink(
    val uuid: String,
    val area: Rect?,
    val target: LinkTarget,
    val name: String,
    val color: Rgba?,
    val back: Boolean,
    val pair: String?,
    val lastModifiedAt: Long,
) {
    fun copy(name: String = this.name, color: Rgba? = this.color, target: LinkTarget = this.target, lastModifiedAt: Long = this.lastModifiedAt) =
        PageLink(uuid, area, target, name, color, back, pair, lastModifiedAt)

    companion object {
        fun newId(): String = UUID.randomUUID().toString()
    }
}

/** Regras puras dos pontos de ligação (sem Android), para os testes de JVM. */
object NoteLinks {

    /** Cor padrão de uma ligação sem cor própria: um azul calmo. */
    val DEFAULT_COLOR = Rgba(52, 120, 246)

    /** O id da [page] para ser alvo de ligações, criado na primeira vez. */
    fun pageIdOf(page: Page): String = page.linkId ?: PageLink.newId().also { page.linkId = it }

    /** O índice da página com o id [pageId] em [doc], ou -1. */
    fun indexOf(doc: Document, pageId: String?): Int =
        if (pageId == null) -1 else doc.pages.indexOfFirst { it.linkId == pageId }

    /** Se a ligação aponta para uma página desta nota que não existe mais (fica cinza). */
    fun isBroken(doc: Document, link: PageLink): Boolean {
        val t = link.target
        return t is LinkTarget.Here && indexOf(doc, t.pageId) < 0
    }

    /** As ligações com área em [page] que contêm o ponto [p] (espaço da página), com folga [slop]. */
    fun hits(page: Page, p: Pt, slop: Double): List<PageLink> =
        page.links.filter { l -> l.area?.outset(slop)?.contains(p) == true }

    /** As voltas (sem área) de [page], na ordem dos marcadores da margem. */
    fun backs(page: Page): List<PageLink> = page.links.filter { it.area == null }

    /**
     * O centro do marcador da volta número [slot] de uma página cujo canto superior direito fica em
     * [topRight] (px da tela), com [dp] px por dp: uma coluna descendo pela margem direita.
     */
    fun backMarker(topRight: Pt, slot: Int, dp: Double): Pt =
        Pt(topRight.x - MARGIN_DP * dp, topRight.y + (MARGIN_DP + slot * STEP_DP) * dp)

    /** Normaliza o endereço digitado: sem esquema, ganha https://. Null quando não parece um endereço. */
    fun normalizeUrl(raw: String): String? {
        val t = raw.trim()
        if (t.isEmpty() || t.any { it.isWhitespace() }) return null
        val lower = t.lowercase()
        if (lower.startsWith("http://") || lower.startsWith("https://") || lower.startsWith("mailto:")) return t
        if (!t.contains('.')) return null
        return "https://$t"
    }

    /**
     * As duas pontas de uma ligação entre a área [area] da página de id [fromPageId] e a página de id
     * [toPageId], ambas nesta nota: a de ida (com área) e a de volta (marcador na margem do destino).
     */
    fun pairHere(fromPageId: String, area: Rect, toPageId: String, name: String, color: Rgba?, now: Long): Pair<PageLink, PageLink> {
        val goId = PageLink.newId()
        val backId = PageLink.newId()
        val go = PageLink(goId, area, LinkTarget.Here(toPageId), name, color, back = false, pair = backId, lastModifiedAt = now)
        val back = PageLink(backId, null, LinkTarget.Here(fromPageId), name, color, back = true, pair = goId, lastModifiedAt = now)
        return go to back
    }

    /** [links] sem as de [uuids]. */
    fun without(links: List<PageLink>, uuids: Set<String>): List<PageLink> = links.filter { it.uuid !in uuids }

    /** As pontas a apagar junto com [link]: ela e a sua par (se estiver nesta nota). */
    fun withPair(link: PageLink): Set<String> = setOfNotNull(link.uuid, link.pair)

    const val MARGIN_DP = 16.0
    const val STEP_DP = 26.0
    const val MARKER_RADIUS_DP = 7.0
    const val MARKER_TOUCH_DP = 16.0
}
