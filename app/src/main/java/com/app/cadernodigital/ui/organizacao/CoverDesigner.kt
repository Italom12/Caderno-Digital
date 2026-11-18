package com.app.cadernodigital.ui.organizacao

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.cadernodigital.R
import com.app.cadernodigital.core.capas.FiltroImagem
import com.app.cadernodigital.core.pal.FontFace
import com.app.cadernodigital.platform.CoverMaker
import com.app.cadernodigital.platform.FontCatalog
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.ui.input.pointer.pointerInput
import com.app.cadernodigital.ui.Editor
import com.app.cadernodigital.ui.theme.LocalPalette
import com.app.cadernodigital.ui.theme.toComposeColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Cores prontas para o fundo da capa (próprias do projeto). */
private val SWATCHES = listOf(
    0xFF2F4858, 0xFF86BBD8, 0xFF1B4332, 0xFF95D5B2, 0xFF7F1D1D, 0xFFF4A261, 0xFF3D348B, 0xFFE9C46A,
    0xFF111827, 0xFFF5F0E6, 0xFF9D4EDD, 0xFFFFC8DD,
).map { it.toInt() }

/**
 * Criar uma capa: fundo (cor, degradê ou imagem com recorte), escurecer/clarear, desfoque, lombada
 * ou plano, título e subtítulo. A capa pronta entra na biblioteca de capas e fica escolhida no
 * seletor que abriu esta tela. [pageMm] é o tamanho da página (largura, altura) em mm.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CoverDesigner(editor: Editor, pageMm: Pair<Double, Double>, onDismiss: () -> Unit) {
    val palette = LocalPalette.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val text = palette.text.toComposeColor()
    val dim = palette.textDim.toComposeColor()
    var spec by remember { mutableStateOf(CoverMaker.Spec()) }
    var image by remember { mutableStateOf<Bitmap?>(null) }
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    var busy by remember { mutableStateOf(false) }
    val ratio = (pageMm.first / pageMm.second).toFloat().coerceIn(0.3f, 3f)
    val defaultName = stringResource(R.string.org_cover_default_name)
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            val bmp = withContext(Dispatchers.IO) {
                runCatching {
                    val tmp = java.io.File.createTempFile("capa-img", null, ctx.cacheDir)
                    try {
                        ctx.contentResolver.openInputStream(uri)?.use { s -> java.io.FileOutputStream(tmp).use { s.copyTo(it) } }
                        CoverMaker.loadImage(tmp)
                    } finally { tmp.delete() }
                }.getOrNull()
            }
            if (bmp != null) { image = bmp; spec = spec.copy(fill = CoverMaker.Fill.IMAGE) } else editor.message = ctx.getString(R.string.org_cover_err_image)
        }
    }
    // A prévia é redesenhada fora da thread principal, um instante depois da última mudança.
    LaunchedEffect(spec, image) {
        delay(60)
        val w = 420
        val h = (w / ratio).toInt().coerceAtLeast(1)
        val s = spec
        val img = image
        preview = withContext(Dispatchers.Default) { runCatching { CoverMaker.render(s, w, h, img) }.getOrNull() }
    }

    Dialog(onDismissRequest = { if (!busy) onDismiss() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.widthIn(max = 860.dp).fillMaxWidth(0.96f).heightIn(max = 760.dp).clip(RoundedCornerShape(28.dp))
                .background(palette.bg.toComposeColor()).border(1.dp, palette.border.toComposeColor(), RoundedCornerShape(28.dp)).padding(20.dp),
        ) {
            Text(stringResource(R.string.org_cover_create), color = text, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(12.dp))
            Row(Modifier.weight(1f, fill = false), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                // Prévia.
                Box(Modifier.width(220.dp).aspectRatio(ratio).clip(RoundedCornerShape(topEnd = 14.dp, bottomEnd = 14.dp, topStart = 4.dp, bottomStart = 4.dp))
                    .background(palette.surface.toComposeColor()).border(1.dp, palette.border.toComposeColor(), RoundedCornerShape(topEnd = 14.dp, bottomEnd = 14.dp, topStart = 4.dp, bottomStart = 4.dp))) {
                    preview?.let { Image(it.asImageBitmap(), null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize()) }
                    // Arrastar o dedo na prévia leva o título para onde ele estiver (posição livre).
                    Box(Modifier.fillMaxSize().pointerInput(Unit) {
                        fun mover(o: androidx.compose.ui.geometry.Offset) {
                            val x = (o.x / size.width).coerceIn(0f, 1f)
                            val y = (o.y / size.height).coerceIn(0f, 1f)
                            spec = spec.copy(titleAt = CoverMaker.TitleAt.FREE, titleX = x, titleY = y)
                        }
                        detectDragGestures(onDragStart = { mover(it) }) { change, _ -> change.consume(); mover(change.position) }
                    })
                }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Caption(stringResource(R.string.org_cover_background))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Chip(stringResource(R.string.org_cover_solid), spec.fill == CoverMaker.Fill.SOLID) { spec = spec.copy(fill = CoverMaker.Fill.SOLID) }
                        Chip(stringResource(R.string.org_cover_gradient), spec.fill == CoverMaker.Fill.GRADIENT) { spec = spec.copy(fill = CoverMaker.Fill.GRADIENT) }
                        Chip(stringResource(R.string.org_cover_image), spec.fill == CoverMaker.Fill.IMAGE) {
                            if (image == null) pick.launch("image/*") else spec = spec.copy(fill = CoverMaker.Fill.IMAGE)
                        }
                    }
                    if (spec.fill != CoverMaker.Fill.IMAGE) {
                        Swatches(spec.color1, livre = true) { spec = spec.copy(color1 = it) }
                        if (spec.fill == CoverMaker.Fill.GRADIENT) Swatches(spec.color2, livre = true) { spec = spec.copy(color2 = it) }
                    } else {
                        Chip(stringResource(R.string.org_cover_pick_image), false) { pick.launch("image/*") }
                        Caption(stringResource(R.string.org_cover_crop))
                        SliderLine(stringResource(R.string.org_cover_zoom), spec.zoom, 1f..3f) { spec = spec.copy(zoom = it) }
                        SliderLine(stringResource(R.string.org_cover_pos_x), spec.focusX, 0f..1f) { spec = spec.copy(focusX = it) }
                        SliderLine(stringResource(R.string.org_cover_pos_y), spec.focusY, 0f..1f) { spec = spec.copy(focusY = it) }
                        Chip(stringResource(R.string.org_cover_blur), spec.blur) { spec = spec.copy(blur = !spec.blur) }
                        Caption(stringResource(R.string.loja_capa_filtro))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Chip(stringResource(R.string.loja_capa_filtro_nenhum), spec.filter == FiltroImagem.Tipo.NENHUM) { spec = spec.copy(filter = FiltroImagem.Tipo.NENHUM) }
                            Chip(stringResource(R.string.loja_capa_filtro_pb), spec.filter == FiltroImagem.Tipo.PRETO_E_BRANCO) { spec = spec.copy(filter = FiltroImagem.Tipo.PRETO_E_BRANCO) }
                            Chip(stringResource(R.string.loja_capa_filtro_sepia), spec.filter == FiltroImagem.Tipo.SEPIA) { spec = spec.copy(filter = FiltroImagem.Tipo.SEPIA) }
                        }
                        SliderLine(stringResource(R.string.loja_capa_contraste), spec.contrast, -1f..1f) { spec = spec.copy(contrast = it) }
                    }
                    SliderLine(stringResource(R.string.org_cover_brightness), spec.brightness, -1f..1f) { spec = spec.copy(brightness = it) }
                    Caption(stringResource(R.string.org_cover_format))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Chip(stringResource(R.string.org_cover_notebook), spec.spine) { spec = spec.copy(spine = true) }
                        Chip(stringResource(R.string.org_cover_flat), !spec.spine) { spec = spec.copy(spine = false) }
                    }
                    Caption(stringResource(R.string.org_cover_text))
                    OutlinedTextField(spec.title, { spec = spec.copy(title = it) }, label = { Text(stringResource(R.string.org_cover_title)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(spec.subtitle, { spec = spec.copy(subtitle = it) }, label = { Text(stringResource(R.string.org_cover_subtitle)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Chip(stringResource(R.string.org_cover_top), spec.titleAt == CoverMaker.TitleAt.TOP) { spec = spec.copy(titleAt = CoverMaker.TitleAt.TOP) }
                        Chip(stringResource(R.string.org_cover_middle), spec.titleAt == CoverMaker.TitleAt.MIDDLE) { spec = spec.copy(titleAt = CoverMaker.TitleAt.MIDDLE) }
                        Chip(stringResource(R.string.org_cover_bottom), spec.titleAt == CoverMaker.TitleAt.BOTTOM) { spec = spec.copy(titleAt = CoverMaker.TitleAt.BOTTOM) }
                        Chip(stringResource(R.string.loja_capa_pos_livre), spec.titleAt == CoverMaker.TitleAt.FREE) { spec = spec.copy(titleAt = CoverMaker.TitleAt.FREE) }
                    }
                    if (spec.titleAt == CoverMaker.TitleAt.FREE) {
                        Text(stringResource(R.string.loja_capa_pos_livre_dica), color = dim, fontSize = 12.sp)
                        SliderLine(stringResource(R.string.org_cover_pos_x), spec.titleX, 0f..1f) { spec = spec.copy(titleX = it) }
                        SliderLine(stringResource(R.string.org_cover_pos_y), spec.titleY, 0f..1f) { spec = spec.copy(titleY = it) }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Chip(stringResource(R.string.org_cover_light_text), spec.titleColor == null && spec.lightText) { spec = spec.copy(lightText = true, titleColor = null) }
                        Chip(stringResource(R.string.org_cover_dark_text), spec.titleColor == null && !spec.lightText) { spec = spec.copy(lightText = false, titleColor = null) }
                        if (spec.font == null) Chip(stringResource(R.string.org_cover_serif), spec.serif) { spec = spec.copy(serif = !spec.serif) }
                    }
                    Caption(stringResource(R.string.loja_capa_cor_titulo))
                    Swatches(spec.titleColor ?: 0, livre = true, cores = TITLE_SWATCHES) { spec = spec.copy(titleColor = it) }
                    Caption(stringResource(R.string.loja_capa_fonte))
                    FontPick(spec.font) { spec = spec.copy(font = it) }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                TextButton(enabled = !busy, onClick = onDismiss) { Text(stringResource(R.string.org_cancel)) }
                Spacer(Modifier.width(8.dp))
                TextButton(enabled = !busy, onClick = {
                    busy = true
                    val s = spec
                    val img = if (s.fill == CoverMaker.Fill.IMAGE) image else null
                    val name = s.title.trim().ifEmpty { defaultName }
                    scope.launch {
                        // Na resolução da página (150 ppp) vezes dois, para ficar nítida com zoom.
                        val w = (pageMm.first / 25.4 * 300).toInt().coerceIn(400, 4000)
                        val h = (pageMm.second / 25.4 * 300).toInt().coerceIn(400, 5600)
                        val pkg = withContext(Dispatchers.IO) { runCatching { CoverMaker.buildPackage(ctx.cacheDir, s, name, w, h, img) }.getOrNull() }
                        busy = false
                        if (pkg != null) { editor.adoptTemplatePackage(pkg, name); onDismiss() } else editor.message = ctx.getString(R.string.org_cover_err_save)
                    }
                }) {
                    if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Text(stringResource(R.string.org_cover_save))
                }
            }
        }
    }
}

@Composable
private fun Caption(t: String) {
    Text(t, color = LocalPalette.current.textDim.toComposeColor(), fontSize = 13.sp, fontWeight = FontWeight.Medium)
}

@Composable
internal fun Chip(label: String, on: Boolean, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Box(
        Modifier.clip(CircleShape).background(if (on) palette.text.toComposeColor() else palette.surface.toComposeColor())
            .border(1.dp, if (on) palette.text.toComposeColor() else palette.border.toComposeColor(), CircleShape)
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
    ) { Text(label, color = if (on) palette.bg.toComposeColor() else palette.text.toComposeColor(), fontSize = 13.sp) }
}

/** Cores prontas para o título. */
private val TITLE_SWATCHES = listOf(0xFFFFFFFF, 0xFF18181B, 0xFFF5F0E6, 0xFFE9C46A, 0xFFF4A261, 0xFF7F1D1D, 0xFF1B4332, 0xFF2F4858).map { it.toInt() }

