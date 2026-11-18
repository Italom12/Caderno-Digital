package com.app.cadernodigital.platform

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.DocumentsContract
import com.app.cadernodigital.core.versoes.VersionPolicy
import org.json.JSONObject
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/**
 * Histórico de versões das notas: depois de um salvamento automático, no máximo uma cópia do
 * arquivo da nota a cada X minutos, guardada em `filesDir/versoes/<uuid da nota>/`. É cache do
 * app (sai sozinho pelos limites de quantidade e espaço); a nota do usuário nunca é tocada.
 * Restaurar cria uma cópia ao lado da nota, com outro uuid, sem sobrescrever nada.
 */
object NoteVersions {
    private const val PREFS = "caderno_versoes"
    private const val KEY_ON = "ligado"
    private const val KEY_INTERVAL = "intervalo_min"
    private const val KEY_PER_NOTE = "max_por_nota"
    private const val KEY_MB = "max_mb"
    private const val META = "nota.json"
    private const val DIR = "versoes"

    /** Uma versão guardada de uma nota. */
    class Version(val file: File, val createdAt: Long, val bytes: Long) {
        val id: String get() = file.nameWithoutExtension
    }

    /** Última versão guardada por nota, para não reler o disco a cada salvamento. */
    private val lastAt = ConcurrentHashMap<String, Long>()

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private fun root(ctx: Context) = File(ctx.applicationContext.filesDir, DIR)

