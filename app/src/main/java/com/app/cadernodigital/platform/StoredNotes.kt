package com.app.cadernodigital.platform

import android.content.Context
import android.graphics.Bitmap
import com.app.cadernodigital.core.export.TextExport
import com.app.cadernodigital.core.geometry.Rect
import com.app.cadernodigital.core.model.Document
import com.app.cadernodigital.core.model.Labelled
import com.app.cadernodigital.core.model.PageLayers
import com.app.cadernodigital.core.model.Rgba
import com.app.cadernodigital.core.model.Rooms
import com.app.cadernodigital.core.model.TextItem
import com.app.cadernodigital.core.model.insets
import com.app.cadernodigital.core.model.resolvedPageColor
import com.app.cadernodigital.core.model.sourceHeight
import com.app.cadernodigital.core.model.sourceWidth
import com.app.cadernodigital.core.pdf.MarkupPainter
import com.app.cadernodigital.core.text.FlowLayout
import com.app.cadernodigital.core.text.FlowPainter
import com.app.cadernodigital.core.text.PageBox
import com.app.cadernodigital.format.DocumentCodec
import java.io.Closeable
import java.io.File
import kotlin.math.roundToInt

/**
 * Notas guardadas lidas e desenhadas fora do editor: para os widgets, o papel de parede, a notificação
 * e as exportações em imagem, texto, Word e PowerPoint. Funciona mesmo com o app fechado (o widget
 * se atualiza sozinho), por isso não usa o editor aberto. Cada leitura usa uma pasta temporária
 * própria, apagada no [Loaded.close].
 */
object StoredNotes {

    /** Uma nota lida: o documento e a pasta temporária com o PDF e as imagens dele. */
    class Loaded(val doc: Document, private val dir: File) : Closeable {
        val pageCount: Int get() = doc.pages.size
        override fun close() { dir.deleteRecursively() }
    }

    @Volatile private var ready = false

    private fun ensureInit(ctx: Context) {
        if (ready) return
        synchronized(this) {
            if (ready) return
            runCatching { FontCatalog.init(ctx) }
            runCatching { TemplateLibrary.init(ctx) }
            ready = true
        }
    }

    /** Lê a nota em [uri]; null se não der para ler (ou se for uma tela infinita). IO. */
    fun read(ctx: Context, uri: String): Loaded? {
        ensureInit(ctx)
        val dir = File(ctx.applicationContext.filesDir, "notas_avulsas/${java.util.UUID.randomUUID()}")
        val pdfDir = File(dir, "pdf").apply { mkdirs() }
        val imgDir = File(dir, "img").apply { mkdirs() }
        val codec = DocumentCodec(AndroidImageCodec(), AndroidTextMeasurer())
        val doc = runCatching {
            ctx.contentResolver.openInputStream(android.net.Uri.parse(uri))?.use { codec.read(it, pdfDir, imgDir) }
        }.getOrNull()
        if (doc == null || doc.pages.isEmpty()) { dir.deleteRecursively(); return null }
        return Loaded(doc, dir)
    }

    /** Apaga o que leituras interrompidas deixaram para trás (chamado de vez em quando). */
    fun purgeLeftovers(ctx: Context) {
        val root = File(ctx.applicationContext.filesDir, "notas_avulsas")
        val old = System.currentTimeMillis() - 6 * 3_600_000L
        root.listFiles()?.filter { it.lastModified() < old }?.forEach { it.deleteRecursively() }
    }

    /** A página [index] desenhada com [heightPx] de altura (largura na proporção dela), sem filtros de leitura. */
    fun renderPage(loaded: Loaded, index: Int, heightPx: Int): Bitmap? = runCatching {
        val doc = loaded.doc
        val page = doc.pages.getOrNull(index) ?: return null
        val i = page.insets(doc)
        val cover = Rect(-i.left, -i.top, i.left + page.width + i.right, i.top + page.height + i.bottom)
        val scale = heightPx.coerceAtLeast(1) / cover.h
        val w = (cover.w * scale).roundToInt().coerceIn(1, 8000)
        val h = (cover.h * scale).roundToInt().coerceIn(1, 8000)
        val surface = AndroidRasterSurface.create(w, h)
        surface.fill(page.resolvedPageColor(doc, null) ?: Rgba(255, 255, 255))
        val r = surface.renderer()
        r.scale(scale, scale)
        r.translate(-cover.left, -cover.top)
        TemplateLibrary.paint(r, doc, page, cover, cover, maxOf(1.0, maxOf(w, h) / 300.0) / scale)
        doc.pdfFile?.let { file ->
            runCatching {
                PdfSource.create(file)?.let { src ->
                    page.pdfKey?.let { pi ->
                        val sw = page.sourceWidth
                        val sh = page.sourceHeight
                        src.renderPage(pi, (sw * scale).toInt().coerceAtLeast(1), (sh * scale).toInt().coerceAtLeast(1), markups = page.markups)?.let { bg ->
                            Rooms.drawBanded(r, bg, Rect(0.0, 0.0, sw, sh), page.rooms, sw, sh)
                            bg.recycle()
                        }
                    }
                    src.close()
                }
            }
        }
        if (page.pdfPage == null) MarkupPainter.paint(r, page.markups, doc.dpi / 72.0)
        val items = ArrayList(page.items)
        PageLayers.paint(items, {
            if (!doc.flow.isEmpty) runCatching {
                val firstFlowPage = if (doc.pages.size > 1 && doc.pages[0].cover) 1 else 0
                val frame = FlowLayout(AndroidTextMeasurer(), MathRendering.Blocking)
                    .layout(doc.flow, doc.pages.map { PageBox(it.sourceWidth, it.sourceHeight) }, doc.dpi, throughPage = index, firstPage = firstFlowPage)
                FlowPainter.paintPage(r, frame, index, Rect(0.0, 0.0, page.width, page.height))
            }
        }) { it.paint(r) }
        surface.bitmap
    }.getOrNull()

    /** O texto corrido da nota, um item por parágrafo. */
    fun flowParagraphs(loaded: Loaded): List<String> = loaded.doc.flow.paragraphs.map { it.plainText() }

    /** O texto de cada página: caixas de texto e rótulos de formas, mais o texto do PDF quando a página vem de um. IO. */
    fun pageTexts(loaded: Loaded): List<TextExport.PageText> {
        val doc = loaded.doc
        val src = doc.pdfFile?.let { runCatching { PdfSource.create(it) }.getOrNull() }
        try {
            return doc.pages.map { page ->
                val typed = page.items.mapNotNull { item ->
                    (item as? TextItem)?.text?.takeIf { it.isNotBlank() } ?: (item as? Labelled)?.label?.text?.takeIf { it.isNotBlank() }
                }
                val pdfText = page.pdfKey?.let { key -> src?.let { s -> runCatching { s.searchText(key)?.text }.getOrNull() } }.orEmpty()
                TextExport.PageText(typed, pdfText)
            }
        } finally {
            runCatching { src?.close() }
        }
    }

    /** O nome da nota sem a extensão, como o explorador mostra. */
    fun displayName(ctx: Context, uri: String): String? = runCatching {
        ctx.contentResolver.query(android.net.Uri.parse(uri), arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()?.let { com.app.cadernodigital.core.util.DocumentKind.stripSuffix(it) }
}
