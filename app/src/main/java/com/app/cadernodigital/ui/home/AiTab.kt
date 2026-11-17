package com.app.cadernodigital.ui.home

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.cadernodigital.R
import com.app.cadernodigital.ui.theme.LocalPalette
import com.app.cadernodigital.ui.theme.toComposeColor
import kotlin.random.Random

/** Aba IA: escolher notas e o nível do assistente (cérebro deslizante). A IA no aparelho chega na Fase 3. */
@Composable
fun AiTab(data: HomeData?, onOpenPage: ((uri: String, page: Int) -> Unit)? = null) {
    val palette = LocalPalette.current
    val levels = stringArrayResource(R.array.home_ai_levels)
    var level by remember { mutableIntStateOf(1) }
    val docs = data?.byRecent?.take(12).orEmpty()
    var picked by remember(data) { mutableStateOf(docs.take(2).map { it.entry.documentUri }.toSet()) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = NAV_SPACE + 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.widthIn(max = 720.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.AutoAwesome, null, tint = Color(0xFFA855F7), modifier = Modifier.size(24.dp))
                Spacer(Modifier.size(8.dp))
                Text(stringResource(R.string.home_ai_title), color = palette.text.toComposeColor(), fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Shield, null, tint = palette.textDim.toComposeColor(), modifier = Modifier.size(15.dp))
                Spacer(Modifier.size(6.dp))
                Text(stringResource(R.string.home_ai_private), color = palette.textDim.toComposeColor(), fontSize = 13.sp)
            }
            // Ferramentas do ML Kit no aparelho (escrita → texto, busca, OCR, formas, traduzir, remover fundo).
            com.app.cadernodigital.ui.ai.AiToolsPanel(onOpenPage)
            Text(stringResource(R.string.ia_assistant_section), color = palette.text.toComposeColor(), fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            if (docs.isNotEmpty()) {
                Text(stringResource(R.string.home_ai_pick, picked.size), color = palette.textDim.toComposeColor(), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    docs.forEach { d ->
                        val on = d.entry.documentUri in picked
                        Row(
                            Modifier.clip(CircleShape).background(if (on) palette.text.toComposeColor() else palette.surface.toComposeColor())
                                .border(1.dp, if (on) Color.Transparent else palette.border.toComposeColor(), CircleShape)
                                .clickable { picked = if (on) picked - d.entry.documentUri else picked + d.entry.documentUri }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (on) {
                                Icon(Icons.Rounded.Check, null, tint = palette.bg.toComposeColor(), modifier = Modifier.size(14.dp))
                                Spacer(Modifier.size(4.dp))
                            }
                            Text(
                                com.app.cadernodigital.core.util.DocumentKind.stripSuffix(d.entry.name),
                                color = if (on) palette.bg.toComposeColor() else palette.textDim.toComposeColor(), fontSize = 13.sp, maxLines = 1,
                            )
                        }
                    }
                }
            }
            com.app.cadernodigital.ui.ai.AssistenteCartao(data)
            BrainSlider(level, levels, onChange = { level = it })
            Box(Modifier.fillMaxWidth().height(50.dp).clip(CircleShape).background(palette.text.toComposeColor().copy(alpha = 0.35f)), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.home_ai_generate, levels[level]), color = palette.bg.toComposeColor(), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
            Text(stringResource(R.string.home_ai_soon), color = palette.textDim.toComposeColor(), fontSize = 12.sp)
        }
    }
}

private class Spark(var x: Float, var y: Float, val v: Float, var life: Float, val color: Color, val s: Float)

/**
 * Controle do nível de inteligência: um cérebro brilhante desliza numa trilha escura; a parte
 * preenchida ganha degradê roxo/azul com faíscas pixeladas que correm para a frente.
 */
