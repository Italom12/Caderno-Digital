package com.app.cadernodigital.ui.home

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import com.app.cadernodigital.core.model.Rgba
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.cadernodigital.R
import com.app.cadernodigital.ui.Editor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Timeline
import com.app.cadernodigital.ui.rememberThumb
import com.app.cadernodigital.ui.theme.LocalPalette
import com.app.cadernodigital.ui.theme.toComposeColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

val PASTEL_BLUE = Color(0xFFC9D8F6)
val PASTEL_PINK = Color(0xFFF6C9DD)
val PASTEL_LILAC = Color(0xFFDDD0F7)
val PANEL_DARK = Color(0xFF0C0C0E)
private val cardSpring = spring<Float>(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium)
private const val WEEK_MS = 7L * 24 * 3600 * 1000
private const val WEEK_GOAL = 7
private const val MAX_RECENT = 60

/** Aba Notas: painel de status, métricas e as notas recentes em cartões ou lista. */
@Composable
fun NotesTab(editor: Editor, data: HomeData?, actions: HomeActions, onNew: () -> Unit, onFolders: () -> Unit, onScan: () -> Unit, onChanged: () -> Unit) {
    if (editor.browseRoot == null) {
        SetupCard(editor, actions)
        return
    }
    val palette = LocalPalette.current
    // 0 = cartões, 1 = lista, 2 = linha do tempo (lista agrupada por mês).
    var view by rememberSaveable { mutableStateOf(0) }
    val list = view != 0
    var dissolving by remember { mutableStateOf(setOf<String>()) }
    val scope = rememberCoroutineScope()
    val trashedMsg = stringResource(R.string.home_moved_to_trash)
    val docs = data?.byRecent?.take(MAX_RECENT).orEmpty()
    val now = remember(data) { System.currentTimeMillis() }
    val favs = remember(data) { com.app.cadernodigital.platform.FavoritePages.all(editor.appCtx) }

    LazyVerticalGrid(
        columns = if (list) GridCells.Fixed(1) else GridCells.Adaptive(170.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = NAV_SPACE + 24.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(if (list) 8.dp else 14.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }, key = "status") {
            StatusPanel(data?.docs?.size ?: 0, onNew, actions.importPdf, onFolders, onScan)
        }
        item(span = { GridItemSpan(maxLineSpan) }, key = "metricas") {
            MetricCards(data, now)
        }
        val reading = data?.continueReading.orEmpty()
        if (reading.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "continuar") {
                ContinueReadingRow(editor, reading) { actions.openFile(it.entry.documentUri) }
            }
        }
        if (favs.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "favoritas") {
                FavoritePagesRow(favs) { f ->
                    editor.pendingPage = f.uri to f.page
                    actions.openFile(f.uri)
                }
            }
        }
        // Notas rápidas: a faixa com as fixadas/recentes; "Ver todas" abre a tela cheia.
        item(span = { GridItemSpan(maxLineSpan) }, key = "rapidas") { com.app.cadernodigital.ui.quick.QuickNotesStrip() }
        item(span = { GridItemSpan(maxLineSpan) }, key = "titulo") {
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.home_recent_title), color = palette.text.toComposeColor(), fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    Text(stringResource(R.string.home_recent_sub, data?.docs?.size ?: 0), color = palette.textDim.toComposeColor(), fontSize = 13.sp)
                }
                ViewSwitch(view) { view = it }
            }
        }
        if (data != null && docs.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "vazio") {
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).border(1.dp, palette.border.toComposeColor(), RoundedCornerShape(22.dp)).padding(32.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(stringResource(R.string.home_empty), color = palette.textDim.toComposeColor(), fontSize = 14.sp) }
            }
        }
        // Linha do tempo: um título de mês antes da primeira nota de cada mês.
        val monthOf = { d: HomeDoc -> java.time.Instant.ofEpochMilli(d.entry.modified).atZone(java.time.ZoneId.systemDefault()).let { it.year * 100 + it.monthValue } }
        docs.forEachIndexed { i, doc ->
          if (view == 2 && (i == 0 || monthOf(docs[i - 1]) != monthOf(doc))) {
            val ym = monthOf(doc)
            item(span = { GridItemSpan(maxLineSpan) }, key = "mes-$ym") { TimelineHeader(ym / 100, ym % 100) }
          }
          item(key = doc.entry.documentUri) {
            DissolveBox(
                active = doc.entry.documentUri in dissolving,
                onDone = {
                    val r = editor.browseRoot ?: return@DissolveBox
                    scope.launch {
                        withContext(Dispatchers.IO) { runCatching { editor.trashEntries(r, listOf(doc.entry)) } }
                        dissolving = dissolving - doc.entry.documentUri
                        editor.message = trashedMsg
                        onChanged()
                    }
                },
                modifier = Modifier.animateItem(),
            ) {
                NoteCard(
                    editor, doc, list, now,
                    onOpen = { actions.openFile(doc.entry.documentUri) },
                    onTrash = { dissolving = dissolving + doc.entry.documentUri },
                    onColor = { c ->
                        val r = editor.browseRoot ?: return@NoteCard
                        scope.launch {
                            withContext(Dispatchers.IO) { runCatching { editor.setItemColor(r, doc.entry.parentDocId, doc.entry.name, c) } }
                            onChanged()
                        }
                    },
                )
            }
          }
        }
    }
}

