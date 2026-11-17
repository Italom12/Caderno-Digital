package com.app.cadernodigital.ui.ai

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.ManageSearch
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.cadernodigital.R
import com.app.cadernodigital.core.ai.InkLines
import com.app.cadernodigital.core.ai.InkTrace
import com.app.cadernodigital.core.geometry.Pt
import com.app.cadernodigital.core.geometry.Rect
import com.app.cadernodigital.core.model.ImageItem
import com.app.cadernodigital.core.model.Stroke
import com.app.cadernodigital.core.model.TextItem
import com.app.cadernodigital.platform.HandwritingIndexStore
import com.app.cadernodigital.platform.OnDeviceAi
import com.app.cadernodigital.ui.AlertDialog
import com.app.cadernodigital.ui.Editor
import com.app.cadernodigital.ui.theme.LocalPalette
import com.app.cadernodigital.ui.theme.toComposeColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Sobre o que as ferramentas de IA agem dentro da nota: a seleção do laço ou a página tocada.
 * Tudo é copiado no momento em que o menu abre, para a seleção poder sumir depois.
 */
class NoteAiTarget(
    val editor: Editor,
    val pageIndex: Int,
    /** Traços já prontos para o reconhecedor (os da seleção, ou os da página inteira). */
    val traces: List<InkTrace>,
    val fromSelection: Boolean,
    val image: ImageItem?,
    val text: String?,
    /** A caixa da seleção, em espaço da página; o texto inserido vai logo abaixo dela. */
    val bounds: Rect?,
)

/** O menu "IA no aparelho" da nota: aberto pelo menu da seleção ou pelo toque longo na página. */
object NoteAi {
    var target by mutableStateOf<NoteAiTarget?>(null)

    /** Abre sobre a seleção do laço. */
    fun openForSelection(editor: Editor) {
        val items = editor.controller.selectedItems()
        val pages = editor.state.document.pages
        val first = items.firstOrNull() ?: return openAtPage(editor, editor.state.currentPageIndex())
        val index = pages.indexOfFirst { p -> p.items.any { it === first } }.takeIf { it >= 0 } ?: editor.state.currentPageIndex()
        var box: Rect? = null
        for (it in items) box = box?.union(it.bounds()) ?: it.bounds()
        val texts = items.filterIsInstance<TextItem>().map { it.text }.filter { it.isNotBlank() }
        target = NoteAiTarget(
            editor, index, InkLines.fromStrokes(items.filterIsInstance<Stroke>()), true,
            items.filterIsInstance<ImageItem>().singleOrNull(), texts.joinToString("\n").ifBlank { null }, box,
        )
        editor.dismissSelectionMenu()
    }

    /** Abre sobre a página que fica em [content] (coordenadas do conteúdo). */
    fun openAt(editor: Editor, content: Pt) {
        openAtPage(editor, editor.state.pageIndexAtContent(content) ?: editor.state.currentPageIndex())
    }

    fun openAtPage(editor: Editor, index: Int) {
        val pages = editor.state.document.pages
        if (pages.isEmpty()) return
        val i = index.coerceIn(0, pages.lastIndex)
        target = NoteAiTarget(editor, i, InkLines.fromStrokes(pages[i].items.filterIsInstance<Stroke>()), false, null, null, null)
    }

    /** Guarda no índice da busca o texto reconhecido de uma página inteira da nota aberta. */
    fun remember(editor: Editor, page: Int, text: String) {
        val doc = editor.state.document
        val uri = editor.currentUri ?: return
        HandwritingIndexStore.putPage(editor.appCtx, doc.uuid, uri, editor.title, page, text)
    }
}

