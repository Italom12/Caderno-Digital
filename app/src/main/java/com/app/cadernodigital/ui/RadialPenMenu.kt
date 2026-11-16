package com.app.cadernodigital.ui

import androidx.compose.foundation.combinedClickable
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.cadernodigital.R
import com.app.cadernodigital.core.tools.Tool
import com.app.cadernodigital.core.tools.ToolConversions
import com.app.cadernodigital.ui.icons.XnotesIcons
import com.app.cadernodigital.ui.theme.LocalPalette
import com.app.cadernodigital.ui.theme.toComposeColor
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/** As ferramentas do anel, na ordem em que aparecem no sentido horário a partir do topo. */
private val RING_TOOLS = listOf(Tool.PEN, Tool.CALLIGRAPHY, Tool.SPEED, Tool.TAPER, Tool.DASHED, Tool.HIGHLIGHTER, Tool.ERASER, Tool.LASSO)

/** Raio de cada camada do menu (do centro para fora). */
private val R_PREVIEW = 44.dp
private val R_TOOLS = 82.dp
private val R_COLORS = 124.dp
private val R_ARC = 152.dp
private val MENU_RADIUS = 170.dp

/** Espaço acima do disco para o carrossel das favoritas, e quanto do arco ele ocupa (graus). */
private val CAROUSEL_SPACE = 64.dp
private const val CAROUSEL_SPAN = 110f

/** Os arcos de ajuste, em graus do Compose (0 = direita, sentido horário): espessura à esquerda, transparência à direita. */
private const val ARC_SPAN = 100f
private const val LEFT_START = 130f
private const val RIGHT_START = -50f

@Composable
private fun toolIcon(t: Tool): ImageVector = when (t) {
    Tool.PEN -> ImageVector.vectorResource(R.drawable.ic_stroke_regular)
    Tool.DASHED -> ImageVector.vectorResource(R.drawable.ic_stroke_dashed)
    Tool.CALLIGRAPHY -> ImageVector.vectorResource(R.drawable.ic_stroke_calligraphy)
    Tool.SPEED -> ImageVector.vectorResource(R.drawable.ic_stroke_speed)
    Tool.TAPER -> ImageVector.vectorResource(R.drawable.ic_stroke_taper)
    Tool.HIGHLIGHTER -> ImageVector.vectorResource(R.drawable.ic_stroke_highlighter)
    Tool.ERASER -> XnotesIcons.eraser
    else -> XnotesIcons.lasso
}