/** Sem pasta escolhida: os dois jeitos de começar, no estilo dos cartões da tela. */
@Composable
private fun SetupCard(editor: Editor, actions: HomeActions) {
    val palette = LocalPalette.current
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stringResource(R.string.home_setup_title), color = palette.text.toComposeColor(), fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.home_setup_sub), color = palette.textDim.toComposeColor(), fontSize = 14.sp)
        Spacer(Modifier.height(20.dp))
        PillButton(stringResource(R.string.home_setup_internal), Icons.Rounded.CheckCircle, primary = true) { editor.useInternalStorage() }
        Spacer(Modifier.height(10.dp))
        PillButton(stringResource(R.string.home_setup_folder), Icons.Rounded.Folder, primary = false) { actions.pickRoot() }
    }
}

/** Botão em pílula: o principal na cor oposta ao fundo, o secundário contornado. */
@Composable
fun PillButton(label: String, icon: ImageVector, primary: Boolean, onDark: Boolean = false, onClick: () -> Unit) {
    val palette = LocalPalette.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) 0.95f else 1f, cardSpring, label = "aperto")
    val fill = when {
        onDark && primary -> Color.White
        onDark -> Color(0x14FFFFFF)
        primary -> palette.text.toComposeColor()
        else -> Color.Transparent
    }
    val fg = when {
        onDark && primary -> Color.Black
        onDark -> Color.White
        primary -> palette.bg.toComposeColor()
        else -> palette.text.toComposeColor()
    }
    Row(
        Modifier.graphicsLayer { scaleX = s; scaleY = s }.height(42.dp).clip(CircleShape).background(fill)
            .border(1.dp, if (primary) Color.Transparent else if (onDark) Color(0x26FFFFFF) else palette.border.toComposeColor(), CircleShape)
            .clickable(interaction, indication = null, onClick = onClick).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(icon, null, tint = fg, modifier = Modifier.size(17.dp))
        Text(label, color = fg, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

/** Painel escuro de status: cartão de prata escovada com o total, estado do salvamento e as ações. */
@Composable
private fun StatusPanel(count: Int, onNew: () -> Unit, onImport: () -> Unit, onFolders: () -> Unit, onScan: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(PANEL_DARK).border(1.dp, Color(0x1AFFFFFF), RoundedCornerShape(28.dp))) {
        val wide = maxWidth >= 620.dp
        // Brilho azul suave no canto, como na referência.
        Box(Modifier.size(260.dp).offset(x = maxWidth - 140.dp, y = (-120).dp).background(Brush.radialGradient(listOf(Color(0x263B82F6), Color.Transparent))))
        if (wide) {
            Row(Modifier.padding(22.dp), horizontalArrangement = Arrangement.spacedBy(22.dp), verticalAlignment = Alignment.CenterVertically) {
                SilverCard(count, Modifier.width(270.dp))
                Column(Modifier.weight(1f)) { StatusBody(onNew, onImport, onFolders, onScan) }
            }
        } else {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                SilverCard(count, Modifier.fillMaxWidth())
                StatusBody(onNew, onImport, onFolders, onScan)
            }
        }
    }
}

