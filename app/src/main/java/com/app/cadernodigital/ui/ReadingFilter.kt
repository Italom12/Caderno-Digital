package com.app.cadernodigital.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.app.cadernodigital.settings.Preferences

/** Tom quente do filtro amarelado: âmbar, como uma luz de leitura. */
private val WARM = Color(0xFFFFA726)

/** Quanto da intensidade vira opacidade em cada filtro (o amarelado satura rápido). */
private const val DIM_SCALE = 0.85f
private const val WARM_SCALE = 0.45f

/** Opacidade do filtro [filter] a [intensity] % (0 quando desligado). */
internal fun readingAlpha(filter: String, intensity: Int): Float {
    val i = intensity.coerceIn(Preferences.READING_MIN, Preferences.READING_MAX) / 100f
    return when (filter) {
        "dim" -> i * DIM_SCALE
        "warm" -> i * WARM_SCALE
        else -> 0f
    }
}

/**
 * O modo leitura: uma película por cima de todo o app (interface, página e PDF) que escurece ou
 * deixa a tela amarelada. Só desenha; os toques passam direto para o que está embaixo. Não muda
 * os arquivos nem a exportação.
 */
@Composable
fun ReadingFilterOverlay(filter: String, intensity: Int) {
    val target = readingAlpha(filter, intensity)
    val alpha by animateFloatAsState(target, tween(durationMillis = 220), label = "modo-leitura")
    // Guarda o último filtro ligado, para o desligar esmaecer na mesma cor.
    var last by remember { mutableStateOf(filter) }
    if (filter != "off") last = filter
    val color = if (last == "warm") WARM else Color.Black
    if (alpha <= 0f) return
    Canvas(Modifier.fillMaxSize()) { drawRect(color.copy(alpha = alpha)) }
}
