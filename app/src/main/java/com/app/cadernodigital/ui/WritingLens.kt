package com.app.cadernodigital.ui

import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.cadernodigital.R
import com.app.cadernodigital.canvas.WritingLensMath
import com.app.cadernodigital.core.geometry.Pt
import com.app.cadernodigital.core.geometry.Rect
import com.app.cadernodigital.core.pal.Pen
import com.app.cadernodigital.core.pal.Renderer
import com.app.cadernodigital.ui.icons.XnotesIcons
import com.app.cadernodigital.ui.theme.LocalPalette
import com.app.cadernodigital.ui.theme.toComposeColor

/** Um traço escrito na caixa da lupa, em pixels da caixa, para a prévia nítida enquanto a janela não muda. */
class LensRun(val points: List<Offset>, val color: Color, val width: Float)

/**
 * O estado da lupa de escrita de uma nota com páginas: aberta ou não, a janela da página que ela
 * amplia (coordenadas de conteúdo), o quanto amplia, o avanço automático e a imagem ampliada da
 * janela. Nada disso é salvo na nota: a tinta escrita na caixa entra na página como qualquer traço,
 * com o mesmo desfazer.
 */
class WritingLensState {
    var open by mutableStateOf(false)
    var widthFrac by mutableStateOf(WritingLensMath.DEFAULT_WIDTH_FRAC)
    var autoAdvance by mutableStateOf(true)
    var window by mutableStateOf<Rect?>(null)
    var pageIndex = -1
    var snapshot by mutableStateOf<ImageBitmap?>(null)
    val runs = mutableStateListOf<LensRun>()
    val live = mutableStateListOf<Offset>()
    var liveColor by mutableStateOf(Color.Black)
    var liveWidth by mutableStateOf(2f)
    var boxW = 0
    var boxH = 0
    /** Altura (px) que o painel da lupa cobre no rodapé da tela da nota. */
    var coverPx by mutableIntStateOf(0)
    /** Verdadeiro enquanto a imagem ampliada é tirada, para a moldura da janela não sair nela. */
    var hideFrame = false
    internal val handler = Handler(Looper.getMainLooper())
    internal var pendingAdvance: Runnable? = null

    fun toggle() {
        open = !open
        if (!open) reset()
    }

    internal fun reset() {
        window = null
        pageIndex = -1
        snapshot = null
        runs.clear()
        live.clear()
        pendingAdvance?.let { handler.removeCallbacks(it) }
        pendingAdvance = null
    }
}

/** A moldura da janela na página, desenhada pelo controlador por cima do conteúdo (coordenadas da tela). */
internal fun paintLensFrame(r: Renderer, editor: Editor, lens: WritingLensState) {
    if (lens.hideFrame) return
    val win = lens.window ?: return
    val st = editor.state
    val a = st.contentToViewport(Pt(win.x, win.y))
    val b = st.contentToViewport(Pt(win.right, win.bottom))
    val color = st.palette.accent
    r.fillRect(Rect(a.x, a.y, b.x - a.x, b.y - a.y), color.scaleAlpha(0.06))
    r.strokeRect(Rect(a.x, a.y, b.x - a.x, b.y - a.y), Pen(color, 1.6, cosmetic = true))
}

