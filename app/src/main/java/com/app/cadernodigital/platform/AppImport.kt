package com.app.cadernodigital.platform

import android.content.Context
import android.net.Uri
import com.app.cadernodigital.core.importer.Importers
import com.app.cadernodigital.core.quick.QuickLabel
import com.app.cadernodigital.core.quick.QuickLogic
import com.app.cadernodigital.core.quick.QuickNote
import com.app.cadernodigital.ui.Editor
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipInputStream

/**
 * Importa o que outros apps de notas exportam para uma pasta nova "Importado de …" na pasta do
 * Caderno, mantendo as subpastas de um zip. Nada que já existe é mexido: o que vem sempre é
 * acrescentado. O que já foi importado antes (mesmo título e mesmo texto) é pulado, para que
 * importar o mesmo arquivo duas vezes não duplique as notas. IO: chame fora da thread principal.
 */
object AppImport {
    class Result {
        var notes = 0
        var quick = 0
        var pdfs = 0
        var duplicates = 0
        var unsupported = 0
    }

    private const val PREFS = "caderno_importados"
    private const val MAX_ENTRY = 64L * 1024 * 1024

    /** Formatos que só o próprio app abre: pedimos para exportar como PDF. */
    private val CLOSED = setOf("sdocx", "goodnotes", "note", "nbx", "notability", "one", "onepkg")