/** Escolha da fonte do título entre as do app e as importadas (sem as monoespaçadas). */
@Composable
private fun FontPick(current: String?, onPick: (String?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val padrao = stringResource(R.string.loja_capa_fonte_padrao)
    val nomes = mapOf(
        FontFace.SANS.id to stringResource(R.string.loja_capa_fonte_sem_serifa),
        FontFace.SERIF.id to stringResource(R.string.loja_capa_fonte_serifa),
        FontFace.HAND.id to stringResource(R.string.loja_capa_fonte_mao),
    )
    val escolhas = remember { FontCatalog.choices().filter { !it.mono } }
    fun nome(id: String) = nomes[id] ?: id
    Box {
        Chip(current?.let(::nome) ?: padrao, current != null) { open = true }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, modifier = Modifier.heightIn(max = 360.dp)) {
            DropdownMenuItem(text = { Text(padrao) }, onClick = { open = false; onPick(null) })
            escolhas.forEach { c ->
                DropdownMenuItem(text = { Text(nome(c.face.id)) }, onClick = { open = false; onPick(c.face.id) })
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Swatches(current: Int, livre: Boolean = false, cores: List<Int> = SWATCHES, onPick: (Int) -> Unit) {
    val palette = LocalPalette.current
    var picker by remember { mutableStateOf(false) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (livre) Box {
            // Cor livre: o seletor completo do app (paleta, espectro e código hex).
            val fora = current !in cores && current != 0
            Box(
                Modifier.size(30.dp).clip(CircleShape).background(if (fora) Color(current) else palette.surface.toComposeColor())
                    .border(if (fora) 3.dp else 1.dp, if (fora) palette.text.toComposeColor() else palette.border.toComposeColor(), CircleShape)
                    .clickable { picker = true },
                contentAlignment = Alignment.Center,
            ) { if (!fora) Text("+", color = palette.text.toComposeColor(), fontSize = 16.sp) }
            if (picker) androidx.compose.runtime.CompositionLocalProvider(com.app.cadernodigital.ui.LocalEyedropper provides false) {
                com.app.cadernodigital.ui.ColorPickerPopup(
                    initial = com.app.cadernodigital.core.model.Rgba((current shr 16) and 0xFF, (current shr 8) and 0xFF, current and 0xFF),
                    recents = emptyList(),
                    onDismiss = { picker = false },
                ) { onPick(it.toArgb()) }
            }
        }
        cores.forEach { c ->
            val on = c == current
            Box(
                Modifier.size(30.dp).clip(CircleShape).background(Color(c))
                    .border(if (on) 3.dp else 1.dp, if (on) palette.text.toComposeColor() else palette.border.toComposeColor(), CircleShape)
                    .clickable { onPick(c) },
            )
        }
    }
}

@Composable
private fun SliderLine(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    val palette = LocalPalette.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = palette.text.toComposeColor(), fontSize = 13.sp, modifier = Modifier.width(96.dp))
        Slider(value, onChange, valueRange = range, modifier = Modifier.weight(1f))
    }
}
