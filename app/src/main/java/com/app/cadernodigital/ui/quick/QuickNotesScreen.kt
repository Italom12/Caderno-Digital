package com.app.cadernodigital.ui.quick

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Repeat as RepeatIcon
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.cadernodigital.R
import com.app.cadernodigital.core.quick.QuickLogic
import com.app.cadernodigital.core.quick.QuickNote
import com.app.cadernodigital.core.quick.Repeat
import com.app.cadernodigital.platform.QuickNotesStore
import com.app.cadernodigital.ui.AlertDialog
import com.app.cadernodigital.ui.Editor
import com.app.cadernodigital.ui.theme.LocalPalette
import com.app.cadernodigital.ui.theme.toComposeColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class QuickFilter(val label: Int, val icon: ImageVector) {
    NOTES(R.string.qn_filter_notes, Icons.Rounded.StickyNote2),
    REMINDERS(R.string.qn_filter_reminders, Icons.Rounded.Notifications),
    ARCHIVE(R.string.qn_filter_archive, Icons.Rounded.Archive),
    TRASH(R.string.qn_filter_trash, Icons.Rounded.Delete),
}

/** A tela cheia das notas rápidas por cima da tela inicial, com entrada em mola. Gancho único em HomeShell. */
@Composable
fun QuickNotesOverlay(editor: Editor) {
    AnimatedVisibility(
        QuickNav.visible,
        enter = fadeIn(tween(220)) + scaleIn(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow), initialScale = 0.96f),
        exit = fadeOut(tween(160)) + scaleOut(tween(160), targetScale = 0.98f),
    ) { QuickNotesScreen(editor) }
}

/**
 * Notas rápidas: busca, filtros (Notas, Lembretes, Arquivo, Lixeira e as etiquetas), a grade em
 * alvenaria com as fixadas em cima, e os botões de criar nota ou lista.
 */
