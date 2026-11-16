package com.app.cadernodigital.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toPixelMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.sin
import kotlin.random.Random

/** Uma partícula: de onde sai, para onde voa, a cor do pixel e quando se solta (0..1). */
private class Particle(val x: Float, val y: Float, val vx: Float, val vy: Float, val size: Float, val color: Color, val start: Float)

/** Parte do tempo em que a varredura atravessa o cartão; no resto as últimas partículas terminam de voar. */
private const val SWEEP = 0.6f
private const val DURATION_MS = 1100

/** Amostra os pixels do cartão a cada [step] px: cada pixel opaco vira uma partícula com a cor dele. */
private fun particlesOf(img: ImageBitmap, step: Int = 6): List<Particle> {
    val map = img.toPixelMap()
    val rnd = Random(img.width * 31 + img.height)
    val out = ArrayList<Particle>()
    var y = 0
    while (y < img.height) {
        var x = 0
        while (x < img.width) {
            val c = map[x, y]
            if (c.alpha > 0.1f && rnd.nextFloat() > 0.3f) {
                out += Particle(
                    x.toFloat(), y.toFloat(),
                    vx = 40f + rnd.nextFloat() * 140f,
                    vy = -(20f + rnd.nextFloat() * 110f),
                    size = 3f + rnd.nextFloat() * 4f,
                    color = c,
                    start = x.toFloat() / img.width * SWEEP + rnd.nextFloat() * 0.08f,
                )
            }
            x += step
        }
        y += step
    }
    return out
}

/**
 * Desintegra o conteúdo em partículas (efeito "estalo"): grava o que está desenhado, varre da
 * esquerda para a direita apagando o cartão e solta partículas com as cores reais dos pixels.
 * Ao terminar chama [onDone] — quem chama remove o item da lista.
 */
@Composable
fun DissolveBox(active: Boolean, onDone: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val layer = rememberGraphicsLayer()
    val progress = remember { Animatable(0f) }
    var parts by remember { mutableStateOf<List<Particle>?>(null) }
    val done by rememberUpdatedState(onDone)
    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        val img = layer.toImageBitmap()
        parts = withContext(Dispatchers.Default) { particlesOf(img) }
        progress.snapTo(0f)
        progress.animateTo(1f, tween(DURATION_MS, easing = LinearEasing))
        done()
    }
    Box(
        modifier.drawWithContent {
            layer.record { this@drawWithContent.drawContent() }
            val p = parts
            if (p == null) {
                drawLayer(layer)
                return@drawWithContent
            }
            val t = progress.value
            val sweep = (t / SWEEP).coerceAtMost(1f) * size.width
            clipRect(left = sweep) { this@drawWithContent.drawLayer(layer) }
            for (q in p) {
                val age = (t - q.start) / (1f - SWEEP)
                if (age < 0f || age > 1f) continue
                val wobble = sin(age * 9f + q.y) * 4f
                drawRect(
                    q.color.copy(alpha = q.color.alpha * (1f - age)),
                    topLeft = Offset(q.x + q.vx * age + wobble, q.y + q.vy * age),
                    size = Size(q.size * (1f - age * 0.5f), q.size * (1f - age * 0.5f)),
                )
            }
        },
    ) { content() }
}
