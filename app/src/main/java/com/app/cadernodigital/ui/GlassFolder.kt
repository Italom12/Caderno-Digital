package com.app.cadernodigital.ui

import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.app.cadernodigital.ui.theme.LocalPalette

/** Quanto cada folha gira e se afasta do centro com a pasta aberta (posição 0 = esquerda, 2 = direita). */
private val SHEET_TILT = floatArrayOf(-10f, 1.5f, 12f)
private val SHEET_SHIFT = floatArrayOf(-0.21f, 0f, 0.21f)

/** Parte da altura da pasta que o painel de vidro da frente cobre. */
private const val GLASS_HEIGHT = 0.58f

/**
 * Uma pasta de vidro: o fundo com a aba, até três folhas (miniaturas das notas) aparecendo por
 * cima, e na frente um painel fosco e translúcido que desfoca as folhas atrás dele. Com [open]
 * de 0 a 1 as folhas se abrem em leque e sobem, como quem espia o que tem dentro. [tint] colore
 * de leve o fundo da pasta; [front] desenha o nome e os botões sobre o vidro.
 */
@Composable
fun GlassFolder(
    sheets: List<ImageBitmap?>,
    open: Float,
    tint: Color?,
    modifier: Modifier = Modifier,
    front: @Composable () -> Unit,
) {
    val palette = LocalPalette.current
    val dark = palette.isDark
    val fan by animateFloatAsState(open, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow), label = "leque")
    val plain = if (dark) Color(0xFF1A1A1D) else Color(0xFFE4E4E8)
    val back = tint?.let { lerpColor(plain, it, if (dark) 0.38f else 0.30f) } ?: plain
    val paper = if (dark) Color(0xFF2A2A2F) else Color.White
    val corner = 22.dp
    val shown = sheets.take(3).ifEmpty { listOf(null) }

    BoxWithConstraints(modifier) {
        val w = maxWidth
        val h = maxHeight
        // Fundo da pasta com a aba no canto superior esquerdo.
        Box(
            Modifier.fillMaxSize().drawBehind {
                val r = corner.toPx()
                val tabH = size.height * 0.11f
                drawRoundRect(back, topLeft = Offset(0f, tabH), size = Size(size.width, size.height - tabH), cornerRadius = CornerRadius(r, r))
                drawRoundRect(back, topLeft = Offset.Zero, size = Size(size.width * 0.42f, tabH * 2.2f), cornerRadius = CornerRadius(r * 0.7f, r * 0.7f))
            },
        )
        Sheets(shown, fan, paper, w, h)
        // O vidro: as mesmas folhas desfocadas por trás (Android 12+), um véu em degradê e um brilho na borda.
        val glass = RoundedCornerShape(corner)
        Box(Modifier.fillMaxWidth().fillMaxHeight(GLASS_HEIGHT).align(Alignment.BottomCenter).clip(glass)) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Box(
                    Modifier.requiredSize(w, h).align(Alignment.BottomCenter).blur(16.dp)
                        .drawBehind { drawRect(back) },
                ) { Sheets(shown, fan, paper, w, h) }
            }
            Box(
                Modifier.fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            if (dark) listOf(Color(0x99303035), Color(0xCC141416))
                            else listOf(Color(0x99FFFFFF), Color(0xDDF6F6F8)),
                        ),
                    )
                    .border(
                        1.dp,
                        Brush.verticalGradient(
                            if (dark) listOf(Color(0x47FFFFFF), Color(0x0FFFFFFF))
                            else listOf(Color(0xFFFFFFFF), Color(0x80FFFFFF)),
                        ),
                        glass,
                    ),
            )
            front()
        }
    }
}

/** As folhas em leque, em coordenadas da pasta inteira ([w] × [h]). */
@Composable
private fun Sheets(shown: List<ImageBitmap?>, fan: Float, paper: Color, w: Dp, h: Dp) {
    Box(Modifier.size(w, h)) {
        shown.forEachIndexed { i, img ->
            val slot = when (shown.size) { 1 -> 1; 2 -> i * 2; else -> i }
            val rest = SHEET_TILT[slot] * 0.35f
            val tilt = rest + (SHEET_TILT[slot] - rest) * fan
            val dx = w * SHEET_SHIFT[slot] * (0.55f + 0.45f * fan)
            // Fechada, a folha do meio fica um pouco mais alta; aberta, todas sobem.
            val lift = if (slot == 1) 0.03f else 0f
            val dy = h * (0.20f - lift - 0.17f * fan)
            Sheet(
                img, paper,
                Modifier.size(w * 0.46f, h * 0.62f).align(Alignment.TopCenter)
                    .offset(x = dx, y = dy)
                    .graphicsLayer { rotationZ = tilt },
            )
        }
    }
}

/** Uma folha de papel com a miniatura da nota, ou com uma pauta suave enquanto ela carrega. */
@Composable
private fun Sheet(img: ImageBitmap?, paper: Color, modifier: Modifier) {
    val shape = RoundedCornerShape(10.dp)
    Box(modifier.shadow(6.dp, shape, ambientColor = Color(0x33000000), spotColor = Color(0x33000000)).clip(shape).background(paper)) {
        if (img != null) {
            Image(img, null, contentScale = ContentScale.Crop, alignment = Alignment.TopCenter, modifier = Modifier.fillMaxSize())
        } else {
            Box(
                Modifier.fillMaxSize().drawBehind {
                    val line = Color(0x24808080)
                    var y = size.height * 0.22f
                    while (y < size.height * 0.9f) {
                        drawLine(line, Offset(size.width * 0.14f, y), Offset(size.width * 0.86f, y), strokeWidth = 1.2f)
                        y += size.height * 0.11f
                    }
                },
            )
        }
    }
}

private fun lerpColor(a: Color, b: Color, t: Float): Color = Color(
    red = a.red + (b.red - a.red) * t,
    green = a.green + (b.green - a.green) * t,
    blue = a.blue + (b.blue - a.blue) * t,
    alpha = 1f,
)
