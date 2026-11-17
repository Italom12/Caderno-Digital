package com.app.cadernodigital.ui.ai

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.ManageSearch
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.cadernodigital.R
import com.app.cadernodigital.core.ai.HandwritingHit
import com.app.cadernodigital.core.ai.HandwritingSearch
import com.app.cadernodigital.core.ai.InkLines
import com.app.cadernodigital.core.ai.NoteHandwriting
import com.app.cadernodigital.platform.HandwritingIndexStore
import com.app.cadernodigital.platform.OnDeviceAi
import com.app.cadernodigital.ui.AlertDialog
import com.app.cadernodigital.ui.theme.LocalPalette
import com.app.cadernodigital.ui.theme.toComposeColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Qual ferramenta da aba IA está aberta num diálogo próprio (as outras usam só o [AiFlow]). */
private enum class Open { NONE, PAD, SEARCH, SHAPES }

/**
 * Os cartões das ferramentas de IA no aparelho, na aba IA: ícone, título, descrição curta e o
 * estado do modelo ("Baixado", "Baixar (x MB)"). [onOpenPage] abre uma nota numa página (busca).
 */
@Composable
fun AiToolsPanel(onOpenPage: ((uri: String, page: Int) -> Unit)?) {
    val ctx = LocalContext.current
    val palette = LocalPalette.current
    val scope = rememberCoroutineScope()
    val flow = remember { AiFlow(ctx, scope) }
    var open by remember { mutableStateOf(Open.NONE) }
    val inkReady by produceState<Boolean?>(null, flow.modelsVersion) { value = OnDeviceAi.isInkModelDownloaded() }
    val segReady by produceState<Boolean?>(null, flow.modelsVersion) { value = OnDeviceAi.isSegmentationReady(ctx) }
    val langs by produceState(emptySet<String>(), flow.modelsVersion) { value = OnDeviceAi.downloadedLanguages() }
    val indexed by produceState(0, open) { value = withContext(Dispatchers.IO) { HandwritingIndexStore.pageCount(ctx) } }
    val pickOcr = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) flow.readText(uri) }
    val pickCut = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) flow.removeBackground(uri) }
    val imageOnly = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)

    val checking = stringResource(R.string.ia_state_checking)
    fun modelState(ready: Boolean?, mb: Int): Pair<String, Boolean> = when (ready) {
        null -> checking to false
        true -> ctx.getString(R.string.ia_state_ready) to true
        false -> ctx.getString(R.string.ia_state_download, mb) to false
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.ia_tools_title), color = palette.text.toComposeColor(), fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        Text(stringResource(R.string.ia_tools_subtitle), color = palette.textDim.toComposeColor(), fontSize = 13.sp)
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            // Duas colunas no celular, três no tablet.
            val cols = if (maxWidth >= 600.dp) 3 else 2
            val w = (maxWidth - 12.dp * (cols - 1)) / cols
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val ink = modelState(inkReady, OnDeviceAi.INK_MODEL_MB)
                ToolCard(Modifier.width(w), Icons.Rounded.Draw, Color(0xFF8B5CF6), stringResource(R.string.ia_ink_title), stringResource(R.string.ia_ink_desc), ink.first, ink.second) {
                    flow.withInkModel { flow.dismiss(); open = Open.PAD }
                }
                ToolCard(Modifier.width(w), Icons.Rounded.ManageSearch, Color(0xFF0EA5E9), stringResource(R.string.ia_search_title), stringResource(R.string.ia_search_desc),
                    stringResource(R.string.ia_state_pages, indexed), indexed > 0) { open = Open.SEARCH }
                ToolCard(Modifier.width(w), Icons.Rounded.DocumentScanner, Color(0xFF10B981), stringResource(R.string.ia_ocr_title), stringResource(R.string.ia_ocr_desc),
                    stringResource(R.string.ia_state_builtin), true) { pickOcr.launch(imageOnly) }
                ToolCard(Modifier.width(w), Icons.Rounded.Category, Color(0xFFF59E0B), stringResource(R.string.ia_shapes_title), stringResource(R.string.ia_shapes_desc),
                    stringResource(R.string.ia_state_builtin), true) { open = Open.SHAPES }
                ToolCard(Modifier.width(w), Icons.Rounded.Translate, Color(0xFFEC4899), stringResource(R.string.ia_translate_title), stringResource(R.string.ia_translate_desc),
                    stringResource(R.string.ia_state_per_language, OnDeviceAi.TRANSLATE_MODEL_MB) + if (langs.isEmpty()) "" else " · " + langs.sorted().joinToString(", ") { it.uppercase() },
                    langs.isNotEmpty()) { flow.openTranslate("") }
                val seg = modelState(segReady, OnDeviceAi.SEGMENTATION_MODULE_MB)
                ToolCard(Modifier.width(w), Icons.Rounded.Wallpaper, Color(0xFF6366F1), stringResource(R.string.ia_removebg_title), stringResource(R.string.ia_removebg_desc), seg.first, seg.second) {
                    pickCut.launch(imageOnly)
                }
            }
        }
    }

    when (open) {
        Open.PAD -> InkPadDialog(flow, onDelete = { flow.deleteInkModel(); open = Open.NONE }) { open = Open.NONE }
        Open.SEARCH -> SearchDialog(onOpen = { h -> open = Open.NONE; onOpenPage?.invoke(h.uri, h.page) }) { open = Open.NONE }
        Open.SHAPES -> AlertDialog(
            onDismissRequest = { open = Open.NONE },
            title = { Text(stringResource(R.string.ia_shapes_title)) },
            text = { Text(stringResource(R.string.ia_shapes_info)) },
            confirmButton = { TextButton(onClick = { open = Open.NONE }) { Text(stringResource(R.string.ia_close)) } },
        )
        Open.NONE -> Unit
    }
    AiFlowHost(flow)
}

