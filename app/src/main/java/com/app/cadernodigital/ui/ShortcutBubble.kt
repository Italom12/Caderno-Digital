package com.app.cadernodigital.ui

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DonutLarge
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.app.cadernodigital.R
import com.app.cadernodigital.core.tools.Tool
import com.app.cadernodigital.ui.icons.XnotesIcons
import com.app.cadernodigital.ui.theme.toComposeColor
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val BUBBLE = 52.dp
private val ITEM = 46.dp
private val FAN_RADIUS = 120.dp
private val TUCK_W = 8.dp
private val TUCK_H = 56.dp

/** Onde a bolinha fica: em que borda e a que altura (0 = topo, 1 = base), e se está escondida na borda. */
private class BubbleSpot(val right: Boolean, val y: Float, val tucked: Boolean)

private fun spotOf(ctx: Context): BubbleSpot = ctx.getSharedPreferences("caderno_bolinha", Context.MODE_PRIVATE).let {
    BubbleSpot(it.getBoolean("direita", true), it.getFloat("altura", 0.6f), it.getBoolean("escondida", false))
}

private fun saveSpot(ctx: Context, s: BubbleSpot) {
    ctx.getSharedPreferences("caderno_bolinha", Context.MODE_PRIVATE).edit()
        .putBoolean("direita", s.right).putFloat("altura", s.y).putBoolean("escondida", s.tucked).apply()
}

private class Shortcut(val icon: ImageVector, val label: String, val on: Boolean = false, val run: () -> Unit)

/**
 * A bolinha flutuante de atalhos, dentro das notas: arrasta-se para qualquer lugar e gruda na
 * borda mais próxima; fica transparente enquanto a caneta escreve; jogada para fora da tela vira
 * um tracinho na borda (um toque traz de volta). Um toque abre um leque com os atalhos.
 */
