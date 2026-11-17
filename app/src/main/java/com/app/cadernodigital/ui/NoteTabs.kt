package com.app.cadernodigital.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.cadernodigital.R
import com.app.cadernodigital.ui.theme.LocalPalette
import com.app.cadernodigital.ui.theme.toComposeColor

/**
 * As abas das notas abertas, em cima da barra da nota. Só aparece com duas ou mais notas abertas;
 * um toque troca de nota (a que sai é salva) e o × fecha a aba.
 */
@Composable
fun NoteTabs(editor: Editor) {
    val tabs = editor.openTabs
    if (tabs.size < 2 || !editor.preferences.noteTabs) return
    val palette = LocalPalette.current
    LazyRow(
        Modifier.fillMaxWidth().background(palette.bg.toComposeColor()).padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        itemsIndexed(tabs, key = { _, t -> t.uri }) { _, t ->
            val on = editor.activeTab?.let { editor.isSameDocument(it, t.uri) } == true
            val bg by animateColorAsState(if (on) palette.text.toComposeColor() else palette.surface.toComposeColor(), label = "aba")
            val fg = if (on) palette.bg.toComposeColor() else palette.text.toComposeColor()
            Row(
                Modifier.animateItem().clip(CircleShape).background(bg)
                    .border(1.dp, if (on) bg else palette.border.toComposeColor(), CircleShape)
                    .clickable(enabled = !on) { editor.onSwitchTab?.invoke(t.uri) }
                    .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(t.name, color = fg, fontSize = 13.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 160.dp))
                Spacer(Modifier.width(4.dp))
                Icon(Icons.Rounded.Close, stringResource(R.string.tab_close), tint = fg.copy(alpha = 0.7f),
                    modifier = Modifier.size(22.dp).clip(CircleShape).clickable { editor.closeTab(t.uri) }.padding(3.dp))
            }
        }
    }
}
