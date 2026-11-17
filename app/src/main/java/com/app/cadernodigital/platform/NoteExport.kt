package com.app.cadernodigital.platform

import android.content.Context
import android.graphics.Bitmap
import com.app.cadernodigital.R
import com.app.cadernodigital.core.export.OfficeFiles
import com.app.cadernodigital.core.export.TextExport
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Os formatos além do PDF: [ext] é a extensão do arquivo e [mime] o tipo dele. */
enum class ExportFormat(val ext: String, val mime: String, val usesImages: Boolean) {
    PNG("png", "image/png", true),
    JPG("jpg", "image/jpeg", true),
    TXT("txt", "text/plain", false),
    MD("md", "text/markdown", false),
    DOCX("docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", true),
    PPTX("pptx", "application/vnd.openxmlformats-officedocument.presentationml.presentation", true),
}

/**
 * Exporta notas guardadas como imagens (uma por página; várias vão num zip), texto (.txt/.md),
 * Word (.docx) ou PowerPoint (.pptx), uma nota ou várias de uma vez (num zip). Tudo no aparelho.
 */
object NoteExport {

    /** Altura das páginas desenhadas: maior na qualidade máxima, menor no arquivo compacto. */
    private fun heightPx(compact: Boolean) = if (compact) 1600 else 2800

    /** O resultado de uma nota: o arquivo pronto e o nome sugerido (com extensão) e o tipo dele. */
    class Result(val file: File, val fileName: String, val mime: String)

    /**
     * Exporta a nota [uri] (chamada [stem]) para um arquivo temporário em [dir]. [progress] recebe
     * (feitas, total) em páginas; [cancel] interrompe. Null quando não deu certo ou foi cancelado. IO.
     */
    fun exportOne(
        ctx: Context, uri: String, stem: String, format: ExportFormat, compact: Boolean, dir: File,
        progress: (Int, Int) -> Unit, cancel: () -> Boolean,
    ): Result? {
        val loaded = StoredNotes.read(ctx, uri) ?: return null
        loaded.use { note ->
            val single = format.usesImages && format != ExportFormat.DOCX && format != ExportFormat.PPTX && note.pageCount == 1
            val (name, mime) = when {
                single -> "$stem.${format.ext}" to format.mime
                format == ExportFormat.PNG || format == ExportFormat.JPG -> "$stem.zip" to "application/zip"
                else -> "$stem.${format.ext}" to format.mime
            }
            val file = File(dir, safe(name))
            val ok = runCatching {
                file.outputStream().buffered().use { out -> write(ctx, note, stem, format, compact, out, single, progress, cancel) }
            }.getOrDefault(false) && !cancel()
            if (!ok) { file.delete(); return null }
            return Result(file, name, mime)
        }
    }

    /**
     * Exporta várias notas num zip só, cada uma com o seu arquivo (as imagens de cada nota numa pasta
     * com o nome dela). [skip] diz quais pular (por exemplo as bloqueadas). Devolve quantas entraram. IO.
     */
    fun exportBatch(
        ctx: Context, notes: List<Pair<String, String>>, format: ExportFormat, compact: Boolean, out: OutputStream,
        progress: (done: Int, total: Int, name: String) -> Unit, cancel: () -> Boolean,
    ): Int {
        var written = 0
        val taken = HashSet<String>()
        ZipOutputStream(out).use { zip ->
            notes.forEachIndexed { i, (uri, stem) ->
                if (cancel()) return written
                progress(i, notes.size, stem)
                val loaded = StoredNotes.read(ctx, uri) ?: return@forEachIndexed
                loaded.use { note ->
                    val base = unique(safe(stem), taken)
                    runCatching {
                        if (format == ExportFormat.PNG || format == ExportFormat.JPG) {
                            for (p in 0 until note.pageCount) {
                                if (cancel()) break
                                val bytes = pageBytes(note, p, format == ExportFormat.PNG, compact) ?: continue
                                zip.putNextEntry(ZipEntry("$base/%s-p%03d.%s".format(base, p + 1, format.ext)))
                                zip.write(bytes)
                                zip.closeEntry()
                            }
                        } else {
                            val buf = ByteArrayOutputStream()
                            write(ctx, note, stem, format, compact, buf, false, { _, _ -> }, cancel)
                            zip.putNextEntry(ZipEntry("$base.${format.ext}"))
                            buf.writeTo(zip)
                            zip.closeEntry()
                        }
                        written++
                    }
                }
            }
            progress(notes.size, notes.size, "")
        }
        return written
    }

