package com.app.cadernodigital.focus

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.sin

/** A grade da cena: 64 x 40 "pixels" grandes. */
private const val GW = 64
private const val GH = 40

/** Linha do chão (a grama começa aqui). */
private const val GROUND = 29

/**
 * A cena em pixel art da tela de Foco, desenhada à mão em retângulos numa grade de 64 x 40:
 * um jardim com cerquinha e casinha; o céu muda com a [hour] do dia (0..24, com fração), as nuvens
 * andam devagar, o sol ou a lua cruzam o céu, e o pé de tomate cresce em estágios com o [growth]
 * (0..1) da sessão. [resting] (pausa) mostra uma borboleta voando em volta da planta.
 */
@Composable
fun PixelFarm(hour: Float, growth: Float, resting: Boolean, modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition(label = "cena")
    val cloud by t.animateFloat(0f, 1f, infiniteRepeatable(tween(90_000, easing = LinearEasing)), label = "nuvens")
    val blink by t.animateFloat(0f, 1f, infiniteRepeatable(tween(2_400, easing = LinearEasing), RepeatMode.Restart), label = "brilho")
    Canvas(modifier) {
        // Pixel inteiro (nítido), centralizado; a sobra das bordas fica com a cor do céu/terra.
        val cell = floor(minOf(size.width / GW, size.height / GH)).coerceAtLeast(1f)
        val ox = floor((size.width - cell * GW) / 2f)
        val oy = floor((size.height - cell * GH) / 2f)
        val sky = skyColors(hour)
        // Preenche a área toda primeiro: céu em cima, terra embaixo.
        drawRect(sky[0], Offset.Zero, Size(size.width, oy + cell * 8))
        drawRect(SOIL_DARK, Offset(0f, oy + cell * (GH - 4)), Size(size.width, size.height))
        val px = Pixels(this, cell, ox, oy)
        drawSky(px, sky)
        drawStarsAndSun(px, hour, blink)
        drawClouds(px, cloud, hour)
        drawHills(px, hour)
        drawGround(px, hour)
        drawFence(px)
        drawHouse(px, hour)
        drawPlant(px, growth)
        if (resting) drawButterfly(px, blink)
        // As bordas laterais que sobraram fora da grade.
        if (ox > 0) {
            drawRect(sky.last(), Offset(0f, oy), Size(ox, cell * GROUND))
            drawRect(sky.last(), Offset(ox + cell * GW, oy), Size(size.width - ox - cell * GW, cell * GROUND))
            drawRect(GRASS, Offset(0f, oy + cell * GROUND), Size(ox, cell * (GH - GROUND)))
            drawRect(GRASS, Offset(ox + cell * GW, oy + cell * GROUND), Size(size.width - ox - cell * GW, cell * (GH - GROUND)))
        }
    }
}

/** Pinta "pixels" da grade. */
private class Pixels(val d: DrawScope, val cell: Float, val ox: Float, val oy: Float) {
    fun dot(x: Int, y: Int, c: Color) = rect(x, y, 1, 1, c)
    fun rect(x: Int, y: Int, w: Int, h: Int, c: Color) {
        if (w <= 0 || h <= 0) return
        d.drawRect(c, Offset(ox + x * cell, oy + y * cell), Size(w * cell, h * cell))
    }
}

private val GRASS = Color(0xFF5BAA4A)
private val GRASS_DARK = Color(0xFF3F8A3A)
private val GRASS_LIGHT = Color(0xFF7CC75B)
private val SOIL = Color(0xFF8A5A3B)
private val SOIL_DARK = Color(0xFF6B4329)
private val WOOD = Color(0xFFC89B63)
private val WOOD_DARK = Color(0xFF9A7046)
private val WALL = Color(0xFFF1E4C8)
private val WALL_SHADE = Color(0xFFD9C6A0)
private val ROOF = Color(0xFFC8553D)
private val ROOF_DARK = Color(0xFF9E3E2D)
private val LEAF = Color(0xFF3E9B4F)
private val LEAF_LIGHT = Color(0xFF6CC06A)
private val TOMATO = Color(0xFFE5483B)
private val TOMATO_LIGHT = Color(0xFFFF7A5C)
private val FLOWER = Color(0xFFFFD447)

