package com.app.cadernodigital.ui.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.cadernodigital.R
import com.app.cadernodigital.core.util.DocumentKind
import com.app.cadernodigital.ui.Editor
import com.app.cadernodigital.ui.rememberThumb
import com.app.cadernodigital.ui.theme.LocalPalette
import com.app.cadernodigital.ui.theme.toComposeColor

/** "Continuar lendo": as notas lidas por último, com a página onde parou e a barra de progresso. */
@Composable
fun ContinueReadingRow(editor: Editor, docs: List<HomeDoc>, onOpen: (HomeDoc) -> Unit) {
    if (docs.isEmpty()) return
    val palette = LocalPalette.current
    Column(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        Text(stringResource(R.string.continue_reading), color = palette.text.toComposeColor(), fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(10.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(end = 8.dp)) {
            items(docs, key = { it.entry.documentUri }) { d -> ContinueCard(editor, d) { onOpen(d) } }
        }
    }
}

@Composable
private fun ContinueCard(editor: Editor, d: HomeDoc, onClick: () -> Unit) {
    val palette = LocalPalette.current
    val p = d.progress ?: return
    val thumb = rememberThumb(editor, d.entry, whole = false)
    var start by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { start = true }
    val fill by animateFloatAsState(if (start) p.fraction else 0f, tween(900), label = "progresso")
    val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier.width(168.dp)
            .shadow(if (palette.isDark) 0.dp else 8.dp, shape, ambientColor = Color(0x1A000000), spotColor = Color(0x1A000000))
            .clip(shape).background(if (palette.isDark) Color(0xFF141416) else Color.White)
            .border(1.dp, palette.border.toComposeColor(), shape).clickable(onClick = onClick),
    ) {
        Box(Modifier.fillMaxWidth().height(104.dp).background(palette.paper.toComposeColor())) {
            if (thumb != null) Image(thumb, null, contentScale = ContentScale.Crop, alignment = Alignment.TopCenter, modifier = Modifier.fillMaxSize())
        }
        Column(Modifier.padding(12.dp)) {
            Text(DocumentKind.stripSuffix(d.entry.name), color = palette.text.toComposeColor(), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(stringResource(R.string.continue_page_of, p.page + 1, p.pages.coerceAtLeast(1)), color = palette.textDim.toComposeColor(), fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(palette.surface.toComposeColor())) {
                Box(Modifier.fillMaxWidth(fill).fillMaxHeight().clip(CircleShape).background(palette.text.toComposeColor()))
            }
        }
    }
}

/** "Páginas favoritas": os favoritos de todas as notas; um toque abre a nota direto na página. */
@Composable
fun FavoritePagesRow(favs: List<com.app.cadernodigital.platform.FavoritePages.Fav>, onOpen: (com.app.cadernodigital.platform.FavoritePages.Fav) -> Unit) {
    val palette = LocalPalette.current
    Column(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        Text(stringResource(R.string.favorite_pages), color = palette.text.toComposeColor(), fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(10.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(end = 8.dp)) {
            items(favs, key = { it.uri + "#" + it.page + it.label }) { f ->
                val shape = RoundedCornerShape(18.dp)
                androidx.compose.foundation.layout.Row(
                    Modifier.clip(shape).background(if (palette.isDark) Color(0xFF141416) else Color.White)
                        .border(1.dp, palette.border.toComposeColor(), shape).clickable { onOpen(f) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Uma fita de marcador na cor do favorito.
                    Box(Modifier.width(6.dp).height(28.dp).clip(RoundedCornerShape(3.dp)).background(f.color?.toComposeColor() ?: palette.textDim.toComposeColor()))
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(f.label.ifBlank { stringResource(R.string.favorite_page_n, f.page + 1) },
                            color = palette.text.toComposeColor(), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(stringResource(R.string.favorite_in_note, DocumentKind.stripSuffix(f.noteName), f.page + 1), color = palette.textDim.toComposeColor(), fontSize = 12.sp, maxLines = 1)
                    }
                }
            }
        }
    }
}
