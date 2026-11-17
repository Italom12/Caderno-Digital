package com.app.cadernodigital.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Article
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Photo
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.automirrored.rounded.TextSnippet
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.cadernodigital.R
import com.app.cadernodigital.core.util.DocumentKind
import com.app.cadernodigital.platform.ExportFormat
import com.app.cadernodigital.platform.NoteExport
import com.app.cadernodigital.security.AppLock
import com.app.cadernodigital.ui.theme.LocalPalette
import com.app.cadernodigital.ui.theme.toComposeColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

/**
 * "Exportar em outro formato…": imagens, texto, Word ou PowerPoint, de uma nota ou de várias (com
 * pastas). O explorador chama [request]; o [ExtraExportHost], posto uma vez na tela, cuida do resto:
 * escolha do formato e da qualidade, desbloqueio de notas bloqueadas, progresso e onde salvar.
 */
object ExtraExport {
    var picked by mutableStateOf<List<BrowseEntry>?>(null)
        internal set

    fun request(entries: List<BrowseEntry>) { if (entries.isNotEmpty()) picked = entries }
}

/** Escolhe onde salvar, já com o nome e o tipo certos (o tipo varia com o formato). */
private class CreateTyped : ActivityResultContract<Pair<String, String>, Uri?>() {
    override fun createIntent(context: Context, input: Pair<String, String>): Intent =
        Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(input.second).putExtra(Intent.EXTRA_TITLE, input.first)

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? = intent?.data.takeIf { resultCode == android.app.Activity.RESULT_OK }
}

private class Progress(val done: Int, val total: Int, val name: String)

@Composable
fun ExtraExportHost(editor: Editor) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var progress by remember { mutableStateOf<Progress?>(null) }
    var cancel by remember { mutableStateOf<AtomicBoolean?>(null) }
    // Uma nota pronta esperando o destino, ou um lote esperando o destino do zip.
    var readyFile by remember { mutableStateOf<NoteExport.Result?>(null) }
    var pendingBatch by remember { mutableStateOf<Triple<List<Pair<String, String>>, ExportFormat, Boolean>?>(null) }
    val doneMsg = stringResource(R.string.extras_export_done)
    val failMsg = stringResource(R.string.extras_export_failed)
    val noneMsg = stringResource(R.string.no_notes_to_export)
    val lockedTitle = stringResource(R.string.extras_unlock_to_export)

    val saveOne = rememberLauncherForActivityResult(CreateTyped()) { uri ->
        val r = readyFile; readyFile = null
        if (uri == null || r == null) { r?.file?.delete(); return@rememberLauncherForActivityResult }
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching { ctx.contentResolver.openOutputStream(uri, "wt")!!.use { o -> r.file.inputStream().use { it.copyTo(o) } } }.isSuccess
                    .also { r.file.delete() }
            }
            editor.message = if (ok) doneMsg else failMsg
        }
    }
    val saveBatch = rememberLauncherForActivityResult(CreateTyped()) { uri ->
        val b = pendingBatch; pendingBatch = null
        if (uri == null || b == null) return@rememberLauncherForActivityResult
        val flag = AtomicBoolean(false)
        cancel = flag
        progress = Progress(0, b.first.size, "")
        scope.launch {
            val n = withContext(Dispatchers.IO) {
                runCatching {
                    ctx.contentResolver.openOutputStream(uri, "wt")!!.use { o ->
                        NoteExport.exportBatch(ctx, b.first, b.second, b.third, o, { d, t, name -> if (!flag.get()) progress = Progress(d, t, name) }, { flag.get() })
                    }
                }.getOrDefault(-1)
            }
            progress = null
            editor.message = when {
                flag.get() -> null
                n <= 0 -> failMsg
                else -> ctx.resources.getQuantityString(R.plurals.extras_export_batch_done, n, n)
            }
        }
    }

    fun start(entries: List<BrowseEntry>, format: ExportFormat, compact: Boolean) {
        val root = editor.browseRoot
        scope.launch {
            // Pastas viram as notas que estão dentro delas (em todos os níveis); telas infinitas ficam de fora.
            val notes = withContext(Dispatchers.IO) {
                entries.flatMap { e ->
                    if (!e.isDir) listOf(e)
                    else if (root == null) emptyList()
                    else runCatching {
                        editor.filesUnder(root, android.provider.DocumentsContract.getDocumentId(Uri.parse(e.documentUri)), true).files
                    }.getOrDefault(emptyList())
                }.filter { DocumentKind.ofName(it.name) == DocumentKind.NOTE }.distinctBy { it.documentUri }
            }
            if (notes.isEmpty()) { editor.message = noneMsg; return@launch }
            // Nota bloqueada só sai depois de desbloqueada.
            val allowed = notes.filter { AppLock.allowOpen(ctx, it.documentUri, lockedTitle) }
            if (allowed.isEmpty()) return@launch
            val pairs = allowed.map { it.documentUri to DocumentKind.stripSuffix(it.name) }
            if (pairs.size > 1 || entries.any { it.isDir }) {
                pendingBatch = Triple(pairs, format, compact)
                val name = if (entries.size == 1) DocumentKind.stripSuffix(entries[0].name) else ctx.getString(R.string.extras_export_batch_name)
                saveBatch.launch("${NoteExport.safe(name)}-${format.ext}.zip" to "application/zip")
                return@launch
            }
            val (uri, stem) = pairs[0]
            val flag = AtomicBoolean(false)
            cancel = flag
            progress = Progress(0, 0, stem)
            val r = withContext(Dispatchers.IO) {
                val dir = java.io.File(ctx.cacheDir, "exportar_extras").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
                NoteExport.exportOne(ctx, uri, stem, format, compact, dir, { d, t -> if (!flag.get()) progress = Progress(d, t, stem) }, { flag.get() })
            }
            progress = null
            when {
                flag.get() -> r?.file?.delete()
                r == null -> editor.message = failMsg
                else -> { readyFile = r; saveOne.launch(r.fileName to r.mime) }
            }
        }
    }

    ExtraExport.picked?.let { entries ->
        FormatDialog(
            count = entries.size,
            onDismiss = { ExtraExport.picked = null },
            onConfirm = { f, compact -> ExtraExport.picked = null; start(entries, f, compact) },
        )
    }
    progress?.let { p ->
        ProgressDialog(p) { cancel?.set(true); progress = null }
    }
}

