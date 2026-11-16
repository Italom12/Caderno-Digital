package com.app.cadernodigital.ui.home

import com.app.cadernodigital.core.util.DocumentKind
import com.app.cadernodigital.platform.DocMetaStore
import com.app.cadernodigital.ui.BrowseEntry
import com.app.cadernodigital.ui.Editor
import com.app.cadernodigital.ui.TrashItem

/** Tipo de documento como a tela inicial mostra. */
enum class DocType { CADERNO, PDF, TELA }

/** Um documento do caderno com o que a tela inicial precisa saber dele. */
class HomeDoc(val entry: BrowseEntry, val type: DocType, val pages: Int, val folder: String?, val progress: com.app.cadernodigital.platform.ReadingProgress.Entry? = null)

/** O retrato do caderno usado pelas abas Notas, Armazenamento e IA. */
class HomeData(
    val docs: List<HomeDoc>,
    val folderCount: Int,
    val trash: List<TrashItem>,
    val cacheBytes: Long,
) {
    val byRecent: List<HomeDoc> get() = docs.sortedByDescending { it.entry.modified }
    /** As notas lidas por último, com a página onde pararam. */
    val continueReading: List<HomeDoc> get() = docs.filter { it.progress != null && it.type != DocType.TELA }.sortedByDescending { it.progress!!.at }.take(8)
    fun bytesOf(t: DocType): Long = docs.filter { it.type == t }.sumOf { it.entry.size }
    val trashBytes: Long get() = trash.sumOf { it.entry.size }
    fun editedSince(ms: Long): Int = docs.count { it.entry.modified >= ms }
    val pages: Int get() = docs.sumOf { it.pages }
}

/** Lê a pasta do caderno inteira (com subpastas), a lixeira e o cache. IO. */
fun loadHomeData(editor: Editor, root: String): HomeData {
    val rootId = editor.browseRootDocId(root)
    val tree = editor.filesUnder(root, rootId, recursive = true)
    val docs = tree.files.filter { DocumentKind.ofName(it.name) != null }.map { e ->
        val meta: DocMetaStore.Meta? = runCatching { editor.docMetaFor(e) }.getOrNull()
        val type = when {
            DocumentKind.ofName(e.name) == DocumentKind.CANVAS -> DocType.TELA
            meta?.pdf == true -> DocType.PDF
            else -> DocType.CADERNO
        }
        // Notas soltas na pasta principal não mostram nome de pasta.
        HomeDoc(e, type, meta?.pages ?: 0, tree.folderNames[e.parentDocId].takeIf { e.parentDocId != rootId }, editor.readingProgress(e.documentUri))
    }
    val trash = runCatching { editor.listTrash(root) }.getOrDefault(emptyList())
    return HomeData(docs, (tree.folderNames.size - 1).coerceAtLeast(0), trash, runCatching { editor.thumbnailCacheBytes() }.getOrDefault(0L))
}

/** "1,2 GB", "340 MB", "12 KB". */
fun formatBytes(b: Long): String = when {
    b >= 1L shl 30 -> String.format(java.util.Locale("pt", "BR"), "%.1f GB", b / (1L shl 30).toDouble())
    b >= 1L shl 20 -> String.format(java.util.Locale("pt", "BR"), "%.0f MB", b / (1L shl 20).toDouble())
    b >= 1L shl 10 -> String.format(java.util.Locale("pt", "BR"), "%.0f KB", b / (1L shl 10).toDouble())
    else -> "$b B"
}