/** O estado do salvamento, a barra e as ações do painel escuro. */
@Composable
private fun StatusBody(onNew: () -> Unit, onImport: () -> Unit, onFolders: () -> Unit, onScan: () -> Unit) = Column {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(Color(0x2634D399)), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.CheckCircle, null, tint = Color(0xFF6EE7B7), modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(stringResource(R.string.home_saved_title), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            // O último backup de verdade (local); sem nenhum, um lembrete de onde fazer.
            val ctx = androidx.compose.ui.platform.LocalContext.current
            val last = remember { com.app.cadernodigital.platform.LocalBackups.lastBackup(ctx) }
            Text(
                if (last > 0) stringResource(R.string.home_saved_sub_last, agoText(last, System.currentTimeMillis())) else stringResource(R.string.home_saved_sub),
                color = Color(0x8CFFFFFF), fontSize = 13.sp,
            )
        }
    }
    Spacer(Modifier.height(14.dp))
    var start by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { start = true }
    val fill by animateFloatAsState(if (start) 1f else 0.05f, tween(1200), label = "barra")
    Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(Color(0x1AFFFFFF))) {
        Box(Modifier.fillMaxWidth(fill).fillMaxHeight().clip(CircleShape).background(Brush.horizontalGradient(listOf(Color(0xFF38BDF8), Color(0xFF6EE7B7)))))
    }
    Spacer(Modifier.height(16.dp))
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PillButton(stringResource(R.string.home_new_note), Icons.Rounded.Edit, primary = true, onDark = true, onClick = onNew)
        PillButton(stringResource(R.string.scan_document), Icons.Rounded.DocumentScanner, primary = false, onDark = true, onClick = onScan)
        PillButton(stringResource(R.string.home_import_pdf), Icons.Rounded.UploadFile, primary = false, onDark = true, onClick = onImport)
        PillButton(stringResource(R.string.home_tab_folders), Icons.Rounded.Folder, primary = false, onDark = true, onClick = onFolders)
        PlannerButton()
    }
}

/** Cartão de prata escovada: degradê metálico, listras finas e reflexo diagonal. */
@Composable
private fun SilverCard(count: Int, modifier: Modifier) {
    Box(
        modifier.height(140.dp).shadow(18.dp, RoundedCornerShape(18.dp)).clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(listOf(Color(0xFFF4F4F6), Color(0xFFC9CBD1), Color(0xFFF7F7F9), Color(0xFFB4B7BE), Color(0xFFE9EAEE)))),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            var y = 0f
            while (y < size.height) {
                drawLine(Color(0x0F000000), Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                y += 2.5f
            }
            drawRect(Brush.linearGradient(listOf(Color.Transparent, Color(0x66FFFFFF), Color.Transparent), start = Offset(0f, size.height), end = Offset(size.width, 0f)))
        }
        Column(Modifier.padding(16.dp)) {
            Text(stringResource(R.string.app_name).uppercase(), color = Color(0x8C000000), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 2.sp)
            Spacer(Modifier.height(14.dp))
            Text(count.toString(), color = Color.Black, fontSize = 36.sp, fontWeight = FontWeight.SemiBold)
            Text(stringResource(R.string.home_notes_on_device), color = Color(0x99000000), fontSize = 13.sp)
        }
        Text("•••• ${java.time.Year.now()}", color = Color(0x80000000), fontSize = 11.sp, letterSpacing = 1.5.sp, modifier = Modifier.align(Alignment.BottomEnd).padding(14.dp))
    }
}

