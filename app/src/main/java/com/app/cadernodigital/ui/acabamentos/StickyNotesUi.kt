package com.app.cadernodigital.ui.acabamentos

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.cadernodigital.R
import com.app.cadernodigital.core.geometry.Pt
import com.app.cadernodigital.core.model.EditStickies
import com.app.cadernodigital.core.model.PageSticky
import com.app.cadernodigital.core.model.Rgba
import com.app.cadernodigital.core.model.Stickies
import com.app.cadernodigital.core.pal.Pen
import com.app.cadernodigital.core.pal.Renderer
import com.app.cadernodigital.ui.AlertDialog
import com.app.cadernodigital.ui.Editor
import com.app.cadernodigital.ui.theme.LocalPalette
import com.app.cadernodigital.ui.theme.toComposeColor

/** Uma nota adesiva aberta para ler/editar: a [sticky] da página [pageIndex]; [isNew] ainda não foi guardada. */
class StickyOpen(val editor: Editor, val pageIndex: Int, val sticky: PageSticky, val isNew: Boolean)

/**
 * As notas adesivas soltas na página (seção 6): um ícone de nota preso a um ponto, que abre o texto
 * com um toque. É um item próprio da página (não uma marcação do PDF), então funciona em qualquer
 * página, com ou sem texto no PDF, e sai no PDF exportado como nota (anotação de texto).
 */
object StickyNotesUi {
    var open by mutableStateOf<StickyOpen?>(null)

    /** Começa uma nota nova no ponto [content] (espaço do conteúdo) da nota de [editor]. */
    fun createAt(editor: Editor, content: Pt) {
        val state = editor.state
        val i = state.pageIndexAtContent(content) ?: return
        val local = state.toPageSpace(i, content)
        open = StickyOpen(editor, i, Stickies.create(local, System.currentTimeMillis()), isNew = true)
    }

    /** Um toque de dedo na página [pageIndex]: abre a nota cujo ícone foi tocado. True = tratado. */
    fun onTap(editor: Editor, pageIndex: Int, viewport: Pt): Boolean {
        val page = editor.state.document.pages.getOrNull(pageIndex) ?: return false
        if (page.stickies.isEmpty()) return false
        val dp = editor.state.devicePxPerDp
        val hit = Stickies.hit(page.stickies, viewport, Stickies.TOUCH_DP * dp) { centerOf(editor, pageIndex, it) } ?: return false
        open = StickyOpen(editor, pageIndex, hit, isNew = false)
        return true
    }

    private fun centerOf(editor: Editor, pageIndex: Int, s: PageSticky): Pt =
        editor.state.contentToViewport(editor.state.fromPageSpace(pageIndex, s.at))

    /** Guarda o texto e a cor de [o] (desfazível). Uma nota nova sem texto não é criada. */
    fun save(o: StickyOpen, text: String, color: Rgba) {
        open = null
        val page = o.editor.state.document.pages.getOrNull(o.pageIndex) ?: return
        if (o.isNew && text.isBlank()) return
        if (!o.isNew && text == o.sticky.text && color == o.sticky.color) return
        val s = o.sticky.copy(text = text, color = color, lastModifiedAt = System.currentTimeMillis())
        o.editor.applyMarkupEdit(EditStickies.of(page, Stickies.put(page.stickies, s)))
    }

    /** Apaga a nota de [o] (já confirmada; desfazível). */
    fun remove(o: StickyOpen) {
        open = null
        val page = o.editor.state.document.pages.getOrNull(o.pageIndex) ?: return
        if (page.stickies.none { it.uuid == o.sticky.uuid }) return
        o.editor.applyMarkupEdit(EditStickies.of(page, Stickies.without(page.stickies, o.sticky.uuid)))
        o.editor.message = o.editor.appCtx.getString(R.string.acab_sticky_removed)
    }

    /** Os ícones das notas nas páginas à vista, em px da tela, por cima de tudo. */
    fun draw(editor: Editor, r: Renderer) {
        val state = editor.state
        val doc = state.document
        val dp = state.devicePxPerDp
        val view = state.visibleContentRect()
        val side = Stickies.ICON_DP * dp
        for (i in state.drawablePageRange()) {
            val pr = state.pageRects.getOrNull(i) ?: continue
            if (!pr.intersects(view)) continue
            val page = doc.pages.getOrNull(i) ?: continue
            for (s in page.stickies) {
                val c = centerOf(editor, i, s)
                val (body, flap) = Stickies.outline(c, side)
                val edge = shade(s.color)
                r.fillPolygon(body, s.color)
                r.strokePolygon(body, Pen(edge, 1.2 * dp))
                r.fillPolygon(flap, edge.withAlpha(200))
                val pen = Pen(edge, 1.4 * dp)
                for (k in 0 until 3) {
                    val y = c.y - side * 0.22 + k * side * 0.18
                    val right = if (k == 2) c.x + side * 0.05 else c.x + side * 0.28
                    r.strokePolyline(listOf(Pt(c.x - side * 0.28, y), Pt(right, y)), pen)
                }
            }
        }
    }

    private fun shade(c: Rgba): Rgba = Rgba((c.r * 0.6).toInt(), (c.g * 0.6).toInt(), (c.b * 0.6).toInt())
}

/** O diálogo da nota adesiva aberta (ler, editar, mudar a cor, apagar com confirmação). */
@Composable
fun StickyNoteDialog(editor: Editor) {
    val o = StickyNotesUi.open?.takeIf { it.editor === editor } ?: return
    val palette = LocalPalette.current
    var text by remember(o) { mutableStateOf(o.sticky.text) }
    var color by remember(o) { mutableStateOf(o.sticky.color) }
    var confirmDelete by remember(o) { mutableStateOf(false) }
    val close = { StickyNotesUi.open = null }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.acab_sticky_delete_q)) },
            text = { Text(stringResource(R.string.acab_sticky_delete_sub), color = palette.textDim.toComposeColor()) },
            confirmButton = { TextButton(onClick = { StickyNotesUi.remove(o) }) { Text(stringResource(R.string.acab_sticky_delete)) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel), color = palette.textDim.toComposeColor()) } },
        )
        return
    }
    AlertDialog(
        onDismissRequest = { StickyNotesUi.save(o, text, color) },
        title = { Text(stringResource(if (o.isNew) R.string.acab_sticky_new else R.string.acab_sticky_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    text, { text = it },
                    placeholder = { Text(stringResource(R.string.acab_sticky_hint)) },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (c in Stickies.COLORS) {
                        Box(
                            Modifier.size(28.dp).clip(CircleShape).background(c.toComposeColor())
                                .border(if (c == color) 2.5.dp else 1.dp, (if (c == color) palette.text else palette.border).toComposeColor(), CircleShape)
                                .clickable { color = c },
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { StickyNotesUi.save(o, text, color) }) { Text(stringResource(R.string.link_save)) } },
        dismissButton = {
            Row {
                if (!o.isNew) {
                    TextButton(onClick = { confirmDelete = true }) { Text(stringResource(R.string.acab_sticky_delete), color = palette.textDim.toComposeColor()) }
                }
                TextButton(onClick = close) { Text(stringResource(R.string.cancel), color = palette.textDim.toComposeColor()) }
            }
        },
    )
}
