package com.app.cadernodigital.platform

import android.content.Context
import android.graphics.Bitmap
import com.app.cadernodigital.core.gallery.GalleryItem
import com.app.cadernodigital.core.gallery.GalleryKind
import com.app.cadernodigital.core.gallery.GalleryModel
import com.app.cadernodigital.core.gallery.GalleryNote
import com.app.cadernodigital.core.model.AudioItem
import com.app.cadernodigital.core.model.ImageItem
import com.app.cadernodigital.core.model.Labelled
import com.app.cadernodigital.core.model.TextItem
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

/**
 * A galeria de conteúdo: lê as notas fora da thread principal e guarda, por nota, o que achou
 * (imagens com miniatura, áudios, PDFs e links). Uma nota só é lida de novo quando o arquivo muda.
 * As miniaturas ficam no cache do app; o índice, num JSON em filesDir.
 */
object ContentGallery {
    /** Uma nota a considerar: endereço, nome mostrado e data de modificação do arquivo. */
    class Source(val uri: String, val name: String, val modified: Long)

    private const val FILE = "galeria_conteudo.json"
    private const val THUMB_PX = 320

    private fun indexFile(ctx: Context) = File(ctx.applicationContext.filesDir, FILE)
    private fun thumbDir(ctx: Context) = File(ctx.applicationContext.cacheDir, "galeria").apply { mkdirs() }

    @Synchronized
    private fun load(ctx: Context): Map<String, GalleryNote> =
        runCatching { GalleryModel.decode(indexFile(ctx).readText()) }.getOrDefault(emptyList()).associateBy { it.uri }

    @Synchronized
    private fun store(ctx: Context, notes: Collection<GalleryNote>) {
        val f = indexFile(ctx)
        val tmp = File(f.parentFile, "$FILE.tmp")
        runCatching {
            tmp.writeText(GalleryModel.encode(notes))
            if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f) }
        }
    }

    /** O que já está em cache, sem ler nada (para mostrar algo de imediato). IO. */
    fun cached(ctx: Context, sources: List<Source>): List<GalleryItem> {
        val have = load(ctx)
        return sources.flatMap { s -> have[s.uri]?.items.orEmpty() }
    }

    /**
     * Lê o que mudou desde a última vez e devolve tudo. [onProgress] recebe (feitas, total) das
     * notas que precisaram ser lidas. Notas bloqueadas ficam de fora. IO.
     */
    fun scan(ctx: Context, sources: List<Source>, onProgress: (Int, Int) -> Unit = { _, _ -> }): List<GalleryItem> {
        val have = load(ctx)
        val visible = sources.filter { s -> runCatching { !com.app.cadernodigital.security.AppLock.isMarked(ctx, s.uri) }.getOrDefault(true) }
        val stale = visible.filter { s -> have[s.uri]?.lastModifiedAt != s.modified }
        val out = HashMap<String, GalleryNote>()
        visible.forEach { s -> have[s.uri]?.takeIf { it.lastModifiedAt == s.modified }?.let { out[s.uri] = it } }
        stale.forEachIndexed { k, s ->
            onProgress(k, stale.size)
            val items = runCatching { read(ctx, s) }.getOrDefault(emptyList())
            out[s.uri] = GalleryNote(have[s.uri]?.uuid ?: java.util.UUID.randomUUID().toString(), s.uri, s.modified, items)
        }
        onProgress(stale.size, stale.size)
        // Miniaturas de notas que sumiram ou mudaram não são mais usadas.
        val used = out.values.flatMap { n -> n.items.mapNotNull { it.thumb } }.toSet()
        thumbDir(ctx).listFiles()?.forEach { if (it.path !in used) it.delete() }
        store(ctx, out.values)
        return visible.flatMap { out[it.uri]?.items.orEmpty() }
    }

    /** O conteúdo de uma nota, página por página. IO. */
    private fun read(ctx: Context, s: Source): List<GalleryItem> {
        val loaded = StoredNotes.read(ctx, s.uri) ?: return emptyList()
        loaded.use { l ->
            val doc = l.doc
            val out = ArrayList<GalleryItem>()
            if (doc.pdfFile != null) out += GalleryItem(GalleryKind.PDF, s.uri, s.name, 0, s.name)
            doc.pages.forEachIndexed { p, page ->
                page.items.forEachIndexed { i, item ->
                    when (item) {
                        is ImageItem -> thumb(ctx, item, "${s.uri}|${s.modified}|$p|$i")?.let { out += GalleryItem(GalleryKind.IMAGE, s.uri, s.name, p, "", it) }
                        is AudioItem -> out += GalleryItem(GalleryKind.AUDIO, s.uri, s.name, p, item.name, durationMs = item.audio.durationMs)
                        else -> Unit
                    }
                    val text = (item as? TextItem)?.text ?: (item as? Labelled)?.label?.text
                    if (!text.isNullOrBlank()) GalleryModel.linksIn(text).forEach { out += GalleryItem(GalleryKind.LINK, s.uri, s.name, p, it) }
                }
            }
            // O texto corrido não diz em que página cai; o link leva à primeira.
            StoredNotes.flowParagraphs(l).forEach { para -> GalleryModel.linksIn(para).forEach { out += GalleryItem(GalleryKind.LINK, s.uri, s.name, 0, it) } }
            return out.distinctBy { listOf(it.kind, it.page, it.label, it.thumb) }
        }
    }

    private fun thumb(ctx: Context, item: ImageItem, id: String): String? {
        val name = MessageDigest.getInstance("SHA-1").digest(id.toByteArray()).take(10).joinToString("") { "%02x".format(it) } + ".jpg"
        val f = File(thumbDir(ctx), name)
        if (f.isFile) return f.path
        val bmp = ImageDecoder.decodeSampledFile(item.image.file.path, THUMB_PX, THUMB_PX) ?: return null
        return runCatching {
            FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.JPEG, 82, it) }
            f.path
        }.getOrNull().also { bmp.recycle() }
    }
}
