package com.app.cadernodigital.ui.organizacao

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items as rowItems
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.cadernodigital.R
import com.app.cadernodigital.core.gallery.GalleryItem
import com.app.cadernodigital.core.gallery.GalleryKind
import com.app.cadernodigital.core.gallery.GalleryModel
import com.app.cadernodigital.platform.ContentGallery
import com.app.cadernodigital.ui.theme.LocalPalette
import com.app.cadernodigital.ui.theme.toComposeColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Galeria de conteúdo: as imagens, os áudios, os PDFs e os links de todas as notas, com filtros por
 * tipo e busca. Tocar num item abre a nota na página dele. A leitura das notas roda fora da thread
 * principal e fica em cache ([ContentGallery]); o que já estava em cache aparece logo.
 */
@Composable
fun ContentGalleryScreen(sources: List<ContentGallery.Source>, onOpenPage: (String, Int) -> Unit, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val palette = LocalPalette.current
        val ctx = LocalContext.current
        val text = palette.text.toComposeColor()
        val dim = palette.textDim.toComposeColor()
        var items by remember { mutableStateOf<List<GalleryItem>>(emptyList()) }
        var progress by remember { mutableStateOf<Pair<Int, Int>?>(0 to 0) }
        var kind by remember { mutableStateOf<GalleryKind?>(null) }
        var query by remember { mutableStateOf("") }
        BackHandler(onBack = onClose)
        LaunchedEffect(sources) {
            items = withContext(Dispatchers.IO) { runCatching { ContentGallery.cached(ctx, sources) }.getOrDefault(emptyList()) }
            items = withContext(Dispatchers.IO) {
                runCatching { ContentGallery.scan(ctx, sources) { d, t -> progress = d to t } }.getOrDefault(items)
            }
            progress = null
        }
        val shown = remember(items, kind, query) { GalleryModel.filter(items, setOfNotNull(kind), query) }

        Column(Modifier.fillMaxSize().background(palette.bg.toComposeColor())) {
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onClose), contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.org_back), tint = text)
                }
                Spacer(Modifier.width(6.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.org_gallery_title), color = text, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    Text(pluralStringResource(R.plurals.org_gallery_count, shown.size, shown.size), color = dim, fontSize = 12.sp)
                }
            }
            // Progresso da leitura (só enquanto há notas novas ou mudadas para ler).
            val p = progress
            val frac by animateFloatAsState(if (p == null) 1f else if (p.second == 0) 0.05f else p.first.toFloat() / p.second, label = "galeria")
            if (p != null) {
                Box(Modifier.padding(horizontal = 20.dp).fillMaxWidth().height(4.dp).clip(CircleShape).background(palette.surface.toComposeColor())) {
                    Box(Modifier.fillMaxWidth(frac).fillMaxHeight().clip(CircleShape).background(text))
                }
                Spacer(Modifier.height(8.dp))
            }
            // Busca.
            Row(
                Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(CircleShape).background(palette.surface.toComposeColor())
                    .border(1.dp, palette.border.toComposeColor(), CircleShape).padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Search, null, tint = dim, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) Text(stringResource(R.string.org_gallery_search), color = dim, fontSize = 14.sp)
                    BasicTextField(query, { query = it }, singleLine = true, textStyle = TextStyle(color = text, fontSize = 14.sp), cursorBrush = SolidColor(text), modifier = Modifier.fillMaxWidth())
                }
            }
            Spacer(Modifier.height(10.dp))
            // Filtros por tipo.
            val kinds = listOf<Pair<GalleryKind?, Int>>(
                null to R.string.org_gallery_all, GalleryKind.IMAGE to R.string.org_gallery_images, GalleryKind.AUDIO to R.string.org_gallery_audios,
                GalleryKind.PDF to R.string.org_gallery_pdfs, GalleryKind.LINK to R.string.org_gallery_links,
            )
            LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowItems(kinds) { (k, res) ->
                    val on = kind == k
                    Box(
                        Modifier.clip(CircleShape).background(if (on) text else palette.surface.toComposeColor())
                            .border(1.dp, if (on) text else palette.border.toComposeColor(), CircleShape)
                            .clickable { kind = k }.padding(horizontal = 16.dp, vertical = 8.dp),
                    ) { Text(stringResource(res), color = if (on) palette.bg.toComposeColor() else text, fontSize = 14.sp) }
                }
            }
            Spacer(Modifier.height(12.dp))
            if (shown.isEmpty() && progress == null) {
                Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.org_gallery_empty), color = dim, fontSize = 14.sp)
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(150.dp),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(shown, key = { "${it.uri}|${it.kind}|${it.page}|${it.label}|${it.thumb}" }) { item ->
                        GalleryTile(item) { onOpenPage(item.uri, item.page); onClose() }
                    }
                }
            }
        }
    }
}

@Composable
private fun GalleryTile(item: GalleryItem, onClick: () -> Unit) {
    val palette = LocalPalette.current
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(palette.surface.toComposeColor())
            .border(1.dp, palette.border.toComposeColor(), shape).clickable(onClick = onClick),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(1.25f).background(palette.bg.toComposeColor()), contentAlignment = Alignment.Center) {
            if (item.kind == GalleryKind.IMAGE && item.thumb != null) {
                val bmp by produceState<ImageBitmap?>(null, item.thumb) {
                    value = withContext(Dispatchers.IO) { runCatching { android.graphics.BitmapFactory.decodeFile(item.thumb)?.asImageBitmap() }.getOrNull() }
                }
                bmp?.let { Image(it, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
            } else {
                val icon: ImageVector = when (item.kind) {
                    GalleryKind.AUDIO -> Icons.Rounded.GraphicEq
                    GalleryKind.PDF -> Icons.Rounded.PictureAsPdf
                    GalleryKind.LINK -> Icons.Rounded.Link
                    GalleryKind.IMAGE -> Icons.Rounded.Image
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(10.dp)) {
                    Icon(icon, null, tint = palette.text.toComposeColor(), modifier = Modifier.size(30.dp))
                    if (item.label.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Text(item.label, color = palette.text.toComposeColor(), fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    if (item.kind == GalleryKind.AUDIO && item.durationMs > 0) {
                        val s = item.durationMs / 1000
                        Text("%d:%02d".format(s / 60, s % 60), color = palette.textDim.toComposeColor(), fontSize = 11.sp)
                    }
                }
            }
        }
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(item.note, color = palette.text.toComposeColor(), fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(stringResource(R.string.org_gallery_page, item.page + 1), color = palette.textDim.toComposeColor(), fontSize = 11.sp)
        }
    }
}

/** As notas da tela inicial que a galeria lê (cadernos e PDFs; telas infinitas ficam de fora). */
fun gallerySources(data: com.app.cadernodigital.ui.home.HomeData): List<ContentGallery.Source> =
    data.docs.filter { it.type != com.app.cadernodigital.ui.home.DocType.TELA }.map {
        ContentGallery.Source(it.entry.documentUri, com.app.cadernodigital.core.util.Paths.stem(it.entry.name), it.entry.modified)
    }
