package com.app.cadernodigital.core.history

import com.app.cadernodigital.core.model.CanvasItem
import com.app.cadernodigital.core.model.Page
import com.app.cadernodigital.core.model.ShapeItem
import com.app.cadernodigital.core.shapes.FillStyle

/** Troca o jeito de preencher (liso, degradê, padrão) das formas selecionadas: um passo de desfazer para todas. */
class RestyleFills(private val entries: List<Entry>) : Command {
    class Entry(val shape: ShapeItem, val before: FillStyle, val after: FillStyle)

    override fun redo() {
        for (e in entries) e.shape.fillStyle = e.after
    }

    override fun undo() {
        for (e in entries) e.shape.fillStyle = e.before
    }

    override fun touched(locate: (CanvasItem) -> Page?): List<Pair<Page, CanvasItem>> =
        entries.mapNotNull { e -> locate(e.shape)?.let { it to e.shape } }

    companion object {
        /** As trocas que dão [style] às [shapes] com preenchimento, deixando de fora as que já o têm. */
        fun of(shapes: List<ShapeItem>, style: FillStyle): List<Entry> = shapes
            .filter { it.fillRgba != null && !it.isFill && it.fillStyle != style }
            .map { Entry(it, it.fillStyle, style) }
    }
}