@Composable
fun QuickNotesScreen(editor: Editor) {
    val ctx = LocalContext.current
    val palette = LocalPalette.current
    val ink = palette.text.toComposeColor()
    LaunchedEffect(Unit) { withContext(Dispatchers.IO) { QuickNotesStore.load(ctx) } }
    val data = QuickNotesStore.data
    var filter by rememberSaveable { mutableStateOf(QuickFilter.NOTES) }
    var label by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var listView by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var fresh by rememberSaveable { mutableStateOf<String?>(null) }
    var trashMenu by remember { mutableStateOf<String?>(null) }
    var confirmForever by remember { mutableStateOf<String?>(null) }
    var confirmEmpty by remember { mutableStateOf(false) }
    var cardMenu by remember { mutableStateOf<String?>(null) }

    // Pedidos de fora (aba Notas, notificação): abrir uma nota ou criar uma.
    val pending = QuickNav.pending
    LaunchedEffect(pending) {
        val p = pending ?: return@LaunchedEffect
        QuickNav.pending = null
        withContext(Dispatchers.IO) { QuickNotesStore.load(ctx) }
        when (p) {
            QuickNav.NEW_TEXT, QuickNav.NEW_LIST -> {
                val n = QuickActions.create(ctx, p == QuickNav.NEW_LIST)
                fresh = n.uuid
                editing = n.uuid
            }
            else -> if (QuickNotesStore.data.note(p) != null) editing = p
        }
    }
    val closeEditor: () -> Unit = {
        val id = editing
        editing = null
        // Uma nota criada agora e deixada em branco não fica guardada.
        if (id != null && id == fresh) {
            if (QuickNotesStore.data.note(id)?.isBlank() == true) QuickActions.deleteForever(ctx, setOf(id))
            fresh = null
        }
    }
    val create: (Boolean) -> Unit = { list ->
        val n = QuickActions.create(ctx, list)
        if (label != null && filter == QuickFilter.NOTES) QuickActions.edit(ctx, n.uuid) { it.copy(labels = listOf(label!!)) }
        fresh = n.uuid
        editing = n.uuid
    }
    BackHandler(enabled = editing == null) { QuickNav.close() }
    // Na lixeira o toque abre Restaurar/Apagar; nas outras, abre a nota (toque longo: ações rápidas).
    val cardClick: (QuickNote) -> Unit = { n -> if (n.trashed) trashMenu = n.uuid else editing = n.uuid }
    val cardLong: (QuickNote) -> Unit = { n -> if (n.trashed) trashMenu = n.uuid else cardMenu = n.uuid }

    val labelNames = remember(data.labels) { data.labels.associate { it.uuid to it.name } }
    val shown = remember(data, filter, label, query) {
        data.notes.filter { n ->
            when (filter) {
                QuickFilter.NOTES -> !n.trashed && !n.archived && (label == null || label in n.labels)
                QuickFilter.ARCHIVE -> !n.trashed && n.archived
                QuickFilter.TRASH -> n.trashed
                QuickFilter.REMINDERS -> false
            } && QuickLogic.matches(n, query, labelNames)
        }.let { if (filter == QuickFilter.TRASH) it.sortedByDescending { n -> n.trashedAt } else QuickLogic.ordered(it) }
    }
    val trashedMsg = stringResource(R.string.qn_moved_trash)
    val undo = stringResource(R.string.qn_undo)
    val archivedMsg = stringResource(R.string.qn_archived)
    val restoredMsg = stringResource(R.string.qn_restored)

    Box(Modifier.fillMaxSize().background(palette.bg.toComposeColor())) {
        Column(Modifier.fillMaxSize()) {
            // Barra de cima: voltar, título, grade/lista.
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundIcon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.qn_back), { QuickNav.close() })
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.qn_title), color = ink, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                if (filter != QuickFilter.REMINDERS) {
                    RoundIcon(if (listView) Icons.Rounded.GridView else Icons.Rounded.ViewAgenda, stringResource(if (listView) R.string.qn_view_grid else R.string.qn_view_list), { listView = !listView })
                }
            }
            SearchPill(query) { query = it }
            // Filtros em pílulas; as etiquetas só aparecem quando existem.
            LazyRow(
                Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp),
                contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(QuickFilter.entries.toList(), key = { it.name }) { f ->
                    ChoicePill(stringResource(f.label), filter == f && label == null, f.icon) { filter = f; label = null }
                }
                items(data.labels.sortedBy { it.name.lowercase() }, key = { it.uuid }) { l ->
                    ChoicePill(l.name, filter == QuickFilter.NOTES && label == l.uuid, Icons.Rounded.Label) { filter = QuickFilter.NOTES; label = l.uuid }
                }
            }
            if (filter == QuickFilter.REMINDERS) {
                RemindersList(editor, query, labelNames) { editing = it }
            } else {
                LazyVerticalStaggeredGrid(
                    columns = if (listView) StaggeredGridCells.Fixed(1) else StaggeredGridCells.Adaptive(168.dp),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 120.dp),
                    verticalItemSpacing = 12.dp,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (filter == QuickFilter.TRASH && shown.isNotEmpty()) item(key = "lixeira", span = StaggeredGridItemSpan.FullLine) {
                        Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.qn_trash_info), color = palette.textDim.toComposeColor(), fontSize = 13.sp, modifier = Modifier.weight(1f))
                            TextButton(onClick = { confirmEmpty = true }) { Text(stringResource(R.string.qn_empty_trash_action), color = palette.danger.toComposeColor()) }
                        }
                    }
                    if (shown.isEmpty()) item(key = "vazio", span = StaggeredGridItemSpan.FullLine) {
                        EmptyCard(
                            when {
                                query.isNotBlank() -> stringResource(R.string.qn_empty_search, query.trim())
                                filter == QuickFilter.ARCHIVE -> stringResource(R.string.qn_empty_archive)
                                filter == QuickFilter.TRASH -> stringResource(R.string.qn_empty_trash)
                                else -> stringResource(R.string.qn_empty_notes)
                            },
                        )
                    }
                    val pinned = if (filter == QuickFilter.NOTES) shown.filter { it.pinned } else emptyList()
                    val others = if (pinned.isEmpty()) shown else shown.filter { !it.pinned }
                    if (pinned.isNotEmpty()) {
                        item(key = "h-fixadas", span = StaggeredGridItemSpan.FullLine) { SectionTitle(stringResource(R.string.qn_pinned), Modifier.animateItem()) }
                        items(pinned, key = { it.uuid }) { n -> QuickNoteCard(n, labelNames, data.reminderOf(n.uuid), Modifier.animateItem(), onClick = { cardClick(n) }, onLongClick = { cardLong(n) }) }
                        if (others.isNotEmpty()) item(key = "h-outras", span = StaggeredGridItemSpan.FullLine) { SectionTitle(stringResource(R.string.qn_others), Modifier.animateItem()) }
                    }
                    items(others, key = { it.uuid }) { n -> QuickNoteCard(n, labelNames, data.reminderOf(n.uuid), Modifier.animateItem(), onClick = { cardClick(n) }, onLongClick = { cardLong(n) }) }
                }
            }
        }

        // Botões de criar, flutuando embaixo à direita (fora da lixeira).
        AnimatedVisibility(
            filter != QuickFilter.TRASH && editing == null,
            modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(20.dp),
            enter = fadeIn() + slideInVertically(spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow)) { it },
            exit = fadeOut() + slideOutVertically { it },
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                FabPill(stringResource(R.string.qn_new_list), Icons.Rounded.Checklist, primary = false) { create(true) }
                FabPill(stringResource(R.string.qn_new_note), Icons.Rounded.Edit, primary = true) { create(false) }
            }
        }

        // A nota aberta sobe por cima da grade.
        AnimatedVisibility(
            editing != null,
            enter = fadeIn(tween(180)) + slideInVertically(spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow)) { it / 6 },
            exit = fadeOut(tween(150)) + slideOutVertically(tween(180)) { it / 8 },
        ) {
            val id = remember { mutableStateOf("") }
            editing?.let { id.value = it }
            if (id.value.isNotEmpty()) QuickNoteEditor(editor, id.value, isNew = id.value == fresh, onClose = closeEditor)
        }
    }

    // Menu do cartão (toque longo) e da lixeira.
    cardMenu?.let { id ->
        val n = data.note(id)
        if (n == null) cardMenu = null else ActionsDialog(onDismiss = { cardMenu = null }, actions = listOf(
            stringResource(if (n.pinned) R.string.qn_unpin else R.string.qn_pin) to { QuickActions.edit(ctx, id) { it.copy(pinned = !it.pinned, archived = false) } },
            stringResource(if (n.archived) R.string.qn_unarchive else R.string.qn_archive) to {
                val arch = !n.archived
                QuickActions.edit(ctx, id) { it.copy(archived = arch, pinned = false) }
                if (arch) editor.say(archivedMsg, undo to { QuickActions.edit(ctx, id) { it.copy(archived = false) } })
            },
            stringResource(R.string.qn_to_trash) to {
                QuickActions.trash(ctx, id)
                editor.say(trashedMsg, undo to { QuickActions.restore(ctx, id) })
            },
        ))
    }
    trashMenu?.let { id ->
        ActionsDialog(onDismiss = { trashMenu = null }, actions = listOf(
            stringResource(R.string.qn_restore) to { QuickActions.restore(ctx, id); editor.say(restoredMsg) },
            stringResource(R.string.qn_delete_forever) to { confirmForever = id },
        ))
    }
    confirmForever?.let { id ->
        AlertDialog(
            onDismissRequest = { confirmForever = null },
            title = { Text(stringResource(R.string.qn_delete_forever_title)) },
            text = { Text(stringResource(R.string.qn_delete_forever_text)) },
            confirmButton = { TextButton(onClick = { confirmForever = null; QuickActions.deleteForever(ctx, setOf(id)) }) { Text(stringResource(R.string.qn_delete_forever), color = palette.danger.toComposeColor()) } },
            dismissButton = { TextButton(onClick = { confirmForever = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    if (confirmEmpty) {
        val ids = data.notes.filter { it.trashed }.map { it.uuid }.toSet()
        AlertDialog(
            onDismissRequest = { confirmEmpty = false },
            title = { Text(stringResource(R.string.qn_empty_trash_title)) },
            text = { Text(stringResource(R.string.qn_empty_trash_text, ids.size)) },
            confirmButton = { TextButton(onClick = { confirmEmpty = false; QuickActions.deleteForever(ctx, ids) }) { Text(stringResource(R.string.qn_empty_trash_action), color = palette.danger.toComposeColor()) } },
            dismissButton = { TextButton(onClick = { confirmEmpty = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text.uppercase(), color = LocalPalette.current.textDim.toComposeColor(), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp,
        modifier = modifier.padding(top = 6.dp, bottom = 2.dp, start = 4.dp))
}

@Composable
private fun EmptyCard(text: String) {
    val palette = LocalPalette.current
    val shape = RoundedCornerShape(22.dp)
    Box(Modifier.fillMaxWidth().padding(top = 12.dp).clip(shape).border(1.dp, palette.border.toComposeColor(), shape).padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, color = palette.textDim.toComposeColor(), fontSize = 14.sp)
    }
}

@Composable
private fun SearchPill(query: String, onChange: (String) -> Unit) {
    val palette = LocalPalette.current
    val ink = palette.text.toComposeColor()
    Row(
        Modifier.padding(horizontal = 20.dp).fillMaxWidth().height(46.dp).clip(CircleShape).background(palette.surface.toComposeColor())
            .border(1.dp, palette.border.toComposeColor(), CircleShape).padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Search, null, tint = palette.textDim.toComposeColor(), modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        BasicTextField(
            query, onChange, Modifier.weight(1f), singleLine = true,
            textStyle = TextStyle(color = ink, fontSize = 15.sp), cursorBrush = SolidColor(ink),
            decorationBox = { inner ->
                Box {
                    if (query.isEmpty()) Text(stringResource(R.string.qn_search), color = palette.textDim.toComposeColor(), fontSize = 15.sp, maxLines = 1)
                    inner()
                }
            },
        )
        if (query.isNotEmpty()) RoundIcon(Icons.Rounded.Close, stringResource(R.string.qn_clear_search), { onChange("") }, small = true)
    }
}

@Composable
private fun FabPill(label: String, icon: ImageVector, primary: Boolean, onClick: () -> Unit) {
    val palette = LocalPalette.current
    val ink = palette.text.toComposeColor()
    val bg = palette.bg.toComposeColor()
    Row(
        Modifier.shadow(12.dp, CircleShape, ambientColor = Color(0x33000000), spotColor = Color(0x33000000)).height(52.dp).clip(CircleShape)
            .background(if (primary) ink else palette.menuBg.toComposeColor()).border(1.dp, if (primary) ink else palette.border.toComposeColor(), CircleShape)
            .clickable(onClick = onClick).padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(icon, null, tint = if (primary) bg else ink, modifier = Modifier.size(20.dp))
        Text(label, color = if (primary) bg else ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** Lista de ações num diálogo arredondado (cada uma fecha o diálogo). */
@Composable
private fun ActionsDialog(onDismiss: () -> Unit, actions: List<Pair<String, () -> Unit>>) {
    val ink = LocalPalette.current.text.toComposeColor()
    AlertDialog(
        onDismissRequest = onDismiss,
        text = {
            Column {
                actions.forEach { (label, run) ->
                    Text(label, color = ink, fontSize = 16.sp, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onDismiss(); run() }.padding(vertical = 14.dp, horizontal = 8.dp))
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/**
 * Todos os lembretes ativos, do próximo ao mais distante. Toque abre a nota; a caixinha seleciona
 * vários para adiar ou cancelar de uma vez.
 */
@Composable
private fun RemindersList(editor: Editor, query: String, labelNames: Map<String, String>, onOpen: (String) -> Unit) {
    val ctx = LocalContext.current
    val palette = LocalPalette.current
    val ink = palette.text.toComposeColor()
    val data = QuickNotesStore.data
    var selected by remember { mutableStateOf(setOf<String>()) }
    val rows = remember(data, query) {
        data.reminders.filter { !it.done }.mapNotNull { r -> data.note(r.noteUuid)?.takeIf { !it.trashed && QuickLogic.matches(it, query, labelNames) }?.let { r to it } }
            .sortedBy { it.first.at }
    }
    selected = selected.filter { id -> rows.any { it.first.uuid == id } }.toSet()
    val snoozed = stringResource(R.string.qn_snoozed)
    val canceled = stringResource(R.string.qn_reminders_canceled)
    Column(Modifier.fillMaxSize()) {
        AnimatedVisibility(selected.isNotEmpty()) {
            Row(
                Modifier.padding(horizontal = 20.dp, vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(palette.surface.toComposeColor())
                    .border(1.dp, palette.border.toComposeColor(), RoundedCornerShape(20.dp)).padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.qn_selected, selected.size), color = ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text(stringResource(R.string.qn_select_all), color = palette.textDim.toComposeColor(), fontSize = 12.sp,
                        modifier = Modifier.clickable { selected = rows.map { it.first.uuid }.toSet() })
                }
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ChoicePill(stringResource(R.string.qn_snooze_hour), false) { QuickActions.snooze(ctx, selected, 3_600_000L); selected = emptySet(); editor.say(snoozed) }
                    ChoicePill(stringResource(R.string.qn_snooze_day), false) { QuickActions.snooze(ctx, selected, 86_400_000L); selected = emptySet(); editor.say(snoozed) }
                    ChoicePill(stringResource(R.string.qn_cancel_reminders), false) { QuickActions.cancelReminders(ctx, selected); selected = emptySet(); editor.say(canceled) }
                    RoundIcon(Icons.Rounded.Close, stringResource(R.string.qn_clear_selection), { selected = emptySet() }, small = true)
                }
            }
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 120.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (rows.isEmpty()) item(key = "vazio") { EmptyCard(stringResource(R.string.qn_empty_reminders)) }
            items(rows, key = { it.first.uuid }) { (r, n) ->
                val on = r.uuid in selected
                val shape = RoundedCornerShape(20.dp)
                Row(
                    Modifier.animateItem().widthIn(max = 760.dp).fillMaxWidth().clip(shape).background(QuickColors.card(n.color))
                        .border(if (on) 2.dp else 1.dp, if (on) ink else palette.border.toComposeColor(), shape)
                        .clickable { if (selected.isNotEmpty()) selected = if (on) selected - r.uuid else selected + r.uuid else onOpen(n.uuid) }
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(40.dp).clip(CircleShape).clickable { selected = if (on) selected - r.uuid else selected + r.uuid }, contentAlignment = Alignment.Center) {
                        Box(
                            Modifier.size(20.dp).clip(RoundedCornerShape(6.dp)).background(if (on) ink else Color.Transparent).border(1.5.dp, ink.copy(alpha = 0.6f), RoundedCornerShape(6.dp)),
                            contentAlignment = Alignment.Center,
                        ) { if (on) Icon(Icons.Rounded.Check, null, tint = palette.bg.toComposeColor(), modifier = Modifier.size(14.dp)) }
                    }
                    Spacer(Modifier.width(6.dp))
                    Column(Modifier.weight(1f)) {
                        val title = n.title.ifBlank { (if (n.isList) n.items.firstOrNull { it.text.isNotBlank() }?.text else n.text.lineSequence().firstOrNull()).orEmpty() }
                            .ifBlank { stringResource(R.string.qn_untitled) }
                        Text(title, color = ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(if (r.repeat == Repeat.NONE) Icons.Rounded.Notifications else Icons.Rounded.RepeatIcon, null, tint = ink.copy(alpha = 0.6f), modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            val rep = when (r.repeat) {
                                Repeat.NONE -> ""
                                Repeat.DAILY -> " · " + stringResource(R.string.qn_repeat_daily)
                                Repeat.WEEKLY -> " · " + stringResource(R.string.qn_repeat_weekly)
                            }
                            Text(whenText(ctx, r.at) + rep, color = ink.copy(alpha = 0.7f), fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}
