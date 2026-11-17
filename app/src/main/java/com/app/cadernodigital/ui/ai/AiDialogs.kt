package com.app.cadernodigital.ui.ai

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.cadernodigital.R
import com.app.cadernodigital.ui.AlertDialog
import com.app.cadernodigital.ui.theme.LocalPalette
import com.app.cadernodigital.ui.theme.toComposeColor

/**
 * Os diálogos das ferramentas de IA, um por [AiPhase]. [onInsertText] e [onInsertImage] só existem
 * dentro da nota (inserem na página); na aba IA o texto pode ser copiado e a imagem salva.
 */
@Composable
fun AiFlowHost(flow: AiFlow, onInsertText: ((String) -> Unit)? = null, onInsertImage: ((Bitmap) -> Unit)? = null) {
    val ctx = LocalContext.current
    when (val p = flow.phase ?: return) {
        is AiPhase.Ask -> AlertDialog(
            onDismissRequest = flow::dismiss,
            title = { Text(stringResource(R.string.ia_download_title)) },
            text = { Text(p.message) },
            confirmButton = { TextButton(onClick = p.go) { Text(stringResource(R.string.ia_download)) } },
            dismissButton = { TextButton(onClick = flow::dismiss) { Text(stringResource(R.string.cancel)) } },
        )
        is AiPhase.Working -> AlertDialog(
            onDismissRequest = {},
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (p.progress == null) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.5.dp)
                        Text(p.label, modifier = Modifier.padding(start = if (p.progress == null) 14.dp else 0.dp))
                    }
                    p.progress?.let { LinearProgressIndicator(progress = { it }, modifier = Modifier.fillMaxWidth()) }
                }
            },
            confirmButton = {},
        )
        is AiPhase.Info -> AlertDialog(
            onDismissRequest = flow::dismiss,
            text = { Text(p.text) },
            confirmButton = { TextButton(onClick = flow::dismiss) { Text(stringResource(R.string.ia_close)) } },
        )
        is AiPhase.Result -> ResultDialog(flow, p, onInsertText)
        is AiPhase.Translate -> TranslateDialog(flow, p, onInsertText)
        is AiPhase.Cutout -> {
            val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
                if (uri != null) {
                    runCatching { ctx.contentResolver.openOutputStream(uri)?.use { it.write(AiFlow.pngBytes(p.bitmap)) } }
                    android.widget.Toast.makeText(ctx, R.string.ia_removebg_saved, android.widget.Toast.LENGTH_SHORT).show()
                }
            }
            AlertDialog(
                onDismissRequest = flow::dismiss,
                title = { Text(stringResource(R.string.ia_removebg_result)) },
                text = {
                    Image(
                        p.bitmap.asImageBitmap(), null,
                        Modifier.fillMaxWidth().heightIn(max = 360.dp).clip(RoundedCornerShape(16.dp)).drawBehind { checkerboard() },
                    )
                },
                confirmButton = {
                    Row {
                        TextButton(onClick = { saveLauncher.launch("recorte.png") }) { Text(stringResource(R.string.ia_removebg_save)) }
                        onInsertImage?.let { ins -> TextButton(onClick = { flow.dismiss(); ins(p.bitmap) }) { Text(stringResource(R.string.ia_removebg_insert)) } }
                    }
                },
                dismissButton = { TextButton(onClick = flow::dismiss) { Text(stringResource(R.string.ia_close)) } },
            )
        }
    }
}

