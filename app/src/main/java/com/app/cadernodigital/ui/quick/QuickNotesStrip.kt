package com.app.cadernodigital.ui.quick

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.cadernodigital.R
import com.app.cadernodigital.core.quick.QuickLogic
import com.app.cadernodigital.platform.QuickNotesStore
import com.app.cadernodigital.ui.home.PillButton
import com.app.cadernodigital.ui.theme.LocalPalette
import com.app.cadernodigital.ui.theme.toComposeColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val STRIP_MAX = 12

/**
 * A faixa "Notas rápidas" da aba Notas: as fixadas e as mais recentes lado a lado, "Nova" e
 * "Ver todas" (que abre a tela cheia). Sem nenhuma nota, um convite discreto para criar.
 */
@Composable
fun QuickNotesStrip() {
    val ctx = LocalContext.current
    val palette = LocalPalette.current
    LaunchedEffect(Unit) { withContext(Dispatchers.IO) { QuickNotesStore.load(ctx) } }
    val data = QuickNotesStore.data
    val notes = remember(data) { QuickLogic.ordered(data.notes.filter { !it.trashed && !it.archived }) }
    val labelNames = remember(data.labels) { data.labels.associate { it.uuid to it.name } }
    val reminders = data.reminders.count { !it.done && data.note(it.noteUuid)?.trashed == false }
    Column(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.qn_title), color = palette.text.toComposeColor(), fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                val sub = pluralStringResource(R.plurals.qn_count_notes, notes.size, notes.size) +
                    if (reminders > 0) " · " + pluralStringResource(R.plurals.qn_count_reminders, reminders, reminders) else ""
                Text(sub, color = palette.textDim.toComposeColor(), fontSize = 13.sp)
            }
            PillButton(stringResource(R.string.qn_new), Icons.Rounded.Add, primary = true) { QuickNav.create(list = false) }
            if (notes.isNotEmpty()) {
                Spacer(Modifier.width(8.dp))
                PillButton(stringResource(R.string.qn_see_all), Icons.AutoMirrored.Rounded.ArrowForward, primary = false) { QuickNav.showAll() }
            }
        }
        Spacer(Modifier.height(10.dp))
        if (notes.isEmpty()) {
            val shape = RoundedCornerShape(22.dp)
            Column(Modifier.fillMaxWidth().clip(shape).border(1.dp, palette.border.toComposeColor(), shape).padding(20.dp)) {
                Text(stringResource(R.string.qn_empty_strip), color = palette.textDim.toComposeColor(), fontSize = 14.sp)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton(stringResource(R.string.qn_new_note), Icons.Rounded.Edit, primary = false) { QuickNav.create(list = false) }
                    PillButton(stringResource(R.string.qn_new_list), Icons.Rounded.Checklist, primary = false) { QuickNav.create(list = true) }
                }
            }
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(end = 8.dp)) {
                items(notes.take(STRIP_MAX), key = { it.uuid }) { n ->
                    QuickNoteCard(
                        n, labelNames, data.reminderOf(n.uuid),
                        Modifier.animateItem().width(196.dp).heightIn(min = 96.dp, max = 220.dp),
                        compact = true,
                        onClick = { QuickNav.openNote(n.uuid) },
                    )
                }
            }
        }
    }
}