/**
 * O menu circular na ponta da caneta: no centro a prévia ao vivo do traço; ao redor as
 * ferramentas; depois as cores; na borda, dois arcos para girar a espessura (esquerda) e a
 * transparência (direita). Abre com mola a partir de [at] (pixels da janela), longe das bordas,
 * e fecha ao tocar fora.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun RadialPenMenu(editor: Editor, at: Offset, onDismiss: () -> Unit) {
    val palette = LocalPalette.current
    val density = LocalDensity.current
    val grow = remember { Animatable(0.4f) }
    LaunchedEffect(Unit) { grow.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow)) }
    var moreColors by remember { mutableStateOf(false) }
    // Sobe a cada ajuste nos arcos, para reler a configuração da ferramenta.
    var bump by remember { mutableStateOf(0) }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var presets by remember { mutableStateOf(com.app.cadernodigital.platform.PenPresets.list(ctx)) }

    val tool = editor.tool
    val stroke = tool.isStroke
    val cfg = remember(tool, bump) { editor.toolConfig(tool) }
    val range = ToolConversions.widthRange(tool)
    val colors = editor.toolbarColors.take(editor.toolbarColorCount)
    val active = editor.activeColorIndex.coerceIn(0, (colors.size - 1).coerceAtLeast(0))
    val ink = colors.getOrNull(active)?.toComposeColor() ?: palette.text.toComposeColor()
    val widthFrac = ((cfg.baseWidth - range.start) / (range.endInclusive - range.start)).toFloat().coerceIn(0f, 1f)
    val alphaFrac = ((ink.alpha - 0.1f) / 0.9f).coerceIn(0f, 1f)
    // O arrasto nos arcos lê os valores de agora sem reiniciar o gesto a cada mudança de cor.
    val liveTool by androidx.compose.runtime.rememberUpdatedState(tool)
    val liveColors by androidx.compose.runtime.rememberUpdatedState(colors)
    val liveActive by androidx.compose.runtime.rememberUpdatedState(active)

    BoxWithConstraints(
        Modifier.fillMaxSize()
            // Tocar fora fecha; o toque é consumido para não riscar a página.
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
    ) {
        val wPx = with(density) { maxWidth.toPx() }
        val hPx = with(density) { maxHeight.toPx() }
        val rPx = with(density) { MENU_RADIUS.toPx() }
        val margin = with(density) { 8.dp.toPx() }
        // Posição inteligente: dentro da tela, com o menu inteiro visível.
        val raw = if (at.isSpecified) at else Offset(wPx / 2, hPx / 2)
        // Em cima sobra espaço para o carrossel das canetas favoritas.
        val top = rPx + with(density) { CAROUSEL_SPACE.toPx() }
        val c = Offset(raw.x.coerceIn(rPx + margin, (wPx - rPx - margin).coerceAtLeast(rPx + margin)), raw.y.coerceIn(top, (hPx - rPx - margin).coerceAtLeast(top)))
        val box = MENU_RADIUS * 2

        Box(
            Modifier
                .offset { IntOffset((c.x - rPx).roundToInt(), (c.y - rPx).roundToInt()) }
                .size(box)
                .graphicsLayer { scaleX = grow.value; scaleY = grow.value; alpha = grow.value.coerceIn(0f, 1f) },
        ) {
            // O disco de fundo e os dois arcos (que também recebem o arrasto).
            Canvas(
                Modifier.fillMaxSize()
                    .shadow(24.dp, CircleShape, ambientColor = Color(0x40000000), spotColor = Color(0x40000000))
                    .clip(CircleShape)
                    .pointerInput(Unit) {
                        val arcIn = R_ARC.toPx() - 22.dp.toPx()
                        val arcOut = R_ARC.toPx() + 22.dp.toPx()
                        val mid = Offset(size.width / 2f, size.height / 2f)
                        fun apply(p: Offset): Boolean {
                            val d = p - mid
                            val r = hypot(d.x, d.y)
                            if (r < arcIn || r > arcOut) return false
                            val a = Math.toDegrees(atan2(d.y.toDouble(), d.x.toDouble())).toFloat()
                            val left = ((a + 360f) % 360f).let { if (it in LEFT_START..LEFT_START + ARC_SPAN) (it - LEFT_START) / ARC_SPAN else null }
                            val right = if (a in RIGHT_START..RIGHT_START + ARC_SPAN) (RIGHT_START + ARC_SPAN - a) / ARC_SPAN else null
                            val tool = liveTool
                            val colors = liveColors
                            val active = liveActive
                            when {
                                // Espessura: sobe ao girar para cima (de baixo para o alto do arco esquerdo).
                                left != null && tool.isStroke -> {
                                    val v = 1f - left
                                    val range = ToolConversions.widthRange(tool)
                                    val w = range.start + (range.endInclusive - range.start) * v
                                    editor.updateToolConfig(tool, editor.toolConfig(tool).copy(baseWidth = ToolConversions.snapWidth(tool, w)))
                                    bump++
                                }
                                right != null && colors.isNotEmpty() -> {
                                    val alpha = (0.1f + 0.9f * right).coerceIn(0.1f, 1f)
                                    editor.setSwatchColor(active, colors[active].withAlpha((alpha * 255).roundToInt()))
                                }
                                else -> return false
                            }
                            return true
                        }
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            if (apply(down.position)) {
                                down.consume()
                                while (true) {
                                    val ev = awaitPointerEvent()
                                    val ch = ev.changes.firstOrNull() ?: break
                                    if (!ch.pressed) break
                                    apply(ch.position)
                                    ch.consume()
                                }
                            }
                        }
                    },
            ) {
                drawCircle(if (palette.isDark) Color(0xF2161618) else Color(0xF7FFFFFF))
                val track = if (palette.isDark) Color(0x26FFFFFF) else Color(0x1A000000)
                val fg = palette.text.toComposeColor()
                val r = R_ARC.toPx()
                val tl = Offset(center.x - r, center.y - r)
                val sz = Size(r * 2, r * 2)
                val st = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                // Arco da espessura (esquerda): enche de baixo para cima.
                drawArc(track, LEFT_START, ARC_SPAN, false, tl, sz, style = st)
                if (stroke) drawArc(fg, LEFT_START + ARC_SPAN * (1f - widthFrac), ARC_SPAN * widthFrac, false, tl, sz, style = st)
                // Arco da transparência (direita): enche de baixo para cima.
                drawArc(track, RIGHT_START, ARC_SPAN, false, tl, sz, style = st)
                drawArc(ink.copy(alpha = 1f), RIGHT_START + ARC_SPAN * (1f - alphaFrac), ARC_SPAN * alphaFrac, false, tl, sz, style = st)
                // Botões dos arcos, na ponta do que está cheio.
                fun knob(deg: Float, col: Color) {
                    val rad = Math.toRadians(deg.toDouble())
                    val p = Offset(center.x + r * cos(rad).toFloat(), center.y + r * sin(rad).toFloat())
                    drawCircle(Color.White, 10.dp.toPx(), p)
                    drawCircle(col, 7.dp.toPx(), p)
                }
                if (stroke) knob(LEFT_START + ARC_SPAN * (1f - widthFrac), fg)
                knob(RIGHT_START + ARC_SPAN * (1f - alphaFrac), ink.copy(alpha = 1f))
            }

            // Rótulos dos arcos com o valor.
            val wLabel = if (stroke) "${stringResource(R.string.radial_width)} ${"%.1f".format(java.util.Locale("pt", "BR"), cfg.baseWidth)}" else ""
            val aLabel = "${stringResource(R.string.radial_opacity)} ${(ink.alpha * 100).roundToInt()}%"
            // No topo e na base do disco, onde o anel de cores deixa espaço livre.
            ArcLabel(wLabel, -90f)
            ArcLabel(aLabel, 90f)

            // Prévia ao vivo no centro: um traço ondulado com a cor, a espessura e a transparência atuais.
            Box(
                Modifier.align(Alignment.Center).size(R_PREVIEW * 2).clip(CircleShape)
                    .background(palette.paper.toComposeColor()).border(1.dp, palette.border.toComposeColor(), CircleShape)
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(Modifier.size(R_PREVIEW * 1.4f)) {
                    val path = Path()
                    val n = 24
                    for (i in 0..n) {
                        val x = size.width * i / n
                        val y = size.height / 2 + sin(i / n.toFloat() * 2 * PI).toFloat() * size.height * 0.22f
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    val w = if (stroke) (cfg.baseWidth.toFloat() * 1.6f).dp.toPx().coerceIn(1.5f, size.height * 0.45f) else 3.dp.toPx()
                    drawPath(path, if (tool == Tool.ERASER) Color(0x66808080) else ink, style = Stroke(width = w, cap = StrokeCap.Round))
                }
            }

            // O anel das ferramentas.
            RING_TOOLS.forEachIndexed { i, t ->
                val deg = -90f + 360f / RING_TOOLS.size * i
                val on = t == tool
                RingItem(deg, R_TOOLS, 44.dp) {
                    Box(
                        Modifier.size(44.dp).clip(CircleShape)
                            .background(if (on) palette.text.toComposeColor() else palette.surfaceHi.toComposeColor())
                            .clickable { editor.selectTool(t) },
                        contentAlignment = Alignment.Center,
                    ) { Icon(toolIcon(t), stringResource(t.labelRes), tint = if (on) palette.bg.toComposeColor() else palette.text.toComposeColor(), modifier = Modifier.size(22.dp)) }
                }
            }

            // O anel das cores (as da barra) e o botão de mais cores.
            val slots = colors.size + 2
            colors.forEachIndexed { i, col ->
                val deg = -90f + 360f / slots * i + 360f / slots / 2
                RingItem(deg, R_COLORS, 30.dp) {
                    Box(
                        Modifier.size(30.dp).clip(CircleShape)
                            .border(if (i == active) 3.dp else 0.dp, palette.text.toComposeColor(), CircleShape)
                            .padding(4.dp)
                            .clip(CircleShape).background(col.toComposeColor().copy(alpha = 1f))
                            .clickable { editor.pickColor(i) },
                    )
                }
            }
            RingItem(-90f + 360f / slots * colors.size + 360f / slots / 2, R_COLORS, 30.dp) {
                Box(
                    Modifier.size(30.dp).clip(CircleShape).background(palette.surface.toComposeColor())
                        .border(1.dp, palette.border.toComposeColor(), CircleShape).clickable { moreColors = true },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Add, stringResource(R.string.radial_more_colors), tint = palette.text.toComposeColor(), modifier = Modifier.size(18.dp))
                    if (moreColors && colors.isNotEmpty()) ColorSwitcherPopup(editor, active) { moreColors = false }
                }
            }
            // Conta-gotas: o menu sai da frente, você toca na página e a cor vai para a bolinha ativa.
            RingItem(-90f + 360f / slots * (colors.size + 1) + 360f / slots / 2, R_COLORS, 30.dp) {
                Box(
                    Modifier.size(30.dp).clip(CircleShape).background(palette.surface.toComposeColor())
                        .border(1.dp, palette.border.toComposeColor(), CircleShape)
                        .clickable {
                            val reopen = editor.radialMenuAt
                            editor.radialMenuAt = null
                            Eyedropper.arm { picked ->
                                if (colors.isNotEmpty()) editor.setSwatchColor(active, picked)
                                editor.radialMenuAt = reopen
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) { Icon(XnotesIcons.eyedropper, stringResource(R.string.radial_eyedropper), tint = palette.text.toComposeColor(), modifier = Modifier.size(16.dp)) }
            }
        }

        // Carrossel em arco com as canetas favoritas (tipo + cor + espessura), acima do disco.
        val items = presets.size + 1
        val step = if (items <= 1) 0f else (CAROUSEL_SPAN / (items - 1)).coerceAtMost(16f)
        val firstDeg = -90f - step * (items - 1) / 2f
        val ringR = with(density) { (MENU_RADIUS + 30.dp).toPx() }
        val itemPx = with(density) { 44.dp.toPx() }
        for (i in 0 until items) {
            val deg = firstDeg + step * i
            val rad = Math.toRadians(deg.toDouble())
            val px = c.x + ringR * cos(rad).toFloat() - itemPx / 2
            val py = c.y + ringR * sin(rad).toFloat() - itemPx / 2
            val pop = remember { Animatable(0f) }
            LaunchedEffect(i, items) { pop.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium)) }
            Box(
                Modifier.offset { IntOffset(px.roundToInt(), py.roundToInt()) }.size(44.dp)
                    .graphicsLayer { scaleX = pop.value; scaleY = pop.value }
                    .shadow(8.dp, CircleShape).clip(CircleShape)
                    .background(if (palette.isDark) Color(0xFF232327) else Color.White),
                contentAlignment = Alignment.Center,
            ) {
                if (i == presets.size) {
                    // "+": guarda a caneta atual como favorita.
                    Box(Modifier.fillMaxSize().clickable {
                        if (stroke && colors.isNotEmpty()) {
                            presets = com.app.cadernodigital.platform.PenPresets.add(ctx, com.app.cadernodigital.platform.PenPresets.Preset(tool, colors[active], editor.toolConfig(tool).baseWidth))
                        }
                    }, contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Add, stringResource(R.string.radial_save_preset), tint = palette.text.toComposeColor(), modifier = Modifier.size(20.dp))
                    }
                } else {
                    val pr = presets[i]
                    Box(
                        Modifier.fillMaxSize().combinedClickable(
                            onClick = {
                                // Aplica: o tipo de caneta, a espessura e a cor (a bolinha igual, ou a ativa recolorida).
                                editor.selectTool(pr.tool)
                                editor.updateToolConfig(pr.tool, editor.toolConfig(pr.tool).copy(baseWidth = pr.width))
                                val same = colors.indexOfFirst { it == pr.color }
                                if (same >= 0) editor.pickColor(same) else if (colors.isNotEmpty()) editor.setSwatchColor(active, pr.color)
                                bump++
                            },
                            onLongClick = { presets = com.app.cadernodigital.platform.PenPresets.remove(ctx, i) },
                        ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(toolIcon(pr.tool), stringResource(R.string.radial_preset, stringResource(pr.tool.labelRes)), tint = pr.color.toComposeColor().copy(alpha = 1f), modifier = Modifier.size(24.dp))
                        // A espessura num pontinho embaixo.
                        Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 5.dp).size((2 + pr.width.coerceIn(0.5, 8.0)).dp).clip(CircleShape).background(pr.color.toComposeColor().copy(alpha = 1f)))
                    }
                }
            }
        }
    }
}

/** Coloca [content] (de lado [size]) no círculo de raio [radius], no ângulo [deg]. */
@Composable
private fun androidx.compose.foundation.layout.BoxScope.RingItem(deg: Float, radius: androidx.compose.ui.unit.Dp, size: androidx.compose.ui.unit.Dp, content: @Composable () -> Unit) {
    val rad = Math.toRadians(deg.toDouble())
    val dx = radius * cos(rad).toFloat()
    val dy = radius * sin(rad).toFloat()
    Box(Modifier.align(Alignment.Center).offset(dx, dy).size(size), contentAlignment = Alignment.Center) { content() }
}

/** Rótulo de um arco, fora do disco, no ângulo [deg]. */
@Composable
private fun androidx.compose.foundation.layout.BoxScope.ArcLabel(text: String, deg: Float) {
    if (text.isEmpty()) return
    val palette = LocalPalette.current
    val rad = Math.toRadians(deg.toDouble())
    val r = (R_TOOLS + R_COLORS) / 2 + 4.dp
    Box(Modifier.align(Alignment.Center).offset(r * cos(rad).toFloat(), r * sin(rad).toFloat())) {
        Text(
            text, color = palette.text.toComposeColor(), fontSize = 10.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clip(CircleShape).background(palette.surface.toComposeColor()).padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}
