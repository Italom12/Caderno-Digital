package com.app.cadernodigital.ui.loja

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.cadernodigital.R
import com.app.cadernodigital.core.loja.AdesivoMeta
import com.app.cadernodigital.core.loja.AdesivosIndice
import com.app.cadernodigital.platform.ImageDecoder
import com.app.cadernodigital.platform.loja.AdesivosBiblioteca
import com.app.cadernodigital.ui.Editor
import com.app.cadernodigital.ui.theme.LocalPalette
import com.app.cadernodigital.ui.theme.toComposeColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * A biblioteca de adesivos (Inserir → Adesivos): busca, filtro por pacote e favoritos, grade com
 * toque para inserir e toque longo para favoritar, renomear ou remover (com confirmação). Daqui
 * também se importam imagens e se abre a loja de pacotes.
 */
@Composable
fun BibliotecaAdesivos(editor: Editor, onAddStickers: () -> Unit, onDismiss: () -> Unit) {
    val palette = LocalPalette.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var busca by remember { mutableStateOf("") }
    // null = todos; "*" = favoritos; senão o id do pacote.
    var filtro by remember { mutableStateOf<String?>(null) }
    var loja by remember { mutableStateOf(false) }
    var remover by remember { mutableStateOf<AdesivoMeta?>(null) }
    var renomear by remember { mutableStateOf<AdesivoMeta?>(null) }
    // Relê quando a biblioteca muda aqui ou quando o editor importa imagens novas.
    val lista by produceState<List<Pair<File, AdesivoMeta>>?>(null, AdesivosBiblioteca.versao, editor.stickers.size) {
        value = withContext(Dispatchers.IO) { AdesivosBiblioteca.listar(ctx) }
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.widthIn(max = 720.dp).fillMaxWidth(0.94f).heightIn(max = 720.dp).clip(RoundedCornerShape(28.dp))
                .background(palette.bg.toComposeColor()).border(1.dp, palette.border.toComposeColor(), RoundedCornerShape(28.dp)).padding(18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.loja_adesivos_titulo), color = palette.text.toComposeColor(), fontSize = 20.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Pilula(stringResource(R.string.loja_adesivos_loja)) { loja = true }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                busca, { busca = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(stringResource(R.string.loja_adesivos_buscar)) },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                shape = RoundedCornerShape(50),
            )
            Spacer(Modifier.height(10.dp))
            val todos = lista.orEmpty()
            val pacotes = remember(todos) { AdesivosIndice.pacotes(todos.map { it.second }) }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Escolha(stringResource(R.string.loja_adesivos_todos), filtro == null) { filtro = null }
                Escolha(stringResource(R.string.loja_adesivos_favoritos), filtro == "*") { filtro = "*" }
                pacotes.forEach { (id, nome) -> Escolha(nome.ifBlank { stringResource(R.string.loja_adesivos_meus) }, filtro == id) { filtro = id } }
            }
            Spacer(Modifier.height(12.dp))
            val porArquivo = remember(todos) { todos.associate { it.second.arquivo to it.first } }
            val visiveis = remember(todos, busca, filtro) {
                AdesivosIndice.filtrar(todos.map { it.second }, busca, filtro?.takeIf { it != "*" }, filtro == "*")
            }
            Box(Modifier.weight(1f, fill = false).heightIn(min = 160.dp)) {
                when {
                    lista == null -> Unit
                    todos.isEmpty() -> Aviso(stringResource(R.string.loja_adesivos_vazio))
                    visiveis.isEmpty() -> Aviso(stringResource(R.string.loja_adesivos_nada))
                    else -> LazyVerticalGrid(
                        columns = GridCells.Adaptive(88.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(visiveis, key = { it.arquivo }) { m ->
                            val f = porArquivo[m.arquivo] ?: return@items
                            Ladrilho(
                                f, m,
                                onInserir = { editor.insertSticker(f); onDismiss() },
                                onFavoritar = { scope.launch(Dispatchers.IO) { AdesivosBiblioteca.alternarFavorito(ctx, m.arquivo) } },
                                onRenomear = { renomear = m },
                                onRemover = { remover = m },
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(stringResource(R.string.loja_adesivos_dica), color = palette.textDim.toComposeColor(), fontSize = 12.sp)
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                Pilula(stringResource(R.string.loja_fechar), onClick = onDismiss)
                Pilula(stringResource(R.string.loja_adesivos_adicionar), cheia = true, onClick = onAddStickers)
            }
        }
    }

    remover?.let { m ->
        AlertDialog(
            onDismissRequest = { remover = null },
            title = { Text(stringResource(R.string.loja_adesivos_remover_titulo)) },
            text = { Text(stringResource(R.string.loja_adesivos_remover_texto)) },
            confirmButton = {
                TextButton(onClick = { remover = null; scope.launch(Dispatchers.IO) { AdesivosBiblioteca.remover(ctx, m.arquivo) } }) {
                    Text(stringResource(R.string.loja_adesivos_remover))
                }
            },
            dismissButton = { TextButton(onClick = { remover = null }) { Text(stringResource(R.string.loja_cancelar)) } },
        )
    }
    renomear?.let { m ->
        var nome by remember(m.arquivo) { mutableStateOf(m.nome) }
        AlertDialog(
            onDismissRequest = { renomear = null },
            title = { Text(stringResource(R.string.loja_adesivos_renomear)) },
            text = { OutlinedTextField(nome, { nome = it }, singleLine = true, label = { Text(stringResource(R.string.loja_adesivos_nome)) }) },
            confirmButton = {
                TextButton(onClick = { renomear = null; val n = nome; scope.launch(Dispatchers.IO) { AdesivosBiblioteca.renomear(ctx, m.arquivo, n) } }) {
                    Text(stringResource(R.string.loja_salvar))
                }
            },
            dismissButton = { TextButton(onClick = { renomear = null }) { Text(stringResource(R.string.loja_cancelar)) } },
        )
    }
    // Depois do diálogo dos adesivos, para abrir por cima dele.
    if (loja) LojaScreen(editor) { loja = false }
}

@Composable
private fun Aviso(texto: String) {
    Text(texto, color = LocalPalette.current.textDim.toComposeColor(), fontSize = 14.sp, modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp, horizontal = 12.dp))
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Ladrilho(file: File, m: AdesivoMeta, onInserir: () -> Unit, onFavoritar: () -> Unit, onRenomear: () -> Unit, onRemover: () -> Unit) {
    val palette = LocalPalette.current
    var menu by remember { mutableStateOf(false) }
    val px = with(LocalDensity.current) { 88.dp.roundToPx() }
    val miniatura by produceState<ImageBitmap?>(null, file) {
        value = withContext(Dispatchers.IO) { ImageDecoder.decodeSampledFile(file.path, px, px)?.asImageBitmap() }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(16.dp))
                .background(if (palette.isDark) Color(0xFF1C1C1F) else Color(0xFFF7F7F8))
                .border(1.dp, palette.border.toComposeColor(), RoundedCornerShape(16.dp))
                .combinedClickable(onClick = onInserir, onLongClick = { menu = true }),
            contentAlignment = Alignment.Center,
        ) {
            miniatura?.let { Image(it, m.nome, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(8.dp)) }
            if (m.favorito) Icon(Icons.Rounded.Star, null, tint = Color(0xFFF4B400), modifier = Modifier.align(Alignment.TopEnd).padding(5.dp).size(16.dp))
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(if (m.favorito) R.string.loja_adesivos_desfavoritar else R.string.loja_adesivos_favoritar)) },
                    onClick = { menu = false; onFavoritar() },
                )
                DropdownMenuItem(text = { Text(stringResource(R.string.loja_adesivos_renomear)) }, onClick = { menu = false; onRenomear() })
                DropdownMenuItem(text = { Text(stringResource(R.string.loja_adesivos_remover)) }, onClick = { menu = false; onRemover() })
            }
        }
        if (m.nome.isNotBlank()) {
            Text(m.nome, color = palette.textDim.toComposeColor(), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp))
        }
    }
}
