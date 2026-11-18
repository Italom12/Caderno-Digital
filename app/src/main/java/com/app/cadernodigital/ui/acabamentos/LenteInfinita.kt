package com.app.cadernodigital.ui.acabamentos

import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.PixelCopy
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
import com.app.cadernodigital.ui.InfiniteEditor
import com.app.cadernodigital.ui.icons.XnotesIcons
import com.app.cadernodigital.ui.theme.LocalPalette
import com.app.cadernodigital.ui.theme.toComposeColor
import java.util.WeakHashMap

/**
 * A lupa de escrita na tela infinita (seção 3.5), irmã da lupa das notas com páginas: uma faixa
 * ampliada no rodapé; o que se escreve nela entra pequeno na janela marcada da tela, pelo mesmo
 * caminho da tinta normal (e do desfazer). Sem página, a "folha" é a largura que estava à vista ao
 * abrir, descendo sem fim; a tela rola sozinha para a janela ficar à vista. A imagem ampliada vem da
 * própria superfície GL (PixelCopy).
 */
class LenteInfinitaState {
    var open by mutableStateOf(false)
    var widthFrac by mutableStateOf(WritingLensMath.DEFAULT_WIDTH_FRAC)
    var autoAdvance by mutableStateOf(true)
    var window by mutableStateOf<Rect?>(null)
    /** A folha virtual: a largura à vista ao abrir, bem comprida para baixo. */
    var sheet: Rect? = null
    var snapshot by mutableStateOf<ImageBitmap?>(null)
    val runs = mutableStateListOf<List<Offset>>()
    val live = mutableStateListOf<Offset>()
    var liveColor by mutableStateOf(Color.Black)
    var liveWidth by mutableStateOf(2f)
    var boxW = 0
    var boxH = 0
    var coverPx by mutableIntStateOf(0)
    /** Muda a cada quadro enquanto aberta, para a moldura acompanhar a tela que rola. */
    var frame by mutableLongStateOf(0L)
    internal val handler = Handler(Looper.getMainLooper())
    internal var pendingAdvance: Runnable? = null

    fun toggle() {
        open = !open
        if (!open) reset()
    }

    internal fun reset() {
        window = null
        sheet = null
        snapshot = null
        runs.clear()
        live.clear()
        pendingAdvance?.let { handler.removeCallbacks(it) }
        pendingAdvance = null
    }
}

