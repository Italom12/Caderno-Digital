package com.app.cadernodigital.platform

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.app.cadernodigital.core.capas.FiltroImagem
import com.app.cadernodigital.core.pal.FontFace
import com.app.cadernodigital.format.TemplatePackage
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Capas personalizadas feitas no app: fundo de cor sólida, degradê ou imagem do usuário (com
 * recorte por zoom e posição, desfoque e escurecer/clarear), formato caderno (lombada) ou plano, e
 * título/subtítulo. A capa é desenhada inteira numa imagem e guardada como modelo de capa
 * (.xtemplate com uma imagem), que entra na biblioteca e pode ir para várias notas.
 */
object CoverMaker {
    enum class Fill { SOLID, GRADIENT, IMAGE }
    /** Onde fica o título; [FREE] usa [Spec.titleX]/[Spec.titleY] (arrastado na prévia). */
    enum class TitleAt { TOP, MIDDLE, BOTTOM, FREE }

    data class Spec(
        val fill: Fill = Fill.SOLID,
        val color1: Int = 0xFF2F4858.toInt(),
        val color2: Int = 0xFF86BBD8.toInt(),
        /** Zoom do recorte da imagem, de 1 (a imagem toda cobrindo a capa) a 3. */
        val zoom: Float = 1f,
        /** Posição do recorte, de 0 a 1 em cada eixo (0,5 = centro). */
        val focusX: Float = 0.5f,
        val focusY: Float = 0.5f,
        /** De -1 (escurece) a 1 (clareia). */
        val brightness: Float = 0f,
        val blur: Boolean = false,
        val spine: Boolean = true,
        val title: String = "",
        val subtitle: String = "",
        val titleAt: TitleAt = TitleAt.TOP,
        val lightText: Boolean = true,
        val serif: Boolean = true,
        /** Filtro da imagem (P&B ou sépia) e o contraste, de -1 a 1. Só valem para o fundo de imagem. */
        val filter: FiltroImagem.Tipo = FiltroImagem.Tipo.NENHUM,
        val contrast: Float = 0f,
        /** Cor livre do título (ARGB); null usa [lightText]. */
        val titleColor: Int? = null,
        /** Fonte do título pelo nome do [FontCatalog]; null usa [serif]. */
        val font: String? = null,
        /** Centro do bloco do título com [TitleAt.FREE], de 0 a 1 em cada eixo. */
        val titleX: Float = 0.5f,
        val titleY: Float = 0.25f,
    )

