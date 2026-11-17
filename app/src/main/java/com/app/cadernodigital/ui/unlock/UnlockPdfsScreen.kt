package com.app.cadernodigital.ui.unlock

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.cadernodigital.R
import com.app.cadernodigital.core.pdf.UnlockBatch
import com.app.cadernodigital.core.pdf.UnlockResult
import com.app.cadernodigital.platform.PdfUnlocker
import com.app.cadernodigital.ui.theme.LocalPalette
import com.app.cadernodigital.ui.theme.toComposeColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Uma linha da lista: o PDF e como ele ficou. */
private class Row1(val src: PdfUnlocker.Source, result: UnlockResult = UnlockResult.WAITING) {
    var result by mutableStateOf(result)
}

/** Ferramentas → Desbloquear PDFs: vários PDFs, uma senha, cópias sem senha numa pasta escolhida. */
@Composable
fun UnlockPdfsScreen(onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        UnlockContent(onClose)
    }
}

@Composable
private fun UnlockContent(onClose: () -> Unit) {
    val palette = LocalPalette.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val rows = remember { mutableStateListOf<Row1>() }
    var password by remember { mutableStateOf("") }
    var show by remember { mutableStateOf(false) }
    var dest by remember { mutableStateOf<Uri?>(null) }
    var running by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf(0) }
    var total by remember { mutableStateOf(0) }
    var report by remember { mutableStateOf<String?>(null) }
    val suffix = stringResource(R.string.unlock_suffix)
    BackHandler(enabled = !running, onBack = onClose)

    fun add(list: List<PdfUnlocker.Source>) {
        for (s in list) if (rows.none { it.src.uri == s.uri }) rows += Row1(s)
        report = null
    }

    val pickFiles = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        scope.launch { add(withContext(Dispatchers.IO) { uris.map { PdfUnlocker.Source(it, PdfUnlocker.nameOf(ctx, it)) } }) }
    }
    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        if (tree != null) scope.launch { add(withContext(Dispatchers.IO) { PdfUnlocker.pdfsInTree(ctx, tree) }) }
    }
    val pickDest = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        if (tree != null) {
            runCatching {
                ctx.contentResolver.takePersistableUriPermission(tree, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            }
            dest = tree
        }
    }

    /** Desbloqueia as linhas [todo] com a senha digitada (as que já deram certo ficam como estão). */
    fun run(todo: List<Row1>) {
        val to = dest ?: return
        if (todo.isEmpty()) return
        running = true
        done = 0
        total = todo.size
        report = null
        val pw = password
        scope.launch {
            val taken = withContext(Dispatchers.IO) { PdfUnlocker.namesIn(ctx, to) }
            for (r in todo) {
                r.result = withContext(Dispatchers.IO) { PdfUnlocker.unlock(ctx, r.src, pw, to, suffix, taken) }
                done++
            }
            val (ok, wrong, failed) = UnlockBatch.summary(rows.map { it.result }.filter { it != UnlockResult.WAITING })
            report = ctx.getString(R.string.unlock_report, ok, wrong, failed)
            running = false
        }
    }

    Column(Modifier.fillMaxSize().background(palette.bg.toComposeColor()).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(CircleShape).clickable(enabled = !running, onClick = onClose), contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back_to_home), tint = palette.text.toComposeColor())
            }
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.unlock_title), color = palette.text.toComposeColor(), fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        }
        Column(
            Modifier.fillMaxSize().padding(horizontal = 20.dp).padding(bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.widthIn(max = 640.dp).fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.unlock_help), color = palette.textDim.toComposeColor(), fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton(stringResource(R.string.unlock_add_files), enabled = !running) { pickFiles.launch(arrayOf("application/pdf")) }
                    PillButton(stringResource(R.string.unlock_add_folder), enabled = !running) { pickFolder.launch(null) }
                    if (rows.isNotEmpty()) PillButton(stringResource(R.string.unlock_clear), enabled = !running) { rows.clear(); report = null }
                }
                OutlinedTextField(
                    password, { password = it }, label = { Text(stringResource(R.string.unlock_password)) }, singleLine = true,
                    visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
                    enabled = !running, modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(show, { show = it })
                    Text(stringResource(R.string.unlock_show_password), color = palette.text.toComposeColor(), fontSize = 14.sp)
                }
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).border(1.dp, palette.border.toComposeColor(), RoundedCornerShape(20.dp)).padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.unlock_dest), color = palette.text.toComposeColor(), fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        Text(
                            dest?.let { android.provider.DocumentsContract.getTreeDocumentId(it).substringAfter(':') .ifBlank { "/" } } ?: stringResource(R.string.unlock_dest_none),
                            color = palette.textDim.toComposeColor(), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                    TextButton(onClick = { pickDest.launch(null) }, enabled = !running) { Text(stringResource(R.string.unlock_pick_dest)) }
                }
                if (running) {
                    Text(stringResource(R.string.unlock_progress, done, total), color = palette.text.toComposeColor(), fontSize = 14.sp)
                    LinearProgressIndicator(progress = { if (total == 0) 0f else done / total.toFloat() }, modifier = Modifier.fillMaxWidth())
                }
                report?.let { Text(it, color = palette.text.toComposeColor(), fontSize = 14.sp, fontWeight = FontWeight.Medium) }
                LazyColumn(
                    Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(20.dp)).border(1.dp, palette.border.toComposeColor(), RoundedCornerShape(20.dp)),
                ) {
                    if (rows.isEmpty()) item {
                        Text(stringResource(R.string.unlock_empty), color = palette.textDim.toComposeColor(), fontSize = 14.sp, modifier = Modifier.padding(16.dp))
                    }
                    itemsIndexed(rows, key = { _, r -> r.src.uri.toString() }) { _, r ->
                        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.PictureAsPdf, null, tint = palette.textDim.toComposeColor(), modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(r.src.name, color = palette.text.toComposeColor(), fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(stringResource(labelOf(r.result)), color = palette.textDim.toComposeColor(), fontSize = 12.sp)
                            }
                        }
                    }
                }
                val retry = rows.filter { UnlockBatch.retryable(it.result) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    val ready = rows.isNotEmpty() && dest != null && !running
                    PillButton(stringResource(R.string.unlock_start), enabled = ready, strong = true) {
                        run(rows.filter { it.result == UnlockResult.WAITING || UnlockBatch.retryable(it.result) || it.result == UnlockResult.FAILED })
                    }
                    if (retry.isNotEmpty() && !running) PillButton(stringResource(R.string.unlock_retry), enabled = dest != null) { run(retry) }
                }
                if (!running && (rows.isEmpty() || dest == null)) Text(stringResource(R.string.unlock_need), color = palette.textDim.toComposeColor(), fontSize = 12.sp)
            }
        }
    }
}

private fun labelOf(r: UnlockResult): Int = when (r) {
    UnlockResult.WAITING -> R.string.unlock_waiting
    UnlockResult.OK -> R.string.unlock_ok
    UnlockResult.NOT_LOCKED -> R.string.unlock_not_locked
    UnlockResult.WRONG_PASSWORD -> R.string.unlock_wrong
    UnlockResult.FAILED -> R.string.unlock_failed
}

@Composable
private fun PillButton(label: String, enabled: Boolean, strong: Boolean = false, onClick: () -> Unit) {
    val palette = LocalPalette.current
    val bg = if (strong) palette.text else palette.surface
    val fg = if (strong) palette.bg else palette.text
    Box(
        Modifier.clip(RoundedCornerShape(50)).background(bg.toComposeColor().copy(alpha = if (enabled) 1f else 0.4f))
            .border(1.dp, palette.border.toComposeColor(), RoundedCornerShape(50))
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
    ) { Text(label, color = fg.toComposeColor(), fontSize = 14.sp, fontWeight = FontWeight.Medium) }
}