    fun enabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_ON, true)
    fun setEnabled(ctx: Context, on: Boolean) = prefs(ctx).edit().putBoolean(KEY_ON, on).apply()

    fun limits(ctx: Context): VersionPolicy.Limits = prefs(ctx).let {
        VersionPolicy.Limits(it.getInt(KEY_INTERVAL, 10), it.getInt(KEY_PER_NOTE, 20), it.getInt(KEY_MB, 300).toLong() * 1024 * 1024)
    }

    fun setLimits(ctx: Context, intervalMinutes: Int, maxPerNote: Int, maxMb: Int) {
        prefs(ctx).edit().putInt(KEY_INTERVAL, intervalMinutes).putInt(KEY_PER_NOTE, maxPerNote).putInt(KEY_MB, maxMb).apply()
        prune(ctx)
    }

    /** O espaço que o histórico ocupa agora. IO. */
    fun usedBytes(ctx: Context): Long = root(ctx).walkTopDown().filter { it.isFile }.sumOf { it.length() }

    private fun safeKey(uuid: String): String = uuid.filter { it.isLetterOrDigit() || it == '-' }.ifEmpty { "nota" }

    /**
     * Chamado depois de um salvamento que deu certo de [noteUri] (nota de uuid [uuid], nome [name]).
     * Guarda uma versão se já passou o intervalo desde a última. IO; deve rodar na fila de
     * salvamentos da nota, para não copiar um arquivo no meio de outra gravação.
     */
    fun afterSave(ctx: Context, noteUri: String, uuid: String, name: String) {
        if (!enabled(ctx)) return
        val key = safeKey(uuid)
        val limits = limits(ctx)
        val now = System.currentTimeMillis()
        val dir = File(root(ctx), key)
        val last = lastAt[key] ?: versionsIn(dir).maxOfOrNull { it.createdAt }
        if (last != null) lastAt[key] = last
        if (!VersionPolicy.due(last, now, limits)) return
        dir.mkdirs()
        val ext = if (name.endsWith(".xcanvas", true) || noteUri.endsWith(".xcanvas", true)) "xcanvas" else "xnote"
        val tmp = File(dir, ".copiando")
        val ok = runCatching {
            ctx.contentResolver.openInputStream(Uri.parse(noteUri))?.use { input -> tmp.outputStream().use { input.copyTo(it, 1 shl 16) } }
                ?: return
            // Só fica uma cópia que é um arquivo de nota inteiro.
            ZipFile(tmp).use { it.getEntry("manifest.json") != null }
        }.getOrDefault(false)
        if (!ok) { tmp.delete(); return }
        val dest = File(dir, "$now.$ext")
        if (!tmp.renameTo(dest)) { tmp.delete(); return }
        lastAt[key] = now
        runCatching {
            File(dir, META).writeText(
                JSONObject().put("uuid", uuid).put("lastModifiedAt", now).put("uri", noteUri).put("nome", name).toString(),
            )
        }
        prune(ctx)
    }

    /** As versões de uma nota pelo uuid dela, da mais nova para a mais antiga. IO. */
    fun list(ctx: Context, uuid: String): List<Version> = versionsIn(File(root(ctx), safeKey(uuid))).sortedByDescending { it.createdAt }

    /** O uuid da nota em [noteUri]: pelo registro das versões (rápido) ou lendo o arquivo. IO. */
    fun uuidOf(ctx: Context, noteUri: String): String? {
        root(ctx).listFiles()?.forEach { d ->
            val meta = runCatching { JSONObject(File(d, META).readText()) }.getOrNull() ?: return@forEach
            if (meta.optString("uri") == noteUri) return meta.optString("uuid").ifEmpty { null }
        }
        return runCatching { ctx.contentResolver.openInputStream(Uri.parse(noteUri))?.use { NotebookBackup.uuidOf(it) } }.getOrNull()
    }

    private fun versionsIn(dir: File): List<Version> =
        dir.listFiles { f -> f.isFile && (f.name.endsWith(".xnote") || f.name.endsWith(".xcanvas")) }.orEmpty()
            .mapNotNull { f -> f.nameWithoutExtension.toLongOrNull()?.let { Version(f, it, f.length()) } }

    /** Apaga as versões que passam dos limites (e as miniaturas delas). */
    fun prune(ctx: Context) {
        val all = root(ctx).listFiles { f -> f.isDirectory }.orEmpty().flatMap { d ->
            versionsIn(d).map { VersionPolicy.Stored(d.name, it.file.path, it.createdAt, it.bytes) }
        }
        for (s in VersionPolicy.toPrune(all, limits(ctx))) {
            val f = File(s.id)
            f.delete()
            File(f.parentFile, f.nameWithoutExtension + ".png").delete()
        }
        // Pastas que ficaram sem versão nenhuma saem também.
        root(ctx).listFiles { f -> f.isDirectory }.orEmpty().forEach { d -> if (versionsIn(d).isEmpty()) d.deleteRecursively() }
        lastAt.clear()
    }

    /** A miniatura da primeira página de [v] (de uma tela infinita, o conteúdo todo), feita uma vez e guardada ao lado. IO. */
    fun thumbnail(ctx: Context, v: Version, heightPx: Int): Bitmap? {
        val png = File(v.file.parentFile, v.id + ".png")
        if (png.exists()) BitmapFactory.decodeFile(png.path)?.let { return it }
        val bmp = if (v.file.name.endsWith(".xcanvas")) {
            com.app.cadernodigital.platform.midia.MidiaArquivos.miniaturaCanvas(ctx, v.file, heightPx) ?: return null
        } else StoredNotes.read(ctx, Uri.fromFile(v.file).toString())?.use { StoredNotes.renderPage(it, 0, heightPx) } ?: return null
        runCatching { png.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 90, it) } }
        return bmp
    }

    /**
     * Cria ao lado da nota (na pasta [parentDocId] do caderno [treeUri]) uma cópia da versão [v]
     * chamada [fileName], com um uuid novo para ser outra nota. Devolve o uri da cópia. IO.
     */
    fun restoreAsCopy(ctx: Context, treeUri: String, parentDocId: String, v: Version, fileName: String): Uri {
        val tree = Uri.parse(treeUri)
        val parent = parentDocId.ifEmpty { DocumentsContract.getTreeDocumentId(tree) }
        val made = DocumentsContract.createDocument(
            ctx.contentResolver, DocumentsContract.buildDocumentUriUsingTree(tree, parent), "application/octet-stream", fileName,
        ) ?: error("Não foi possível criar a cópia")
        try {
            ctx.contentResolver.openOutputStream(made, "wt")?.use { out -> copyWithNewUuid(v.file, out, java.util.UUID.randomUUID().toString()) }
                ?: error("Não foi possível gravar a cópia")
        } catch (t: Throwable) {
            // A cópia pela metade é nossa (acabou de ser criada): sai para não parecer uma nota inteira.
            runCatching { DocumentsContract.deleteDocument(ctx.contentResolver, made) }
            throw t
        }
        return made
    }

    /** Copia o zip da nota trocando só o uuid no manifesto; as outras entradas vão como estão. */
    internal fun copyWithNewUuid(src: File, out: java.io.OutputStream, newUuid: String) {
        ZipFile(src).use { zip ->
            ZipOutputStream(out.buffered(1 shl 16)).use { zos ->
                for (e in zip.entries()) {
                    if (e.name == "manifest.json") {
                        val text = zip.getInputStream(e).use { it.readBytes().toString(Charsets.UTF_8) }
                        zos.putNextEntry(ZipEntry(e.name).apply { time = e.time })
                        zos.write(VersionPolicy.replaceNoteUuid(text, newUuid).toByteArray(Charsets.UTF_8))
                        zos.closeEntry()
                    } else {
                        // Mantém o método (as imagens/PDF vão guardados sem compressão, como o app espera).
                        val copy = ZipEntry(e.name).apply {
                            time = e.time
                            method = e.method
                            if (e.method == ZipEntry.STORED) { size = e.size; compressedSize = e.size; crc = e.crc }
                        }
                        zos.putNextEntry(copy)
                        zip.getInputStream(e).use { it.copyTo(zos, 1 shl 16) }
                        zos.closeEntry()
                    }
                }
            }
        }
    }
}