/** O estado da lupa de cada tela infinita aberta. */
object LenteInfinita {
    private val states = WeakHashMap<InfiniteEditor, LenteInfinitaState>()
    fun of(canvas: InfiniteEditor): LenteInfinitaState = states.getOrPut(canvas) { LenteInfinitaState() }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun LenteInfinitaHost(canvas: InfiniteEditor) {
    val lens = LenteInfinita.of(canvas)
    if (!lens.open) return
    val palette = LocalPalette.current
    DisposableEffect(lens) {
        onDispose { lens.pendingAdvance?.let { lens.handler.removeCallbacks(it) } }
    }
    LaunchedEffect(lens) {
        while (lens.open) withFrameNanos { lens.frame = it }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // A moldura da janela por cima da tela (não pega toques).
        val accent = palette.accent.toComposeColor()
        Canvas(Modifier.fillMaxSize()) {
            lens.frame
            val win = lens.window ?: return@Canvas
            val vp = canvas.viewport
            val a = vp.contentToViewport(Pt(win.x, win.y))
            val b = vp.contentToViewport(Pt(win.right, win.bottom))
            val tl = Offset(a.x.toFloat(), a.y.toFloat())
            val sz = Size((b.x - a.x).toFloat(), (b.y - a.y).toFloat())
            drawRect(accent.copy(alpha = 0.06f), tl, sz)
            drawRect(accent, tl, sz, style = Stroke(1.6f * density))
        }
        val boxHeight = (maxHeight * 0.28f).coerceIn(140.dp, 280.dp)
        val shape = RoundedCornerShape(24.dp)
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(12.dp)
                .widthIn(max = 1100.dp)
                .fillMaxWidth()
                .onSizeChanged { lens.coverPx = it.height + (12 * canvas.view.resources.displayMetrics.density).toInt() }
                .clip(shape)
                .background(palette.surface.toComposeColor())
                .border(1.dp, palette.border.toComposeColor(), shape),
        ) {
            Bar(canvas, lens)
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(boxHeight)
                    .onSizeChanged {
                        val changed = it.width != lens.boxW || it.height != lens.boxH
                        lens.boxW = it.width
                        lens.boxH = it.height
                        if (changed) {
                            lens.window?.let { w -> lens.window = resized(lens, w) }
                            ensureWindow(canvas, lens)
                        }
                    }
                    .pointerInteropFilter { ev -> forward(canvas, lens, ev) },
            ) {
                val dim = palette.textDim.toComposeColor()
                Canvas(Modifier.fillMaxSize()) {
                    val snap = lens.snapshot
                    if (snap != null) drawImage(snap) else drawRect(palette.bg.toComposeColor())
                    val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 10f))
                    drawLine(dim.copy(alpha = 0.35f), Offset(0f, size.height * 0.72f), Offset(size.width, size.height * 0.72f), 1.5f, pathEffect = dash)
                    val ax = size.width * WritingLensMath.ADVANCE_AT.toFloat()
                    drawLine(accent.copy(alpha = if (lens.autoAdvance) 0.55f else 0.2f), Offset(ax, 0f), Offset(ax, size.height), 2f, pathEffect = dash)
                    for (run in lens.runs) drawRun(this, run, lens.liveColor, lens.liveWidth)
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
private fun Bar(canvas: InfiniteEditor, lens: LenteInfinitaState) {
    val palette = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        LensButton(XnotesIcons.close, stringResource(R.string.lens_close)) { lens.toggle() }
        Text(stringResource(R.string.lens_title), color = palette.text.toComposeColor(), fontSize = 13.sp, maxLines = 1, softWrap = false,
            modifier = Modifier.padding(start = 2.dp, end = 8.dp))
        LensButton(XnotesIcons.undo, stringResource(R.string.undo), enabled = canvas.canUndo) {
            canvas.undo()
            if (lens.runs.isNotEmpty()) lens.runs.removeAt(lens.runs.lastIndex)
            refreshSoon(canvas, lens)
        }
        LensButton(XnotesIcons.prev, stringResource(R.string.lens_back)) { moveWindow(canvas, lens) { p, w -> WritingLensMath.back(p, w) } }
        LensButton(XnotesIcons.next, stringResource(R.string.lens_next)) { moveWindow(canvas, lens) { p, w -> WritingLensMath.advance(p, w) } }
        LensButton(XnotesIcons.arrowDown, stringResource(R.string.lens_new_line)) { moveWindow(canvas, lens) { p, w -> WritingLensMath.newLine(p, w) } }
        LensButton(XnotesIcons.zoomOut, stringResource(R.string.lens_zoom_out)) { zoom(canvas, lens, 1.2) }
        LensButton(XnotesIcons.zoomIn, stringResource(R.string.lens_zoom_in)) { zoom(canvas, lens, 1 / 1.2) }
        val autoBg = if (lens.autoAdvance) palette.text.toComposeColor() else Color.Transparent
        val autoFg = if (lens.autoAdvance) palette.bg.toComposeColor() else palette.textDim.toComposeColor()
        Box(
            Modifier.clip(CircleShape).background(autoBg).border(1.dp, palette.border.toComposeColor(), CircleShape)
                .clickable { lens.autoAdvance = !lens.autoAdvance }.padding(horizontal = 12.dp, vertical = 6.dp),
        ) { Text(stringResource(R.string.lens_auto), color = autoFg, fontSize = 12.sp, maxLines = 1, softWrap = false) }
    }
}

@Composable
private fun LensButton(icon: ImageVector, description: String, enabled: Boolean = true, onClick: () -> Unit) {
    val palette = LocalPalette.current
    val tint = if (enabled) palette.text else palette.textDim.scaleAlpha(0.5)
    Box(Modifier.size(36.dp).clip(CircleShape).clickable(enabled = enabled, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, description, tint = tint.toComposeColor(), modifier = Modifier.size(20.dp))
    }
}

/** A folha virtual: a largura à vista agora, comprida para baixo (a tela infinita não tem fim). */
private fun sheetNow(canvas: InfiniteEditor): Rect {
    val v = canvas.viewport.visibleContentRect()
    return Rect(v.x, v.y, v.w, v.h * SHEET_SCREENS)
}

private fun ensureWindow(canvas: InfiniteEditor, lens: LenteInfinitaState) {
    if (lens.boxW <= 0 || lens.boxH <= 0 || lens.window != null) return
    val sheet = sheetNow(canvas).also { lens.sheet = it }
    val (w, h) = WritingLensMath.windowSize(sheet, lens.widthFrac, lens.boxH.toDouble() / lens.boxW)
    lens.window = WritingLensMath.start(sheet, sheet.y, w, h)
    afterMove(canvas, lens)
}

private fun resized(lens: LenteInfinitaState, win: Rect): Rect {
    val sheet = lens.sheet ?: return win
    val (w, h) = WritingLensMath.windowSize(sheet, lens.widthFrac, lens.boxH.toDouble() / lens.boxW.coerceAtLeast(1))
    return WritingLensMath.resize(sheet, win, w, h)
}

private fun zoom(canvas: InfiniteEditor, lens: LenteInfinitaState, factor: Double) {
    lens.widthFrac = (lens.widthFrac * factor).coerceIn(WritingLensMath.MIN_WIDTH_FRAC, WritingLensMath.MAX_WIDTH_FRAC)
    val win = lens.window ?: return ensureWindow(canvas, lens)
    lens.window = resized(lens, win)
    afterMove(canvas, lens)
}

private fun moveWindow(canvas: InfiniteEditor, lens: LenteInfinitaState, step: (Rect, Rect) -> Rect) {
    val win = lens.window ?: return ensureWindow(canvas, lens)
    val sheet = lens.sheet ?: return
    lens.window = step(sheet, win)
    afterMove(canvas, lens)
}

private fun afterMove(canvas: InfiniteEditor, lens: LenteInfinitaState) {
    lens.runs.clear()
    reveal(canvas, lens)
    canvas.requestRender()
    refreshSoon(canvas, lens)
}

/** Rola a tela para a janela ficar entre o topo e o painel da lupa. */
private fun reveal(canvas: InfiniteEditor, lens: LenteInfinitaState) {
    val win = lens.window ?: return
    val vp = canvas.viewport
    val margin = 16.0 * canvas.view.resources.displayMetrics.density
    val top = vp.contentToViewport(Pt(win.x, win.y))
    val bottom = vp.contentToViewport(Pt(win.right, win.bottom))
    val limit = vp.heightPx - lens.coverPx - margin
    val dy = when {
        bottom.y > limit -> bottom.y - limit
        top.y < vp.insetTop + margin -> top.y - (vp.insetTop + margin)
        else -> 0.0
    }
    val dx = when {
        bottom.x > vp.widthPx - margin -> bottom.x - (vp.widthPx - margin)
        top.x < margin -> top.x - margin
        else -> 0.0
    }
    if (dx != 0.0 || dy != 0.0) vp.panByContent(dx / vp.zoom, dy / vp.zoom)
}

private fun refreshSoon(canvas: InfiniteEditor, lens: LenteInfinitaState) {
    lens.handler.postDelayed({ if (lens.open) takeSnapshot(canvas, lens) }, 250)
    lens.handler.postDelayed({ if (lens.open) takeSnapshot(canvas, lens) }, 900)
}

/** Copia da superfície GL o pedaço da janela, já ampliado para o tamanho da caixa. */
private fun takeSnapshot(canvas: InfiniteEditor, lens: LenteInfinitaState) {
    val win = lens.window ?: return
    val w = lens.boxW
    val h = lens.boxH
    val view = canvas.view
    if (w <= 0 || h <= 0 || view.width <= 0 || view.height <= 0) return
    val vp = canvas.viewport
    val a = vp.contentToViewport(Pt(win.x, win.y))
    val b = vp.contentToViewport(Pt(win.right, win.bottom))
    val src = android.graphics.Rect(a.x.toInt(), a.y.toInt(), b.x.toInt(), b.y.toInt())
    if (!src.intersect(0, 0, view.width, view.height) || src.width() <= 0 || src.height() <= 0) return
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    runCatching {
        PixelCopy.request(view, src, bmp, { result ->
            if (result == PixelCopy.SUCCESS && lens.open) lens.snapshot = bmp.asImageBitmap()
        }, lens.handler)
    }
}

/** Leva um toque da caixa para a tela infinita, na janela, com a escala certa (só a caneta escreve, ou o dedo se ligado). */
private fun forward(canvas: InfiniteEditor, lens: LenteInfinitaState, ev: MotionEvent): Boolean {
    val win = lens.window ?: return true
    if (lens.boxW <= 0) return true
    val tool = ev.getToolType(0)
    val pen = tool == MotionEvent.TOOL_TYPE_STYLUS || tool == MotionEvent.TOOL_TYPE_ERASER
    if (!pen && !canvas.interaction.fingerDraws) return true
    val vp = canvas.viewport
    val k = (win.w * vp.zoom / lens.boxW).toFloat()
    val tl = vp.contentToViewport(Pt(win.x, win.y))
    val m = Matrix().apply {
        setScale(k, k)
        postTranslate(tl.x.toFloat(), tl.y.toFloat())
    }
    val copy = MotionEvent.obtain(ev)
    copy.transform(m)
    try {
        canvas.view.input?.invoke(copy)
    } finally {
        copy.recycle()
    }
    val inks = canvas.tool.isStroke && tool != MotionEvent.TOOL_TYPE_ERASER
    when (ev.actionMasked) {
        MotionEvent.ACTION_DOWN -> {
            lens.pendingAdvance?.let { lens.handler.removeCallbacks(it) }
            lens.pendingAdvance = null
            lens.live.clear()
            if (inks) {
                val cfg = canvas.configFor(canvas.tool)
                lens.liveColor = cfg.rgba.toComposeColor()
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
            if (lens.live.isNotEmpty()) lens.runs.add(lens.live.toList())
            lens.live.clear()
            refreshSoon(canvas, lens)
            if (lens.autoAdvance && inks && WritingLensMath.shouldAdvance((maxX / lens.boxW).toDouble())) {
                val r = Runnable {
                    lens.pendingAdvance = null
                    moveWindow(canvas, lens) { p, w -> WritingLensMath.advance(p, w) }
                }
                lens.pendingAdvance = r
                lens.handler.postDelayed(r, ADVANCE_DELAY_MS)
            }
        }
        MotionEvent.ACTION_CANCEL -> lens.live.clear()
    }
    return true
}

private const val ADVANCE_DELAY_MS = 650L

/** Quantas telas de altura a folha virtual da lupa tem. */
private const val SHEET_SCREENS = 400.0