    private fun write(
        ctx: Context, note: StoredNotes.Loaded, stem: String, format: ExportFormat, compact: Boolean, out: OutputStream,
        single: Boolean, progress: (Int, Int) -> Unit, cancel: () -> Boolean,
    ): Boolean {
        val total = note.pageCount
        when (format) {
            ExportFormat.TXT, ExportFormat.MD -> {
                val labels = TextExport.Labels(ctx.getString(R.string.extras_export_page_n), ctx.getString(R.string.extras_export_recognized))
                val text = TextExport.build(stem, StoredNotes.flowParagraphs(note), StoredNotes.pageTexts(note), labels, format == ExportFormat.MD)
                out.write(text.toByteArray(Charsets.UTF_8))
                progress(total, total)
            }
            ExportFormat.PNG, ExportFormat.JPG -> {
                val png = format == ExportFormat.PNG
                if (single) {
                    out.write(pageBytes(note, 0, png, compact) ?: return false)
                    progress(1, 1)
                } else {
                    ZipOutputStream(out).let { zip ->
                        for (p in 0 until total) {
                            if (cancel()) return false
                            progress(p, total)
                            val bytes = pageBytes(note, p, png, compact) ?: continue
                            zip.putNextEntry(ZipEntry("%s-p%03d.%s".format(safe(stem), p + 1, format.ext)))
                            zip.write(bytes)
                            zip.closeEntry()
                        }
                        zip.finish()
                    }
                    progress(total, total)
                }
            }
            ExportFormat.DOCX, ExportFormat.PPTX -> {
                val texts = if (format == ExportFormat.DOCX) StoredNotes.pageTexts(note) else emptyList()
                val flow = StoredNotes.flowParagraphs(note).filter { it.isNotBlank() }
                val pages = ArrayList<OfficeFiles.PageImage>()
                for (p in 0 until total) {
                    if (cancel()) return false
                    progress(p, total)
                    // Fotos e escrita: JPEG no modo compacto, PNG na qualidade máxima.
                    val bmp = StoredNotes.renderPage(note, p, heightPx(compact) * 2 / 3) ?: continue
                    val bytes = encode(bmp, !compact, compact)
                    var text = texts.getOrNull(p)?.let { TextExport.pageLines(it) }.orEmpty()
                    if (p == 0 && flow.isNotEmpty() && format == ExportFormat.DOCX) text = (flow + listOfNotNull(text.takeIf { it.isNotBlank() })).joinToString("\n")
                    pages += OfficeFiles.PageImage(bytes, bmp.width, bmp.height, !compact, text)
                    bmp.recycle()
                }
                if (format == ExportFormat.DOCX) OfficeFiles.writeDocx(out, stem, pages) else OfficeFiles.writePptx(out, stem, pages)
                progress(total, total)
            }
        }
        return true
    }

    private fun pageBytes(note: StoredNotes.Loaded, index: Int, png: Boolean, compact: Boolean): ByteArray? {
        val bmp = StoredNotes.renderPage(note, index, heightPx(compact)) ?: return null
        return try { encode(bmp, png, compact) } finally { bmp.recycle() }
    }

    private fun encode(bmp: Bitmap, png: Boolean, compact: Boolean): ByteArray = ByteArrayOutputStream().also { o ->
        if (png) bmp.compress(Bitmap.CompressFormat.PNG, 100, o)
        else bmp.compress(Bitmap.CompressFormat.JPEG, if (compact) 80 else 92, o)
    }.toByteArray()

    /** [name] sem os caracteres que um nome de arquivo não aceita. */
    fun safe(name: String): String =
        buildString { for (c in name) append(if (c in "/\\:*?\"<>|" || c < ' ') '_' else c) }.trim().ifBlank { "nota" }

    private fun unique(stem: String, taken: MutableSet<String>): String {
        var n = stem
        var i = 2
        while (!taken.add(n.lowercase())) n = "$stem (${i++})"
        return n
    }
}
