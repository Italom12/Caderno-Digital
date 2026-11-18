package com.app.cadernodigital.platform.midia

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.app.cadernodigital.core.geometry.Rect
import com.app.cadernodigital.core.infinite.InfiniteDocument
import com.app.cadernodigital.core.midia.ImagensSoltas
import com.app.cadernodigital.core.midia.Videos
import com.app.cadernodigital.core.model.Document
import com.app.cadernodigital.core.model.ImageData
import com.app.cadernodigital.core.model.ImageItem
import com.app.cadernodigital.core.model.Page
import com.app.cadernodigital.core.model.Rgba
import com.app.cadernodigital.core.model.VideoData
import com.app.cadernodigital.format.CanvasCodec
import com.app.cadernodigital.platform.AndroidImageCodec
import com.app.cadernodigital.platform.AndroidRasterSurface
import com.app.cadernodigital.platform.AndroidTextMeasurer
import com.app.cadernodigital.platform.FontCatalog
import com.app.cadernodigital.platform.ImageDecoder
import java.io.Closeable
import java.io.File
import kotlin.math.roundToInt

/**
 * A parte de arquivos das funções de mídia: notas feitas de imagens, cartões de vídeo (cópia do
 * vídeo + miniatura do primeiro quadro) e telas infinitas lidas e desenhadas fora do editor (para o
 * histórico de versões e a apresentação). Tudo aqui é IO: chame fora da thread principal.
 */
object MidiaArquivos {

    // ---------------- Notas feitas de imagens ----------------

    /**
     * Põe uma imagem de [imagens] por página em [doc] (que já vem com as páginas de uma nota nova),
     * centralizada e inteira; acrescenta páginas do mesmo tamanho se faltarem e tira as que sobrarem.
     * As imagens que não dão para ler ficam de fora. False se nenhuma entrou.
     */
    fun encherComImagens(doc: Document, imagens: List<File>): Boolean {
        val codec = AndroidImageCodec()
        val modelo = doc.pages.firstOrNull() ?: return false
        var usadas = 0
        for (f in imagens) {
            val size = codec.probeFile(f.path) ?: continue
            if (size.width <= 0 || size.height <= 0) continue
            val turn = ImageDecoder.exifTurn(f.path)
            val (iw, ih) = if (turn % 180 != 0) size.height to size.width else size.width to size.height
            val page = doc.pages.getOrNull(usadas) ?: Page(modelo.width, modelo.height, style = modelo.style).also { doc.pages.add(it) }
            val rect = ImagensSoltas.encaixe(iw.toDouble(), ih.toDouble(), page.width, page.height)
            page.items.add(ImageItem(ImageData(f, size.width, size.height), rect, orientation = turn))
            usadas++
        }
        if (usadas == 0) return false
        while (doc.pages.size > usadas) doc.pages.removeAt(doc.pages.lastIndex)
        return true
    }

    // ---------------- Cartões de vídeo ----------------

    sealed interface Video {
        /** O cartão pronto: a miniatura ([poster], com o botão e a duração), o tamanho dela e o vídeo copiado. */
        class Ok(val poster: File, val w: Int, val h: Int, val video: VideoData, val grande: Boolean) : Video
        object Demais : Video
        object Ilegivel : Video
    }