/** Os três cartões pastel: total (azul), páginas (rosa) e meta da semana com anel (lilás). */
@Composable
private fun MetricCards(data: HomeData?, now: Long) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val wide = maxWidth >= 620.dp
        val total = data?.docs?.size ?: 0
        val pdfs = data?.docs?.count { it.type == DocType.PDF } ?: 0
        val week = data?.editedSince(now - WEEK_MS) ?: 0
        val cards = listOf<@Composable (Modifier) -> Unit>(
            { m -> Metric(m, PASTEL_BLUE, stringResource(R.string.home_metric_total), total.toString(), stringResource(R.string.home_metric_total_sub, data?.folderCount ?: 0, pdfs)) },
            { m -> Metric(m, PASTEL_PINK, stringResource(R.string.home_metric_pages), (data?.pages ?: 0).toString(), stringResource(R.string.home_metric_pages_sub)) },
            { m -> GoalMetric(m, week, WEEK_GOAL) },
        )
        if (wide) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                cards.forEachIndexed { i, c -> c(Modifier.weight(if (i == 0) 1.4f else 1f)) }
            }
        } else {
            // No celular: o total largo em cima, páginas e meta lado a lado.
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                cards[0](Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    cards[1](Modifier.weight(1f))
                    cards[2](Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun Metric(modifier: Modifier, color: Color, label: String, value: String, sub: String) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val rise by animateDpAsState(if (shown) 0.dp else 16.dp, spring(dampingRatio = 0.7f), label = "subida")
    Column(modifier.offset(y = rise).height(150.dp).clip(RoundedCornerShape(24.dp)).background(color).padding(18.dp)) {
        Text(label, color = Color(0x99000000), fontSize = 13.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.weight(1f))
        Text(value, color = Color.Black, fontSize = 40.sp, fontWeight = FontWeight.SemiBold)
        Text(sub, color = Color(0x99000000), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun GoalMetric(modifier: Modifier, done: Int, goal: Int) {
    val target = (done.toFloat() / goal).coerceIn(0f, 1f)
    var start by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { start = true }
    val sweep by animateFloatAsState(if (start) target else 0f, tween(1200), label = "anel")
    Row(modifier.height(150.dp).clip(RoundedCornerShape(24.dp)).background(PASTEL_LILAC).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(56.dp)) {
            val st = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
            drawArc(Color(0x1A000000), 0f, 360f, false, style = st)
            drawArc(Color(0xFF111111), -90f, 360f * sweep, false, style = st)
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(stringResource(R.string.home_metric_goal), color = Color(0x99000000), fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(if (done >= goal) "$done" else "$done/$goal", color = Color.Black, fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
            Text(if (done >= goal) stringResource(R.string.home_metric_goal_done, goal) else stringResource(R.string.home_metric_goal_sub),
                color = Color(0x99000000), fontSize = 12.sp)
        }
    }
}

/** Alternar cartões/lista: uma pílula que desliza com mola. */
@Composable
private fun ViewSwitch(view: Int, onChange: (Int) -> Unit) {
    val palette = LocalPalette.current
    val segW = 84.dp
    val x by animateDpAsState(segW * view, spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium), label = "pílula")
    Box(Modifier.clip(CircleShape).background(palette.surface.toComposeColor()).border(1.dp, palette.border.toComposeColor(), CircleShape).padding(4.dp)) {
        Box(Modifier.offset(x = x).size(segW, 36.dp).shadow(4.dp, CircleShape).clip(CircleShape).background(palette.bg.toComposeColor()))
        Row {
            Segment(Icons.Rounded.GridView, stringResource(R.string.home_view_cards), view == 0, segW) { onChange(0) }
            Segment(Icons.Rounded.ViewAgenda, stringResource(R.string.home_view_list), view == 1, segW) { onChange(1) }
            Segment(Icons.Rounded.Timeline, stringResource(R.string.home_view_timeline), view == 2, segW) { onChange(2) }
        }
    }
}

@Composable
private fun Segment(icon: ImageVector, label: String, on: Boolean, w: Dp, onClick: () -> Unit) {
    val palette = LocalPalette.current
    val c = if (on) palette.text.toComposeColor() else palette.textDim.toComposeColor()
    Row(
        Modifier.size(w, 36.dp).clip(CircleShape).clickable(remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = c, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = c, fontSize = 13.sp)
    }
}

/** "agora", "há 5 min", "há 3 h", "ontem", "há 4 dias". */
@Composable
fun agoText(modified: Long, now: Long): String {
    val min = ((now - modified) / 60000).coerceAtLeast(0)
    return when {
        min < 1 -> stringResource(R.string.home_ago_now)
        min < 60 -> stringResource(R.string.home_ago_min, min.toInt())
        min < 60 * 24 -> stringResource(R.string.home_ago_hours, (min / 60).toInt())
        min < 60 * 48 -> stringResource(R.string.home_ago_yesterday)
        else -> stringResource(R.string.home_ago_days, (min / 1440).toInt())
    }
}

@Composable
fun typeLabel(t: DocType): String = stringResource(when (t) {
    DocType.CADERNO -> R.string.home_type_notebook
    DocType.PDF -> R.string.home_type_pdf
    DocType.TELA -> R.string.home_type_canvas
})

private fun typeIcon(t: DocType): ImageVector = when (t) {
    DocType.CADERNO -> Icons.Rounded.Gesture
    DocType.PDF -> Icons.Rounded.PictureAsPdf
    DocType.TELA -> Icons.Rounded.Description
}

/** Um cartão de nota (grade) ou uma linha (lista), com miniatura real, mola ao tocar e o botão da lixeira. */
@Composable
private fun NoteCard(editor: Editor, doc: HomeDoc, list: Boolean, now: Long, onOpen: () -> Unit, onTrash: () -> Unit, onColor: (Rgba?) -> Unit) {
    val palette = LocalPalette.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) 0.97f else 1f, cardSpring, label = "aperto")
    val thumb = rememberThumb(editor, doc.entry, whole = false)
    val name = com.app.cadernodigital.core.util.DocumentKind.stripSuffix(doc.entry.name)
    val meta = listOfNotNull(typeLabel(doc.type), doc.folder, agoText(doc.entry.modified, now)).joinToString(" · ")
    val shape = RoundedCornerShape(if (list) 18.dp else 22.dp)
    val tag = doc.entry.color?.toComposeColor()
    val card = Modifier.graphicsLayer { scaleX = s; scaleY = s }
        .shadow(if (palette.isDark) 0.dp else 10.dp, shape, ambientColor = Color(0x1F000000), spotColor = Color(0x1F000000))
        .clip(shape).background(if (palette.isDark) Color(0xFF141416) else Color.White)
        .border(if (tag != null) 2.dp else 1.dp, tag ?: palette.border.toComposeColor(), shape)
        .clickable(interaction, indication = null, onClick = onOpen)
    val trash = @Composable { m: Modifier -> NoteMenu(m, name, doc.entry.color, onColor, onTrash) }
    if (list) {
        Row(card.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Thumb(thumb, Modifier.size(width = 46.dp, height = 58.dp).clip(RoundedCornerShape(10.dp)).border(1.dp, palette.border.toComposeColor(), RoundedCornerShape(10.dp)))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (tag != null) {
                        Box(Modifier.size(9.dp).clip(CircleShape).background(tag))
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(name, color = palette.text.toComposeColor(), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(typeIcon(doc.type), null, tint = palette.textDim.toComposeColor(), modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(meta, color = palette.textDim.toComposeColor(), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            trash(Modifier)
        }
    } else {
        Column(card) {
            Box(Modifier.fillMaxWidth().aspectRatio(5f / 4f)) {
                Thumb(thumb, Modifier.fillMaxSize())
                trash(Modifier.align(Alignment.TopEnd).padding(10.dp))
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(palette.border.toComposeColor()))
            Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (tag != null) {
                        Box(Modifier.size(9.dp).clip(CircleShape).background(tag))
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(name, color = palette.text.toComposeColor(), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(typeIcon(doc.type), null, tint = palette.textDim.toComposeColor(), modifier = Modifier.size(12.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(meta, color = palette.textDim.toComposeColor(), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun Thumb(img: androidx.compose.ui.graphics.ImageBitmap?, modifier: Modifier) {
    val palette = LocalPalette.current
    Box(modifier.background(palette.paper.toComposeColor()), contentAlignment = Alignment.Center) {
        if (img != null) Image(img, null, contentScale = ContentScale.Crop, alignment = Alignment.TopCenter, modifier = Modifier.fillMaxSize())
        else Icon(Icons.Rounded.Gesture, null, tint = palette.textDim.toComposeColor(), modifier = Modifier.size(26.dp))
    }
}

/** Cores que uma nota pode ganhar (a cor fica guardada pelo explorador, junto da pasta). */
private val NOTE_COLORS = listOf(
    Rgba(239, 68, 68), Rgba(249, 115, 22), Rgba(234, 179, 8), Rgba(34, 197, 94),
    Rgba(59, 130, 246), Rgba(168, 85, 247), Rgba(236, 72, 153), Rgba(120, 113, 108),
)

/** O ⋯ do cartão: uma fileira de cores (ou nenhuma) e "Mover para a lixeira". */
@Composable
private fun NoteMenu(modifier: Modifier, name: String, current: Rgba?, onColor: (Rgba?) -> Unit, onTrash: () -> Unit) {
    val palette = LocalPalette.current
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        Box(
            Modifier.size(32.dp).clip(CircleShape).background(palette.text.toComposeColor()).clickable { open = true },
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.MoreHoriz, stringResource(R.string.home_note_options, name), tint = palette.bg.toComposeColor(), modifier = Modifier.size(18.dp)) }
        DropdownMenu(open, onDismissRequest = { open = false }, shape = RoundedCornerShape(18.dp), containerColor = palette.menuBg.toComposeColor()) {
            Text(stringResource(R.string.home_note_color), color = palette.textDim.toComposeColor(), fontSize = 12.sp, modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 6.dp))
            Row(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                // Sem cor: um círculo vazio cortado.
                ColorDot(null, current == null, stringResource(R.string.home_note_no_color)) { open = false; onColor(null) }
                NOTE_COLORS.forEach { c -> ColorDot(c, current == c, null) { open = false; onColor(c) } }
            }
            Spacer(Modifier.height(6.dp))
            DropdownMenuItem(
                text = { Text(stringResource(R.string.home_move_to_trash)) },
                leadingIcon = { Icon(Icons.Rounded.Delete, null) },
                onClick = { open = false; onTrash() },
            )
        }
    }
}

@Composable
private fun ColorDot(c: Rgba?, selected: Boolean, label: String?, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Box(
        Modifier.size(30.dp).clip(CircleShape)
            .border(if (selected) 2.dp else 0.dp, if (selected) palette.text.toComposeColor() else androidx.compose.ui.graphics.Color.Transparent, CircleShape)
            .padding(3.dp).clip(CircleShape)
            .background(c?.toComposeColor() ?: palette.surface.toComposeColor())
            .border(if (c == null) 1.dp else 0.dp, palette.border.toComposeColor(), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (c == null) Canvas(Modifier.size(14.dp)) { drawLine(palette.textDim.toComposeColor(), Offset(0f, size.height), Offset(size.width, 0f), strokeWidth = 2f) }
        if (label != null) Box(Modifier.semantics { contentDescription = label })
    }
}

/** "Planejador": cria um caderno com datas reais e abre. */
@Composable
private fun PlannerButton() {
    val editor = LocalHomeEditor.current ?: return
    val open = LocalHomeOpen.current
    val ctx = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var show by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    PillButton(stringResource(R.string.planner_button), Icons.Rounded.CalendarMonth, primary = false, onDark = true) {
        if (editor.browseRoot == null) editor.message = ctx.getString(R.string.planner_needs_folder) else show = true
    }
    if (show) PlannerDialog(busy, onDismiss = { show = false }, onCreate = { spec ->
        busy = true
        scope.launch {
            val uri = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { editor.createPlannerFile(spec) }
            busy = false
            show = false
            if (uri != null) open(uri) else editor.message = ctx.getString(R.string.err_create_note)
        }
    })
}

/** O editor e o "abrir arquivo" para os botões do painel, sem passar por todos os parâmetros. */
val LocalHomeEditor = androidx.compose.runtime.staticCompositionLocalOf<Editor?> { null }
val LocalHomeOpen = androidx.compose.runtime.staticCompositionLocalOf<(String) -> Unit> { {} }

/** O título de um mês na linha do tempo: um ponto na linha e "novembro de 2026". */
@Composable
private fun TimelineHeader(year: Int, month: Int) {
    val palette = LocalPalette.current
    Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(palette.text.toComposeColor()))
        Spacer(Modifier.width(10.dp))
        Text(
            stringResource(R.string.home_timeline_month, com.app.cadernodigital.core.template.PlannerGen.monthName(month).lowercase(), year),
            color = palette.text.toComposeColor(), fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f).height(1.dp).background(palette.border.toComposeColor()))
    }
}
