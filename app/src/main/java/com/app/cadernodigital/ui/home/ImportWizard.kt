package com.app.cadernodigital.ui.home

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.cadernodigital.R
import com.app.cadernodigital.ui.Editor
import com.app.cadernodigital.ui.theme.LocalPalette
import com.app.cadernodigital.ui.theme.toComposeColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Um app de onde importar: o nome e o passo a passo para exportar dele. */
private class Source(val name: Int, val how: Int)

private val SOURCES = listOf(
    Source(R.string.appimport_src_keep, R.string.appimport_how_keep),
    Source(R.string.appimport_src_evernote, R.string.appimport_how_evernote),
    Source(R.string.appimport_src_notion, R.string.appimport_how_notion),
    Source(R.string.appimport_src_obsidian, R.string.appimport_how_obsidian),
    Source(R.string.appimport_src_joplin, R.string.appimport_how_joplin),
    Source(R.string.appimport_src_samsung, R.string.appimport_how_samsung),
    Source(R.string.appimport_src_goodnotes, R.string.appimport_how_goodnotes),
    Source(R.string.appimport_src_onenote, R.string.appimport_how_onenote),
    Source(R.string.appimport_src_apple, R.string.appimport_how_apple),
    Source(R.string.appimport_src_files, R.string.appimport_how_files),
)

/**
 * "Importar de outro app": escolha o app, veja como exportar dele e escolha os arquivos. Tudo
 * entra numa pasta nova "Importado de …"; o que já existe no Caderno não é mexido.
 */
@Composable
fun ImportWizard(editor: Editor, onClose: () -> Unit) {
    val palette = LocalPalette.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var open by remember { mutableStateOf<Int?>(null) }
    var busy by remember { mutableStateOf<String?>(null) }
    var result by remember { mutableStateOf<String?>(null) }
    var source by remember { mutableStateOf("") }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        busy = ""
        result = null
        scope.launch {
            val r = withContext(Dispatchers.IO) {
                runCatching { com.app.cadernodigital.platform.AppImport.run(ctx, editor, uris, source) { busy = it } }.getOrNull()
            }
            busy = null
            result = if (r == null) ctx.getString(R.string.appimport_failed)
            else ctx.getString(R.string.appimport_done, r.notes, r.pdfs, r.quick, r.duplicates) +
                (if (r.unsupported > 0) "\n" + ctx.getString(R.string.appimport_unsupported, r.unsupported) else "")
        }
    }
    Dialog(onDismissRequest = { if (busy == null) onClose() }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(palette.bg.toComposeColor()).statusBarsPadding(), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 720.dp).fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(44.dp).clip(CircleShape).clickable(enabled = busy == null, onClick = onClose), contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back_to_home), tint = palette.text.toComposeColor())
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.appimport_title), color = palette.text.toComposeColor(), fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
                }
                Text(stringResource(R.string.appimport_intro), color = palette.textDim.toComposeColor(), fontSize = 14.sp)
                if (busy != null) {
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(palette.surface.toComposeColor()).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = palette.text.toComposeColor())
                        Spacer(Modifier.width(12.dp))
                        Text(stringResource(R.string.appimport_busy, busy.orEmpty()), color = palette.text.toComposeColor(), fontSize = 14.sp, maxLines = 2)
                    }
                }
                result?.let {
                    Text(it, color = palette.text.toComposeColor(), fontSize = 14.sp,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(palette.surface.toComposeColor()).padding(16.dp))
                }
                SOURCES.forEachIndexed { i, s ->
                    val shape = RoundedCornerShape(22.dp)
                    val name = stringResource(s.name)
                    Column(Modifier.fillMaxWidth().clip(shape).border(1.dp, palette.border.toComposeColor(), shape).background(palette.surface.toComposeColor())) {
                        Row(Modifier.fillMaxWidth().clickable { open = if (open == i) null else i }.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(name, color = palette.text.toComposeColor(), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            Icon(if (open == i) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = palette.textDim.toComposeColor())
                        }
                        AnimatedVisibility(open == i) {
                            Column(Modifier.padding(start = 18.dp, end = 18.dp, bottom = 18.dp)) {
                                Text(stringResource(s.how), color = palette.textDim.toComposeColor(), fontSize = 14.sp, lineHeight = 21.sp)
                                Spacer(Modifier.height(12.dp))
                                Row(
                                    Modifier.clip(CircleShape).background(palette.text.toComposeColor())
                                        .clickable(enabled = busy == null) { source = name; pick.launch(arrayOf("*/*")) }
                                        .padding(horizontal = 18.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Rounded.FileOpen, null, tint = palette.bg.toComposeColor(), modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(stringResource(R.string.appimport_pick), color = palette.bg.toComposeColor(), fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
