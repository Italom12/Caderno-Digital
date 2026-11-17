package com.app.cadernodigital.platform

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import com.app.cadernodigital.core.pdf.UnlockBatch
import com.app.cadernodigital.core.pdf.UnlockResult
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException

/**
 * Tira a senha de PDFs com o PdfBox (Apache 2.0), só com a senha certa: abre o original só para ler e
 * grava uma cópia sem proteção numa pasta escolhida. O original nunca é alterado e a senha não é guardada.
 */
object PdfUnlocker {

    /** Um PDF da lista: onde está e o nome que mostra. */
    class Source(val uri: Uri, val name: String)

    /** O nome que o provedor dá para [uri], ou o último pedaço do caminho. */
    fun nameOf(ctx: Context, uri: Uri): String = runCatching {
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/') ?: "documento.pdf"

    /** Todos os PDFs dentro da pasta [tree] (e das subpastas). */
    fun pdfsInTree(ctx: Context, tree: Uri): List<Source> {
        val out = ArrayList<Source>()
        val root = DocumentsContract.getTreeDocumentId(tree)
        val pending = ArrayDeque<String>().apply { add(root) }
        val cols = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
        )
        while (pending.isNotEmpty()) {
            val parent = pending.removeFirst()
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parent)
            runCatching {
                ctx.contentResolver.query(children, cols, null, null, null)?.use { c ->
                    while (c.moveToNext()) {
                        val id = c.getString(0)
                        val name = c.getString(1) ?: continue
                        val mime = c.getString(2)
                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) pending.add(id)
                        else if (UnlockBatch.isPdf(name, mime)) out += Source(DocumentsContract.buildDocumentUriUsingTree(tree, id), name)
                    }
                }
            }
        }
        return out
    }

    /** Os nomes que já existem na pasta [tree] (só o primeiro nível), para não sobrescrever nada. */
    fun namesIn(ctx: Context, tree: Uri): MutableSet<String> {
        val out = HashSet<String>()
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        runCatching {
            ctx.contentResolver.query(children, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { c ->
                while (c.moveToNext()) c.getString(0)?.let { out += it }
            }
        }
        return out
    }

    /**
     * Grava em [dest] (um arquivo do app) a cópia sem senha do PDF em [uri], aberto com [password],
     * para abrir na hora um PDF com senha. Fora da thread principal; o original não muda.
     */
    fun unlockToFile(ctx: Context, uri: Uri, password: String, dest: java.io.File): UnlockResult {
        PDFBoxResourceLoader.init(ctx.applicationContext)
        val doc = try {
            ctx.contentResolver.openInputStream(uri)?.use { input ->
                PDDocument.load(input, password, MemoryUsageSetting.setupTempFileOnly())
            } ?: return UnlockResult.FAILED
        } catch (_: InvalidPasswordException) {
            return UnlockResult.WRONG_PASSWORD
        } catch (_: Throwable) {
            return UnlockResult.FAILED
        }
        return doc.use { d ->
            val wasLocked = d.isEncrypted
            if (wasLocked) d.isAllSecurityToBeRemoved = true
            val ok = runCatching { dest.outputStream().use { d.save(it) } }.isSuccess
            when {
                !ok -> { dest.delete(); UnlockResult.FAILED }
                wasLocked -> UnlockResult.OK
                else -> UnlockResult.NOT_LOCKED
            }
        }
    }

    /**
     * Grava em [destTree] a cópia sem senha de [src], aberta com [password]. Chamar fora da thread
     * principal. [taken] são os nomes já usados na pasta (atualizado com o novo).
     */
    fun unlock(ctx: Context, src: Source, password: String, destTree: Uri, suffix: String, taken: MutableSet<String>): UnlockResult {
        PDFBoxResourceLoader.init(ctx.applicationContext)
        val doc = try {
            ctx.contentResolver.openInputStream(src.uri)?.use { input ->
                PDDocument.load(input, password, MemoryUsageSetting.setupTempFileOnly())
            } ?: return UnlockResult.FAILED
        } catch (_: InvalidPasswordException) {
            return UnlockResult.WRONG_PASSWORD
        } catch (_: Throwable) {
            return UnlockResult.FAILED
        }
        return doc.use { d ->
            val wasLocked = d.isEncrypted
            if (wasLocked) d.isAllSecurityToBeRemoved = true
            val name = UnlockBatch.unique(UnlockBatch.outputName(src.name, suffix), taken)
            val parent = DocumentsContract.buildDocumentUriUsingTree(destTree, DocumentsContract.getTreeDocumentId(destTree))
            val out = runCatching { DocumentsContract.createDocument(ctx.contentResolver, parent, "application/pdf", name) }.getOrNull()
                ?: return@use UnlockResult.FAILED
            taken += name
            val ok = runCatching { ctx.contentResolver.openOutputStream(out)?.use { d.save(it) } != null }.getOrDefault(false)
            if (!ok) {
                // Uma cópia pela metade não serve: apaga só o arquivo que este passo acabou de criar.
                runCatching { DocumentsContract.deleteDocument(ctx.contentResolver, out) }
                UnlockResult.FAILED
            } else if (wasLocked) UnlockResult.OK else UnlockResult.NOT_LOCKED
        }
    }
}