/** Um cartão de ferramenta: ícone num quadrado colorido, título, descrição e a pílula do estado. */
@Composable
private fun ToolCard(
    modifier: Modifier, icon: ImageVector, tint: Color, title: String, desc: String, state: String, ready: Boolean, onClick: () -> Unit,
) {
    val palette = LocalPalette.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) 0.96f else 1f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium), label = "cartão")
    Column(
        modifier.scale(s).clip(RoundedCornerShape(24.dp)).background(palette.surface.toComposeColor())
            .border(1.dp, palette.border.toComposeColor(), RoundedCornerShape(24.dp))
            .clickable(source, indication = null, onClick = onClick).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(tint.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
        }
        Text(title, color = palette.text.toComposeColor(), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Text(desc, color = palette.textDim.toComposeColor(), fontSize = 12.sp, lineHeight = 16.sp, minLines = 3, maxLines = 3)
        Row(
            Modifier.clip(CircleShape).background(if (ready) tint.copy(alpha = 0.14f) else palette.bg.toComposeColor())
                .border(1.dp, if (ready) Color.Transparent else palette.border.toComposeColor(), CircleShape)
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (ready) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(tint))
                Spacer(Modifier.size(6.dp))
            }
            Text(state, color = if (ready) tint else palette.textDim.toComposeColor(), fontSize = 11.sp, maxLines = 1)
        }
    }
}

/** Um quadro para escrever com o dedo ou a caneta e ver o reconhecimento (sem abrir uma nota). */
@Composable
private fun InkPadDialog(flow: AiFlow, onDelete: () -> Unit, onDismiss: () -> Unit) {
    val palette = LocalPalette.current
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    var current by remember { mutableStateOf<List<Offset>>(emptyList()) }
    val ink = palette.text.toComposeColor()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.ia_pad_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.ia_ink_hint), color = palette.textDim.toComposeColor(), fontSize = 12.sp)
                Canvas(
                    Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(18.dp)).background(palette.bg.toComposeColor())
                        .border(1.dp, palette.border.toComposeColor(), RoundedCornerShape(18.dp))
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { current = listOf(it) },
                                onDragEnd = { if (current.isNotEmpty()) strokes += current; current = emptyList() },
                                onDragCancel = { current = emptyList() },
                            ) { change, _ -> current = current + change.position }
                        },
                ) {
                    for (s in strokes + listOf(current)) {
                        if (s.size < 2) continue
                        val path = Path().apply { moveTo(s[0].x, s[0].y); for (p in s.drop(1)) lineTo(p.x, p.y) }
                        drawPath(path, ink, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                }
                TextButton(onClick = onDelete) { Text(stringResource(R.string.ia_delete_model), color = palette.textDim.toComposeColor(), fontSize = 12.sp) }
            }
        },
        confirmButton = {
            Row {
                TextButton(onClick = { strokes.clear() }) { Text(stringResource(R.string.ia_pad_clear)) }
                TextButton(onClick = {
                    val traces = InkLines.fromArrays(
                        strokes.map { s -> FloatArray(s.size) { s[it].x } },
                        strokes.map { s -> FloatArray(s.size) { s[it].y } },
                        null,
                    )
                    flow.recognizeInk(traces)
                }, enabled = strokes.isNotEmpty()) { Text(stringResource(R.string.ia_pad_recognize)) }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.ia_close)) } },
    )
}

/** "Buscar na escrita": procura nas páginas indexadas e abre a nota na página do resultado. */
@Composable
private fun SearchDialog(onOpen: (HandwritingHit) -> Unit, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val palette = LocalPalette.current
    var query by remember { mutableStateOf("") }
    val notes by produceState<List<NoteHandwriting>?>(null) { value = withContext(Dispatchers.IO) { HandwritingIndexStore.all(ctx) } }
    var hits by remember { mutableStateOf<List<HandwritingHit>>(emptyList()) }
    LaunchedEffect(query, notes) { hits = notes?.let { HandwritingSearch.search(it, query) }.orEmpty() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.ia_search_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(stringResource(R.string.ia_search_hint)) })
                Column(Modifier.heightIn(max = 340.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val list = notes
                    when {
                        list != null && list.all { it.pages.isEmpty() } ->
                            Text(stringResource(R.string.ia_search_none_indexed), color = palette.textDim.toComposeColor(), fontSize = 13.sp)
                        query.isNotBlank() && hits.isEmpty() ->
                            Text(stringResource(R.string.ia_search_empty), color = palette.textDim.toComposeColor(), fontSize = 13.sp)
                    }
                    for (h in hits) {
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(palette.surface.toComposeColor())
                                .border(1.dp, palette.border.toComposeColor(), RoundedCornerShape(16.dp))
                                .clickable { onOpen(h) }.padding(12.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(com.app.cadernodigital.core.util.DocumentKind.stripSuffix(h.title), color = palette.text.toComposeColor(),
                                    fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.weight(1f))
                                Text(stringResource(R.string.ia_search_page, h.page + 1), color = palette.textDim.toComposeColor(), fontSize = 12.sp)
                            }
                            Text(h.snippet, color = palette.textDim.toComposeColor(), fontSize = 12.sp, maxLines = 2)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.ia_close)) } },
    )
}
