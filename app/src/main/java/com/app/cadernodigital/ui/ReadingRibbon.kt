package com.app.cadernodigital.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkBorder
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.cadernodigital.R

private val RIBBON = Color(0xFFD9483B)

/**
 * O marcador de leitura na tela: uma fita vermelha pendurada no canto quando a página do marcador
 * está aberta, e, ao abrir a nota longe dele, uma pílula "Ir para o marcador" por alguns segundos.
 */
@Composable
fun ReadingRibbon(editor: Editor) {
    val mark = editor.readingMarker ?: return
    Box(Modifier.fillMaxSize()) {
        // A fita: aparece descendo quando a página marcada é a da tela.
        AnimatedVisibility(
            editor.pageIndex == mark,
            Modifier.align(Alignment.TopEnd).padding(end = 28.dp, top = 96.dp),
            enter = slideInVertically { -it } + fadeIn(), exit = slideOutVertically { -it } + fadeOut(),
        ) {
            Canvas(Modifier.size(22.dp, 46.dp).clickable { editor.toggleReadingMarker() }) {
                val p = Path().apply {
                    moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width, size.height)
                    lineTo(size.width / 2, size.height * 0.78f); lineTo(0f, size.height); close()
                }
                drawPath(p, RIBBON)
                drawLine(Color(0x33FFFFFF), Offset(size.width * 0.3f, 0f), Offset(size.width * 0.3f, size.height * 0.85f), 2f)
            }
        }
        // Ao abrir a nota numa página diferente da marcada: um convite para voltar ao marcador.
        var invite by remember(mark) { mutableStateOf(editor.pageIndex != mark) }
        LaunchedEffect(mark) { kotlinx.coroutines.delay(6000); invite = false }
        AnimatedVisibility(
            invite && editor.pageIndex != mark,
            Modifier.align(Alignment.BottomCenter).padding(bottom = 32.dp),
            enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut(),
        ) {
            Row(
                Modifier.shadow(12.dp, CircleShape).background(Color(0xF21C1C1F), CircleShape)
                    .clickable { invite = false; editor.goToReadingMarker() }
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.BookmarkBorder, null, tint = RIBBON, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.marker_go, mark + 1), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