    /** A capa [w]×[h] px. [image] é a foto do usuário (usada quando [Spec.fill] é IMAGE). */
    fun render(spec: Spec, w: Int, h: Int, image: Bitmap?): Bitmap {
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        when {
            spec.fill == Fill.IMAGE && image != null -> drawImage(c, spec, w, h, image, paint)
            spec.fill == Fill.GRADIENT -> {
                paint.shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), spec.color1, spec.color2, Shader.TileMode.CLAMP)
                c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
                paint.shader = null
            }
            else -> c.drawColor(spec.color1)
        }
        // Escurecer ou clarear tudo por igual.
        if (spec.brightness != 0f) {
            val a = (kotlin.math.abs(spec.brightness) * 0.65f * 255).roundToInt().coerceIn(0, 255)
            c.drawColor(if (spec.brightness < 0) Color.argb(a, 0, 0, 0) else Color.argb(a, 255, 255, 255))
        }
        val spineW = if (spec.spine) w * 0.075f else 0f
        if (spec.spine) drawSpine(c, w, h, spineW)
        drawTitle(c, spec, w, h, spineW)
        return out
    }

    private fun drawImage(c: Canvas, spec: Spec, w: Int, h: Int, image: Bitmap, paint: Paint) {
        var src = image
        if (spec.blur) {
            // Desfoque barato: reduz e amplia de novo com filtro.
            val small = Bitmap.createScaledBitmap(image, max(1, image.width / 14), max(1, image.height / 14), true)
            src = Bitmap.createScaledBitmap(small, image.width, image.height, true)
            small.recycle()
        }
        val cover = max(w.toFloat() / src.width, h.toFloat() / src.height) * spec.zoom.coerceIn(1f, 3f)
        val dw = src.width * cover
        val dh = src.height * cover
        val left = -(dw - w) * spec.focusX.coerceIn(0f, 1f)
        val top = -(dh - h) * spec.focusY.coerceIn(0f, 1f)
        val m = Matrix().apply { postScale(cover, cover); postTranslate(left, top) }
        val filtro = FiltroImagem.matriz(spec.filter, spec.contrast)
        if (filtro != null) paint.colorFilter = android.graphics.ColorMatrixColorFilter(android.graphics.ColorMatrix(filtro))
        c.drawBitmap(src, m, paint)
        paint.colorFilter = null
        if (src !== image) src.recycle()
    }

    /** A lombada: faixa mais escura à esquerda, com um brilho fino e a sombra da dobra. */
    private fun drawSpine(c: Canvas, w: Int, h: Int, sw: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.argb(70, 0, 0, 0)
        c.drawRect(0f, 0f, sw, h.toFloat(), p)
        p.shader = LinearGradient(sw, 0f, sw + w * 0.05f, 0f, Color.argb(80, 0, 0, 0), Color.argb(0, 0, 0, 0), Shader.TileMode.CLAMP)
        c.drawRect(sw, 0f, sw + w * 0.05f, h.toFloat(), p)
        p.shader = null
        p.color = Color.argb(60, 255, 255, 255)
        c.drawRect(sw - w * 0.004f, 0f, sw, h.toFloat(), p)
        // Costura: uma linha tracejada perto da borda da lombada.
        p.color = Color.argb(90, 255, 255, 255)
        p.strokeWidth = w * 0.0025f
        val dash = h * 0.012f
        var y = dash
        val x = sw * 0.72f
        while (y < h) { c.drawLine(x, y, x, (y + dash).coerceAtMost(h.toFloat()), p); y += dash * 2 }
    }

    private fun drawTitle(c: Canvas, spec: Spec, w: Int, h: Int, spineW: Float) {
        if (spec.title.isBlank() && spec.subtitle.isBlank()) return
        val area = RectF(spineW + w * 0.08f, h * 0.08f, w - w * 0.08f, h - h * 0.08f)
        val color = spec.titleColor ?: if (spec.lightText) Color.WHITE else Color.rgb(24, 24, 27)
        // Sombra só para letra clara: em letra escura ela suja mais do que ajuda.
        val shadow = Color.luminance(color) > 0.5f
        val face = if (spec.serif) Typeface.SERIF else Typeface.SANS_SERIF
        fun typeface(bold: Boolean): Typeface = spec.font?.let { id ->
            runCatching { FontCatalog.resolve(FontFace(id), bold, false).typeface }.getOrNull()
        } ?: Typeface.create(face, if (bold) Typeface.BOLD else Typeface.NORMAL)
        fun layout(text: String, size: Float, bold: Boolean): StaticLayout? {
            if (text.isBlank()) return null
            val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color
                textSize = size
                typeface = typeface(bold)
                if (shadow) setShadowLayer(size * 0.08f, 0f, size * 0.03f, Color.argb(90, 0, 0, 0))
            }
            return StaticLayout.Builder.obtain(text.trim(), 0, text.trim().length, tp, area.width().toInt().coerceAtLeast(1))
                .setAlignment(Layout.Alignment.ALIGN_CENTER).setLineSpacing(0f, 1.05f).setMaxLines(4).build()
        }
        val t = layout(spec.title, w * 0.085f, true)
        val s = layout(spec.subtitle, w * 0.042f, false)
        val gap = if (t != null && s != null) w * 0.025f else 0f
        val total = (t?.height ?: 0) + gap + (s?.height ?: 0)
        val top = when (spec.titleAt) {
            TitleAt.TOP -> area.top + h * 0.06f
            TitleAt.MIDDLE -> area.centerY() - total / 2
            TitleAt.BOTTOM -> area.bottom - total - h * 0.04f
            TitleAt.FREE -> {
                val (_, cy) = FiltroImagem.posicaoLivre(spec.titleX, spec.titleY, area.width() / w, total / h)
                cy * h - total / 2
            }
        }
        // Na posição livre o bloco anda também na horizontal, preso dentro da capa.
        val left = if (spec.titleAt == TitleAt.FREE) {
            val (cx, _) = FiltroImagem.posicaoLivre(spec.titleX, spec.titleY, area.width() / w, total / h)
            cx * w - area.width() / 2
        } else area.left
        c.save()
        c.translate(left, top)
        t?.draw(c)
        c.translate(0f, (t?.height ?: 0) + gap)
        s?.draw(c)
        c.restore()
    }

    /** Lê a imagem em [file] reduzida para no máximo [maxSide] px no lado maior, já de pé. IO. */
    fun loadImage(file: File, maxSide: Int = 2400): Bitmap? = ImageDecoder.decodeSampledFile(file.path, maxSide, maxSide)

    /**
     * Desenha a capa em [wPx]×[hPx] e grava um pacote de modelo de capa com ela; devolve o arquivo
     * do pacote (temporário, em [dir]). IO.
     */
    fun buildPackage(dir: File, spec: Spec, name: String, wPx: Int, hPx: Int, image: Bitmap?): File {
        val bmp = render(spec, wPx, hPx, image)
        val pic = File.createTempFile("capa", ".jpg", dir)
        try {
            FileOutputStream(pic).use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            bmp.recycle()
            val json = org.json.JSONObject()
                .put("xtemplate", 1).put("id", "com.app.cadernodigital.capa.${java.util.UUID.randomUUID()}")
                .put("name", name).put("license", "MIT").put("kind", "cover")
                .put("tags", org.json.JSONArray(listOf("capa")))
                .put("items", org.json.JSONArray().put(org.json.JSONObject().put("type", "image").put("src", "images/capa.jpg").put("fit", "cover")))
                .toString()
            val out = File.createTempFile("pkg", ".xtemplate", dir)
            TemplatePackage.write(out, json, listOf("images/capa.jpg" to pic))
            return out
        } finally {
            pic.delete()
        }
    }
}