/** Xadrez cinza atrás do recorte, para a transparência aparecer. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.checkerboard() {
    val cell = 10.dp.toPx()
    drawRect(Color(0xFFF2F2F2))
    var y = 0f
    var row = 0
    while (y < size.height) {
        var x = if (row % 2 == 0) 0f else cell
        while (x < size.width) {
            drawRect(Color(0xFFDADADA), Offset(x, y), Size(cell, cell))
            x += cell * 2
        }
        y += cell
        row++
    }
}

private fun copyText(ctx: android.content.Context, text: String) {
    val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
    cm.setPrimaryClip(android.content.ClipData.newPlainText(ctx.getString(R.string.ia_result_title), text))
    android.widget.Toast.makeText(ctx, R.string.ia_copied, android.widget.Toast.LENGTH_SHORT).show()
}

/** O texto reconhecido, que dá para corrigir antes de copiar, inserir ou traduzir. */
@Composable
private fun ResultDialog(flow: AiFlow, p: AiPhase.Result, onInsertText: ((String) -> Unit)?) {
    val ctx = LocalContext.current
    var text by remember(p) { mutableStateOf(p.text) }
    AlertDialog(
        onDismissRequest = flow::dismiss,
        title = { Text(p.title) },
        text = {
            OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 320.dp))
        },
        confirmButton = {
            FlowRow(horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { flow.openTranslate(text) }) { Text(stringResource(R.string.ia_translate_action)) }
                TextButton(onClick = { copyText(ctx, text) }) { Text(stringResource(R.string.ia_copy)) }
                onInsertText?.let { ins -> TextButton(onClick = { flow.dismiss(); ins(text) }) { Text(stringResource(R.string.ia_insert)) } }
            }
        },
        dismissButton = { TextButton(onClick = flow::dismiss) { Text(stringResource(R.string.ia_close)) } },
    )
}

/** O tradutor: idioma de origem e de destino em pílulas, o texto e, depois de traduzir, a tradução. */
@Composable
private fun TranslateDialog(flow: AiFlow, p: AiPhase.Translate, onInsertText: ((String) -> Unit)?) {
    val ctx = LocalContext.current
    val names = stringArrayResource(R.array.ia_language_names)
    var text by remember(p) { mutableStateOf(p.text) }
    var from by remember(p) { mutableIntStateOf(p.from) }
    var to by remember(p) { mutableIntStateOf(p.to) }
    AlertDialog(
        onDismissRequest = flow::dismiss,
        title = { Text(stringResource(R.string.ia_translate_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LanguagePills(stringResource(R.string.ia_translate_from), names, from) { from = it }
                LanguagePills(stringResource(R.string.ia_translate_to), names, to) { to = it }
                OutlinedTextField(
                    text, { text = it }, Modifier.fillMaxWidth().heightIn(min = 96.dp, max = 220.dp),
                    label = { Text(stringResource(R.string.ia_translate_input)) },
                )
                p.output?.let { out ->
                    Text(stringResource(R.string.ia_result_translated), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Box(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                            .background(LocalPalette.current.surface.toComposeColor()).padding(14.dp),
                    ) { Text(out) }
                }
            }
        },
        confirmButton = {
            FlowRow(horizontalArrangement = Arrangement.End) {
                p.output?.let { out ->
                    TextButton(onClick = { copyText(ctx, out) }) { Text(stringResource(R.string.ia_copy)) }
                    onInsertText?.let { ins -> TextButton(onClick = { flow.dismiss(); ins(out) }) { Text(stringResource(R.string.ia_insert)) } }
                }
                TextButton(onClick = { flow.translate(text, from, to) }, enabled = text.isNotBlank() && from != to) {
                    Text(stringResource(R.string.ia_translate_action))
                }
            }
        },
        dismissButton = { TextButton(onClick = flow::dismiss) { Text(stringResource(R.string.ia_close)) } },
    )
}

@Composable
private fun LanguagePills(label: String, names: Array<String>, picked: Int, onPick: (Int) -> Unit) {
    val palette = LocalPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, color = palette.textDim.toComposeColor(), fontSize = 12.sp)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            names.forEachIndexed { i, n ->
                val on = i == picked
                Text(
                    n,
                    color = if (on) palette.bg.toComposeColor() else palette.text.toComposeColor(),
                    fontSize = 13.sp,
                    modifier = Modifier.clip(CircleShape)
                        .background(if (on) palette.text.toComposeColor() else palette.surface.toComposeColor())
                        .border(1.dp, if (on) Color.Transparent else palette.border.toComposeColor(), CircleShape)
                        .clickable { onPick(i) }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
    }
}
