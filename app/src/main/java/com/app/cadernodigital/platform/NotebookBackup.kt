package com.app.cadernodigital.platform

import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import org.json.JSONObject
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Cópia de segurança do caderno: um .zip com todas as notas e pastas (na mesma estrutura), as cores
 * guardadas em cada pasta e um arquivo de informações. A restauração JUNTA com o que já existe:
 * só no backup → adiciona; só no aparelho → mantém; nos dois → fica a versão modificada por último.
 * Nada do aparelho é apagado. A lixeira não entra no backup.
 */
object NotebookBackup {
    const val INFO = "caderno-backup.json"
    private const val FILES = "arquivos/"
    private const val SIDECAR = ".xnote"
    private const val COLORS = "colors.json"
    private const val TRASH = "trash"

    /** Diferença mínima (ms) para uma versão contar como mais nova; zip guarda horas de 2 em 2 s. */
    private const val CLOCK_SLACK_MS = 2000L

    class Info(val created: Long, val device: String, val files: Int, val bytes: Long)
    class Result(val added: Int, val updated: Int, val kept: Int)

    private class Child(val id: String, val name: String, val dir: Boolean, val modified: Long, val size: Long)

    private fun isNote(name: String) = name.endsWith(".xnote", true) || name.endsWith(".xcanvas", true)

    /** O uuid gravado no manifesto de uma nota, ou null (nota antiga ou arquivo ilegível). */
    internal fun uuidOf(input: InputStream): String? = runCatching {
        ZipInputStream(input.buffered()).use { z ->
            while (true) {
                val e = z.nextEntry ?: return@use null
                if (e.name == "manifest.json") {
                    // O uuid fica no começo do manifesto; basta ler um pedaço, sem carregar as páginas.
                    val head = ByteArray(4096)
                    var n = 0
                    while (n < head.size) {
                        val r = z.read(head, n, head.size - n)
                        if (r <= 0) break
                        n += r
                    }
                    return@use Regex("\"uuid\"\\s*:\\s*\"([^\"]+)\"").find(String(head, 0, n, Charsets.UTF_8))?.groupValues?.get(1)
                }
            }
            @Suppress("UNREACHABLE_CODE") null
        }
    }.getOrNull()

    private fun uuidOfDoc(context: Context, tree: Uri, id: String): String? =
        runCatching { context.contentResolver.openInputStream(DocumentsContract.buildDocumentUriUsingTree(tree, id))?.use { uuidOf(it) } }.getOrNull()

