package com.app.cadernodigital.core.history

import com.app.cadernodigital.core.model.CanvasItem
import com.app.cadernodigital.core.model.LayerState
import com.app.cadernodigital.core.model.Page

/**
 * Uma edição das camadas de uma página (criar, apagar, renomear, mostrar/ocultar, travar, reordenar,
 * mover itens de camada), guardada como o estado antes e depois. Mostrar/ocultar também entra no
 * desfazer: assim todo comando é desfeito no mesmo estado de camadas em que foi feito, e um item
 * apagado numa camada que depois foi ocultada volta para o lugar certo.
 */
class PageLayersEdit(
    private val page: Page,
    private val before: LayerState,
    private val after: LayerState,
) : Command {
    override fun redo() = after.restore(page)
    override fun undo() = before.restore(page)

    /** A ordem e o que aparece mudam na página toda: repinta tudo. */
    override fun touched(locate: (CanvasItem) -> Page?): List<Pair<Page, CanvasItem>>? = null

    companion object {
        /** Faz [edit] em [page] e devolve o comando que desfaz, ou null se nada mudou. */
        fun record(page: Page, edit: () -> Unit): PageLayersEdit? {
            val before = LayerState.capture(page)
            edit()
            val after = LayerState.capture(page)
            return if (before.sameAs(after)) null else PageLayersEdit(page, before, after)
        }
    }
}
