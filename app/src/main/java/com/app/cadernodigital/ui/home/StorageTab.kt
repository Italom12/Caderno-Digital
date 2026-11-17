package com.app.cadernodigital.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.Grid4x4
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.cadernodigital.R
import com.app.cadernodigital.ui.Editor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val COLS = 32
private const val ROWS = 6

/** Uma categoria de espaço: cor, ícone, nome e bytes. */
private class Cat(val id: String, val label: String, val icon: ImageVector, val color: Color, val bytes: Long)

/**
 * Armazenamento: blocos de partículas coloridos por categoria (proporcionais ao espaço) e o total.
 * Limpar o cache dissolve os blocos dele; a lixeira abre no explorador, que pede confirmação.
 */
@Composable
fun StorageTab(editor: Editor, data: HomeData?, onChanged: () -> Unit, onOpenTrash: () -> Unit, onOpenPage: (String, Int) -> Unit = { _, _ -> }) {
    val scope = rememberCoroutineScope()
    var galleryOpen by remember { mutableStateOf(false) }
    if (galleryOpen && data != null) {
        val sources = remember(data) { com.app.cadernodigital.ui.organizacao.gallerySources(data) }
        com.app.cadernodigital.ui.organizacao.ContentGalleryScreen(sources, onOpenPage) { galleryOpen = false }
    }
    var cacheGone by remember(data) { mutableStateOf(false) }
    val cats = listOf(
        Cat("cadernos", stringResource(R.string.home_storage_notebooks), Icons.Rounded.Gesture, Color(0xFF60A5FA), data?.bytesOf(DocType.CADERNO) ?: 0),
        Cat("pdfs", stringResource(R.string.home_storage_pdfs), Icons.Rounded.PictureAsPdf, Color(0xFFA78BFA), data?.bytesOf(DocType.PDF) ?: 0),
        Cat("telas", stringResource(R.string.home_storage_canvases), Icons.Rounded.Grid4x4, Color(0xFF34D399), data?.bytesOf(DocType.TELA) ?: 0),
        Cat("cache", stringResource(R.string.home_storage_cache), Icons.Rounded.Image, Color(0xFFFBBF24), if (cacheGone) 0 else data?.cacheBytes ?: 0),
        Cat("lixeira", stringResource(R.string.home_storage_trash), Icons.Rounded.Delete, Color(0xFFF87171), data?.trashBytes ?: 0),
    )
    val used = cats.sumOf { it.bytes }
    val shown by animateFloatAsState(used.toFloat(), tween(900), label = "total")
    // Cada categoria ganha células proporcionais ao que ocupa; sobra um respiro vazio no fim.
    val cells = remember(data, cacheGone) {
        val total = (used * 1.25).coerceAtLeast(1.0)
        val out = ArrayList<Cat?>()
        for (c in cats) repeat(((c.bytes / total) * COLS * ROWS).toInt().coerceAtLeast(if (c.bytes > 0) 1 else 0)) { out += c }
        while (out.size < COLS * ROWS) out += null
        out.take(COLS * ROWS)
    }
    // As células do cache continuam no lugar enquanto se dissolvem.
    val layout = remember(data) { cells }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = NAV_SPACE + 24.dp)) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(PANEL_DARK).border(1.dp, Color(0x1AFFFFFF), RoundedCornerShape(28.dp)).padding(20.dp)) {
            Text(stringResource(R.string.home_storage_used), color = Color(0x8CFFFFFF), fontSize = 13.sp)
            Text(formatBytes(shown.toLong()), color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(18.dp))
            for (r in 0 until ROWS) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    for (c in 0 until COLS) {
                        val cat = layout[r * COLS + c]
                        Box(Modifier.weight(1f).aspectRatio(1f).padding(vertical = 1.dp)) {
                            if (cat == null) {
                                Box(Modifier.fillMaxSize().clip(RoundedCornerShape(2.dp)).background(Color(0x0AFFFFFF)))
                            } else {
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = !(cat.id == "cache" && cacheGone),
                                    enter = fadeIn() + scaleIn(),
                                    exit = fadeOut(tween(350, delayMillis = c * 14)) + scaleOut(tween(350, delayMillis = c * 14), targetScale = 0.2f) +
                                        slideOutVertically(tween(350, delayMillis = c * 14)) { -it },
                                ) { DotCell(cat.color) }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            cats.forEach { c ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(16.dp)).background(Color(0x0AFFFFFF)).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(c.color.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
                        Icon(c.icon, null, tint = c.color, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(c.label, color = Color.White, fontSize = 14.sp)
                        Text(formatBytes(c.bytes), color = Color(0x73FFFFFF), fontSize = 12.sp)
                    }
                    when (c.id) {
                        "cache" -> if (c.bytes > 0) PillButton(stringResource(R.string.home_storage_clear_cache), Icons.Rounded.Image, primary = true, onDark = true) {
                            cacheGone = true
                            scope.launch {
                                withContext(Dispatchers.IO) { runCatching { editor.clearThumbnailCache() } }
                                editor.refreshThumbnails()
                                kotlinx.coroutines.delay(900)
                                onChanged()
                            }
                        }
                        "lixeira" -> PillButton(stringResource(R.string.home_storage_open_trash), Icons.Rounded.Delete, primary = false, onDark = true, onClick = onOpenTrash)
                    }
                }
            }
            // Galeria de conteúdo: imagens, áudios, PDFs e links de todas as notas.
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(16.dp)).background(Color(0x0AFFFFFF)).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(Color(0x26F472B6)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Image, null, tint = Color(0xFFF472B6), modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.org_gallery_title), color = Color.White, fontSize = 14.sp)
                    Text(stringResource(R.string.org_gallery_sub), color = Color(0x73FFFFFF), fontSize = 12.sp)
                }
                PillButton(stringResource(R.string.org_gallery_open), Icons.Rounded.Image, primary = true, onDark = true) { galleryOpen = true }
            }
            Spacer(Modifier.height(10.dp))
            Text(stringResource(R.string.home_storage_note), color = Color(0x66FFFFFF), fontSize = 12.sp)
        }
    }
}

/** Uma célula com textura de pontinhos na cor da categoria. */
@Composable
private fun DotCell(color: Color) {
    Canvas(Modifier.fillMaxSize().clip(RoundedCornerShape(2.dp)).background(color.copy(alpha = 0.2f))) {
        val step = size.width / 3f
        for (i in 0..2) for (j in 0..2) drawCircle(color, radius = size.width * 0.09f, center = Offset(step * (i + 0.5f), step * (j + 0.5f)))
    }
}