/**
 * A lupa de escrita: uma faixa ampliada no rodapé da nota. O que se escreve nela (com a caneta)
 * vai para a janela marcada na página, em tamanho pequeno, pelo mesmo caminho da tinta normal;
 * ao chegar perto do fim da faixa, a janela avança sozinha e, no fim da linha, desce para a próxima.
 * Tem a sua própria barra: fechar, desfazer, voltar, avançar, nova linha, ampliar e avanço automático.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun WritingLens(editor: Editor) {
    val lens = editor.writingLens
    if (!lens.open || !editor.noteOpen) return
    val palette = LocalPalette.current

    DisposableEffect(lens) {
        editor.controller.lensOverlay = { r -> paintLensFrame(r, editor, lens) }
        onDispose {
            editor.controller.lensOverlay = null
            lens.pendingAdvance?.let { lens.handler.removeCallbacks(it) }
            editor.view.requestRender()
        }
    }
    // Virou a página: a janela recomeça na página nova.
    LaunchedEffect(editor.pageIndex) {
        if (lens.window != null && lens.pageIndex != editor.state.currentPageIndex()) {
            lens.reset()
            ensureWindow(editor, lens)
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val boxHeight = (maxHeight * 0.28f).coerceIn(140.dp, 280.dp)
        val shape = RoundedCornerShape(24.dp)
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 12.dp, vertical = 12.dp)
                .widthIn(max = 1100.dp)
                .fillMaxWidth()
                .onSizeChanged { lens.coverPx = it.height + (12 * editor.state.devicePxPerDp).toInt() }
                .clip(shape)
                .background(palette.surface.toComposeColor())
                .border(1.dp, palette.border.toComposeColor(), shape),
        ) {
            LensBar(editor, lens)
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(boxHeight)
                    .onSizeChanged {
                        val changed = it.width != lens.boxW || it.height != lens.boxH
                        lens.boxW = it.width
                        lens.boxH = it.height
                        if (changed) {
                            lens.window?.let { w -> lens.window = resized(editor, lens, w) }
                            ensureWindow(editor, lens)
                        }
                    }
                    .pointerInteropFilter { ev -> forward(editor, lens, ev) },
            ) {
                val accent = palette.accent.toComposeColor()
                val dim = palette.textDim.toComposeColor()
                Canvas(Modifier.fillMaxSize()) {
                    val snap = lens.snapshot
                    if (snap != null) drawImage(snap) else drawRect(palette.bg.toComposeColor())
                    // A linha de base e o ponto em que a janela avança.
                    val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 10f))
                    drawLine(dim.copy(alpha = 0.35f), Offset(0f, size.height * 0.72f), Offset(size.width, size.height * 0.72f), 1.5f, pathEffect = dash)
                    val ax = size.width * WritingLensMath.ADVANCE_AT.toFloat()
                    drawLine(accent.copy(alpha = if (lens.autoAdvance) 0.55f else 0.2f), Offset(ax, 0f), Offset(ax, size.height), 2f, pathEffect = dash)
                    for (run in lens.runs) drawRun(this, run.points, run.color, run.width)
                    if (lens.live.isNotEmpty()) drawRun(this, lens.live, lens.liveColor, lens.liveWidth)
                }
            }
        }
    }
}

private fun drawRun(scope: androidx.compose.ui.graphics.drawscope.DrawScope, pts: List<Offset>, color: Color, width: Float) {
    if (pts.isEmpty()) return
    if (pts.size == 1) {
        scope.drawCircle(color, width / 2f, pts[0])
        return
    }
    val path = Path().apply {
        moveTo(pts[0].x, pts[0].y)
        for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y)
    }
    scope.drawPath(path, color, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

@Composable
private fun LensBar(editor: Editor, lens: WritingLensState) {
    val palette = LocalPalette.current
    // Rolável: no celular os botões não cabem numa linha só.
    Row(
        Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        LensButton(XnotesIcons.close, stringResource(R.string.lens_close)) { lens.toggle() }
        Text(
            stringResource(R.string.lens_title),
            color = palette.text.toComposeColor(),
            fontSize = 13.sp,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(start = 2.dp, end = 8.dp),
        )
        LensButton(XnotesIcons.undo, stringResource(R.string.undo), enabled = editor.canUndo) {
            editor.undo()
            if (lens.runs.isNotEmpty()) lens.runs.removeAt(lens.runs.lastIndex)
            refreshSoon(editor, lens)
        }
        LensButton(XnotesIcons.prev, stringResource(R.string.lens_back)) { moveWindow(editor, lens) { p, w -> WritingLensMath.back(p, w) } }
        LensButton(XnotesIcons.next, stringResource(R.string.lens_next)) { moveWindow(editor, lens) { p, w -> WritingLensMath.advance(p, w) } }
        LensButton(XnotesIcons.arrowDown, stringResource(R.string.lens_new_line)) { moveWindow(editor, lens) { p, w -> WritingLensMath.newLine(p, w) } }
        LensButton(XnotesIcons.zoomOut, stringResource(R.string.lens_zoom_out)) { zoom(editor, lens, 1.2) }
        LensButton(XnotesIcons.zoomIn, stringResource(R.string.lens_zoom_in)) { zoom(editor, lens, 1 / 1.2) }
        val autoBg = if (lens.autoAdvance) palette.text.toComposeColor() else Color.Transparent
        val autoFg = if (lens.autoAdvance) palette.bg.toComposeColor() else palette.textDim.toComposeColor()
        Box(
            Modifier
                .clip(CircleShape)
                .background(autoBg)
                .border(1.dp, palette.border.toComposeColor(), CircleShape)
                .clickable { lens.autoAdvance = !lens.autoAdvance }
                .padding(horizontal = 12.dp, vertical = 6.dp),
        ) { Text(stringResource(R.string.lens_auto), color = autoFg, fontSize = 12.sp, maxLines = 1, softWrap = false) }
    }
}

@Composable
private fun LensButton(icon: ImageVector, description: String, enabled: Boolean = true, onClick: () -> Unit) {
    val palette = LocalPalette.current
    val tint = if (enabled) palette.text else palette.textDim.scaleAlpha(0.5)
    Box(
        Modifier.size(36.dp).clip(CircleShape).clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, description, tint = tint.toComposeColor(), modifier = Modifier.size(20.dp)) }
}

/** Abre a janela na página atual se ainda não há uma (ou se a página dela sumiu). */
private fun ensureWindow(editor: Editor, lens: WritingLensState) {
    if (lens.boxW <= 0 || lens.boxH <= 0) return
    val st = editor.state
    val page = st.pageRects.getOrNull(lens.pageIndex)
    if (lens.window != null && page != null) return
    val pi = st.currentPageIndex()
    val pr = st.pageRects.getOrNull(pi) ?: return
    val (w, h) = WritingLensMath.windowSize(pr, lens.widthFrac, lens.boxH.toDouble() / lens.boxW)
    lens.pageIndex = pi
    lens.window = WritingLensMath.start(pr, st.visibleContentRect().y, w, h)
    afterMove(editor, lens)
}

