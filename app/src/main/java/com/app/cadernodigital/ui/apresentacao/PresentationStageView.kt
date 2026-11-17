package com.app.cadernodigital.ui.apresentacao

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.os.SystemClock
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import com.app.cadernodigital.core.apresentacao.PresentationInk
import kotlin.math.abs
import kotlin.math.min

/**
 * O palco da apresentação: a página inteira, centralizada no fundo preto, com o laser e a
 * caneta temporária por cima. A mesma classe serve à tela do tablet ([interactive], recebe os
 * toques) e à tela externa (só espelha o mesmo [ink]).
 */
@SuppressLint("ViewConstructor")
class PresentationStageView(
    context: Context,
    private val ink: PresentationInk,
    private val interactive: Boolean,
) : View(context) {

    var bitmap: Bitmap? = null
        set(value) { field = value; invalidate() }

    /** Navegação pedida pelo palco: -1 volta, +1 avança. */
    var onStep: (Int) -> Unit = {}
    /** Qualquer toque (para mostrar os controles de novo). */
    var onTouched: () -> Unit = {}

    private val page = RectF()
    private val bmpPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val penPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND; color = PEN_COLOR
    }
    private val trailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; color = LASER_COLOR }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val path = Path()
    private val listener: () -> Unit = { postInvalidateOnAnimation() }

    private val gestures = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent) = true
        override fun onSingleTapUp(e: MotionEvent): Boolean {
            // Terço esquerdo volta; o resto avança (como virar a página de um livro).
            onStep(if (e.x < width / 3f) -1 else 1)
            return true
        }
        override fun onFling(e1: MotionEvent?, e2: MotionEvent, vx: Float, vy: Float): Boolean {
            if (abs(vx) < abs(vy) || abs(vx) < 600f) return false
            onStep(if (vx < 0) 1 else -1)
            return true
        }
    })

    init {
        setBackgroundColor(Color.BLACK)
        isFocusable = interactive
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); ink.addListener(listener) }
    override fun onDetachedFromWindow() { ink.removeListener(listener); super.onDetachedFromWindow() }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val bmp = bitmap ?: return
        // A página inteira cabendo na tela, centralizada.
        val s = min(width / bmp.width.toFloat(), height / bmp.height.toFloat())
        val w = bmp.width * s
        val h = bmp.height * s
        page.set((width - w) / 2f, (height - h) / 2f, (width + w) / 2f, (height + h) / 2f)
        canvas.drawBitmap(bmp, null, page, bmpPaint)
        val now = SystemClock.uptimeMillis()
        ink.sweep(now)
        drawPen(canvas, now)
        drawLaser(canvas, now)
        if (ink.animating(now)) postInvalidateOnAnimation()
    }

    private fun px(x: Float) = page.left + x * page.width()
    private fun py(y: Float) = page.top + y * page.height()

    private fun drawPen(canvas: Canvas, now: Long) {
        val a = ink.penAlpha(now)
        if (a <= 0f) return
        penPaint.strokeWidth = page.width() * 0.006f
        penPaint.alpha = (a * 255).toInt()
        for (st in ink.strokes) {
            val pts = st.points
            if (pts.isEmpty()) continue
            path.reset()
            path.moveTo(px(pts[0].x), py(pts[0].y))
            if (pts.size == 1) path.lineTo(px(pts[0].x) + 0.1f, py(pts[0].y))
            for (i in 1 until pts.size) {
                // Curva pelo meio dos pontos: traço macio sem custo.
                val p0 = pts[i - 1]
                val p1 = pts[i]
                path.quadTo(px(p0.x), py(p0.y), (px(p0.x) + px(p1.x)) / 2f, (py(p0.y) + py(p1.y)) / 2f)
            }
            path.lineTo(px(pts.last().x), py(pts.last().y))
            canvas.drawPath(path, penPaint)
        }
    }

    private fun drawLaser(canvas: Canvas, now: Long) {
        val a = ink.laserAlpha(now)
        if (a <= 0f || ink.laser.isEmpty()) return
        val r = page.width() * 0.012f
        val pts = ink.laser
        for (i in 1 until pts.size) {
            val t = ink.trailAlpha(pts[i], now) * a
            if (t <= 0f) continue
            trailPaint.strokeWidth = r * (0.4f + 0.9f * t)
            trailPaint.alpha = (t * 150).toInt()
            canvas.drawLine(px(pts[i - 1].x), py(pts[i - 1].y), px(pts[i].x), py(pts[i].y), trailPaint)
        }
        val last = pts.last()
        val cx = px(last.x)
        val cy = py(last.y)
        val glow = r * 2.6f
        dotPaint.shader = RadialGradient(cx, cy, glow, intArrayOf(LASER_COLOR, LASER_COLOR and 0x00FFFFFF), floatArrayOf(0.25f, 1f), Shader.TileMode.CLAMP)
        dotPaint.alpha = (a * 255).toInt()
        canvas.drawCircle(cx, cy, glow, dotPaint)
        corePaint.alpha = (a * 230).toInt()
        canvas.drawCircle(cx, cy, r * 0.45f, corePaint)
    }

    /** Toque na tela, em coordenadas da página (0..1); fora dela fica preso na borda. */
    private fun norm(e: MotionEvent, i: Int = 0): Pair<Float, Float> {
        val w = page.width().coerceAtLeast(1f)
        val h = page.height().coerceAtLeast(1f)
        return ((e.getX(i) - page.left) / w).coerceIn(0f, 1f) to ((e.getY(i) - page.top) / h).coerceIn(0f, 1f)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (!interactive) return false
        onTouched()
        // Botão da caneta apertado: avança (o primário) ou volta (o secundário).
        if (e.actionMasked == MotionEvent.ACTION_DOWN && e.getToolType(0) == MotionEvent.TOOL_TYPE_STYLUS) {
            if (e.buttonState and MotionEvent.BUTTON_STYLUS_PRIMARY != 0) { onStep(1); return true }
            if (e.buttonState and MotionEvent.BUTTON_STYLUS_SECONDARY != 0) { onStep(-1); return true }
        }
        if (ink.mode == PresentationInk.Mode.NAVIGATE) return gestures.onTouchEvent(e)
        val t = SystemClock.uptimeMillis()
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> norm(e).let { (x, y) -> ink.down(x, y, t) }
            MotionEvent.ACTION_MOVE -> {
                for (h in 0 until e.historySize) {
                    val x = ((e.getHistoricalX(0, h) - page.left) / page.width().coerceAtLeast(1f)).coerceIn(0f, 1f)
                    val y = ((e.getHistoricalY(0, h) - page.top) / page.height().coerceAtLeast(1f)).coerceIn(0f, 1f)
                    ink.move(x, y, t)
                }
                norm(e).let { (x, y) -> ink.move(x, y, t) }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> ink.up(t)
        }
        return true
    }

    /** A caneta pairando sobre a tela move o laser, sem precisar encostar. */
    override fun onHoverEvent(e: MotionEvent): Boolean {
        if (!interactive || ink.mode != PresentationInk.Mode.LASER || e.getToolType(0) != MotionEvent.TOOL_TYPE_STYLUS) return super.onHoverEvent(e)
        val t = SystemClock.uptimeMillis()
        when (e.actionMasked) {
            MotionEvent.ACTION_HOVER_ENTER -> norm(e).let { (x, y) -> ink.down(x, y, t) }
            MotionEvent.ACTION_HOVER_MOVE -> norm(e).let { (x, y) -> ink.move(x, y, t) }
            MotionEvent.ACTION_HOVER_EXIT -> ink.up(t)
        }
        return true
    }

    override fun onGenericMotionEvent(e: MotionEvent): Boolean {
        // O botão da caneta apertado no ar também muda de página.
        if (interactive && e.actionMasked == MotionEvent.ACTION_BUTTON_PRESS && e.getToolType(0) == MotionEvent.TOOL_TYPE_STYLUS) {
            when (e.actionButton) {
                MotionEvent.BUTTON_STYLUS_PRIMARY -> { onStep(1); return true }
                MotionEvent.BUTTON_STYLUS_SECONDARY -> { onStep(-1); return true }
            }
        }
        return super.onGenericMotionEvent(e)
    }

    companion object {
        private const val LASER_COLOR = 0xFFFF2D3D.toInt()
        private const val PEN_COLOR = 0xFFFF2D7A.toInt()
    }
}