    private fun children(context: Context, tree: Uri, parentId: String): List<Child> {
        val uri = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentId)
        val cols = arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE, Document.COLUMN_LAST_MODIFIED, Document.COLUMN_SIZE)
        val out = ArrayList<Child>()
        context.contentResolver.query(uri, cols, null, null, null)?.use { c ->
            while (c.moveToNext()) {
                out += Child(
                    c.getString(0), c.getString(1) ?: continue, c.getString(2) == Document.MIME_TYPE_DIR,
                    if (c.isNull(3)) 0L else c.getLong(3), if (c.isNull(4)) 0L else c.getLong(4),
                )
            }
        }
        return out
    }

    /** Grava o backup de [treeUri] em [out]. [progress] recebe (feitos, total). Devolve o resumo. IO. */
    fun write(context: Context, treeUri: String, out: OutputStream, progress: (Int, Int) -> Unit = { _, _ -> }): Info {
        val tree = Uri.parse(treeUri)
        val root = DocumentsContract.getTreeDocumentId(tree)
        // Primeiro a lista inteira, para o progresso saber o total.
        val files = ArrayList<Pair<String, Child>>()
        val dirs = ArrayList<String>()
        fun walk(id: String, path: String, top: Boolean) {
            for (c in children(context, tree, id)) {
                val rel = path + c.name
                if (c.dir) {
                    // A lixeira (dentro do .xnote da pasta principal) fica de fora.
                    if (!top || c.name != SIDECAR) {
                        dirs += "$rel/"
                        walk(c.id, "$rel/", false)
                    } else {
                        dirs += "$rel/"
                        for (s in children(context, tree, c.id)) {
                            if (s.dir && s.name == TRASH) continue
                            if (s.dir) { dirs += "$rel/${s.name}/"; walk(s.id, "$rel/${s.name}/", false) } else files += "$rel/${s.name}" to s
                        }
                    }
                } else files += rel to c
            }
        }
        walk(root, "", true)
        var bytes = 0L
        val uuids = JSONObject()
        for ((rel, c) in files) if (isNote(c.name)) uuidOfDoc(context, tree, c.id)?.let { uuids.put(rel, it) }
        ZipOutputStream(out.buffered(1 shl 16)).use { zip ->
            val now = System.currentTimeMillis()
            zip.putNextEntry(ZipEntry(INFO))
            zip.write(
                JSONObject().put("formato", 2).put("criado", now).put("aparelho", "${Build.MANUFACTURER} ${Build.MODEL}")
                    .put("arquivos", files.size).put("bytes", files.sumOf { it.second.size }).put("uuids", uuids)
                    .toString().toByteArray(Charsets.UTF_8),
            )
            zip.closeEntry()
            // As notas rápidas (ficam no app, não na pasta do caderno). Backups antigos não têm esta entrada.
            runCatching { QuickNotesStore.exportBytes(context) }.getOrNull()?.let { quick ->
                zip.putNextEntry(ZipEntry(QuickNotesStore.BACKUP_ENTRY))
                zip.write(quick)
                zip.closeEntry()
            }
            for (d in dirs) {
                zip.putNextEntry(ZipEntry(FILES + d))
                zip.closeEntry()
            }
            val buf = ByteArray(1 shl 16)
            files.forEachIndexed { i, (rel, c) ->
                val e = ZipEntry(FILES + rel).apply { if (c.modified > 0) time = c.modified }
                zip.putNextEntry(e)
                runCatching {
                    context.contentResolver.openInputStream(DocumentsContract.buildDocumentUriUsingTree(tree, c.id))?.use { input ->
                        while (true) {
                            val n = input.read(buf)
                            if (n <= 0) break
                            zip.write(buf, 0, n)
                            bytes += n
                        }
                    }
                }
                zip.closeEntry()
                progress(i + 1, files.size)
            }
        }
        return Info(System.currentTimeMillis(), "${Build.MANUFACTURER} ${Build.MODEL}", files.size, bytes)
    }

    /** Lê só as informações do backup (sem restaurar). Null se não for um backup do Caderno Digital. IO. */
    fun peek(input: InputStream): Info? {
        ZipInputStream(input.buffered()).use { zip ->
            while (true) {
                val e = zip.nextEntry ?: return null
                if (e.name == INFO) {
                    val o = JSONObject(zip.readBytes().toString(Charsets.UTF_8))
                    return Info(o.optLong("criado"), o.optString("aparelho"), o.optInt("arquivos"), o.optLong("bytes"))
                }
            }
        }
    }

    /**
     * Junta o backup [input] com o caderno em [treeUri]. Arquivos que faltam são criados; os que
     * existem só são trocados se a versão do backup for mais nova; as cores das pastas se somam
     * (as do aparelho valem quando as duas têm cor para a mesma nota). Nada é apagado. IO.
     */
    fun merge(context: Context, treeUri: String, input: InputStream, progress: (Int) -> Unit = {}): Result {
        val tree = Uri.parse(treeUri)
        val root = DocumentsContract.getTreeDocumentId(tree)
        val dirCache = HashMap<String, String>().apply { put("", root) }
        var added = 0
        var updated = 0
        var kept = 0
        var seenInfo = false

        fun dirFor(path: String): String {
            dirCache[path]?.let { return it }
            val parentPath = path.trimEnd('/').substringBeforeLast('/', "").let { if (it.isEmpty()) "" else "$it/" }
            val parent = dirFor(parentPath)
            val name = path.trimEnd('/').substringAfterLast('/')
            val found = children(context, tree, parent).firstOrNull { it.dir && it.name == name }?.id
            val id = found ?: DocumentsContract.createDocument(
                context.contentResolver, DocumentsContract.buildDocumentUriUsingTree(tree, parent), Document.MIME_TYPE_DIR, name,
            )?.let { DocumentsContract.getDocumentId(it) } ?: error("Não foi possível criar a pasta $name")
            dirCache[path] = id
            return id
        }

        // Todas as notas do aparelho por uuid (só as que têm um uuid só: cópias idênticas ficam de fora).
        class Here(val id: String, val modified: Long)
        val byUuid = HashMap<String, Here?>()
        fun index(id: String) {
            for (c in children(context, tree, id)) {
                if (c.dir) { if (c.name != SIDECAR) index(c.id) }
                else if (isNote(c.name)) uuidOfDoc(context, tree, c.id)?.let { u -> byUuid[u] = if (byUuid.containsKey(u)) null else Here(c.id, c.modified) }
            }
        }
        index(root)

        ZipInputStream(input.buffered(1 shl 16)).use { zip ->
            // O arquivo de informações vem primeiro: sem ele, nada é gravado.
            if (zip.nextEntry?.name != INFO) error("Este arquivo não é um backup do Caderno Digital.")
            val info = runCatching { JSONObject(zip.readBytes().toString(Charsets.UTF_8)) }.getOrNull() ?: JSONObject()
            val backupUuids = info.optJSONObject("uuids") ?: JSONObject()
            seenInfo = true
            var n = 0
            while (true) {
                val e = zip.nextEntry ?: break
                // Notas rápidas: juntam pelo uuid (fica a mais nova), sem apagar nada do aparelho.
                if (e.name == QuickNotesStore.BACKUP_ENTRY) { runCatching { QuickNotesStore.mergeBackup(context, zip.readBytes()) }; continue }
                if (!e.name.startsWith(FILES)) continue
                val rel = e.name.removePrefix(FILES)
                // Proteção contra caminhos que tentam sair da pasta do caderno.
                if (rel.isEmpty() || rel.split('/').any { it == ".." }) continue
                if (e.isDirectory) { dirFor(rel); continue }
                val folderPath = rel.substringBeforeLast('/', "").let { if (it.isEmpty()) "" else "$it/" }
                val name = rel.substringAfterLast('/')
                val parent = dirFor(folderPath)
                val sameName = children(context, tree, parent).firstOrNull { !it.dir && it.name == name }
                // A mesma nota pelo uuid, mesmo que tenha sido renomeada ou mudado de pasta.
                val uuid = backupUuids.optString(rel).takeIf { it.isNotEmpty() }
                val twin = uuid?.let { byUuid[it] }
                val sameNameUuid = if (uuid != null && sameName != null && isNote(name)) uuidOfDoc(context, tree, sameName.id) else null
                val existing: Child? = when {
                    twin != null -> Child(twin.id, name, false, twin.modified, 0)
                    // Nome igual mas outra nota (uuid diferente): as duas ficam; a do backup entra com outro nome.
                    sameName != null && uuid != null && sameNameUuid != null && sameNameUuid != uuid -> null
                    else -> sameName
                }
                val target = if (existing == null && sameName != null) restoredName(name) else name
                when {
                    name == COLORS && folderPath.endsWith("$SIDECAR/") && existing != null -> {
                        // Cores: soma as do backup às do aparelho, sem trocar as que já existem.
                        val uri = DocumentsContract.buildDocumentUriUsingTree(tree, existing.id)
                        val mine = runCatching { context.contentResolver.openInputStream(uri)?.use { JSONObject(it.readBytes().toString(Charsets.UTF_8)) } }.getOrNull() ?: JSONObject()
                        val theirs = runCatching { JSONObject(zip.readBytes().toString(Charsets.UTF_8)) }.getOrNull() ?: JSONObject()
                        val mc = mine.optJSONObject("colors") ?: JSONObject()
                        val tc = theirs.optJSONObject("colors") ?: JSONObject()
                        var changed = false
                        for (k in tc.keys()) if (!mc.has(k)) { mc.put(k, tc.get(k)); changed = true }
                        if (changed) context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(mine.put("colors", mc).toString().toByteArray(Charsets.UTF_8)) }
                    }
                    existing == null -> {
                        val made = DocumentsContract.createDocument(
                            context.contentResolver, DocumentsContract.buildDocumentUriUsingTree(tree, parent), "application/octet-stream", target,
                        ) ?: continue
                        context.contentResolver.openOutputStream(made, "wt")?.use { zip.copyTo(it, 1 shl 16) }
                        added++
                    }
                    e.time > existing.modified + CLOCK_SLACK_MS -> {
                        context.contentResolver.openOutputStream(DocumentsContract.buildDocumentUriUsingTree(tree, existing.id), "wt")?.use { zip.copyTo(it, 1 shl 16) }
                        updated++
                    }
                    else -> kept++
                }
                progress(++n)
            }
        }
        check(seenInfo)
        return Result(added, updated, kept)
    }

    /** "Aula.xnote" → "Aula (restaurada).xnote". */
    internal fun restoredName(name: String): String {
        val dot = name.lastIndexOf('.')
        return if (dot <= 0) "$name (restaurada)" else name.substring(0, dot) + " (restaurada)" + name.substring(dot)
    }
}
