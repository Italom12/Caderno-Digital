package com.app.cadernodigital.platform

import android.content.Context
import com.app.cadernodigital.core.model.NoteLinks
import com.app.cadernodigital.core.model.PageLink
import com.app.cadernodigital.format.DocumentCodec

/**
 * Entrega na hora uma ponta de ligação a uma nota que não está aberta: lê o arquivo, põe a ponta na
 * página e grava de volta (num arquivo temporário primeiro, para uma falha nunca estragar a nota).
 * A cópia em [LinkInbox] continua lá como reserva até a entrega dar certo; ao abrir a nota, uma
 * ponta que já está nela não entra de novo.
 */
object LinkDelivery {

    /**
     * Põe [link] na página [pageId] (ou, sem ela, a [pageIndex]) da nota em [noteUri], se ela for mesmo
     * a de uuid [noteUuid]. Devolve se gravou (ou se a ponta já estava lá). IO.
     */
    fun deliver(ctx: Context, noteUuid: String, noteUri: String, pageId: String?, pageIndex: Int, link: PageLink): Boolean = runCatching {
        if (noteUri.isBlank()) return false
        val loaded = StoredNotes.read(ctx, noteUri) ?: return false
        loaded.use { l ->
            val doc = l.doc
            if (doc.uuid != noteUuid || doc.pages.isEmpty()) return false
            // As marcações de um PDF guardam as coordenadas do PDF, que só o editor aberto sabe calcular:
            // nesses casos fica para quando a nota abrir.
            if (doc.pdfFile != null && doc.pages.any { it.markups.isNotEmpty() }) return false
            val i = NoteLinks.indexOf(doc, pageId).takeIf { it >= 0 } ?: pageIndex.coerceIn(0, doc.pages.lastIndex)
            val page = doc.pages[i]
            if (page.links.any { it.uuid == link.uuid }) return true
            if (pageId != null && page.linkId == null) page.linkId = pageId
            page.links = page.links + link
            doc.lastModifiedAt = System.currentTimeMillis()
            val tmp = java.io.File.createTempFile("ligacao", ".xnote", ctx.cacheDir)
            try {
                val codec = DocumentCodec(AndroidImageCodec(), AndroidTextMeasurer())
                java.io.FileOutputStream(tmp).use { codec.write(doc, it) }
                com.app.cadernodigital.core.util.copyOver(tmp, 64 * 1024) {
                    ctx.contentResolver.openOutputStream(android.net.Uri.parse(noteUri), "wt")
                }
            } finally {
                tmp.delete()
            }
        }
    }.getOrDefault(false)
}
