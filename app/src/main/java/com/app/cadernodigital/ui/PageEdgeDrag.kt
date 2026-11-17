package com.app.cadernodigital.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.cadernodigital.R
import com.app.cadernodigital.core.geometry.Pt
import com.app.cadernodigital.core.model.PageEdge
import com.app.cadernodigital.core.model.PageMargins
import com.app.cadernodigital.core.model.resolvedMargins
import com.app.cadernodigital.core.model.sourceHeight
import com.app.cadernodigital.core.model.sourceWidth
import kotlin.math.roundToInt

private val HANDLE = 44.dp

/**
 * "Arrastar as bordas": quatro alças no meio das bordas da página atual; puxar uma para fora
 * estende a página daquele lado (empurrar para dentro recolhe). O que já está escrito não sai do
 * lugar — só o papel cresce. A mudança entra quando a alça é solta.
 */
@Composable
fun PageEdgeDrag(editor: Editor) {
    if (!editor.edgeDragMode || !editor.noteOpen || editor.canvasOpen) return
    val density = LocalDensity.current
    // A tela anda (rolagem, zoom) sem avisar esta camada: ela relê a posição da página algumas vezes por segundo.
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(120); tick++ } }
    var overlayAt by remember { mutableStateOf(Offset.Zero) }
    var drag by remember { mutableStateOf<Pair<PageEdge, Float>?>(null) }

    Box(Modifier.fillMaxSize().onGloballyPositioned { overlayAt = it.positionInWindow() }) {
        @Suppress("UNUSED_EXPRESSION") tick
        val st = editor.state
        val index = st.currentPageIndex()
        val page = st.document.pages.getOrNull(index)
        val pr = st.pageRects.getOrNull(index)
        if (page != null && pr != null) {
            val loc = IntArray(2).also { editor.view.getLocationInWindow(it) }
            fun screen(x: Double, y: Double): Offset {
                val p = st.contentToViewport(Pt(x, y))
                return Offset((p.x + loc[0] - overlayAt.x).toFloat(), (p.y + loc[1] - overlayAt.y).toFloat())
            }
            val tl = screen(pr.x, pr.y)
            val br = screen(pr.x + pr.w, pr.y + pr.h)
            // O contorno do papel como vai ficar, enquanto uma alça é puxada.
            val d = drag
            val l = tl.x - (if (d?.first == PageEdge.LEFT) d.second else 0f)
            val r = br.x + (if (d?.first == PageEdge.RIGHT) d.second else 0f)
            val t = tl.y - (if (d?.first == PageEdge.TOP) d.second else 0f)
            val b = br.y + (if (d?.first == PageEdge.BOTTOM) d.second else 0f)
            Canvas(Modifier.fillMaxSize()) {
                drawRect(
                    Color(0xFF3B82F6), Offset(l, t), androidx.compose.ui.geometry.Size(r - l, b - t),
                    style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))),
                )
            }
            val hPx = with(density) { HANDLE.toPx() }
            listOf(
                PageEdge.LEFT to Offset(l, (t + b) / 2), PageEdge.RIGHT to Offset(r, (t + b) / 2),
                PageEdge.TOP to Offset((l + r) / 2, t), PageEdge.BOTTOM to Offset((l + r) / 2, b),
            ).forEach { (edge, c) ->
                Box(
                    Modifier.offset { IntOffset((c.x - hPx / 2).roundToInt(), (c.y - hPx / 2).roundToInt()) }
                        .size(HANDLE).shadow(8.dp, CircleShape).background(Color(0xFF3B82F6), CircleShape)
                        .border(3.dp, Color.White, CircleShape)
                        .pointerInput(edge, index) {
                            detectDragGestures(
                                onDragStart = { drag = edge to 0f },
                                onDragCancel = { drag = null },
                                onDragEnd = {
                                    val moved = drag?.second ?: 0f
                                    drag = null
                                    // Pixels de tela para a fração da largura (ou altura) da própria página.
                                    val size = if (edge == PageEdge.LEFT || edge == PageEdge.RIGHT) page.sourceWidth else page.sourceHeight
                                    val delta = moved / st.zoom / size
                                    val now = page.resolvedMargins(st.document).edge(edge) ?: 0.0
                                    val next = (now + delta).coerceIn(0.0, PageMargins.MAX)
                                    editor.setCurrentPageMargins(page.margins.withEdge(edge, if (next < 0.005) null else next))
                                },
                            ) { change, amount ->
                                change.consume()
                                val out = when (edge) {
                                    PageEdge.LEFT -> -amount.x
                                    PageEdge.RIGHT -> amount.x
                                    PageEdge.TOP -> -amount.y
                                    PageEdge.BOTTOM -> amount.y
                                }
                                drag = edge to ((drag?.second ?: 0f) + out)
                            }
                        },
                )
            }
        }
        // Concluir: some com as alças.
        Row(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 40.dp).shadow(10.dp, CircleShape)
                .background(Color(0xF21C1C1F), RoundedCornerShape(50)).clickable { editor.edgeDragMode = false }
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.edge_drag_done), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}
