package com.app.cadernodigital.core.model

import com.app.cadernodigital.core.geometry.Rect

/**
 * Quais pontos de ligação viram links clicáveis num PDF exportado (regras puras, testáveis na JVM).
 * Só as pontas com área entram: as de página desta nota viram um salto para a página (GoTo) e as de
 * site, um endereço (URI). As voltas (marcador na margem), as quebradas e as que levam a outra nota
 * ficam de fora, porque a outra nota não está dentro do arquivo exportado.
 */
object PageLinkExport {

    /** Um link a escrever: a área [area] (espaço da página) da página [pageIndex] leva a [toPage] ou a [url]. */
    data class Placed(val pageIndex: Int, val area: Rect, val toPage: Int?, val url: String?)

    /** Os links clicáveis de [doc], página por página. */
    fun of(doc: Document): List<Placed> {
        val out = ArrayList<Placed>()
        doc.pages.forEachIndexed { i, page ->
            for (l in page.links) {
                val area = l.area ?: continue
                if (area.w <= 0.0 || area.h <= 0.0) continue
                when (val t = l.target) {
                    is LinkTarget.Here -> {
                        val to = NoteLinks.indexOf(doc, t.pageId)
                        if (to >= 0) out += Placed(i, area, to, null)
                    }
                    is LinkTarget.Site -> out += Placed(i, area, null, t.url)
                    is LinkTarget.Note -> {
                        // Uma ligação para outra nota que, na verdade, aponta para esta mesma nota vira salto interno.
                        if (t.noteUuid == doc.uuid) {
                            val to = NoteLinks.indexOf(doc, t.pageId).takeIf { it >= 0 } ?: t.pageIndex
                            if (to in doc.pages.indices) out += Placed(i, area, to, null)
                        }
                    }
                }
            }
        }
        return out
    }
}

/** Editar uma ligação depois de criada (regras puras). */
object PageLinkEdit {

    /** As cores oferecidas para uma ligação (null = a cor padrão). */
    val COLORS: List<Rgba?> = listOf(
        null, Rgba(233, 84, 70), Rgba(242, 153, 52), Rgba(232, 190, 40),
        Rgba(64, 168, 96), Rgba(34, 160, 170), Rgba(140, 92, 220), Rgba(222, 86, 160), Rgba(110, 110, 110),
    )

    /** [links] com as pontas de [uuids] renomeadas para [name] e pintadas de [color], marcadas em [now]. */
    fun restyled(links: List<PageLink>, uuids: Set<String>, name: String, color: Rgba?, now: Long): List<PageLink> =
        links.map { if (it.uuid in uuids) it.copy(name = name.trim(), color = color, lastModifiedAt = now) else it }
}