/** O menu da IA dentro da nota e os diálogos das ferramentas, para o painel de [editor] (a tela dividida tem dois). */
@Composable
fun NoteAiSheet(editor: Editor) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val flow = remember { AiFlow(ctx, scope) }
    // O alvo continua valendo enquanto a ferramenta escolhida trabalha (para inserir na página certa).
    var active by remember { mutableStateOf<NoteAiTarget?>(null) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) flow.removeBackground(uri) }

    NoteAi.target?.takeIf { it.editor === editor }?.let { t ->
        val close = { NoteAi.target = null }
        val run: (() -> Unit) -> Unit = { action -> active = t; close(); action() }
        AlertDialog(
            onDismissRequest = close,
            title = { Text(stringResource(R.string.ia_note_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (t.traces.isNotEmpty()) {
                        AiRow(Icons.Rounded.Draw, stringResource(if (t.fromSelection) R.string.ia_note_ink_selection else R.string.ia_note_ink_page),
                            stringResource(R.string.ia_note_traces, t.traces.size)) {
                            run {
                                flow.recognizeInk(t.traces) { text -> if (!t.fromSelection) NoteAi.remember(t.editor, t.pageIndex, text) }
                            }
                        }
                    }
                    if (t.image != null) {
                        AiRow(Icons.Rounded.DocumentScanner, stringResource(R.string.ia_note_ocr_image)) {
                            run { scope.launch { flow.readText(withContext(Dispatchers.IO) { AiFlow.decode(t.image.image.file, 3000) }) } }
                        }
                        AiRow(Icons.Rounded.Wallpaper, stringResource(R.string.ia_note_removebg_image)) {
                            run { scope.launch { flow.removeBackground(withContext(Dispatchers.IO) { AiFlow.decode(t.image.image.file, 2048) }) } }
                        }
                    } else {
                        AiRow(Icons.Rounded.DocumentScanner, stringResource(R.string.ia_note_ocr_page)) {
                            run { flow.readText(t.editor.aiRenderPage(t.pageIndex)) }
                        }
                        AiRow(Icons.Rounded.Wallpaper, stringResource(R.string.ia_note_removebg_pick)) {
                            run { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                        }
                    }
                    // Solucionador de matemática: a escrita é lida no aparelho e vai para o diálogo, onde pode ser corrigida.
                    if (t.traces.isNotEmpty() || t.text != null) {
                        AiRow(Icons.Rounded.Calculate, stringResource(R.string.mat_resolver_ia), stringResource(R.string.mat_resolver_ia_sub)) {
                            run {
                                if (t.traces.isEmpty()) {
                                    com.app.cadernodigital.ui.matematica.Matematica.abrirSolucionador(t.editor, t.pageIndex, t.bounds, t.text.orEmpty())
                                } else {
                                    flow.withInkModel {
                                        flow.phase = AiPhase.Working(t.editor.appCtx.getString(R.string.ia_working_ink))
                                        val lido = OnDeviceAi.recognizeInk(t.traces).replace('\n', ' ')
                                        flow.phase = null
                                        com.app.cadernodigital.ui.matematica.Matematica.abrirSolucionador(t.editor, t.pageIndex, t.bounds, lido)
                                    }
                                }
                            }
                        }
                    }
                    if (t.text != null) {
                        AiRow(Icons.Rounded.Translate, stringResource(R.string.ia_note_translate)) { run { flow.openTranslate(t.text) } }
                    }
                    if (!t.fromSelection) {
                        AiRow(Icons.Rounded.ManageSearch, stringResource(R.string.ia_note_index)) { run { indexNote(flow, t.editor, scope) } }
                    }
                }
            },
            confirmButton = { TextButton(onClick = close) { Text(stringResource(R.string.ia_close)) } },
        )
    }

    com.app.cadernodigital.ui.matematica.MatematicaHost(editor)
    AiFlowHost(
        flow,
        onInsertText = { text -> active?.let { it.editor.aiInsertText(text, it.pageIndex, it.bounds) } },
        onInsertImage = { bmp -> active?.let { insertImage(it, bmp) } },
    )
}

/** Põe o recorte na página: sobre a imagem original, se havia uma, senão no meio da página. */
private fun insertImage(t: NoteAiTarget, bmp: Bitmap) {
    val ed = t.editor
    val bytes = AiFlow.pngBytes(bmp)
    val img = t.image
    val pr = ed.state.pageRects.getOrNull(t.pageIndex)
    val page = ed.state.document.pages.getOrNull(t.pageIndex)
    if (img != null && pr != null && page != null) {
        val cover = ed.state.footprint(page)
        val c = img.bounds().center
        ed.insertImageAt(bytes, Pt(c.x + pr.left - cover.left + 24.0, c.y + pr.top - cover.top + 24.0))
    } else {
        ed.insertImageAt(bytes, null)
    }
}

/** Reconhece a escrita de todas as páginas da nota aberta e guarda no índice da busca. */
private fun indexNote(flow: AiFlow, editor: Editor, scope: kotlinx.coroutines.CoroutineScope) {
    val pages = editor.state.document.pages
    // Os traços são lidos aqui, na thread da tela, onde a nota é mexida.
    val perPage = pages.map { p -> InkLines.fromStrokes(p.items.filterIsInstance<Stroke>()) }
    flow.withInkModel {
        var done = 0
        for ((i, traces) in perPage.withIndex()) {
            flow.phase = AiPhase.Working(editor.appCtx.getString(R.string.ia_working_index, i + 1, perPage.size), (i + 1f) / perPage.size)
            val text = if (traces.isEmpty()) "" else OnDeviceAi.recognizeInk(traces)
            withContext(Dispatchers.IO) { NoteAi.remember(editor, i, text) }
            if (text.isNotBlank()) done++
        }
        flow.phase = AiPhase.Info(editor.appCtx.getString(R.string.ia_note_indexed, done))
    }
}

@Composable
private fun AiRow(icon: ImageVector, title: String, sub: String? = null, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = palette.text.toComposeColor(), modifier = Modifier.size(22.dp))
        Spacer(Modifier.size(14.dp))
        Column {
            Text(title, color = palette.text.toComposeColor(), fontSize = 15.sp)
            sub?.let { Text(it, color = palette.textDim.toComposeColor(), fontSize = 12.sp) }
        }
    }
}