private fun resized(editor: Editor, lens: WritingLensState, win: Rect): Rect {
    val pr = editor.state.pageRects.getOrNull(lens.pageIndex) ?: return win
    val (w, h) = WritingLensMath.windowSize(pr, lens.widthFrac, lens.boxH.toDouble() / lens.boxW.coerceAtLeast(1))
    return WritingLensMath.resize(pr, win, w, h)
}

private fun zoom(editor: Editor, lens: WritingLensState, factor: Double) {
    lens.widthFrac = (lens.widthFrac * factor).coerceIn(WritingLensMath.MIN_WIDTH_FRAC, WritingLensMath.MAX_WIDTH_FRAC)
    val win = lens.window ?: return ensureWindow(editor, lens)
    lens.window = resized(editor, lens, win)
    afterMove(editor, lens)
}

private fun moveWindow(editor: Editor, lens: WritingLensState, step: (Rect, Rect) -> Rect) {
    val win = lens.window ?: return ensureWindow(editor, lens)
    val pr = editor.state.pageRects.getOrNull(lens.pageIndex) ?: return
    lens.window = step(pr, win)
    afterMove(editor, lens)
}

/** A janela mudou: some a prévia antiga, a página rola para a janela ficar à vista acima da lupa e a imagem é refeita. */
private fun afterMove(editor: Editor, lens: WritingLensState) {
    lens.runs.clear()
    reveal(editor, lens)
    editor.view.requestRender()
    takeSnapshot(editor, lens)
    refreshSoon(editor, lens)
}

/** Rola a nota para a janela ficar visível entre o topo e o painel da lupa (quando a rolagem permite). */
private fun reveal(editor: Editor, lens: WritingLensState) {
    val win = lens.window ?: return
    val st = editor.state
    val margin = 16.0 * st.devicePxPerDp
    val top = st.contentToViewport(Pt(win.x, win.y))
    val bottom = st.contentToViewport(Pt(win.right, win.bottom))
    val limit = st.viewportH - lens.coverPx - margin
    val dy = when {
        bottom.y > limit -> bottom.y - limit
        top.y < st.insetTop + margin -> top.y - (st.insetTop + margin)
        else -> 0.0
    }
    val left = st.insetLeft + margin
    val right = st.viewportW - st.insetRight - margin
    val dx = when {
        bottom.x > right -> bottom.x - right
        top.x < left -> top.x - left
        else -> 0.0
    }
    if (dx != 0.0 || dy != 0.0) st.scrollBy(dx, dy)
}

