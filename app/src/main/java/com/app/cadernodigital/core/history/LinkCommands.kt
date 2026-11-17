package com.app.cadernodigital.core.history

import com.app.cadernodigital.core.model.CanvasItem
import com.app.cadernodigital.core.model.Page
import com.app.cadernodigital.core.model.PageLink

/**
 * Troca as listas de pontos de ligação de uma ou mais páginas de uma vez (criar uma ligação de ida e
 * volta mexe em duas páginas; apagar, também). Montado antes da edição e aplicado com redo(), como as
 * marcações. Nenhum item muda, e os marcadores são desenhados por cima a cada quadro.
 */
class EditLinks(private val changes: List<Triple<Page, List<PageLink>, List<PageLink>>>) : Command {
    override fun redo() {
        for ((page, _, after) in changes) page.links = after
    }

    override fun undo() {
        for ((page, before, _) in changes.asReversed()) page.links = before
    }

    override fun touched(locate: (CanvasItem) -> Page?): List<Pair<Page, CanvasItem>> = emptyList()

    companion object {
        /** A edição que põe [after] como as ligações de cada página, guardando as de agora para desfazer. */
        fun of(after: Map<Page, List<PageLink>>): EditLinks =
            EditLinks(after.map { (page, list) -> Triple(page, page.links, list) })
    }
}