/** Quão escuro está (0 = dia, 1 = noite), para escurecer a paisagem. */
private fun nightness(hour: Float): Float = when {
    hour < 5f -> 1f
    hour < 7f -> 1f - (hour - 5f) / 2f
    hour < 17.5f -> 0f
    hour < 19.5f -> (hour - 17.5f) / 2f
    else -> 1f
}

private fun shade(c: Color, hour: Float): Color = lerp(c, Color(0xFF141B3A), nightness(hour) * 0.6f)

/** As faixas do céu, de cima para baixo, para a hora. */
private fun skyColors(hour: Float): List<Color> {
    val night = listOf(Color(0xFF0B1030), Color(0xFF121A45), Color(0xFF1B2558), Color(0xFF26306A))
    val dawn = listOf(Color(0xFF3B4A8C), Color(0xFF8A6FB0), Color(0xFFF2A07B), Color(0xFFFFD39A))
    val day = listOf(Color(0xFF5FB4F0), Color(0xFF7CC4F4), Color(0xFF9BD3F7), Color(0xFFBFE3F9))
    val dusk = listOf(Color(0xFF2E3A7A), Color(0xFF8E4F8F), Color(0xFFE9765A), Color(0xFFFFB067))
    fun mix(a: List<Color>, b: List<Color>, f: Float) = a.indices.map { lerp(a[it], b[it], f.coerceIn(0f, 1f)) }
    return when {
        hour < 4.5f -> night
        hour < 6f -> mix(night, dawn, (hour - 4.5f) / 1.5f)
        hour < 8f -> mix(dawn, day, (hour - 6f) / 2f)
        hour < 16.5f -> day
        hour < 18f -> mix(day, dusk, (hour - 16.5f) / 1.5f)
        hour < 19.5f -> mix(dusk, night, (hour - 18f) / 1.5f)
        else -> night
    }
}

private fun drawSky(p: Pixels, sky: List<Color>) {
    // Faixas com uma linha pontilhada entre elas: o degradê "de pixel".
    val band = GROUND / sky.size + 1
    for (y in 0 until GROUND) {
        val i = (y / band).coerceAtMost(sky.size - 1)
        p.rect(0, y, GW, 1, sky[i])
        if (y % band == band - 1 && i + 1 < sky.size) {
            for (x in 0 until GW step 2) p.dot(x + (y and 1), y, sky[i + 1])
        }
    }
}

private val STARS = listOf(3 to 2, 9 to 6, 15 to 3, 22 to 8, 28 to 2, 35 to 5, 41 to 1, 47 to 7, 53 to 3, 59 to 6, 12 to 11, 44 to 12, 31 to 10, 56 to 11)

private fun drawStarsAndSun(p: Pixels, hour: Float, blink: Float) {
    val n = nightness(hour)
    if (n > 0.3f) {
        val a = ((n - 0.3f) / 0.7f).coerceIn(0f, 1f)
        STARS.forEachIndexed { i, (x, y) ->
            val tw = ((blink * STARS.size + i) % STARS.size) < 1.5f // uma ou duas estrelas piscam de cada vez
            p.dot(x, y, Color.White.copy(alpha = a * if (tw) 0.35f else 0.9f))
        }
    }
    // O sol de 6h às 18h e a lua no resto: sobem num arco da esquerda para a direita.
    val isDay = hour in 6f..18f
    val f = if (isDay) (hour - 6f) / 12f else ((hour + 6f) % 24f) / 12f
    val cx = (4 + f * (GW - 12)).toInt()
    val cy = (17 - sin(f * PI).toFloat() * 14f).toInt()
    if (isDay) {
        val sun = Color(0xFFFFE066)
        val glow = Color(0x55FFF2B0)
        p.rect(cx - 1, cy - 4, 4, 8, glow); p.rect(cx - 3, cy - 2, 8, 4, glow)
        p.rect(cx - 1, cy - 3, 4, 6, sun); p.rect(cx - 2, cy - 2, 6, 4, sun)
        p.rect(cx, cy - 2, 2, 1, Color(0xFFFFF6C8))
    } else {
        val moon = Color(0xFFF4F1E1)
        p.rect(cx - 1, cy - 3, 4, 6, moon); p.rect(cx - 2, cy - 2, 6, 4, moon)
        // A parte escura da lua crescente, com a cor do céu daquela altura.
        val sky = skyColors(hour)[(cy / (GROUND / 4 + 1)).coerceIn(0, 3)]
        p.rect(cx + 1, cy - 3, 3, 5, sky); p.rect(cx + 2, cy - 2, 2, 4, sky)
        p.dot(cx - 1, cy, Color(0xFFD9D4BC))
    }
}