/** Refaz a imagem ampliada daqui a pouco, quando o cache da página já tem a tinta nova. */
private fun refreshSoon(editor: Editor, lens: WritingLensState) {
    lens.handler.postDelayed({ if (lens.open) takeSnapshot(editor, lens) }, 350)
    lens.handler.postDelayed({ if (lens.open) takeSnapshot(editor, lens) }, 1200)
}

/** Desenha a janela da página, ampliada, numa imagem do tamanho da caixa da lupa. */
private fun takeSnapshot(editor: Editor, lens: WritingLensState) {
    val win = lens.window ?: return
    val w = lens.boxW
    val h = lens.boxH
    if (w <= 0 || h <= 0 || editor.view.width <= 0) return
    val st = editor.state
    val k = (w / (win.w * st.zoom)).toFloat()
    val tl = st.contentToViewport(Pt(win.x, win.y))
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = android.graphics.Canvas(bmp)
    c.scale(k, k)
    c.translate(-tl.x.toFloat(), -tl.y.toFloat())
    lens.hideFrame = true
    try {
        editor.view.draw(c)
    } catch (_: RuntimeException) {
        // Uma página que não desenha em software só deixa a prévia sem fundo.
    } finally {
        lens.hideFrame = false
    }
    lens.snapshot = bmp.asImageBitmap()
}

/**
 * Leva um toque da caixa para a tela da nota, na janela, com a escala certa, e guarda a prévia.
 * Só a caneta escreve na lupa (o dedo também, quando "desenhar com o dedo" está ligado).
 */
private fun forward(editor: Editor, lens: WritingLensState, ev: MotionEvent): Boolean {
    val win = lens.window ?: return true
    if (lens.boxW <= 0) return true
    val tool = ev.getToolType(0)
    val pen = tool == MotionEvent.TOOL_TYPE_STYLUS || tool == MotionEvent.TOOL_TYPE_ERASER
    if (!pen && !editor.controller.fingerDraws) return true
    val st = editor.state
    val k = (win.w * st.zoom / lens.boxW).toFloat()
    val tl = st.contentToViewport(Pt(win.x, win.y))
    val m = Matrix().apply {
        setScale(k, k)
        postTranslate(tl.x.toFloat(), tl.y.toFloat())
    }
    val copy = MotionEvent.obtain(ev)
    copy.transform(m)
    try {
        editor.view.input?.invoke(copy)
    } finally {
        copy.recycle()
    }
    val inks = editor.controller.tool.isStroke && tool != MotionEvent.TOOL_TYPE_ERASER
    when (ev.actionMasked) {
        MotionEvent.ACTION_DOWN -> {
            lens.pendingAdvance?.let { lens.handler.removeCallbacks(it) }
            lens.pendingAdvance = null
            lens.live.clear()
            if (inks) {
                val cfg = editor.controller.configFor(editor.controller.tool)
                lens.liveColor = (cfg.colorOverride ?: editor.controller.inkColor).toComposeColor()
                lens.liveWidth = (cfg.baseWidth * lens.boxW / win.w).toFloat().coerceAtLeast(1.5f)
                lens.live.add(Offset(ev.x, ev.y))
            }
        }
        MotionEvent.ACTION_MOVE -> if (inks && lens.live.isNotEmpty()) {
            for (i in 0 until ev.historySize) lens.live.add(Offset(ev.getHistoricalX(0, i), ev.getHistoricalY(0, i)))
            lens.live.add(Offset(ev.x, ev.y))
        }
        MotionEvent.ACTION_UP -> {
            val maxX = lens.live.maxOfOrNull { it.x } ?: ev.x
            if (lens.live.isNotEmpty()) lens.runs.add(LensRun(lens.live.toList(), lens.liveColor, lens.liveWidth))
            lens.live.clear()
            refreshSoon(editor, lens)
            if (lens.autoAdvance && inks && WritingLensMath.shouldAdvance((maxX / lens.boxW).toDouble())) {
                val r = Runnable {
                    lens.pendingAdvance = null
                    moveWindow(editor, lens) { p, w -> WritingLensMath.advance(p, w) }
                }
                lens.pendingAdvance = r
                lens.handler.postDelayed(r, ADVANCE_DELAY_MS)
            }
        }
        MotionEvent.ACTION_CANCEL -> lens.live.clear()
    }
    return true
}

/** Espera depois de levantar a caneta antes de avançar: um pingo no "i" ou um acento ainda cabem. */
private const val ADVANCE_DELAY_MS = 650L
