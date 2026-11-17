package com.app.cadernodigital.ui.versoes

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.cadernodigital.R
import com.app.cadernodigital.core.versoes.VersionPolicy
import com.app.cadernodigital.platform.NoteVersions
import com.app.cadernodigital.ui.home.PillButton
import com.app.cadernodigital.ui.home.formatBytes
import com.app.cadernodigital.ui.theme.LocalPalette
import com.app.cadernodigital.ui.theme.toComposeColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * A tela "Versões" de uma nota: as cópias guardadas pelo histórico, com data/hora e miniatura, e
 * "Restaurar como cópia" (cria "Nome (versão de …)" ao lado; a nota atual nunca é sobrescrita).
 * [treeUri] é a pasta do caderno e [parentDocId] a pasta onde a nota está.
 */
@Composable
fun NoteVersionsDialog(
    noteUri: String,
    noteName: String,
    treeUri: String?,
    parentDocId: String,
    onMessage: (String) -> Unit,
    onRestored: () -> Unit,
    onClose: () -> Unit,
) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        VersionsContent(noteUri, noteName, treeUri, parentDocId, onMessage, onRestored, onClose)
    }
}

@Composable
private fun VersionsContent(
    noteUri: String,
    noteName: String,
    treeUri: String?,
    parentDocId: String,
    onMessage: (String) -> Unit,
    onRestored: () -> Unit,
    onClose: () -> Unit,
) {
    val palette = LocalPalette.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var reload by remember { mutableIntStateOf(0) }
    var settingsOpen by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val versions by produceState<List<NoteVersions.Version>?>(null, reload) {
        value = withContext(Dispatchers.IO) {
            runCatching { NoteVersions.uuidOf(ctx, noteUri)?.let { NoteVersions.list(ctx, it) }.orEmpty() }.getOrDefault(emptyList())
        }
    }
    val prefix = stringResource(R.string.versions_copy_prefix)
    val restoredFmt = stringResource(R.string.versions_restored)
    val failMsg = stringResource(R.string.versions_restore_failed)
    val dateFmt = remember { java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT, java.util.Locale("pt", "BR")) }

    fun restore(v: NoteVersions.Version) {
        val tree = treeUri ?: return onMessage(failMsg)
        if (busy) return
        busy = true
        scope.launch {
            val name = VersionPolicy.copyName(noteName, v.createdAt, prefix)
            val ok = runCatching { withContext(Dispatchers.IO) { NoteVersions.restoreAsCopy(ctx, tree, parentDocId, v, name) } }.isSuccess
            busy = false
            onMessage(if (ok) String.format(restoredFmt, name) else failMsg)
            if (ok) { onRestored(); onClose() }
        }
    }

    androidx.activity.compose.BackHandler(onBack = onClose)
    Column(Modifier.fillMaxSize().background(palette.bg.toComposeColor()).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onClose), contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back_to_home), tint = palette.text.toComposeColor())
            }
            Spacer(Modifier.width(6.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.versions_title), color = palette.text.toComposeColor(), fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                Text(com.app.cadernodigital.core.util.DocumentKind.stripSuffix(noteName), color = palette.textDim.toComposeColor(), fontSize = 13.sp, maxLines = 1)
            }
            Box(Modifier.size(44.dp).clip(CircleShape).clickable { settingsOpen = !settingsOpen }, contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Tune, stringResource(R.string.versions_settings), tint = palette.text.toComposeColor())
            }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.widthIn(max = 760.dp).fillMaxWidth()) {
                androidx.compose.animation.AnimatedVisibility(settingsOpen) {
                    VersionSettings(onChanged = { reload++ })
                }
                val list = versions
                when {
                    list == null -> Text(stringResource(R.string.versions_loading), color = palette.textDim.toComposeColor(), fontSize = 13.sp, modifier = Modifier.padding(vertical = 12.dp))
                    list.isEmpty() -> Text(stringResource(R.string.versions_empty), color = palette.textDim.toComposeColor(), fontSize = 13.sp, modifier = Modifier.padding(vertical = 12.dp))
                    else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 8.dp)) {
                        items(list, key = { it.id }) { v ->
                            VersionRow(v, dateFmt.format(java.util.Date(v.createdAt)), busy) { restore(v) }
                        }
                        item { Spacer(Modifier.height(24.dp)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun VersionRow(v: NoteVersions.Version, date: String, busy: Boolean, onRestore: () -> Unit) {
    val palette = LocalPalette.current
    val ctx = LocalContext.current
    val shape = RoundedCornerShape(20.dp)
    val heightPx = with(LocalDensity.current) { 96.dp.roundToPx() }
    val thumb by produceState<android.graphics.Bitmap?>(null, v.id) {
        value = withContext(Dispatchers.IO) { runCatching { NoteVersions.thumbnail(ctx, v, heightPx) }.getOrNull() }
    }
    Row(
        Modifier.fillMaxWidth().clip(shape).background(palette.surface.toComposeColor()).border(1.dp, palette.border.toComposeColor(), shape).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(width = 72.dp, height = 96.dp).clip(RoundedCornerShape(10.dp)).background(palette.bg.toComposeColor()).border(1.dp, palette.border.toComposeColor(), RoundedCornerShape(10.dp))) {
            thumb?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(date, color = palette.text.toComposeColor(), fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Text(formatBytes(v.bytes), color = palette.textDim.toComposeColor(), fontSize = 12.sp)
        }
        PillButton(stringResource(R.string.versions_restore_copy), Icons.Rounded.ContentCopy, primary = false) { if (!busy) onRestore() }
    }
}

/** Ligar/desligar, intervalo, quantas por nota e o espaço máximo. */
@Composable
private fun VersionSettings(onChanged: () -> Unit) {
    val palette = LocalPalette.current
    val ctx = LocalContext.current
    var on by remember { mutableStateOf(NoteVersions.enabled(ctx)) }
    var limits by remember { mutableStateOf(NoteVersions.limits(ctx)) }
    var used by remember { mutableStateOf(-1L) }
    LaunchedEffect(limits) { used = withContext(Dispatchers.IO) { NoteVersions.usedBytes(ctx) } }
    val mb = (limits.maxTotalBytes / (1024 * 1024)).toInt()
    fun set(interval: Int = limits.intervalMinutes, perNote: Int = limits.maxPerNote, maxMb: Int = mb) {
        NoteVersions.setLimits(ctx, interval, perNote, maxMb)
        limits = NoteVersions.limits(ctx)
        onChanged()
    }
    val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(shape).border(1.dp, palette.border.toComposeColor(), shape).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(Modifier.fillMaxWidth().clickable { on = !on; NoteVersions.setEnabled(ctx, on) }, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.versions_enabled), color = palette.text.toComposeColor(), fontSize = 14.sp)
                Text(stringResource(R.string.versions_enabled_sub), color = palette.textDim.toComposeColor(), fontSize = 12.sp)
            }
            Switch(on, { on = it; NoteVersions.setEnabled(ctx, it) })
        }
        Text(stringResource(R.string.versions_interval), color = palette.textDim.toComposeColor(), fontSize = 12.sp)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (m in listOf(5, 10, 30, 60)) Choice(stringResource(R.string.versions_minutes, m), limits.intervalMinutes == m) { set(interval = m) }
        }
        Text(stringResource(R.string.versions_per_note), color = palette.textDim.toComposeColor(), fontSize = 12.sp)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (n in listOf(10, 20, 50)) Choice("$n", limits.maxPerNote == n) { set(perNote = n) }
        }
        Text(stringResource(R.string.versions_space), color = palette.textDim.toComposeColor(), fontSize = 12.sp)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (n in listOf(100, 300, 1000)) Choice(formatBytes(n.toLong() * 1024 * 1024), mb == n) { set(maxMb = n) }
        }
        if (used >= 0) Text(stringResource(R.string.versions_used, formatBytes(used)), color = palette.textDim.toComposeColor(), fontSize = 12.sp)
    }
}

@Composable
private fun Choice(label: String, selected: Boolean, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Box(
        Modifier.clip(CircleShape)
            .background(if (selected) palette.text.toComposeColor() else palette.surface.toComposeColor())
            .border(1.dp, if (selected) palette.text.toComposeColor() else palette.border.toComposeColor(), CircleShape)
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
    ) { Text(label, color = if (selected) palette.bg.toComposeColor() else palette.text.toComposeColor(), fontSize = 13.sp) }
}
