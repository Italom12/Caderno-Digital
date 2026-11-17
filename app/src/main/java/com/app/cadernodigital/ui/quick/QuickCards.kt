package com.app.cadernodigital.ui.quick

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Repeat as RepeatIcon
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.cadernodigital.R
import com.app.cadernodigital.core.quick.QuickLogic
import com.app.cadernodigital.core.quick.QuickNote
import com.app.cadernodigital.core.quick.Reminder
import com.app.cadernodigital.core.quick.Repeat
import com.app.cadernodigital.ui.theme.LocalPalette
import com.app.cadernodigital.ui.theme.toComposeColor
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Uma cor de cartão: tom suave no claro, tom fundo e apagado no escuro, para não brigar com o tema neutro. */
class QuickSwatch(val key: String, val light: Color, val dark: Color, @StringRes val name: Int)

object QuickColors {
    val all = listOf(
        QuickSwatch("", Color.White, Color(0xFF141416), R.string.qn_color_none),
        QuickSwatch("areia", Color(0xFFF4ECDF), Color(0xFF2A2620), R.string.qn_color_areia),
        QuickSwatch("pessego", Color(0xFFF8E1D5), Color(0xFF32241E), R.string.qn_color_pessego),
        QuickSwatch("rosa", Color(0xFFF6DFE8), Color(0xFF31222A), R.string.qn_color_rosa),
        QuickSwatch("lilas", Color(0xFFE8E1F7), Color(0xFF262236), R.string.qn_color_lilas),
        QuickSwatch("ceu", Color(0xFFDDE8F7), Color(0xFF1C2532), R.string.qn_color_ceu),
        QuickSwatch("menta", Color(0xFFDAF0E7), Color(0xFF1A2B26), R.string.qn_color_menta),
        QuickSwatch("salvia", Color(0xFFE4EBD8), Color(0xFF23291E), R.string.qn_color_salvia),
        QuickSwatch("grafite", Color(0xFFE7E7EA), Color(0xFF242428), R.string.qn_color_grafite),
    )

    fun of(key: String): QuickSwatch = all.firstOrNull { it.key == key } ?: all[0]

    @Composable
    fun card(key: String): Color = of(key).let { if (LocalPalette.current.isDark) it.dark else it.light }
}

/** "Hoje, 18:00", "Amanhã, 08:00" ou "20 nov., 09:30". */
fun whenText(ctx: Context, at: Long): String {
    val zone = ZoneId.systemDefault()
    val t = Instant.ofEpochMilli(at).atZone(zone)
    val hm = t.format(DateTimeFormatter.ofPattern("HH:mm"))
    val today = LocalDate.now(zone)
    return when (t.toLocalDate()) {
        today -> ctx.getString(R.string.qn_today_at, hm)
        today.plusDays(1) -> ctx.getString(R.string.qn_tomorrow_at, hm)
        else -> t.format(DateTimeFormatter.ofPattern(if (t.year == today.year) "d MMM, HH:mm" else "d MMM yyyy, HH:mm", Locale("pt", "BR")))
    }
}

