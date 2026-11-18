package com.app.cadernodigital.platform.loja

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import com.app.cadernodigital.core.loja.Desenho
import kotlin.math.cos
import kotlin.math.sin

/**
 * Os adesivos próprios do projeto, desenhados por código (formas simples em [Canvas]), sem
 * nenhuma imagem de terceiros. Cada um sai num PNG transparente de [LADO] px.
 */
object AdesivosDesenhados {
    const val LADO = 320

    /** O adesivo [d] desenhado; null para uma forma desconhecida. */
    fun desenhar(d: Desenho, lado: Int = LADO): Bitmap? {
        val bmp = Bitmap.createBitmap(lado, lado, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val s = lado / 100f
        c.scale(s, s)
        val cor = d.cor ?: Color.rgb(73, 80, 87)
        val ok = when (d.forma) {
            "estrela" -> { estrela(c, cor); true }
            "coracao" -> { coracao(c, cor); true }
            "check" -> { circuloComTraco(c, cor) { p -> p.moveTo(30f, 52f); p.lineTo(44f, 66f); p.lineTo(72f, 36f) }; true }
            "exclamacao" -> { circuloComSinal(c, cor, "!"); true }
            "interrogacao" -> { circuloComSinal(c, cor, "?"); true }
            "seta" -> { seta(c, cor); true }
            "lampada" -> { lampada(c, cor); true }
            "relogio" -> { relogio(c, cor); true }
            "bandeira" -> { bandeira(c, cor); true }
            "alvo" -> { alvo(c, cor); true }
            "sol" -> { sol(c, cor); true }
            "nuvem" -> { nuvem(c, cor, 50f); true }
            "chuva" -> { chuva(c, cor); true }
            "lua" -> { lua(c, cor); true }
            "arcoiris" -> { arcoIris(c); true }
            "feliz" -> { carinha(c, cor, 1); true }
            "neutro" -> { carinha(c, cor, 0); true }
            "triste" -> { carinha(c, cor, -1); true }
            "etiqueta" -> { etiqueta(c, cor, d.texto.orEmpty()); true }
            else -> false
        }
        if (!ok) { bmp.recycle(); return null }
        return bmp
    }

    private fun cheio(cor: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cor; style = Paint.Style.FILL }

    private fun traco(cor: Int, largura: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = cor; style = Paint.Style.STROKE; strokeWidth = largura
        strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }

    /** Borda branca grossa em volta da forma, como um adesivo recortado. */
    private fun comBorda(c: Canvas, p: Path, cor: Int) {
        c.drawPath(p, traco(Color.WHITE, 7f))
        c.drawPath(p, cheio(cor))
        c.drawPath(p, traco(escurecer(cor, 0.75f), 1.6f))
    }

    private fun escurecer(cor: Int, f: Float) =
        Color.rgb((Color.red(cor) * f).toInt(), (Color.green(cor) * f).toInt(), (Color.blue(cor) * f).toInt())

    private fun clarear(cor: Int, f: Float) = Color.rgb(
        (Color.red(cor) + (255 - Color.red(cor)) * f).toInt(),
        (Color.green(cor) + (255 - Color.green(cor)) * f).toInt(),
        (Color.blue(cor) + (255 - Color.blue(cor)) * f).toInt(),
    )

    private fun estrela(c: Canvas, cor: Int) {
        val p = Path()
        for (i in 0 until 10) {
            val r = if (i % 2 == 0) 42f else 18f
            val a = Math.toRadians(-90.0 + i * 36.0)
            val x = 50f + r * cos(a).toFloat()
            val y = 53f + r * sin(a).toFloat()
            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        p.close()
        comBorda(c, p, cor)
    }

    private fun coracao(c: Canvas, cor: Int) {
        val p = Path().apply {
            moveTo(50f, 86f)
            cubicTo(14f, 62f, 8f, 40f, 18f, 26f)
            cubicTo(28f, 12f, 46f, 16f, 50f, 32f)
            cubicTo(54f, 16f, 72f, 12f, 82f, 26f)
            cubicTo(92f, 40f, 86f, 62f, 50f, 86f)
            close()
        }
        comBorda(c, p, cor)
        c.drawOval(RectF(24f, 28f, 34f, 38f), cheio(clarear(cor, 0.6f)))
    }

    private fun circulo(c: Canvas, cor: Int) {
        comBorda(c, Path().apply { addCircle(50f, 50f, 40f, Path.Direction.CW) }, cor)
    }

    private fun circuloComTraco(c: Canvas, cor: Int, desenho: (Path) -> Unit) {
        circulo(c, cor)
        c.drawPath(Path().also(desenho), traco(Color.WHITE, 9f))
    }

    private fun circuloComSinal(c: Canvas, cor: Int, sinal: String) {
        circulo(c, cor)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 58f; textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        c.drawText(sinal, 50f, 70f, p)
    }

    private fun seta(c: Canvas, cor: Int) {
        val p = Path().apply {
            moveTo(10f, 40f); lineTo(56f, 40f); lineTo(56f, 22f); lineTo(90f, 50f)
            lineTo(56f, 78f); lineTo(56f, 60f); lineTo(10f, 60f); close()
        }
        comBorda(c, p, cor)
    }

    private fun lampada(c: Canvas, cor: Int) {
        val bulbo = Path().apply {
            addCircle(50f, 40f, 28f, Path.Direction.CW)
            addRect(38f, 56f, 62f, 72f, Path.Direction.CW)
        }
        comBorda(c, bulbo, cor)
        c.drawRoundRect(RectF(37f, 72f, 63f, 88f), 4f, 4f, cheio(Color.rgb(134, 142, 150)))
        c.drawLine(40f, 78f, 60f, 78f, traco(Color.WHITE, 1.6f))
        c.drawLine(40f, 83f, 60f, 83f, traco(Color.WHITE, 1.6f))
        c.drawArc(RectF(34f, 24f, 56f, 46f), 190f, 70f, false, traco(Color.WHITE, 4f))
    }

    private fun relogio(c: Canvas, cor: Int) {
        circulo(c, cor)
        c.drawCircle(50f, 50f, 31f, cheio(Color.WHITE))
        val t = traco(escurecer(cor, 0.8f), 5f)
        c.drawLine(50f, 50f, 50f, 29f, t)
        c.drawLine(50f, 50f, 64f, 58f, t)
        for (i in 0 until 12) {
            val a = Math.toRadians(i * 30.0)
            c.drawPoint(50f + 26f * sin(a).toFloat(), 50f - 26f * cos(a).toFloat(), traco(escurecer(cor, 0.8f), 3f))
        }
    }

    private fun bandeira(c: Canvas, cor: Int) {
        c.drawLine(24f, 12f, 24f, 90f, traco(Color.WHITE, 10f))
        c.drawLine(24f, 12f, 24f, 90f, traco(Color.rgb(73, 80, 87), 5f))
        val p = Path().apply {
            moveTo(27f, 14f); cubicTo(45f, 6f, 60f, 24f, 84f, 14f)
            lineTo(84f, 54f); cubicTo(60f, 64f, 45f, 46f, 27f, 54f); close()
        }
        comBorda(c, p, cor)
    }

    private fun alvo(c: Canvas, cor: Int) {
        circulo(c, cor)
        c.drawCircle(50f, 50f, 29f, cheio(Color.WHITE))
        c.drawCircle(50f, 50f, 19f, cheio(cor))
        c.drawCircle(50f, 50f, 9f, cheio(Color.WHITE))
        c.drawCircle(50f, 50f, 4f, cheio(cor))
    }

    private fun sol(c: Canvas, cor: Int) {
        val raio = traco(cor, 6f)
        for (i in 0 until 8) {
            val a = Math.toRadians(i * 45.0)
            c.drawLine(50f + 30f * cos(a).toFloat(), 50f + 30f * sin(a).toFloat(), 50f + 44f * cos(a).toFloat(), 50f + 44f * sin(a).toFloat(), raio)
        }
        comBorda(c, Path().apply { addCircle(50f, 50f, 24f, Path.Direction.CW) }, cor)
    }

    private fun nuvem(c: Canvas, cor: Int, y: Float) {
        // A união dos círculos, para a borda contornar só o lado de fora.
        val partes = listOf(
            Path().apply { addCircle(36f, y + 4f, 16f, Path.Direction.CW) },
            Path().apply { addCircle(54f, y - 8f, 20f, Path.Direction.CW) },
            Path().apply { addCircle(70f, y + 4f, 15f, Path.Direction.CW) },
            Path().apply { addRoundRect(RectF(20f, y + 2f, 86f, y + 20f), 9f, 9f, Path.Direction.CW) },
        )
        val u = Path()
        for (pt in partes) u.op(pt, Path.Op.UNION)
        comBorda(c, u, cor)
    }

    private fun chuva(c: Canvas, cor: Int) {
        nuvem(c, Color.rgb(173, 181, 189), 38f)
        val gota = traco(cor, 5f)
        for ((x, y) in listOf(34f to 70f, 50f to 76f, 66f to 70f)) c.drawLine(x, y, x - 4f, y + 12f, gota)
    }

    private fun lua(c: Canvas, cor: Int) {
        val cheia = Path().apply { addCircle(50f, 50f, 36f, Path.Direction.CW) }
        val corte = Path().apply { addCircle(66f, 40f, 30f, Path.Direction.CW) }
        cheia.op(corte, Path.Op.DIFFERENCE)
        comBorda(c, cheia, cor)
        c.drawCircle(76f, 70f, 3f, cheio(Color.rgb(252, 196, 25)))
        c.drawCircle(84f, 22f, 2.4f, cheio(Color.rgb(252, 196, 25)))
    }

    private fun arcoIris(c: Canvas) {
        val cores = listOf(0xFFE03131, 0xFFF76707, 0xFFFCC419, 0xFF37B24D, 0xFF1C7ED6, 0xFF7048E8).map { it.toInt() }
        c.drawArc(RectF(8f, 22f, 92f, 106f), 180f, 180f, false, traco(Color.WHITE, 40f).apply { strokeCap = Paint.Cap.BUTT })
        cores.forEachIndexed { i, cor ->
            val r = 38f - i * 5.5f
            c.drawArc(RectF(50f - r, 64f - r, 50f + r, 64f + r), 180f, 180f, false, traco(cor, 6f).apply { strokeCap = Paint.Cap.BUTT })
        }
        nuvem(c, Color.WHITE, 66f)
    }

    private fun carinha(c: Canvas, cor: Int, humor: Int) {
        circulo(c, cor)
        val olho = cheio(Color.rgb(52, 58, 64))
        c.drawCircle(37f, 42f, 5f, olho)
        c.drawCircle(63f, 42f, 5f, olho)
        val boca = traco(Color.rgb(52, 58, 64), 5f)
        when {
            humor > 0 -> c.drawArc(RectF(32f, 44f, 68f, 72f), 20f, 140f, false, boca)
            humor < 0 -> c.drawArc(RectF(34f, 60f, 66f, 82f), 200f, 140f, false, boca)
            else -> c.drawLine(36f, 64f, 64f, 64f, boca)
        }
        if (humor > 0) {
            val bochecha = cheio(Color.argb(90, 240, 101, 149))
            c.drawCircle(28f, 56f, 6f, bochecha)
            c.drawCircle(72f, 56f, 6f, bochecha)
        }
    }

    private fun etiqueta(c: Canvas, cor: Int, texto: String) {
        val p = Path().apply {
            moveTo(6f, 32f); lineTo(80f, 32f); lineTo(95f, 50f); lineTo(80f, 68f); lineTo(6f, 68f); close()
        }
        comBorda(c, p, cor)
        c.drawCircle(83f, 50f, 3.2f, cheio(Color.WHITE))
        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 17f
        }
        // Encolhe o texto até caber na etiqueta.
        while (tp.textSize > 8f && tp.measureText(texto) > 66f) tp.textSize -= 0.5f
        c.drawText(texto, 42f, 50f + tp.textSize * 0.36f, tp)
    }
}
