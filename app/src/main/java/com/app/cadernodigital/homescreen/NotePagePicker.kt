package com.app.cadernodigital.homescreen

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.cadernodigital.R
import com.app.cadernodigital.security.PillButton
import com.app.cadernodigital.ui.theme.LocalPalette
import com.app.cadernodigital.ui.theme.toComposeColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Escolher uma nota e uma página dela: primeiro a lista das notas (as bloqueadas aparecem com o
 * cadeado e não podem ser escolhidas), depois a página, com a prévia e setas. [onPicked] recebe a escolha.
 */
@Composable
fun NotePagePicker(confirmLabel: String, modifier: Modifier = Modifier, extra: @Composable () -> Unit = {}, onPicked: (NoteChoice, Int) -> Unit) {
    val palette = LocalPalette.current
    val ctx = LocalContext.current
    var chosen by remember { mutableStateOf<NoteChoice?>(null) }
    val notes by produceState<List<NoteChoice>?>(null) { value = withContext(Dispatchers.IO) { runCatching { PageImages.allNotes(ctx) }.getOrDefault(emptyList()) } }
    AnimatedContent(chosen, transitionSpec = { fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) togetherWith fadeOut() }, label = "escolha", modifier = modifier) { note ->
        if (note == null) {
            val list = notes
            when {
                list == null -> Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = palette.text.toComposeColor())
                }
                list.isEmpty() -> Text(stringResource(R.string.picker_no_notes), color = palette.textDim.toComposeColor(), fontSize = 14.sp, modifier = Modifier.padding(16.dp))
                else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
                    item { Text(stringResource(R.string.picker_choose_note), color = palette.textDim.toComposeColor(), fontSize = 13.sp, modifier = Modifier.padding(bottom = 4.dp)) }
                    items(list, key = { it.uri }) { n -> NoteRow(n) { if (!n.locked) chosen = n } }
                }
            }
        } else {
            PagePick(note, confirmLabel, extra, onBack = { chosen = null }) { page -> onPicked(note, page) }
        }
    }
}

@Composable
private fun NoteRow(n: NoteChoice, onClick: () -> Unit) {
    val palette = LocalPalette.current
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(palette.surface.toComposeColor()).border(1.dp, palette.border.toComposeColor(), shape)
            .clickable(enabled = !n.locked, onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp).alpha(if (n.locked) 0.55f else 1f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(if (n.locked) Icons.Rounded.Lock else Icons.Rounded.Description, null, tint = palette.text.toComposeColor(), modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(n.name, color = palette.text.toComposeColor(), fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        if (n.locked) Text(stringResource(R.string.picker_locked), color = palette.textDim.toComposeColor(), fontSize = 12.sp)
    }
}

@Composable
private fun PagePick(note: NoteChoice, confirmLabel: String, extra: @Composable () -> Unit, onBack: () -> Unit, onConfirm: (Int) -> Unit) {
    val palette = LocalPalette.current
    val ctx = LocalContext.current
    var page by remember { mutableIntStateOf(0) }
    val count by produceState(0, note.uri) { value = withContext(Dispatchers.IO) { PageImages.pageCount(ctx, note.uri) } }
    val preview by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, note.uri, page) {
        value = null
        value = withContext(Dispatchers.IO) { PageImages.page(ctx, note.uri, page, 900)?.asImageBitmap() }
    }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(note.name, color = palette.text.toComposeColor(), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Text(stringResource(R.string.picker_other_note), color = palette.textDim.toComposeColor(), fontSize = 13.sp,
                modifier = Modifier.clip(CircleShape).clickable(onClick = onBack).padding(horizontal = 12.dp, vertical = 8.dp))
        }
        Spacer(Modifier.height(10.dp))
        val shape = RoundedCornerShape(20.dp)
        Box(
            Modifier.fillMaxWidth().height(320.dp).clip(shape).background(palette.surface.toComposeColor()).border(1.dp, palette.border.toComposeColor(), shape),
            contentAlignment = Alignment.Center,
        ) {
            val img = preview
            if (img == null) CircularProgressIndicator(color = palette.text.toComposeColor(), modifier = Modifier.size(28.dp))
            else Image(img, null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(10.dp))
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundIcon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, stringResource(R.string.widget_prev), page > 0) { page-- }
            Text(if (count > 0) stringResource(R.string.widget_page_of, page + 1, count) else "", color = palette.text.toComposeColor(), fontSize = 14.sp,
                modifier = Modifier.padding(horizontal = 16.dp))
            RoundIcon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, stringResource(R.string.widget_next), page < count - 1) { page++ }
        }
        Spacer(Modifier.height(12.dp))
        extra()
        PillButton(confirmLabel, enabled = count > 0) { onConfirm(page) }
    }
}

@Composable
private fun RoundIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, enabled: Boolean, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Box(
        Modifier.size(44.dp).clip(CircleShape).background(palette.surface.toComposeColor()).clickable(enabled = enabled, onClick = onClick).alpha(if (enabled) 1f else 0.35f),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, desc, tint = palette.text.toComposeColor()) }
}
