package com.app.cadernodigital.ui.loja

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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.cadernodigital.R
import com.app.cadernodigital.core.model.Rgba
import com.app.cadernodigital.core.template.EdicaoModelo
import com.app.cadernodigital.core.template.ParamType
import com.app.cadernodigital.core.template.TemplateParam
import com.app.cadernodigital.format.TemplateReader
import com.app.cadernodigital.platform.TemplateLibrary
import com.app.cadernodigital.platform.loja.ModeloEditado
import com.app.cadernodigital.ui.ColorPickerPopup
import com.app.cadernodigital.ui.Editor
import com.app.cadernodigital.ui.LocalEyedropper
import com.app.cadernodigital.ui.TemplateLibraryUi
import com.app.cadernodigital.ui.theme.LocalPalette
import com.app.cadernodigital.ui.theme.toComposeColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.UUID

/** Cores prontas para linhas e destaques. */
private val CORES = listOf("#1f2937", "#6b7280", "#2563eb", "#0f766e", "#15803d", "#ca8a04", "#ea580c", "#dc2626", "#be185d", "#7c3aed")

/**
 * Editar um modelo da biblioteca: nome, cores, espessura e os parâmetros do `.xtemplate`
 * (espaçamento, quantidades, cores próprias), com prévia ao vivo. Salva como modelo novo.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EditorDeModelo(editor: Editor, entry: TemplateLibrary.Entry, onDismiss: () -> Unit) {
    val palette = LocalPalette.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val t = entry.template
    var nome by remember { mutableStateOf(ctx.getString(R.string.loja_editor_nome_padrao, t.name)) }
    var corLinhas by remember { mutableStateOf<String?>(null) }
    var corDestaque by remember { mutableStateOf<String?>(null) }
    var espessura by remember { mutableStateOf<Double?>(null) }
    val valores = remember { mutableStateMapOf<String, Any>().apply { t.params.forEach { put(it.name, EdicaoModelo.valorInicial(it)) } } }
    var salvando by remember { mutableStateOf(false) }
    val id = remember { "com.app.cadernodigital.editado." + UUID.randomUUID() }
    val uuid = remember { UUID.randomUUID().toString() }

    fun ajustes() = EdicaoModelo.Ajustes(nome, corLinhas, corDestaque, espessura, valores.toMap())
    // A prévia relê o modelo editado a cada mudança (o texto é pequeno).
    val previa = remember(nome, corLinhas, corDestaque, espessura, valores.toMap()) {
        runCatching { TemplateReader.read(EdicaoModelo.aplicar(entry.text, ajustes(), id, uuid, 0L)) }.getOrNull()
    }

    Dialog(onDismissRequest = { if (!salvando) onDismiss() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.widthIn(max = 880.dp).fillMaxWidth(0.96f).heightIn(max = 780.dp).clip(RoundedCornerShape(28.dp))
                .background(palette.bg.toComposeColor()).border(1.dp, palette.border.toComposeColor(), RoundedCornerShape(28.dp)).padding(20.dp),
        ) {
            Text(stringResource(R.string.loja_editor_titulo), color = palette.text.toComposeColor(), fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(12.dp))
            Row(Modifier.weight(1f, fill = false), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                Box(Modifier.width(200.dp)) {
                    (previa ?: t).let { MiniModelo(it, entry.key, 200.dp) }
                }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(nome, { nome = it }, singleLine = true, label = { Text(stringResource(R.string.loja_editor_nome)) }, modifier = Modifier.fillMaxWidth())
                    if (t.usesInk || t.usesAccent) Rotulo(stringResource(R.string.loja_editor_cores))
                    if (t.usesInk) {
                        Text(stringResource(R.string.loja_editor_cor_linhas), color = palette.text.toComposeColor(), fontSize = 13.sp)
                        LinhaDeCores(corLinhas, comPagina = true) { corLinhas = it }
                    }
                    if (t.usesAccent) {
                        Text(stringResource(R.string.loja_editor_cor_destaque), color = palette.text.toComposeColor(), fontSize = 13.sp)
                        LinhaDeCores(corDestaque, comPagina = true) { corDestaque = it }
                    }
                    Rotulo(stringResource(R.string.loja_editor_espessura))
                    LinhaDeValor(String.format(Locale.ROOT, "%.2f mm", espessura ?: 0.25), (espessura ?: 0.25).toFloat(), 0.1f..1.5f) { espessura = it.toDouble() }
                    Rotulo(stringResource(R.string.loja_editor_parametros))
                    if (t.params.isEmpty()) Text(stringResource(R.string.loja_editor_sem_ajustes), color = palette.textDim.toComposeColor(), fontSize = 13.sp)
                    t.params.forEach { p -> Parametro(p, valores[p.name]) { valores[p.name] = it } }
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically) {
                if (salvando) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                Pilula(stringResource(R.string.loja_cancelar), ativo = !salvando, onClick = onDismiss)
                Pilula(stringResource(R.string.loja_editor_salvar), cheia = true, ativo = !salvando && previa != null && nome.isNotBlank()) {
                    salvando = true
                    val texto = EdicaoModelo.aplicar(entry.text, ajustes(), id, uuid, System.currentTimeMillis())
                    val n = nome.trim()
                    scope.launch {
                        val r = withContext(Dispatchers.IO) { runCatching { ModeloEditado.salvar(ctx, entry, texto, n) } }
                        salvando = false
                        r.onSuccess {
                            TemplateLibraryUi.version++
                            editor.message = ctx.getString(R.string.loja_editor_salvo, it.template.name)
                            onDismiss()
                        }.onFailure { editor.message = ctx.getString(R.string.loja_editor_erro) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Rotulo(t: String) {
    Text(t, color = LocalPalette.current.textDim.toComposeColor(), fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 4.dp))
}

/** Um parâmetro do modelo: régua para números e comprimentos, cores para os de cor. */
@Composable
private fun Parametro(p: TemplateParam, valor: Any?, onChange: (Any) -> Unit) {
    val palette = LocalPalette.current
    val rotulo = p.label?.takeIf { it.isNotBlank() } ?: p.name
    Text(rotulo, color = palette.text.toComposeColor(), fontSize = 13.sp)
    if (p.type == ParamType.COLOR) {
        LinhaDeCores(valor as? String, comPagina = false) { if (it != null) onChange(it) }
        return
    }
    val atual = (valor as? Number)?.toDouble() ?: p.default
    val min = p.min ?: (p.default * 0.25).coerceAtMost(p.default - 1.0).coerceAtLeast(0.0)
    val max = (p.max ?: (p.default * 3.0).coerceAtLeast(p.default + 1.0)).coerceAtLeast(min + 0.001)
    val texto = when (p.type) {
        ParamType.INTEGER -> Math.round(atual).toString()
        ParamType.LENGTH -> String.format(Locale.ROOT, "%.1f mm", atual)
        else -> String.format(Locale.ROOT, "%.2f", atual)
    }
    LinhaDeValor(texto, atual.toFloat(), min.toFloat()..max.toFloat()) { onChange(p.clamp(it.toDouble())) }
}

