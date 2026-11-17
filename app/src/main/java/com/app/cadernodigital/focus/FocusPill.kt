package com.app.cadernodigital.focus

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.cadernodigital.R
import com.app.cadernodigital.ui.Editor
import kotlin.math.roundToInt

/**
 * O Foco por cima do app: a tela de Foco (tela cheia) quando aberta, e a pílula do tempo dentro
 * da nota quando há sessão em andamento. Montado uma vez na raiz da atividade.
 */
@Composable
fun FocusOverlays(editor: Editor) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { FocusTimer.init(ctx) }
    val uri = if (editor.noteOpen) editor.currentUri else null
    val name = editor.title
    SideEffect { FocusTimer.noteHint = uri?.let { it to name } }
    if (FocusTimer.screenOpen) {
        FocusScreen(onClose = { FocusTimer.close() })
    } else if (editor.noteOpen && FocusTimer.run != null) {
        FocusFloatingPill()
    }
}

/** A cor de cada fase: foco em coral, pausa curta em menta, pausa longa em azul, livre em lilás, temporizador em âmbar. */
fun phaseColor(run: FocusRun?, mode: FocusMode): Color = when {
    (run?.mode ?: mode) == FocusMode.LIVRE -> Color(0xFFB59CFF)
    (run?.mode ?: mode) == FocusMode.TEMPORIZADOR -> Color(0xFFFFC14D)
    run?.phase == FocusPhase.PAUSA_CURTA -> Color(0xFF6EE7B7)
    run?.phase == FocusPhase.PAUSA_LONGA -> Color(0xFF7DD3FC)
    else -> Color(0xFFFF7A66)
}

/** O tempo que a tela mostra: o que falta, ou o que passou no cronômetro livre. */
fun shownTime(run: FocusRun, now: Long): String =
    if (run.durationMs > 0) FocusEngine.clock(run.remaining(now)) else FocusEngine.clockUp(run.elapsed(now))

/** Pílula pequena e arrastável com o tempo, dentro da nota; um toque abre a tela de Foco. */
@Composable
private fun FocusFloatingPill() {
    val ctx = LocalContext.current
    val density = LocalDensity.current
    val run = FocusTimer.run ?: return
    val now = FocusTimer.now
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wPx = with(density) { maxWidth.toPx() }
        val hPx = with(density) { maxHeight.toPx() }
        val pw = with(density) { 118.dp.toPx() }
        val ph = with(density) { 40.dp.toPx() }
        val start = remember { FocusTimer.pillSpot(ctx) }
        var fx by remember { mutableFloatStateOf(start.first) }
        var fy by remember { mutableFloatStateOf(start.second) }
        val x = (fx * (wPx - pw)).coerceIn(0f, (wPx - pw).coerceAtLeast(0f))
        val y = (fy * (hPx - ph)).coerceIn(0f, (hPx - ph).coerceAtLeast(0f))
        val color = phaseColor(run, run.mode)
        Row(
            Modifier.offset { IntOffset(x.roundToInt(), y.roundToInt()) }
                .height(40.dp)
                .shadow(12.dp, CircleShape).clip(CircleShape)
                .background(Color(0xEB111113))
                .border(1.dp, Color(0x26FFFFFF), CircleShape)
                .pointerInput(wPx, hPx) {
                    detectDragGestures(onDragEnd = { FocusTimer.savePillSpot(ctx, fx, fy) }) { change, d ->
                        change.consume()
                        if (wPx > pw) fx = ((fx * (wPx - pw) + d.x) / (wPx - pw)).coerceIn(0f, 1f)
                        if (hPx > ph) fy = ((fy * (hPx - ph) + d.y) / (hPx - ph)).coerceIn(0f, 1f)
                    }
                }
                .clickable { FocusTimer.open() }
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(if (run.running) color else color.copy(alpha = 0.4f)))
            Spacer(Modifier.width(8.dp))
            Icon(if (run.running) Icons.Rounded.Timer else Icons.Rounded.Pause, stringResource(R.string.focus_open), tint = Color.White, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(shownTime(run, now), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace)
        }
    }
}