/** Pílula pequena dentro do cartão (lembrete, etiqueta). */
@Composable
fun QuickChip(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector? = null, onClick: (() -> Unit)? = null) {
    val palette = LocalPalette.current
    val ink = palette.text.toComposeColor()
    Row(
        Modifier.clip(CircleShape).background(ink.copy(alpha = 0.07f)).border(1.dp, ink.copy(alpha = 0.10f), CircleShape)
            .let { if (onClick != null) it.combinedClickableCompat(onClick) else it }
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (icon != null) Icon(icon, null, tint = ink.copy(alpha = 0.75f), modifier = Modifier.size(13.dp))
        Text(text, color = ink.copy(alpha = 0.8f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@OptIn(ExperimentalFoundationApi::class)
private fun Modifier.combinedClickableCompat(onClick: () -> Unit) = this.combinedClickable(onClick = onClick)

/**
 * O cartão de uma nota rápida na grade: cor suave, título, começo do texto ou da lista (com a
 * barra de progresso), lembrete e etiquetas. Encolhe de leve com mola ao ser tocado.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun QuickNoteCard(
    note: QuickNote,
    labelNames: Map<String, String>,
    reminder: Reminder?,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    selected: Boolean = false,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    val palette = LocalPalette.current
    val ctx = LocalContext.current
    val ink = palette.text.toComposeColor()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium), label = "aperto")
    val bg by animateColorAsState(QuickColors.card(note.color), label = "cor")
    val shape = RoundedCornerShape(22.dp)
    val borderColor = if (selected) ink else palette.border.toComposeColor()
    Column(
        modifier.graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape).background(bg).border(if (selected) 2.dp else 1.dp, borderColor, shape)
            .combinedClickable(interaction, indication = null, onClick = onClick, onLongClick = onLongClick)
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            if (note.title.isNotBlank()) {
                Text(note.title, color = ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            } else Spacer(Modifier.weight(1f))
            if (note.pinned) Icon(Icons.Rounded.PushPin, stringResource(R.string.qn_pinned), tint = ink.copy(alpha = 0.55f), modifier = Modifier.padding(start = 6.dp).size(15.dp))
        }
        if (note.title.isNotBlank() && (note.text.isNotBlank() || note.items.isNotEmpty())) Spacer(Modifier.height(6.dp))
        if (note.isList) {
            val (open, done) = QuickLogic.splitItems(note.items.filter { it.text.isNotBlank() })
            val shown = open.take(if (compact) 3 else 7)
            shown.forEach { item ->
                Row(Modifier.padding(start = if (item.indent > 0) 14.dp else 0.dp, top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CheckBoxOutlineBlank, null, tint = ink.copy(alpha = 0.5f), modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(item.text, color = ink.copy(alpha = 0.85f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (open.size > shown.size) Text(stringResource(R.string.qn_items_more, open.size - shown.size), color = ink.copy(alpha = 0.55f), fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
            if (done.isNotEmpty()) {
                if (!compact && shown.isEmpty()) done.take(3).forEach { item ->
                    Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.CheckBox, null, tint = ink.copy(alpha = 0.4f), modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(item.text, color = ink.copy(alpha = 0.45f), fontSize = 13.sp, maxLines = 1, textDecoration = TextDecoration.LineThrough, overflow = TextOverflow.Ellipsis)
                    }
                }
                Text(stringResource(R.string.qn_checked_count, done.size), color = ink.copy(alpha = 0.55f), fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
            }
            val progress = QuickLogic.progress(note.items)
            if (open.isNotEmpty() || done.isNotEmpty()) {
                val fill by animateFloatAsState(progress, spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessLow), label = "progresso")
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(ink.copy(alpha = 0.08f))) {
                    Box(Modifier.fillMaxWidth(fill).fillMaxHeight().clip(CircleShape).background(ink.copy(alpha = 0.7f)))
                }
            }
        } else if (note.text.isNotBlank()) {
            Text(note.text.trim(), color = ink.copy(alpha = 0.8f), fontSize = 13.sp, lineHeight = 18.sp, maxLines = if (compact) 4 else 12, overflow = TextOverflow.Ellipsis)
        } else if (note.title.isBlank()) {
            Text(stringResource(R.string.qn_untitled), color = ink.copy(alpha = 0.45f), fontSize = 13.sp)
        }
        val labels = note.labels.mapNotNull { labelNames[it] }
        if (reminder != null || labels.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (reminder != null) QuickChip(whenText(ctx, reminder.at), if (reminder.repeat == Repeat.NONE) Icons.Rounded.Notifications else Icons.Rounded.RepeatIcon)
                labels.take(if (compact) 1 else 4).forEach { QuickChip(it) }
            }
        }
    }
}