    fun run(ctx: Context, editor: Editor, uris: List<Uri>, sourceName: String, onProgress: (String) -> Unit): Result? {
        val tree = editor.browseRoot ?: return null
        val rootId = android.provider.DocumentsContract.getTreeDocumentId(Uri.parse(tree))
        // A pasta "Importado de …" só é criada quando algo vai ser gravado nela (nada de pasta vazia).
        val folderName = ctx.getString(com.app.cadernodigital.R.string.appimport_folder_name, sourceName)
        var baseIdOrNull: String? = null
        fun baseId(): String = baseIdOrNull ?: (editor.createFolderId(tree, rootId, folderName) ?: error("pasta")).also { baseIdOrNull = it }
        val folders = HashMap<String, String>() // caminho dentro do zip -> id da pasta criada
        val seen = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val newSeen = HashSet<String>()
        val r = Result()
        val quickNotes = ArrayList<Pair<QuickNote, List<String>>>()

        fun folderFor(path: String): String {
            if (path.isBlank()) return baseId()
            folders[path]?.let { return it }
            val parent = folderFor(path.substringBeforeLast('/', ""))
            val id = editor.createFolderId(tree, parent, path.substringAfterLast('/')) ?: parent
            folders[path] = id
            return id
        }

        fun fingerprint(vararg parts: String): String {
            val md = MessageDigest.getInstance("SHA-1")
            parts.forEach { md.update(it.toByteArray(Charsets.UTF_8)); md.update(0) }
            return md.digest().joinToString("") { "%02x".format(it) }
        }

        fun textNote(n: Importers.TextNote) {
            val fp = fingerprint("t", n.title, n.markdown)
            if (seen.contains(fp) || !newSeen.add(fp)) { r.duplicates++; return }
            onProgress(n.title)
            if (editor.createMarkdownNoteFile(tree, folderFor(n.folder), n.title, n.markdown.ifBlank { " " }) != null) r.notes++
        }

        fun pdf(name: String, folder: String, bytes: ByteArray) {
            val fp = fingerprint("p", name, bytes.size.toString(), bytes.take(4096).joinToString(","))
            if (seen.contains(fp) || !newSeen.add(fp)) { r.duplicates++; return }
            onProgress(name)
            val tmp = File.createTempFile("importado", ".pdf", ctx.cacheDir)
            tmp.writeBytes(bytes)
            // O PDF é copiado para dentro da nota; o temporário pode ir embora depois.
            if (editor.createPdfNoteFile(tree, folderFor(folder), name, tmp) != null) r.pdfs++
            tmp.delete()
        }

        // Imagens soltas: fora de um zip, cada uma vira uma nota; dentro de um zip, as de uma mesma pasta
        // viram uma nota só, uma por página (juntadas até o zip acabar, em arquivos temporários).
        val tmpImgs = File(ctx.cacheDir, "importar_imagens/${java.util.UUID.randomUUID()}")
        var zipAtual: String? = null
        val imagensDoZip = LinkedHashMap<String, MutableList<Pair<String, File>>>() // pasta no zip -> (caminho, arquivo)

        fun notaDeImagens(titulo: String, folder: String, imagens: List<Pair<String, File>>) {
            if (imagens.isEmpty()) return
            val fp = fingerprint("i", titulo, *imagens.map { (n, f) -> n.substringAfterLast('/') + ":" + f.length() }.toTypedArray())
            if (seen.contains(fp) || !newSeen.add(fp)) { r.duplicates++; return }
            onProgress(titulo)
            if (editor.createImagesNoteFile(tree, folderFor(folder), titulo, imagens.map { it.second }) != null) r.notes++
        }

        fun imagem(path: String, bytes: ByteArray) {
            tmpImgs.mkdirs()
            val f = File.createTempFile("img", null, tmpImgs).apply { writeBytes(bytes) }
            if (zipAtual == null) notaDeImagens(Importers.cleanName(path), "", listOf(path to f))
            else imagensDoZip.getOrPut(path.substringBeforeLast('/', "")) { ArrayList() } += path to f
        }

        fun fecharZip() {
            val zip = zipAtual ?: return
            for ((dir, lista) in imagensDoZip) {
                val ordem = com.app.cadernodigital.core.midia.ImagensSoltas.porPasta(lista.map { it.first })[dir].orEmpty()
                val porCaminho = lista.toMap()
                val folder = Importers.cleanFolder("$dir/x")
                val titulo = folder.substringAfterLast('/').ifBlank { Importers.cleanName(zip) }
                notaDeImagens(titulo, folder, ordem.mapNotNull { c -> porCaminho[c]?.let { c to it } })
            }
            imagensDoZip.clear()
            zipAtual = null
        }

        fun file(path: String, bytes: ByteArray) {
            val name = path.substringAfterLast('/')
            val ext = name.substringAfterLast('.', "").lowercase()
            val folder = Importers.cleanFolder(path)
            val text by lazy { String(bytes, Charsets.UTF_8) }
            when (ext) {
                "json" -> Importers.keepNote(text)?.let { quickNotes += it }
                "enex" -> Importers.enex(text).forEach { textNote(it.copy(folder = folder)) }
                "md", "markdown", "txt" -> textNote(Importers.TextNote(Importers.cleanName(name), Importers.markdownBody(text), folder))
                "html", "htm" -> textNote(Importers.TextNote(Importers.cleanName(name), Importers.htmlToMarkdown(text), folder))
                "jex" -> Importers.untar(bytes).forEach { (n, b) ->
                    if (n.endsWith(".md")) Importers.joplinItem(String(b, Charsets.UTF_8))?.let { textNote(it.copy(folder = folder)) }
                }
                "docx" -> zipEntries(bytes).firstOrNull { it.first == "word/document.xml" }?.let {
                    textNote(Importers.TextNote(Importers.cleanName(name), Importers.docxText(String(it.second, Charsets.UTF_8)), folder))
                }
                "pptx" -> {
                    val slides = zipEntries(bytes).filter { Regex("ppt/slides/slide\\d+\\.xml").matches(it.first) }
                        .sortedBy { it.first.filter(Char::isDigit).toIntOrNull() ?: 0 }
                    val md = slides.mapIndexed { i, s -> "## Slide ${i + 1}\n" + Importers.slideText(String(s.second, Charsets.UTF_8)) }.joinToString("\n\n")
                    textNote(Importers.TextNote(Importers.cleanName(name), md, folder))
                }
                "pdf" -> pdf(Importers.cleanName(name), folder, bytes)
                "png", "jpg", "jpeg", "webp" -> if (com.app.cadernodigital.core.midia.ImagensSoltas.ehImagem(path) && !path.startsWith("__MACOSX/") && !name.startsWith(".")) imagem(path, bytes)
                in CLOSED -> r.unsupported++
                else -> Unit // anexos e o resto ficam de fora
            }
        }

        for (uri in uris) {
            val name = displayName(ctx, uri) ?: uri.lastPathSegment.orEmpty()
            val lower = name.lowercase()
            // Um .docx/.pptx também é um zip por dentro, mas é lido como um arquivo só.
            val isZip = lower.endsWith(".zip") || (!lower.endsWith(".docx") && !lower.endsWith(".pptx") && sniffZip(ctx, uri))
            runCatching {
                if (isZip) {
                    zipAtual = name
                    ctx.contentResolver.openInputStream(uri)?.use { input ->
                        val z = ZipInputStream(input)
                        // O Keep exporta cada nota em .json e .html: o .html fica de fora para não duplicar.
                        var e = z.nextEntry
                        val keepHtml = ArrayList<String>()
                        while (e != null) {
                            if (!e.isDirectory && e.size <= MAX_ENTRY) {
                                val path = e.name
                                val bytes = z.readBytes()
                                if (path.contains("Keep/", ignoreCase = true) && path.endsWith(".html", ignoreCase = true)) keepHtml += path
                                else file(path, bytes)
                            }
                            e = z.nextEntry
                        }
                    }
                    fecharZip()
                } else {
                    ctx.contentResolver.openInputStream(uri)?.use { file(name, it.readBytes()) }
                }
            }
            // Um zip que falhou no meio ainda vira nota com as imagens que chegaram.
            runCatching { fecharZip() }
            zipAtual = null
        }
        tmpImgs.deleteRecursively()

        // As notas do Keep viram notas rápidas, com as etiquetas criadas pelo nome.
        if (quickNotes.isNotEmpty()) {
            QuickNotesStore.update(ctx, now = true) { d ->
                val labels = d.labels.toMutableList()
                val existing = d.notes.map { fingerprint("q", it.title, it.text, it.items.joinToString("\n") { i -> i.text }) }.toHashSet()
                val add = ArrayList<QuickNote>()
                for ((n, names) in quickNotes) {
                    val fp = fingerprint("q", n.title, n.text, n.items.joinToString("\n") { it.text })
                    if (!existing.add(fp)) { r.duplicates++; continue }
                    val ids = names.map { nm ->
                        labels.firstOrNull { it.name.equals(nm, ignoreCase = true) }?.uuid
                            ?: QuickLabel(QuickLogic.newId(), nm, System.currentTimeMillis()).also { labels += it }.uuid
                    }
                    add += n.copy(labels = ids)
                    r.quick++
                }
                d.copy(notes = d.notes + add, labels = labels)
            }
        }
        seen.edit().apply { newSeen.forEach { putBoolean(it, true) } }.apply()
        return r
    }

    private fun zipEntries(bytes: ByteArray): List<Pair<String, ByteArray>> = runCatching {
        val out = ArrayList<Pair<String, ByteArray>>()
        ZipInputStream(bytes.inputStream()).use { z ->
            var e = z.nextEntry
            while (e != null) { if (!e.isDirectory) out += e.name to z.readBytes(); e = z.nextEntry }
        }
        out
    }.getOrDefault(emptyList())

    /** Se o arquivo começa como um zip ("PK"), mesmo sem a extensão. */
    private fun sniffZip(ctx: Context, uri: Uri): Boolean = runCatching {
        ctx.contentResolver.openInputStream(uri)?.use { val b = ByteArray(2); it.read(b) == 2 && b[0] == 'P'.code.toByte() && b[1] == 'K'.code.toByte() } ?: false
    }.getOrDefault(false)

    private fun displayName(ctx: Context, uri: Uri): String? = runCatching {
        ctx.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()
}