    /** O tamanho do arquivo em [uri], ou -1 se o provedor não disser. */
    fun tamanho(ctx: Context, uri: Uri): Long = runCatching {
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else -1L
        } ?: -1L
    }.getOrDefault(-1L)

    fun nome(ctx: Context, uri: Uri): String? = runCatching {
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    /**
     * Copia o vídeo de [uri] para [dir] (a pasta temporária das imagens da nota) e faz a miniatura do
     * primeiro quadro com o botão de tocar e a duração desenhados nela. O vídeo nunca é recodificado.
     */
    fun prepararVideo(ctx: Context, uri: Uri, dir: File): Video {
        val declarado = tamanho(ctx, uri)
        if (declarado > Videos.MAX_BYTES) return Video.Demais
        val ext = Videos.extensao(nome(ctx, uri), runCatching { ctx.contentResolver.getType(uri) }.getOrNull())
        val file = File.createTempFile("vid", null, dir)
        val copiado = runCatching {
            ctx.contentResolver.openInputStream(uri)?.use { input ->
                file.outputStream().use { out ->
                    val buf = ByteArray(1 shl 16)
                    var total = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        total += n
                        if (total > Videos.MAX_BYTES) return@use -1L
                        out.write(buf, 0, n)
                    }
                    total
                }
            } ?: 0L
        }.getOrDefault(0L)
        if (copiado < 0) { file.delete(); return Video.Demais }
        if (copiado == 0L) { file.delete(); return Video.Ilegivel }
        val mmr = MediaMetadataRetriever()
        try {
            mmr.setDataSource(file.path)
            val dur = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
            val frame = mmr.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            if (dur == null || frame == null) { file.delete(); return Video.Ilegivel }
            val poster = desenharPoster(frame, Videos.duracao(dur))
            frame.recycle()
            val pf = File.createTempFile("img", null, dir)
            pf.outputStream().use { poster.compress(Bitmap.CompressFormat.PNG, 92, it) }
            val w = poster.width
            val h = poster.height
            poster.recycle()
            return Video.Ok(pf, w, h, VideoData(file, ext, dur), Videos.tamanho(copiado) == Videos.Tamanho.GRANDE)
        } catch (_: Throwable) {
            file.delete()
            return Video.Ilegivel
        } finally {
            runCatching { mmr.release() }
        }
    }

    /** O primeiro quadro reduzido, com uma sombra embaixo, o botão de tocar no meio e a duração no canto. */
    private fun desenharPoster(frame: Bitmap, duracao: String): Bitmap {
        val maxLado = 960f
        val s = minOf(1f, maxLado / maxOf(frame.width, frame.height))
        val w = (frame.width * s).roundToInt().coerceAtLeast(16)
        val h = (frame.height * s).roundToInt().coerceAtLeast(16)
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawBitmap(frame, null, RectF(0f, 0f, w.toFloat(), h.toFloat()), Paint(Paint.FILTER_BITMAP_FLAG))
        val sombra = Paint().apply { shader = LinearGradient(0f, h * 0.55f, 0f, h.toFloat(), 0x00000000, 0x99000000.toInt(), Shader.TileMode.CLAMP) }
        c.drawRect(0f, h * 0.55f, w.toFloat(), h.toFloat(), sombra)
        val r = minOf(w, h) * 0.13f
        val cx = w / 2f
        val cy = h / 2f
        c.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xE6FFFFFF.toInt() })
        val tri = Path().apply {
            moveTo(cx - r * 0.32f, cy - r * 0.45f)
            lineTo(cx + r * 0.52f, cy)
            lineTo(cx - r * 0.32f, cy + r * 0.45f)
            close()
        }
        c.drawPath(tri, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF111111.toInt() })
        val texto = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = maxOf(14f, minOf(w, h) * 0.075f)
            isFakeBoldText = true
        }
        val tw = texto.measureText(duracao)
        val pad = texto.textSize * 0.45f
        val bx = w - tw - pad * 3
        val by = h - texto.textSize - pad * 3
        c.drawRoundRect(RectF(bx, by, w - pad, h - pad), texto.textSize, texto.textSize, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xB3000000.toInt() })
        c.drawText(duracao, bx + pad, h - pad - pad * 0.9f - texto.descent() * 0.2f, texto)
        return out
    }

    // ---------------- Telas infinitas fora do editor ----------------

    /** Uma tela infinita lida de um arquivo; [close] apaga as imagens temporárias dela. */
    class CanvasLido(val doc: InfiniteDocument, private val dir: File) : Closeable {
        override fun close() { dir.deleteRecursively() }
    }

    /** Lê a tela infinita em [uri] (arquivo ou documento); null se não for uma. */
    fun lerCanvas(ctx: Context, uri: Uri): CanvasLido? {
        runCatching { FontCatalog.init(ctx) }
        val dir = File(ctx.applicationContext.cacheDir, "canvas_avulso/${java.util.UUID.randomUUID()}").apply { mkdirs() }
        val codec = CanvasCodec(AndroidImageCodec(), AndroidTextMeasurer())
        val doc = runCatching { ctx.contentResolver.openInputStream(uri)?.use { codec.read(it, dir) } }.getOrNull()
        if (doc == null) { dir.deleteRecursively(); return null }
        return CanvasLido(doc, dir)
    }

    /** A área [area] do canvas desenhada em [w]×[h] px, com a cor do papel dele (branco se não tiver). */
    fun desenharArea(doc: InfiniteDocument, area: Rect, w: Int, h: Int): Bitmap {
        val surface = AndroidRasterSurface.create(w.coerceAtLeast(1), h.coerceAtLeast(1))
        surface.fill(doc.background.paperColor ?: Rgba(255, 255, 255))
        val r = surface.renderer()
        val s = minOf(w / area.w, h / area.h)
        r.translate((w - area.w * s) / 2.0, (h - area.h * s) / 2.0)
        r.scale(s, s)
        r.translate(-area.left, -area.top)
        for (item in doc.items.toList()) {
            val b = item.paintBounds()
            if (b.intersects(area)) runCatching { item.paint(r) }
        }
        return surface.bitmap
    }

    /** A miniatura de uma versão de tela infinita: o conteúdo todo, [heightPx] de altura (paisagem). */
    fun miniaturaCanvas(ctx: Context, file: File, heightPx: Int): Bitmap? {
        val c = lerCanvas(ctx, Uri.fromFile(file)) ?: return null
        return c.use {
            val b = it.doc.contentBounds()
            val h = heightPx.coerceAtLeast(16)
            val w = (h * 1.414).roundToInt()
            val area = com.app.cadernodigital.core.midia.ApresentacaoCanvas.naProporcao(
                (b?.takeIf { r -> r.w > 0 && r.h > 0 } ?: Rect(0.0, 0.0, 100.0, 100.0)).let { r -> r.outset(maxOf(r.w, r.h) * 0.05) },
                w.toDouble() / h,
            )
            desenharArea(it.doc, area, w, h)
        }
    }
}