@Composable
private fun LinhaDeValor(texto: String, valor: Float, faixa: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    val palette = LocalPalette.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Slider(valor.coerceIn(faixa.start, faixa.endInclusive), onChange, valueRange = faixa, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(10.dp))
        Text(texto, color = palette.textDim.toComposeColor(), fontSize = 13.sp, modifier = Modifier.width(72.dp))
    }
}

/** Cores prontas, "a da página" (null) quando [comPagina], e uma cor livre pelo seletor do app. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LinhaDeCores(atual: String?, comPagina: Boolean, onPick: (String?) -> Unit) {
    val palette = LocalPalette.current
    var seletor by remember { mutableStateOf(false) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (comPagina) Escolha(stringResource(R.string.loja_editor_cor_da_pagina), atual == null) { onPick(null) }
        CORES.forEach { c ->
            val on = atual.equals(c, ignoreCase = true)
            Box(
                Modifier.size(30.dp).clip(CircleShape).background(Color(android.graphics.Color.parseColor(c)))
                    .border(if (on) 3.dp else 1.dp, if (on) palette.text.toComposeColor() else palette.border.toComposeColor(), CircleShape)
                    .clickable { onPick(c) },
            )
        }
        Box {
            val livre = atual != null && CORES.none { it.equals(atual, ignoreCase = true) }
            val cor = atual?.let { runCatching { android.graphics.Color.parseColor(it) }.getOrNull() }
            Box(
                Modifier.size(30.dp).clip(CircleShape).background(if (livre && cor != null) Color(cor) else palette.surface.toComposeColor())
                    .border(if (livre) 3.dp else 1.dp, if (livre) palette.text.toComposeColor() else palette.border.toComposeColor(), CircleShape)
                    .clickable { seletor = true },
                contentAlignment = Alignment.Center,
            ) { if (!livre) Text("+", color = palette.text.toComposeColor(), fontSize = 16.sp) }
            if (seletor) CompositionLocalProvider(LocalEyedropper provides false) {
                ColorPickerPopup(
                    initial = cor?.let { Rgba(android.graphics.Color.red(it), android.graphics.Color.green(it), android.graphics.Color.blue(it)) },
                    recents = emptyList(),
                    onDismiss = { seletor = false },
                ) { onPick(String.format(Locale.ROOT, "#%02x%02x%02x", it.r, it.g, it.b)) }
            }
        }
    }
}
