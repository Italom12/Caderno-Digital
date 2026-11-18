package com.app.cadernodigital.platform

import com.app.cadernodigital.core.model.Document
import com.app.cadernodigital.core.model.PageLinkExport
import com.app.cadernodigital.core.pdf.PageFrame
import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSInteger
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.interactive.action.PDActionGoTo
import com.tom_roush.pdfbox.pdmodel.interactive.action.PDActionURI
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationLink
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageFitDestination

/**
 * Os pontos de ligação da nota como links clicáveis no PDF exportado: um salto (GoTo) para a página
 * de destino ou um endereço (URI) para os sites. Sem borda: a área já aparece como a pessoa desenhou.
 */
internal object PdfPageLinks {

    /**
     * Escreve os links de [doc] em [out], cujas páginas são as de [doc] na mesma ordem; [frameOf] diz
     * onde cada página foi desenhada. Uma falha num link não derruba a exportação.
     */
    fun write(doc: Document, out: PDDocument, frameOf: (Int) -> PageFrame?) {
        val placed = runCatching { PageLinkExport.of(doc) }.getOrDefault(emptyList())
        if (placed.isEmpty()) return
        val count = out.numberOfPages
        for (p in placed) runCatching {
            if (p.pageIndex >= count) return@runCatching
            val frame = frameOf(p.pageIndex) ?: return@runCatching
            val page = out.getPage(p.pageIndex)
            val box = frame.toUser(p.area)
            val link = PDAnnotationLink()
            link.rectangle = PDRectangle(box.left.toFloat(), box.top.toFloat(), box.w.toFloat(), box.h.toFloat())
            link.border = COSArray().apply { repeat(3) { add(COSInteger.ZERO) } }
            val to = p.toPage
            if (to != null) {
                if (to >= count) return@runCatching
                link.action = PDActionGoTo().apply { destination = PDPageFitDestination().apply { setPage(out.getPage(to)) } }
            } else {
                val url = p.url ?: return@runCatching
                link.action = PDActionURI().apply { uri = url }
                link.contents = url
            }
            val annots = page.annotations
            annots.add(link)
            page.annotations = annots
        }
    }
}
