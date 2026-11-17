package com.app.cadernodigital.ui.quick

import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatIndentDecrease
import androidx.compose.material.icons.automirrored.rounded.FormatIndentIncrease
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Repeat as RepeatIcon
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.outlined.PushPin as PushPinOutline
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.app.cadernodigital.R
import com.app.cadernodigital.core.quick.CheckItem
import com.app.cadernodigital.core.quick.QuickLogic
import com.app.cadernodigital.core.quick.Repeat
import com.app.cadernodigital.platform.QuickNotesStore
import com.app.cadernodigital.platform.QuickReminders
import com.app.cadernodigital.ui.AlertDialog
import com.app.cadernodigital.ui.Editor
import com.app.cadernodigital.ui.theme.LocalPalette
import com.app.cadernodigital.ui.theme.toComposeColor

/**
 * A nota rápida aberta, em tela cheia na cor do cartão: título, texto ou lista de verificação
 * (os marcados descem para "Concluídos", recolhível), lembrete, etiquetas, cor, fixar, arquivar,
 * compartilhar e lixeira. Tudo é gravado enquanto se escreve.
 */
@Composable
fun QuickNoteEditor(editor: Editor, uuid: String, isNew: Boolean, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val palette = LocalPalette.current
    val ink = palette.text.toComposeColor()
    val data = QuickNotesStore.data
    val note = data.note(uuid)
    if (note == null) {
        LaunchedEffect(uuid) { onClose() }
        return
    }
    val reminder = data.reminderOf(uuid)
    val labelNames = remember(data.labels) { data.labels.associate { it.uuid to it.name } }
    val bg by animateColorAsState(QuickColors.card(note.color), label = "fundo")
    var menu by remember { mutableStateOf(false) }
    var labelsOpen by remember { mutableStateOf(false) }
    var reminderOpen by remember { mutableStateOf(false) }
    var confirmDeleteChecked by remember { mutableStateOf(false) }
    var doneExpanded by rememberSaveable { mutableStateOf(true) }
    // O item que deve receber o foco (o recém-criado), e o que está com o foco agora.
    var focusAsk by remember { mutableStateOf(if (isNew && note.isList) note.items.firstOrNull()?.uuid else null) }
    var focused by remember { mutableStateOf<String?>(null) }
    val edit: ((com.app.cadernodigital.core.quick.QuickNote) -> com.app.cadernodigital.core.quick.QuickNote) -> Unit = { QuickActions.edit(ctx, uuid, it) }
    fun items(f: (List<CheckItem>) -> List<CheckItem>) = edit { it.copy(items = f(it.items)) }
    fun item(id: String, f: (CheckItem) -> CheckItem) {
        val t = System.currentTimeMillis()
        items { list -> list.map { if (it.uuid == id) f(it).copy(lastModifiedAt = t) else it } }
    }
    BackHandler(onBack = onClose)

    val trashedMsg = stringResource(R.string.qn_moved_trash)
    val undo = stringResource(R.string.qn_undo)
    val archivedMsg = stringResource(R.string.qn_archived)
    val unarchivedMsg = stringResource(R.string.qn_unarchived)
    val notifOffMsg = stringResource(R.string.qn_notif_off)
    val restoredMsg = stringResource(R.string.qn_restored)
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) editor.say(notifOffMsg)
    }

    Column(Modifier.fillMaxSize().background(bg).statusBarsPadding().navigationBarsPadding().imePadding()) {
        // Barra de cima: voltar e as ações da nota.
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundIcon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.qn_back), onClose)
            Spacer(Modifier.weight(1f))
            if (note.trashed) {
                TextButton(onClick = { QuickActions.restore(ctx, uuid); editor.say(restoredMsg) }) {
                    Icon(Icons.Rounded.Restore, null, tint = ink, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.qn_restore), color = ink)
                }
            } else {
                RoundIcon(if (note.pinned) Icons.Rounded.PushPin else Icons.Outlined.PushPinOutline, stringResource(if (note.pinned) R.string.qn_unpin else R.string.qn_pin)) {
                    edit { it.copy(pinned = !it.pinned, archived = if (!it.pinned) false else it.archived) }
                }
                RoundIcon(if (reminder != null) Icons.Rounded.Notifications else Icons.Rounded.NotificationsNone, stringResource(R.string.qn_reminder)) { reminderOpen = true }
                RoundIcon(if (note.archived) Icons.Rounded.Unarchive else Icons.Rounded.Archive, stringResource(if (note.archived) R.string.qn_unarchive else R.string.qn_archive)) {
                    val archiving = !note.archived
                    edit { it.copy(archived = archiving, pinned = if (archiving) false else it.pinned) }
                    editor.say(if (archiving) archivedMsg else unarchivedMsg, undo to { edit { it.copy(archived = !archiving) } })
                    if (archiving) onClose()
                }
                Box {
                    RoundIcon(Icons.Rounded.MoreVert, stringResource(R.string.qn_more)) { menu = true }
                    DropdownMenu(menu, { menu = false }, containerColor = palette.menuBg.toComposeColor(), shape = RoundedCornerShape(18.dp)) {
                        MenuRow(stringResource(R.string.qn_labels)) { menu = false; labelsOpen = true }
                        MenuRow(stringResource(if (note.isList) R.string.qn_to_text else R.string.qn_to_list)) {
                            menu = false
                            val t = System.currentTimeMillis()
                            edit {
                                if (it.isList) it.copy(isList = false, text = QuickLogic.itemsToText(QuickLogic.orderedItems(it.items)), items = emptyList())
                                else it.copy(isList = true, items = QuickLogic.textToItems(it.text, t).ifEmpty { listOf(CheckItem(QuickLogic.newId(), "", lastModifiedAt = t)) }, text = "")
                            }
                        }
                        if (note.isList && note.items.any { it.checked }) {
                            MenuRow(stringResource(R.string.qn_uncheck_all)) {
                                menu = false
                                val t = System.currentTimeMillis()
                                items { l -> l.map { if (it.checked) it.copy(checked = false, lastModifiedAt = t) else it } }
                            }
                            MenuRow(stringResource(R.string.qn_delete_checked)) { menu = false; confirmDeleteChecked = true }
                        }
                        MenuRow(stringResource(R.string.qn_share)) {
                            menu = false
                            val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, QuickLogic.shareText(note))
                            if (note.title.isNotBlank()) send.putExtra(Intent.EXTRA_SUBJECT, note.title)
                            runCatching { ctx.startActivity(Intent.createChooser(send, ctx.getString(R.string.qn_share_chooser))) }
                        }
                        MenuRow(stringResource(R.string.qn_to_trash)) {
                            menu = false
                            QuickActions.trash(ctx, uuid)
                            editor.say(trashedMsg, undo to { QuickActions.restore(ctx, uuid) })
                            onClose()
                        }
                    }
                }
            }
        }

        val (open, done) = QuickLogic.splitItems(note.items)
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(start = 22.dp, end = 22.dp, bottom = 24.dp)) {
            item(key = "titulo") {
                val titleFocus = remember { FocusRequester() }
                LaunchedEffect(Unit) { if (isNew && !note.isList) runCatching { titleFocus.requestFocus() } }
                PlainField(
                    note.title, { v -> edit { it.copy(title = v) } }, stringResource(R.string.qn_title_hint),
                    TextStyle(color = ink, fontSize = 22.sp, fontWeight = FontWeight.SemiBold), Modifier.fillMaxWidth().padding(vertical = 8.dp).focusRequester(titleFocus),
                    readOnly = note.trashed,
                )
            }
            val labels = note.labels.mapNotNull { id -> labelNames[id] }
            if (reminder != null || labels.isNotEmpty()) item(key = "fichas") {
                FlowRow(Modifier.padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (reminder != null) QuickChip(whenText(ctx, reminder.at), if (reminder.repeat == Repeat.NONE) Icons.Rounded.Notifications else Icons.Rounded.RepeatIcon) { if (!note.trashed) reminderOpen = true }
                    labels.forEach { QuickChip(it, Icons.Rounded.Label) { if (!note.trashed) labelsOpen = true } }
                }
            }
            if (!note.isList) {
                item(key = "texto") {
                    PlainField(
                        note.text, { v -> edit { it.copy(text = v) } }, stringResource(R.string.qn_text_hint),
                        TextStyle(color = ink, fontSize = 16.sp, lineHeight = 24.sp), Modifier.fillMaxWidth().heightIn(min = 240.dp),
                        readOnly = note.trashed,
                    )
                }
            } else {
                items(open, key = { it.uuid }) { it2 ->
                    ItemRow(
                        it2, focusAsk == it2.uuid, focused == it2.uuid, note.trashed,
                        onFocus = { has -> if (has) { focused = it2.uuid; if (focusAsk == it2.uuid) focusAsk = null } else if (focused == it2.uuid) focused = null },
                        onText = { v -> item(it2.uuid) { it.copy(text = v) } },
                        onCheck = { item(it2.uuid) { it.copy(checked = !it.checked) } },
                        onNext = {
                            val n = CheckItem(QuickLogic.newId(), "", indent = it2.indent, lastModifiedAt = System.currentTimeMillis())
                            items { l -> l.toMutableList().apply { add(indexOfFirst { it.uuid == it2.uuid } + 1, n) } }
                            focusAsk = n.uuid
                        },
                        onIndent = { item(it2.uuid) { it.copy(indent = if (it.indent > 0) 0 else 1) } },
                        onRemove = { items { l -> l.filter { it.uuid != it2.uuid } } },
                        modifier = Modifier.animateItem(),
                    )
                }
                if (!note.trashed) item(key = "adicionar") {
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable {
                            val n = CheckItem(QuickLogic.newId(), "", lastModifiedAt = System.currentTimeMillis())
                            // O novo item entra depois do último a fazer (antes dos concluídos).
                            items { l -> l.toMutableList().apply { add(indexOfLast { !it.checked } + 1, n) } }
                            focusAsk = n.uuid
                        }.padding(vertical = 10.dp).animateItem(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Add, null, tint = ink.copy(alpha = 0.6f), modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(stringResource(R.string.qn_add_item), color = ink.copy(alpha = 0.6f), fontSize = 15.sp)
                    }
                }
                if (done.isNotEmpty()) {
                    item(key = "concluidos") {
                        val turn by animateFloatAsState(if (doneExpanded) 0f else -90f, label = "seta")
                        Row(
                            Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(12.dp)).clickable { doneExpanded = !doneExpanded }
                                .padding(vertical = 8.dp).animateItem(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.ExpandMore, null, tint = ink.copy(alpha = 0.6f), modifier = Modifier.size(20.dp).rotate(turn))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.qn_done_items, done.size), color = ink.copy(alpha = 0.6f), fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                    if (doneExpanded) items(done, key = { it.uuid }) { it2 ->
                        ItemRow(
                            it2, false, focused == it2.uuid, note.trashed,
                            onFocus = { has -> focused = if (has) it2.uuid else if (focused == it2.uuid) null else focused },
                            onText = { v -> item(it2.uuid) { it.copy(text = v) } },
                            onCheck = { item(it2.uuid) { it.copy(checked = !it.checked) } },
                            onNext = {}, onIndent = { item(it2.uuid) { it.copy(indent = if (it.indent > 0) 0 else 1) } },
                            onRemove = { items { l -> l.filter { it.uuid != it2.uuid } } },
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
            }
        }

        // Rodapé: as cores do cartão e quando foi editada.
        if (!note.trashed) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                LazyRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = 4.dp)) {
                    items(QuickColors.all, key = { it.key }) { s ->
                        val sel = s.key == note.color
                        val ring by animateFloatAsState(if (sel) 1f else 0f, label = "anel")
                        val fill = if (palette.isDark) s.dark else s.light
                        val name = stringResource(s.name)
                        Box(
                            Modifier.size(30.dp).clip(CircleShape).background(fill)
                                .border((1 + ring * 1.5f).dp, if (sel) ink else palette.border.toComposeColor(), CircleShape)
                                .clickable(onClickLabel = name) { edit { it.copy(color = s.key) } },
                            contentAlignment = Alignment.Center,
                        ) { if (sel) Icon(Icons.Rounded.Check, name, tint = ink, modifier = Modifier.size(15.dp)) }
                    }
                }
                Spacer(Modifier.width(10.dp))
                Text(stringResource(R.string.qn_edited, whenText(ctx, note.lastModifiedAt)), color = ink.copy(alpha = 0.5f), fontSize = 11.sp, maxLines = 1)
            }
        } else {
            Text(stringResource(R.string.qn_trashed_note), color = ink.copy(alpha = 0.6f), fontSize = 13.sp, modifier = Modifier.padding(16.dp))
        }
    }

    if (labelsOpen) LabelsDialog(note.labels.toSet(), data.labels, onDismiss = { labelsOpen = false }, onToggle = { id ->
        edit { n -> n.copy(labels = if (id in n.labels) n.labels - id else n.labels + id) }
    }, onCreate = { name ->
        val l = QuickActions.addLabel(ctx, name)
        edit { n -> if (l.uuid in n.labels) n else n.copy(labels = n.labels + l.uuid) }
    })
    if (reminderOpen) {
        val pastMsg = stringResource(R.string.qn_past_time)
        val exactOff = stringResource(R.string.qn_exact_off)
        val allow = stringResource(R.string.qn_exact_allow)
        val removedMsg = stringResource(R.string.qn_reminder_removed)
        ReminderDialog(reminder, onDismiss = { reminderOpen = false }, onRemove = {
            reminderOpen = false
            reminder?.let { QuickActions.cancelReminders(ctx, setOf(it.uuid)) }
            editor.say(removedMsg)
        }) { at, repeat ->
            val now = System.currentTimeMillis()
            val next = QuickLogic.nextFire(at, repeat, now, java.time.ZoneId.systemDefault())
            if (next == null) {
                editor.say(pastMsg)
                return@ReminderDialog
            }
            reminderOpen = false
            val exact = QuickActions.setReminder(ctx, uuid, next, repeat)
            if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                notifLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
            if (!exact) {
                // Aviso discreto: o lembrete vale, só pode atrasar; um toque leva à permissão.
                val intent = QuickReminders.exactSettingsIntent(ctx)
                editor.say(exactOff, intent?.let { allow to { runCatching { ctx.startActivity(it) }; Unit } })
            } else editor.say(ctx.getString(R.string.qn_reminder_set, whenText(ctx, next)))
        }
    }
    if (confirmDeleteChecked) {
        val count = note.items.count { it.checked }
        AlertDialog(
            onDismissRequest = { confirmDeleteChecked = false },
            title = { Text(stringResource(R.string.qn_delete_checked_title)) },
            text = { Text(stringResource(R.string.qn_delete_checked_text, count)) },
            confirmButton = { TextButton(onClick = { confirmDeleteChecked = false; items { l -> l.filter { !it.checked } } }) { Text(stringResource(R.string.qn_delete)) } },
            dismissButton = { TextButton(onClick = { confirmDeleteChecked = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/** Uma linha da lista: caixinha, texto e, com o foco, recuo e remover. */
@Composable
private fun ItemRow(
    item: CheckItem,
    askFocus: Boolean,
    hasFocus: Boolean,
    readOnly: Boolean,
    onFocus: (Boolean) -> Unit,
    onText: (String) -> Unit,
    onCheck: () -> Unit,
    onNext: () -> Unit,
    onIndent: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalPalette.current
    val ink = palette.text.toComposeColor()
    val focus = remember { FocusRequester() }
    LaunchedEffect(askFocus) { if (askFocus) runCatching { focus.requestFocus() } }
    val check by animateFloatAsState(if (item.checked) 1f else 0f, label = "marcado")
    Row(modifier.fillMaxWidth().padding(start = if (item.indent > 0) 28.dp else 0.dp, top = 2.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(36.dp).clip(CircleShape).clickable(enabled = !readOnly, onClickLabel = stringResource(R.string.qn_check_item), onClick = onCheck),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.size(20.dp).clip(RoundedCornerShape(6.dp)).background(ink.copy(alpha = check * 0.85f))
                    .border(1.5.dp, ink.copy(alpha = 0.55f + 0.3f * check), RoundedCornerShape(6.dp)),
                contentAlignment = Alignment.Center,
            ) { if (item.checked) Icon(Icons.Rounded.Check, null, tint = palette.bg.toComposeColor(), modifier = Modifier.size(14.dp)) }
        }
        Spacer(Modifier.width(4.dp))
        PlainField(
            item.text, onText, stringResource(R.string.qn_item_hint),
            TextStyle(
                color = if (item.checked) ink.copy(alpha = 0.5f) else ink, fontSize = 16.sp,
                textDecoration = if (item.checked) TextDecoration.LineThrough else TextDecoration.None,
            ),
            Modifier.weight(1f).padding(vertical = 6.dp).focusRequester(focus).onFocusChanged { onFocus(it.isFocused) },
            imeNext = onNext, readOnly = readOnly,
        )
        if (hasFocus && !readOnly) {
            if (!item.checked) RoundIcon(if (item.indent > 0) Icons.AutoMirrored.Rounded.FormatIndentDecrease else Icons.AutoMirrored.Rounded.FormatIndentIncrease,
                stringResource(if (item.indent > 0) R.string.qn_outdent else R.string.qn_indent), onIndent, small = true)
            RoundIcon(Icons.Rounded.Close, stringResource(R.string.qn_remove_item), onRemove, small = true)
        }
    }
}

/** Campo de texto sem moldura, com a dica esmaecida quando vazio. [imeNext] = a tecla Enter cria o próximo item. */
@Composable
private fun PlainField(
    value: String,
    onChange: (String) -> Unit,
    hint: String,
    style: TextStyle,
    modifier: Modifier,
    readOnly: Boolean = false,
    imeNext: (() -> Unit)? = null,
) {
    val ink = LocalPalette.current.text.toComposeColor()
    BasicTextField(
        value = value,
        onValueChange = { v ->
            // Numa linha de lista, um Enter colado ou digitado vira um item novo.
            if (imeNext != null && v.contains('\n')) { onChange(v.replace("\n", "")); imeNext() } else onChange(v)
        },
        modifier = modifier,
        readOnly = readOnly,
        textStyle = style,
        cursorBrush = SolidColor(ink),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = if (imeNext != null) ImeAction.Next else ImeAction.Default),
        keyboardActions = KeyboardActions(onNext = { imeNext?.invoke() }),
        decorationBox = { inner ->
            Box {
                if (value.isEmpty()) Text(hint, style = style.copy(color = ink.copy(alpha = 0.38f), textDecoration = TextDecoration.None))
                inner()
            }
        },
    )
}

/** Botão redondo de ícone com o clique por último (para usar como bloco). */
@Composable
internal fun RoundIcon(icon: ImageVector, label: String, onClick: () -> Unit) = RoundIcon(icon, label, onClick, small = false)

@Composable
internal fun RoundIcon(icon: ImageVector, label: String, onClick: () -> Unit, small: Boolean) {
    val ink = LocalPalette.current.text.toComposeColor()
    Box(Modifier.size(if (small) 36.dp else 44.dp).clip(CircleShape).clickable(onClickLabel = label, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, label, tint = if (small) ink.copy(alpha = 0.6f) else ink, modifier = Modifier.size(if (small) 18.dp else 22.dp))
    }
}

@Composable
private fun MenuRow(label: String, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(label, color = LocalPalette.current.text.toComposeColor()) }, onClick = onClick)
}
