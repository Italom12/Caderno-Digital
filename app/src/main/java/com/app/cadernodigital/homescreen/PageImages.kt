package com.app.cadernodigital.homescreen

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.DocumentsContract
import com.app.cadernodigital.core.util.DocumentKind
import com.app.cadernodigital.platform.ReadingProgress
import com.app.cadernodigital.platform.StoredNotes
import com.app.cadernodigital.security.AppLock
import com.app.cadernodigital.settings.LiveSettings
import com.app.cadernodigital.settings.SettingsRepository
import java.io.File

/** Uma nota que dá para escolher: onde está, o nome e se está bloqueada. */
class NoteChoice(val uri: String, val name: String, val modified: Long, val locked: Boolean)

/**
 * As notas e as imagens das páginas para widgets, papel de parede e notificação. As imagens ficam num
 * cache em disco, refeito só quando a nota muda (pela data de modificação do arquivo).
 */
object PageImages {

    /** A data de modificação do arquivo em [uri], que serve de versão; null se ele sumiu. IO. */
    fun stamp(ctx: Context, uri: String): Long? = runCatching {
        ctx.contentResolver.query(Uri.parse(uri), arrayOf(DocumentsContract.Document.COLUMN_LAST_MODIFIED), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getLong(0) else null
        }
    }.getOrNull()

    private fun cacheDir(ctx: Context) = File(ctx.applicationContext.filesDir, "paginas_fixadas").apply { mkdirs() }

    /**
     * A página [page] da nota [uri] com [heightPx] de altura, do cache quando a nota não mudou. Null se a
     * nota sumiu, não abre ou está bloqueada (nota bloqueada nunca aparece fora do app). IO.
     */
    fun page(ctx: Context, uri: String, page: Int, heightPx: Int): Bitmap? {
        if (AppLock.isMarked(ctx, uri)) return null
        val stamp = stamp(ctx, uri) ?: return null
        val key = Integer.toHexString("$uri#$page#$heightPx#$stamp".hashCode()) + "-" + uri.length
        val file = File(cacheDir(ctx), "$key.png")
        if (file.exists()) BitmapFactory.decodeFile(file.path)?.let { return it }
        val bmp = StoredNotes.read(ctx, uri)?.use { StoredNotes.renderPage(it, page.coerceIn(0, it.pageCount - 1), heightPx) } ?: return null
        runCatching {
            // Guarda pouco: as imagens mais antigas saem.
            cacheDir(ctx).listFiles()?.sortedByDescending { it.lastModified() }?.drop(40)?.forEach { it.delete() }
            file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        return bmp
    }

    /** Quantas páginas a nota tem (0 se não abre). IO. */
    fun pageCount(ctx: Context, uri: String): Int {
        val key = "$uri#${stamp(ctx, uri) ?: return 0}"
        counts[key]?.let { return it }
        return (StoredNotes.read(ctx, uri)?.use { it.pageCount } ?: 0).also { if (it > 0) counts[key] = it }
    }

    private val counts = java.util.concurrent.ConcurrentHashMap<String, Int>()

    /** As notas recentes que ainda existem, da mais nova para a mais antiga, com o progresso de leitura. IO. */
    fun recents(ctx: Context): List<Pair<NoteChoice, ReadingProgress.Entry?>> {
        val docs = runCatching { LiveSettings.get(SettingsRepository(ctx)).recentDocs }.getOrDefault(emptyList())
        return docs.filter { DocumentKind.ofName(it.name) == DocumentKind.NOTE }.mapNotNull { r ->
            val st = stamp(ctx, r.uri) ?: return@mapNotNull null
            NoteChoice(r.uri, DocumentKind.stripSuffix(r.name), st, AppLock.isMarked(ctx, r.uri)) to ReadingProgress.get(ctx, AppLock.keyOf(r.uri))
        }
    }

    /** Todas as notas da pasta do caderno (em todos os níveis), mais novas primeiro. IO. */
    fun allNotes(ctx: Context): List<NoteChoice> {
        val root = runCatching { LiveSettings.get(SettingsRepository(ctx)).browseRoot }.getOrNull() ?: return recents(ctx).map { it.first }
        val tree = Uri.parse(root)
        val out = ArrayList<NoteChoice>()
        val start = runCatching { DocumentsContract.getTreeDocumentId(tree) }.getOrNull() ?: return emptyList()
        val stack = ArrayDeque<String>().apply { add(start) }
        val seen = HashSet<String>()
        while (stack.isNotEmpty() && out.size < 2000) {
            val id = stack.removeLast()
            if (!seen.add(id)) continue
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, id)
            runCatching {
                ctx.contentResolver.query(children, arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE, DocumentsContract.Document.COLUMN_LAST_MODIFIED,
                ), null, null, null)?.use { c ->
                    while (c.moveToNext()) {
                        val docId = c.getString(0)
                        val name = c.getString(1) ?: continue
                        if (name.startsWith(".")) continue // pastas internas do app (lixeira, cores)
                        if (c.getString(2) == DocumentsContract.Document.MIME_TYPE_DIR) stack.add(docId)
                        else if (DocumentKind.ofName(name) == DocumentKind.NOTE) {
                            val uri = DocumentsContract.buildDocumentUriUsingTree(tree, docId).toString()
                            out += NoteChoice(uri, DocumentKind.stripSuffix(name), c.getLong(3), AppLock.isMarked(ctx, uri))
                        }
                    }
                }
            }
        }
        return out.sortedByDescending { it.modified }
    }
}