@Composable
fun BrainSlider(value: Int, levels: Array<String>, onChange: (Int) -> Unit) {
    val steps = levels.size - 1
    var drag by remember { mutableStateOf<Float?>(null) }
    val target = drag ?: (value / steps.toFloat())
    val pos by animateFloatAsState(target, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium), label = "cérebro")
    val sparks = remember { ArrayList<Spark>() }
    var tick by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val rnd = Random(7)
        while (true) {
            withFrameNanos { t ->
                val spawn = 1 + (pos * 4).toInt()
                repeat(spawn) {
                    sparks += Spark(rnd.nextFloat() * pos, rnd.nextFloat(), 0.002f + rnd.nextFloat() * 0.006f, 1f,
                        if (rnd.nextFloat() < 0.55f) Color(0xFFC084FC) else Color(0xFF60A5FA), if (rnd.nextFloat() < 0.7f) 2f else 3f)
                }
                val it = sparks.iterator()
                while (it.hasNext()) {
                    val p = it.next()
                    p.x += p.v
                    p.life -= 0.02f
                    if (p.life <= 0f || p.x > pos) it.remove()
                }
                tick = t.toFloat()
            }
        }
    }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Color(0xFF111113)).border(1.dp, Color(0x1AFFFFFF), RoundedCornerShape(22.dp)).padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.home_ai_level), color = Color(0x8CFFFFFF), fontSize = 17.sp)
            Spacer(Modifier.size(6.dp))
            Text(levels[value], color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.home_ai_faster), color = Color(0x73FFFFFF), fontSize = 13.sp, modifier = Modifier.weight(1f))
            Text(stringResource(R.string.home_ai_smarter), color = Color(0x73FFFFFF), fontSize = 13.sp)
        }
        Spacer(Modifier.height(8.dp))
        BoxWithConstraints(
            Modifier.fillMaxWidth().height(46.dp).clip(RoundedCornerShape(12.dp)).background(Color(0x0FFFFFFF))
                .pointerInput(steps) {
                    detectTapGestures { o -> onChange(((o.x / size.width) * steps).let { kotlin.math.round(it).toInt() }.coerceIn(0, steps)) }
                }
                .pointerInput(steps) {
                    detectHorizontalDragGestures(
                        onDragEnd = { drag?.let { onChange(kotlin.math.round(it * steps).toInt().coerceIn(0, steps)) }; drag = null },
                        onDragCancel = { drag = null },
                    ) { change, _ -> drag = (change.position.x / size.width).coerceIn(0f, 1f) }
                },
        ) {
            val w = maxWidth
            Box(Modifier.fillMaxHeight().fillMaxWidth(pos.coerceAtLeast(0.001f)).background(Brush.horizontalGradient(listOf(Color(0x1A7C3AED), Color(0x59D946EF), Color(0x6638BDF8)))))
            Canvas(Modifier.fillMaxSize()) {
                tick // lê o relógio de quadros para redesenhar as faíscas a cada quadro
                val g = 2.dp.toPx()
                for (p in sparks) {
                    drawRect(p.color.copy(alpha = p.life.coerceIn(0f, 1f)), Offset((p.x * size.width / g).toInt() * g, (p.y * size.height / g).toInt() * g), Size(p.s * g / 2, p.s * g / 2))
                }
                for (i in 0..steps) drawCircle(Color(0x40FFFFFF), 2.5.dp.toPx(), Offset(size.width * i / steps, size.height / 2))
            }
            Box(Modifier.offset(x = w * pos - 22.dp).size(44.dp).align(Alignment.CenterStart), contentAlignment = Alignment.Center) {
                Box(Modifier.size(30.dp).shadow(18.dp, CircleShape, ambientColor = Color(0xFFEC4899), spotColor = Color(0xFFA855F7)))
                Icon(Icons.Rounded.Psychology, null, tint = Color(0xFFF9A8D4), modifier = Modifier.size(32.dp))
            }
        }
        Spacer(Modifier.height(6.dp))
        BoxWithConstraints(Modifier.fillMaxWidth().height(20.dp)) {
            Text(stringResource(R.string.home_ai_recommended), color = Color(0x73FFFFFF), fontSize = 13.sp, modifier = Modifier.offset(x = maxWidth / steps - 44.dp))
        }
    }
}
