package com.app.cadernodigital.ui.loja

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.cadernodigital.R
import com.app.cadernodigital.core.export.SiteEstatico
import com.app.cadernodigital.homescreen.NoteChoice
import com.app.cadernodigital.homescreen.PageImages
import com.app.cadernodigital.platform.loja.ExportarSite
import com.app.cadernodigital.ui.Editor
import com.app.cadernodigital.ui.theme.LocalPalette
import com.app.cadernodigital.ui.theme.toComposeColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

/**
 * Perfil → Exportar site: escolher notas e gerar um .zip com um site estático delas (abre em
 * qualquer navegador, sem internet e sem servidor). Notas bloqueadas aparecem na lista, mas não
 * podem ser marcadas e nunca entram.
 */
@Composable
fun ExportarSiteScreen(editor: Editor, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val palette = LocalPalette.current
    val scope = rememberCoroutineScope()
    val notas by produceState<List<NoteChoice>?>(null) { value = withContext(Dispatchers.IO) { runCatching { PageImages.allNotes(ctx) }.getOrDefault(emptyList()) } }
    val marcadas = remember { mutableStateListOf<String>() }
    var gerando by remember { mutableStateOf(false) }
    var feitas by remember { mutableStateOf(0) }
    var total by remember { mutableStateOf(0) }

    val salvar = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val escolhidas = notas.orEmpty().filter { it.uri in marcadas && !it.locked }
        gerando = true
        feitas = 0
        total = escolhidas.size
        val rotulos = SiteEstatico.Rotulos(
            tituloSite = ctx.getString(R.string.loja_site_html_titulo),
            geradoEm = ctx.getString(R.string.loja_site_html_gerado),
            pagina = ctx.getString(R.string.loja_site_html_pagina),
            paginas = ctx.getString(R.string.loja_site_html_paginas),
            voltar = ctx.getString(R.string.loja_site_html_voltar),
            textoCorrido = ctx.getString(R.string.loja_site_html_texto),
            buscar = ctx.getString(R.string.loja_site_html_buscar),
            nadaEncontrado = ctx.getString(R.string.loja_site_html_nada),
        )
        val data = DateFormat.getDateTimeInstance(DateFormat.LONG, DateFormat.SHORT).format(Date())
        scope.launch {
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    ctx.contentResolver.openOutputStream(uri, "wt")!!.use { out ->
                        ExportarSite.exportar(ctx, escolhidas, out, rotulos, data) { f, t -> scope.launch { feitas = f; total = t } }
                    }
                }
            }
            gerando = false
            editor.message = r.fold(
                onSuccess = {
                    if (it.puladas > 0) ctx.getString(R.string.loja_site_pronto_puladas, it.notas, it.puladas)
                    else ctx.resources.getQuantityString(R.plurals.loja_site_pronto, it.notas, it.notas)
                },
                onFailure = { ctx.getString(R.string.loja_site_erro) },
            )
            if (r.isSuccess) onClose()
        }
    }

    TelaCheia(stringResource(R.string.loja_site_titulo), onClose, podeFechar = !gerando) {
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
                Text(stringResource(R.string.loja_site_dica), color = palette.textDim.toComposeColor(), fontSize = 13.sp, modifier = Modifier.padding(horizontal = 20.dp))
                Spacer(Modifier.height(10.dp))
                val lista = notas
                when {
                    lista == null -> Text(stringResource(R.string.loja_site_carregando), color = palette.textDim.toComposeColor(), modifier = Modifier.padding(20.dp))
                    lista.isEmpty() -> Text(stringResource(R.string.loja_site_vazio), color = palette.textDim.toComposeColor(), modifier = Modifier.padding(20.dp))
                    else -> {
                        Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Pilula(stringResource(R.string.loja_site_todas), ativo = !gerando) {
                                marcadas.clear(); marcadas.addAll(lista.filter { !it.locked }.map { it.uri })
                            }
                            Pilula(stringResource(R.string.loja_site_nenhuma), ativo = !gerando) { marcadas.clear() }
                        }
                        Spacer(Modifier.height(8.dp))
                        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(lista, key = { it.uri }) { n ->
                                val marcada = n.uri in marcadas
                                Row(
                                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).border(1.dp, palette.border.toComposeColor(), RoundedCornerShape(16.dp))
                                        .clickable(enabled = !n.locked && !gerando) { if (marcada) marcadas.remove(n.uri) else marcadas.add(n.uri) }
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Checkbox(marcada, { if (it) marcadas.add(n.uri) else marcadas.remove(n.uri) }, enabled = !n.locked && !gerando)
                                    Text(n.name, color = palette.text.toComposeColor().copy(alpha = if (n.locked) 0.5f else 1f), fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                    if (n.locked) Text(stringResource(R.string.loja_site_bloqueada), color = palette.textDim.toComposeColor(), fontSize = 12.sp, modifier = Modifier.padding(end = 10.dp))
                                }
                            }
                        }
                    }
                }
                Column(Modifier.padding(20.dp)) {
                    if (gerando) {
                        Text(stringResource(R.string.loja_site_gerando, feitas, total), color = palette.textDim.toComposeColor(), fontSize = 13.sp)
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(progress = { if (total == 0) 0f else feitas / total.toFloat() }, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(10.dp))
                    }
                    val n = marcadas.size
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        Pilula(pluralStringResource(R.plurals.loja_site_exportar, n, n), cheia = true, ativo = n > 0 && !gerando) {
                            salvar.launch(ctx.getString(R.string.loja_site_arquivo))
                        }
                    }
                }
            }
        }
    }
}