/** Uma nuvem de pixels com [w] de largura. */
private fun cloudAt(p: Pixels, x: Int, y: Int, w: Int, c: Color, shadow: Color) {
    p.rect(x + 2, y, w - 5, 1, c)
    p.rect(x + 1, y + 1, w - 2, 1, c)
    p.rect(x, y + 2, w, 2, c)
    p.rect(x + 1, y + 4, w - 2, 1, shadow)
}

private fun drawClouds(p: Pixels, phase: Float, hour: Float) {
    val n = nightness(hour)
    val c = lerp(Color(0xFFFFFFFF), Color(0xFF59628F), n)
    val s = lerp(Color(0xFFDCE9F5), Color(0xFF3E4672), n)
    // Três nuvens a velocidades diferentes, dando a volta pela tela.
    listOf(Triple(0f, 4, 12), Triple(0.45f, 9, 9), Triple(0.75f, 2, 7)).forEachIndexed { i, (start, y, w) ->
        val speed = 1f + i * 0.6f
        val span = GW + w
        val x = (((start + phase * speed) % 1f) * span).toInt() - w
        cloudAt(p, x, y, w, c, s)
    }
}

private fun drawHills(p: Pixels, hour: Float) {
    val far = shade(Color(0xFF8CC7A1), hour)
    val near = shade(Color(0xFF6DB37E), hour)
    for (x in 0 until GW) {
        val h1 = (3 + 2.5 * sin(x / 9.0) + 1.5 * sin(x / 4.0 + 1)).toInt().coerceAtLeast(1)
        p.rect(x, GROUND - h1 - 2, 1, h1 + 2, far)
        val h2 = (2 + 2 * sin(x / 7.0 + 2.2)).toInt().coerceAtLeast(0)
        p.rect(x, GROUND - h2, 1, h2, near)
    }
}

private fun drawGround(p: Pixels, hour: Float) {
    val g = shade(GRASS, hour)
    val gd = shade(GRASS_DARK, hour)
    val gl = shade(GRASS_LIGHT, hour)
    p.rect(0, GROUND, GW, GH - GROUND, g)
    // Tufos de grama.
    for (x in 0 until GW step 3) p.dot(x + (x / 3 and 1), GROUND, gl)
    for (x in 1 until GW step 5) p.dot(x, GROUND + 3 + (x and 1), gd)
    // O canteiro de terra no meio, com sulcos.
    val soil = shade(SOIL, hour)
    val soilD = shade(SOIL_DARK, hour)
    p.rect(24, GROUND + 4, 16, 4, soil)
    p.rect(25, GROUND + 8, 14, 1, soilD)
    for (x in 25 until 39 step 3) p.dot(x, GROUND + 5, soilD)
    for (x in 26 until 39 step 3) p.dot(x, GROUND + 7, soilD)
    // A trilha que vai até a casinha.
    p.rect(50, GROUND + 4, 3, GH - GROUND - 4, shade(Color(0xFFD8C08A), hour))
}

private fun drawFence(p: Pixels) {
    // Cerquinha na esquerda: estacas com ponta e duas travessas.
    for (i in 0 until 6) {
        val x = 2 + i * 4
        p.rect(x, GROUND - 5, 2, 7, WOOD)
        p.dot(x, GROUND - 6, WOOD)
        p.rect(x + 1, GROUND - 4, 1, 6, WOOD_DARK)
    }
    p.rect(1, GROUND - 3, 23, 1, WOOD)
    p.rect(1, GROUND, 23, 1, WOOD)
    p.rect(1, GROUND - 2, 23, 1, WOOD_DARK.copy(alpha = 0.5f))
}

