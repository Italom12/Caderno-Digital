package com.app.cadernodigital.platform

import android.content.Context
import com.app.cadernodigital.core.model.Page
import com.app.cadernodigital.core.model.PageMargins
import com.app.cadernodigital.core.model.PageStyle
import com.app.cadernodigital.format.DocumentCodec
import java.io.File

/**
 * Aplicar uma capa a várias notas de uma vez (seleção no explorador). Cada nota é lida, ganha a
 * capa (ou troca a que tinha), é gravada num arquivo temporário, conferida (lida de volta com o mesmo
 * número de páginas) e só então substitui o arquivo original. Nada do conteúdo da nota é apagado.
 */
object CoverBatch {
    class Result(val done: Int, val failed: Int)

    /** Dá a capa [style] a cada nota em [uris]. IO. */
    fun apply(ctx: Context, uris: List<String>, style: PageStyle): Result {
        var done = 0
        var failed = 0
        for (uri in uris) if (runCatching { applyOne(ctx, uri, style) }.getOrDefault(false)) done++ else failed++
        return Result(done, failed)
    }

    private fun applyOne(ctx: Context, uri: String, style: PageStyle): Boolean {
        val app = ctx.applicationContext
        val dir = File(app.cacheDir, "capa-lote/${java.util.UUID.randomUUID()}")
        val pdfDir = File(dir, "pdf").apply { mkdirs() }
        val imgDir = File(dir, "img").apply { mkdirs() }
        try {
            runCatching { TemplateLibrary.init(app) }
            runCatching { FontCatalog.init(app) }
            val codec = DocumentCodec(AndroidImageCodec(), AndroidTextMeasurer())
            val u = android.net.Uri.parse(uri)
            val doc = app.contentResolver.openInputStream(u)?.use { codec.read(it, pdfDir, imgDir) } ?: return false
            if (doc.pages.isEmpty()) return false
            TemplateLibrary.embed(doc, style.template, imgDir)
            val first = doc.pages.first()
            if (first.cover) {
                first.style = style
            } else {
                val page = Page(first.width, first.height, style = style, margins = PageMargins(0.0, 0.0, 0.0, 0.0)).also { it.cover = true }
                doc.pages.add(0, page)
            }
            doc.lastModifiedAt = System.currentTimeMillis()
            val tmp = File(dir, "nota.tmp")
            tmp.outputStream().use { codec.write(doc, it) }
            // Confere a cópia antes de tocar no original.
            val check = File(dir, "conferir").apply { mkdirs() }
            val back = tmp.inputStream().use { codec.read(it, File(check, "pdf").apply { mkdirs() }, File(check, "img").apply { mkdirs() }) }
            if (back.pages.size != doc.pages.size) return false
            app.contentResolver.openOutputStream(u, "wt")?.use { out -> tmp.inputStream().use { it.copyTo(out) } } ?: return false
            return true
        } finally {
            dir.deleteRecursively()
        }
    }
}
