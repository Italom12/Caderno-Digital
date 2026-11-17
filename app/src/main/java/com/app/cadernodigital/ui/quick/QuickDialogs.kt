package com.app.cadernodigital.ui.quick

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.cadernodigital.R
import com.app.cadernodigital.core.quick.QuickLabel
import com.app.cadernodigital.core.quick.Reminder
import com.app.cadernodigital.core.quick.Repeat
import com.app.cadernodigital.ui.AlertDialog
import com.app.cadernodigital.ui.theme.LocalPalette
import com.app.cadernodigital.ui.theme.toComposeColor
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/** Pílula de escolha: a escolhida fica na cor do texto. */
@Composable
internal fun ChoicePill(label: String, selected: Boolean, icon: ImageVector? = null, onClick: () -> Unit) {
    val palette = LocalPalette.current
    val ink = palette.text.toComposeColor()
    Row(
        Modifier.clip(CircleShape).background(if (selected) ink else palette.surface.toComposeColor())
            .border(1.dp, if (selected) ink else palette.border.toComposeColor(), CircleShape)
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icon != null) Icon(icon, null, tint = if (selected) palette.bg.toComposeColor() else ink, modifier = Modifier.size(16.dp))
        Text(label, color = if (selected) palette.bg.toComposeColor() else ink, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

/**
 * Marcar o lembrete: atalhos (hoje à tarde, amanhã cedo, próxima segunda), data, hora e repetição.
 * [onSave] recebe o horário (epoch ms) e a repetição.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderDialog(current: Reminder?, onDismiss: () -> Unit, onRemove: () -> Unit, onSave: (Long, Repeat) -> Unit) {
    val palette = LocalPalette.current
    val zone = ZoneId.systemDefault()
    val start = remember {
        current?.let { Instant.ofEpochMilli(it.at).atZone(zone).toLocalDateTime() }
            ?: java.time.LocalDateTime.now(zone).plusHours(1).withMinute(0)
    }
    var date by remember { mutableStateOf(start.toLocalDate()) }
    var hour by remember { mutableIntStateOf(start.hour) }
    var minute by remember { mutableIntStateOf(start.minute) }
    var repeat by remember { mutableStateOf(current?.repeat ?: Repeat.NONE) }
    var pickDate by remember { mutableStateOf(false) }
    var pickTime by remember { mutableStateOf(false) }
    val today = LocalDate.now(zone)
    val nowTime = LocalTime.now(zone)
    fun set(d: LocalDate, h: Int, m: Int) { date = d; hour = h; minute = m }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (current == null) R.string.qn_reminder_add else R.string.qn_reminder_edit)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (nowTime.isBefore(LocalTime.of(18, 0))) {
                        ChoicePill(stringResource(R.string.qn_today_at, "18:00"), date == today && hour == 18 && minute == 0) { set(today, 18, 0) }
                    }
                    val tomorrow = today.plusDays(1)
                    ChoicePill(stringResource(R.string.qn_tomorrow_at, "08:00"), date == tomorrow && hour == 8 && minute == 0) { set(tomorrow, 8, 0) }
                    val monday = today.with(TemporalAdjusters.next(DayOfWeek.MONDAY))
                    val mondayLabel = monday.format(DateTimeFormatter.ofPattern("EEE, d MMM", Locale("pt", "BR"))) + ", 08:00"
                    ChoicePill(mondayLabel, date == monday && hour == 8 && minute == 0) { set(monday, 8, 0) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChoicePill(date.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale("pt", "BR"))), false, Icons.Rounded.CalendarMonth) { pickDate = true }
                    ChoicePill(String.format(Locale.ROOT, "%02d:%02d", hour, minute), false, Icons.Rounded.Schedule) { pickTime = true }
                }
                Text(stringResource(R.string.qn_reminder), color = palette.textDim.toComposeColor(), fontSize = 12.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChoicePill(stringResource(R.string.qn_repeat_none), repeat == Repeat.NONE) { repeat = Repeat.NONE }
                    ChoicePill(stringResource(R.string.qn_repeat_daily), repeat == Repeat.DAILY) { repeat = Repeat.DAILY }
                    ChoicePill(stringResource(R.string.qn_repeat_weekly), repeat == Repeat.WEEKLY) { repeat = Repeat.WEEKLY }
                }
                if (current != null) {
                    TextButton(onClick = onRemove) { Text(stringResource(R.string.qn_reminder_remove), color = palette.danger.toComposeColor()) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(date.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli(), repeat) }) { Text(stringResource(R.string.qn_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )

    if (pickDate) {
        // O DatePicker trabalha com meia-noite em UTC.
        val state = rememberDatePickerState(initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                    pickDate = false
                }) { Text(stringResource(R.string.qn_ok)) }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text(stringResource(R.string.cancel)) } },
        ) { DatePicker(state) }
    }
    if (pickTime) {
        val state = rememberTimePickerState(hour, minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { pickTime = false },
            title = { Text(stringResource(R.string.qn_reminder_time)) },
            text = { TimePicker(state) },
            confirmButton = { TextButton(onClick = { hour = state.hour; minute = state.minute; pickTime = false }) { Text(stringResource(R.string.qn_ok)) } },
            dismissButton = { TextButton(onClick = { pickTime = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/** Escolher as etiquetas da nota e criar novas. */
@Composable
fun LabelsDialog(chosen: Set<String>, labels: List<QuickLabel>, onDismiss: () -> Unit, onToggle: (String) -> Unit, onCreate: (String) -> Unit) {
    val palette = LocalPalette.current
    val ink = palette.text.toComposeColor()
    var name by remember { mutableStateOf("") }
    val add = { if (name.isNotBlank()) { onCreate(name); name = "" } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.qn_labels)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (labels.isEmpty()) Text(stringResource(R.string.qn_no_labels), color = palette.textDim.toComposeColor(), fontSize = 13.sp)
                Column(Modifier.heightIn(max = 280.dp).verticalScroll(rememberScrollState())) {
                    labels.sortedBy { it.name.lowercase() }.forEach { l ->
                        val on = l.uuid in chosen
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onToggle(l.uuid) }.padding(vertical = 10.dp, horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier.size(20.dp).clip(RoundedCornerShape(6.dp)).background(if (on) ink else palette.surface.toComposeColor())
                                    .border(1.5.dp, ink.copy(alpha = 0.6f), RoundedCornerShape(6.dp)),
                                contentAlignment = Alignment.Center,
                            ) { if (on) Icon(Icons.Rounded.Check, null, tint = palette.bg.toComposeColor(), modifier = Modifier.size(14.dp)) }
                            Spacer(Modifier.width(12.dp))
                            Text(l.name, color = ink, fontSize = 15.sp)
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BasicTextField(
                        name, { name = it.take(40) },
                        Modifier.weight(1f).clip(CircleShape).background(palette.surface.toComposeColor())
                            .border(1.dp, palette.border.toComposeColor(), CircleShape).padding(horizontal = 14.dp, vertical = 10.dp),
                        textStyle = TextStyle(color = ink, fontSize = 14.sp),
                        singleLine = true,
                        cursorBrush = SolidColor(ink),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { add() }),
                        decorationBox = { inner ->
                            Box {
                                if (name.isEmpty()) Text(stringResource(R.string.qn_new_label), color = palette.textDim.toComposeColor(), fontSize = 14.sp)
                                inner()
                            }
                        },
                    )
                    Spacer(Modifier.width(8.dp))
                    TextButton(onClick = add, enabled = name.isNotBlank()) { Text(stringResource(R.string.qn_add)) }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.qn_done)) } },
    )
}