private fun drawHouse(p: Pixels, hour: Float) {
    val x = 44
    val top = GROUND - 9
    // Telhado em degraus.
    for (r in 0 until 5) p.rect(x - 1 + r, top - 5 + r - 1, 16 - r * 2, 1, if (r == 0) ROOF_DARK else ROOF)
    p.rect(x - 2, top - 1, 18, 1, ROOF_DARK)
    // Paredes.
    p.rect(x, top, 14, 9, WALL)
    p.rect(x + 12, top, 2, 9, WALL_SHADE)
    // Chaminé.
    p.rect(x + 10, top - 7, 2, 3, Color(0xFF8E8A86))
    // Porta e janela (a janela acende à noite).
    p.rect(x + 6, top + 3, 3, 6, WOOD_DARK)
    p.dot(x + 8, top + 6, FLOWER)
    val lit = nightness(hour) > 0.5f
    val win = if (lit) Color(0xFFFFD66B) else Color(0xFF8FC9EE)
    p.rect(x + 1, top + 2, 4, 3, win)
    p.rect(x + 3, top + 2, 1, 3, WALL_SHADE)
    p.rect(x + 1, top + 3, 4, 1, WALL_SHADE)
    p.rect(x + 10, top + 2, 2, 3, win)
}

/** O pé de tomate, em seis estágios: semente, broto, folhinhas, caule, flor e tomates. */
private fun drawPlant(p: Pixels, growth: Float) {
    val stage = (growth.coerceIn(0f, 1f) * 5.999f).toInt()
    val cx = 31
    val base = GROUND + 4 // onde o caule sai da terra
    // O montinho de terra.
    p.rect(cx - 2, base - 1, 5, 1, SOIL_DARK)
    p.rect(cx - 1, base - 2, 3, 1, SOIL_DARK)
    when (stage) {
        0 -> p.dot(cx, base - 3, Color(0xFFE3C48A)) // a semente aparecendo
        else -> {
            val height = intArrayOf(0, 2, 4, 7, 9, 11)[stage]
            p.rect(cx, base - 2 - height, 1, height, LEAF)
            if (stage >= 1) { p.dot(cx - 1, base - 2 - height, LEAF_LIGHT); p.dot(cx + 1, base - 2 - height, LEAF_LIGHT) }
            if (stage >= 2) { p.rect(cx - 2, base - 4, 2, 1, LEAF_LIGHT); p.rect(cx + 1, base - 5, 2, 1, LEAF_LIGHT) }
            if (stage >= 3) {
                p.rect(cx - 3, base - 7, 3, 1, LEAF); p.dot(cx - 3, base - 8, LEAF_LIGHT)
                p.rect(cx + 1, base - 8, 3, 1, LEAF); p.dot(cx + 3, base - 9, LEAF_LIGHT)
            }
            if (stage >= 4) {
                p.rect(cx - 3, base - 10, 3, 1, LEAF_LIGHT)
                p.rect(cx + 1, base - 11, 2, 1, LEAF)
                if (stage == 4) { p.dot(cx - 3, base - 11, FLOWER); p.dot(cx + 2, base - 12, FLOWER) }
            }
            if (stage >= 5) {
                // Tomates maduros, com brilho.
                fun tomato(x: Int, y: Int) {
                    p.rect(x, y, 3, 2, TOMATO); p.rect(x + 1, y - 1, 1, 1, LEAF); p.dot(x, y, TOMATO_LIGHT)
                    p.rect(x, y + 2, 3, 1, Color(0xFFB8362C))
                }
                tomato(cx - 4, base - 9)
                tomato(cx + 2, base - 6)
                tomato(cx - 1, base - 14)
            }
        }
    }
}

private fun drawButterfly(p: Pixels, phase: Float) {
    val a = phase * 2f * PI.toFloat()
    val x = 31 + (sin(a) * 7f).toInt()
    val y = GROUND - 8 + (sin(a * 2f) * 2f).toInt()
    val wing = Color(0xFFFFA4C8)
    val open = (phase * 12f).toInt() % 2 == 0
    if (open) { p.dot(x - 1, y, wing); p.dot(x + 1, y, wing); p.dot(x - 1, y + 1, wing); p.dot(x + 1, y + 1, wing) }
    else { p.dot(x - 1, y, wing); p.dot(x + 1, y, wing) }
    p.dot(x, y, Color(0xFF3A2A2A)); p.dot(x, y + 1, Color(0xFF3A2A2A))
}