@Composable
fun ShortcutBubble(editor: Editor) {
    val ctx = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    var spot by remember { mutableStateOf(spotOf(ctx)) }
    var open by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf(false) }
    val fade by animateFloatAsState(if (PenTip.touching && !open && !dragging) 0.25f else 1f, tween(220), label = "bolinha")

    val prefs = editor.preferences
    val shortcuts = listOf(
        Shortcut(ImageVector.vectorResource(R.drawable.ic_stroke_regular), stringResource(Tool.PEN.labelRes), editor.tool == Tool.PEN) { editor.selectTool(Tool.PEN) },
        Shortcut(XnotesIcons.eraser, stringResource(Tool.ERASER.labelRes), editor.tool == Tool.ERASER) { editor.selectTool(Tool.ERASER) },
        Shortcut(XnotesIcons.lasso, stringResource(Tool.LASSO.labelRes), editor.tool == Tool.LASSO) { editor.selectTool(Tool.LASSO) },
        Shortcut(Icons.AutoMirrored.Rounded.Undo, stringResource(R.string.undo)) { editor.undo() },
        Shortcut(Icons.AutoMirrored.Rounded.Redo, stringResource(R.string.redo)) { editor.redo() },
        Shortcut(Icons.Rounded.TouchApp, stringResource(R.string.bubble_finger), prefs.fingerDraws) {
            editor.applyPreferences(editor.preferences.copy(fingerDraws = !editor.preferences.fingerDraws))
        },
        Shortcut(Icons.Rounded.DonutLarge, stringResource(R.string.radial_menu)) { editor.openRadialMenu() },
        Shortcut(Icons.Rounded.WbTwilight, stringResource(R.string.reading_mode), prefs.readingFilter != "off") {
            val next = when (editor.preferences.readingFilter) { "off" -> "dim"; "dim" -> "warm"; else -> "off" }
            editor.applyHomePreferences(editor.preferences.copy(readingFilter = next))
        },
        Shortcut(Icons.Rounded.Timer, stringResource(R.string.focus_title), com.app.cadernodigital.focus.FocusTimer.run != null) {
            com.app.cadernodigital.focus.FocusTimer.open()
        },
    )

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wPx = with(density) { maxWidth.toPx() }
        val hPx = with(density) { maxHeight.toPx() }
        val bPx = with(density) { BUBBLE.toPx() }
        val edge = with(density) { 8.dp.toPx() }
        val restX = if (spot.right) wPx - bPx - edge else edge
        val x = remember { Animatable(restX) }
        val y = remember { Animatable(spot.y * (hPx - bPx)) }
        // Ao trocar de borda ou de tamanho de tela, desliza até o lugar certo.
        LaunchedEffect(spot.right, wPx) { if (!dragging) x.animateTo(if (spot.right) wPx - bPx - edge else edge, spring(dampingRatio = 0.7f)) }

        if (open) {
            // Fundo que fecha o leque ao tocar fora.
            Box(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, indication = null) { open = false })
        }

        if (spot.tucked) {
            // Escondida: um tracinho na borda; tocar traz a bolinha de volta.
            val tw = with(density) { TUCK_W.toPx() }
            Box(
                Modifier.offset { IntOffset((if (spot.right) wPx - tw else 0f).roundToInt(), y.value.roundToInt()) }
                    .size(TUCK_W, TUCK_H)
                    .clip(RoundedCornerShape(if (spot.right) 8.dp else 0.dp, if (spot.right) 0.dp else 8.dp, if (spot.right) 0.dp else 8.dp, if (spot.right) 8.dp else 0.dp))
                    // Cor do texto meio transparente: aparece tanto no tema claro quanto no escuro.
                    .background(com.app.cadernodigital.ui.theme.LocalPalette.current.text.toComposeColor().copy(alpha = 0.55f))
                    .clickable { spot = BubbleSpot(spot.right, spot.y, false).also { saveSpot(ctx, it) } },
            )
            return@BoxWithConstraints
        }

        // O leque de atalhos, abrindo para dentro da tela.
        if (open) {
            val center = androidx.compose.ui.geometry.Offset(x.value + bPx / 2, y.value + bPx / 2)
            val n = shortcuts.size
            // Meio círculo virado para o centro da tela; mais aberto quando a bolinha está no meio da altura.
            val faceDeg = if (spot.right) 180f else 0f
            val span = 160f
            shortcuts.forEachIndexed { i, s ->
                val pop = remember { Animatable(0f) }
                LaunchedEffect(Unit) { pop.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium)) }
                val deg = faceDeg - span / 2 + span / (n - 1) * i
                val rad = deg * PI / 180.0
                val r = with(density) { FAN_RADIUS.toPx() } * pop.value
                val iPx = with(density) { ITEM.toPx() }
                val ix = (center.x + r * cos(rad).toFloat() - iPx / 2).coerceIn(0f, wPx - iPx)
                val iy = (center.y + r * sin(rad).toFloat() - iPx / 2).coerceIn(0f, hPx - iPx)
                Box(
                    Modifier.offset { IntOffset(ix.roundToInt(), iy.roundToInt()) }.size(ITEM)
                        .graphicsLayer { scaleX = pop.value; scaleY = pop.value }
                        .shadow(10.dp, CircleShape).clip(CircleShape)
                        .background(if (s.on) Color.White else Color(0xF21C1C1F))
                        .clickable { s.run(); open = false },
                    contentAlignment = Alignment.Center,
                ) { Icon(s.icon, s.label, tint = if (s.on) Color.Black else Color.White, modifier = Modifier.size(22.dp)) }
            }
        }

        Box(
            Modifier.offset { IntOffset(x.value.roundToInt(), y.value.roundToInt()) }.size(BUBBLE)
                .graphicsLayer { alpha = fade }
                .shadow(14.dp, CircleShape).clip(CircleShape)
                .background(Color(0xE6000000))
                .border(1.dp, Color(0x26FFFFFF), CircleShape)
                .pointerInput(wPx, hPx) {
                    detectDragGestures(
                        onDragStart = { dragging = true; open = false },
                        onDragCancel = { dragging = false },
                        onDragEnd = {
                            dragging = false
                            val cx = x.value + bPx / 2
                            // Jogada além da borda: esconde como tracinho.
                            val tuck = x.value < -bPx * 0.15f || x.value > wPx - bPx * 0.85f
                            val right = cx > wPx / 2
                            val yf = (y.value / (hPx - bPx)).coerceIn(0f, 1f)
                            spot = BubbleSpot(right, yf, tuck).also { saveSpot(ctx, it) }
                            scope.launch { x.animateTo(if (right) wPx - bPx - edge else edge, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow)) }
                        },
                    ) { change, d ->
                        change.consume()
                        scope.launch {
                            x.snapTo((x.value + d.x).coerceIn(-bPx * 0.6f, wPx - bPx * 0.4f))
                            y.snapTo((y.value + d.y).coerceIn(0f, hPx - bPx))
                        }
                    }
                }
                .clickable { open = !open },
            contentAlignment = Alignment.Center,
        ) {
            Icon(if (open) Icons.Rounded.Close else Icons.Rounded.Widgets, stringResource(R.string.bubble_shortcuts), tint = Color.White, modifier = Modifier.size(24.dp))
        }
    }
}