@Composable
private fun FormatDialog(count: Int, onDismiss: () -> Unit, onConfirm: (ExportFormat, Boolean) -> Unit) {
    val palette = LocalPalette.current
    var format by remember { mutableStateOf(ExportFormat.DOCX) }
    var compact by remember { mutableStateOf(false) }
    val options = listOf(
        Triple(ExportFormat.DOCX, Icons.Rounded.Description, R.string.extras_fmt_docx),
        Triple(ExportFormat.PPTX, Icons.Rounded.Slideshow, R.string.extras_fmt_pptx),
        Triple(ExportFormat.PNG, Icons.Rounded.Image, R.string.extras_fmt_png),
        Triple(ExportFormat.JPG, Icons.Rounded.Photo, R.string.extras_fmt_jpg),
        Triple(ExportFormat.TXT, Icons.AutoMirrored.Rounded.TextSnippet, R.string.extras_fmt_txt),
        Triple(ExportFormat.MD, Icons.AutoMirrored.Rounded.Article, R.string.extras_fmt_md),
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.extras_export_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                if (count > 1) Text(stringResource(R.string.extras_export_many, count), color = palette.textDim.toComposeColor(), fontSize = 13.sp)
                options.forEach { (f, icon, label) -> Option(icon, stringResource(label), ".${f.ext}", f == format) { format = f } }
                if (format.usesImages) {
                    Spacer(Modifier.height(4.dp))
                    Text(stringResource(R.string.extras_quality), color = palette.text.toComposeColor(), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        com.app.cadernodigital.security.Chip(stringResource(R.string.pdf_quality_best), !compact) { compact = false }
                        com.app.cadernodigital.security.Chip(stringResource(R.string.pdf_quality_small), compact) { compact = true }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(format, compact) }) { Text(stringResource(R.string.pdf_quality_export)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun Option(icon: ImageVector, title: String, sub: String, selected: Boolean, onClick: () -> Unit) {
    val palette = LocalPalette.current
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape)
            .background(if (selected) palette.surface.toComposeColor() else palette.menuBg.toComposeColor())
            .border(if (selected) 2.dp else 1.dp, if (selected) palette.text.toComposeColor() else palette.border.toComposeColor(), shape)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(palette.bg.toComposeColor()), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = palette.text.toComposeColor(), modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Text(title, color = palette.text.toComposeColor(), fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
        Text(sub, color = palette.textDim.toComposeColor(), fontSize = 12.sp)
    }
}

@Composable
private fun ProgressDialog(p: Progress, onCancel: () -> Unit) {
    val palette = LocalPalette.current
    AlertDialog(
        onDismissRequest = {},
        title = { Text(stringResource(R.string.extras_exporting)) },
        text = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                    progress = { if (p.total > 0) p.done.toFloat() / p.total else 0f },
                    modifier = Modifier.size(36.dp), color = palette.text.toComposeColor(), trackColor = palette.surface.toComposeColor(),
                )
                Spacer(Modifier.width(16.dp))
                Column {
                    if (p.name.isNotBlank()) Text(p.name, color = palette.text.toComposeColor(), fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (p.total > 0) Text("${p.done} / ${p.total}", color = palette.textDim.toComposeColor(), fontSize = 12.sp)
                }
            }
        },
        confirmButton = { TextButton(onClick = onCancel) { Text(stringResource(R.string.cancel)) } },
    )
}
