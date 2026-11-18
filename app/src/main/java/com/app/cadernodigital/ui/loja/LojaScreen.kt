package com.app.cadernodigital.ui.loja

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.cadernodigital.R
import com.app.cadernodigital.core.loja.AdesivosIndice
import com.app.cadernodigital.core.loja.Catalogo
import com.app.cadernodigital.core.loja.Desenho
import com.app.cadernodigital.core.model.Rgba
import com.app.cadernodigital.core.template.Template
import com.app.cadernodigital.core.template.TemplateKind
import com.app.cadernodigital.core.template.TemplateValues
import com.app.cadernodigital.format.TemplateReader
import com.app.cadernodigital.platform.TemplateLibrary
import com.app.cadernodigital.platform.loja.AdesivosDesenhados
import com.app.cadernodigital.platform.loja.Loja
import com.app.cadernodigital.ui.Editor
import com.app.cadernodigital.ui.TemplateLibraryUi
import com.app.cadernodigital.ui.TemplatePreview
import com.app.cadernodigital.ui.theme.LocalPalette
import com.app.cadernodigital.ui.theme.toComposeColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Folha A4 em mm, para as prévias da loja. */
private val A4 = 210.0 to 297.0

/**
 * A loja (Perfil → Loja, ou "Mais na loja" nos adesivos): os pacotes próprios que vêm com o app,
 * o catálogo online opcional e a aba de editar modelos (templates editáveis).
 */
@Composable
fun LojaScreen(editor: Editor, onClose: () -> Unit) {
    var aba by remember { mutableStateOf(0) }
    var ocupado by remember { mutableStateOf(false) }
    TelaCheia(stringResource(R.string.loja_titulo), onClose, podeFechar = !ocupado) {
        Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Escolha(stringResource(R.string.loja_aba_pacotes), aba == 0) { aba = 0 }
            Escolha(stringResource(R.string.loja_aba_meus_modelos), aba == 1) { aba = 1 }
        }
        Spacer(Modifier.height(12.dp))
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Box(Modifier.widthIn(max = 760.dp).fillMaxWidth()) {
                if (aba == 0) Pacotes(editor) { ocupado = it } else EditarModelos(editor)
            }
        }
    }
}

@Composable
private fun Pacotes(editor: Editor, onOcupado: (Boolean) -> Unit) {
    val ctx = LocalContext.current
    val palette = LocalPalette.current
    val scope = rememberCoroutineScope()
    val embutidos by produceState<List<Catalogo.Pacote>>(emptyList()) { value = withContext(Dispatchers.IO) { Loja.catalogoEmbutido(ctx) } }
    var versaoInstalados by remember { mutableStateOf(0) }
    val instalados by produceState<Map<String, Loja.Instalado>>(emptyMap(), versaoInstalados) { value = withContext(Dispatchers.IO) { Loja.instalados(ctx) } }
    val instalando = remember { mutableStateMapOf<String, Boolean>() }
    // Catálogo online: null = ainda não pedido; carregando; lista; ou erro.
    var remoto by remember { mutableStateOf<List<Catalogo.Pacote>?>(null) }
    var carregandoRemoto by remember { mutableStateOf(false) }
    var erroRemoto by remember { mutableStateOf(false) }
    val url = Loja.urlCatalogoRemoto

    fun instalar(p: Catalogo.Pacote) {
        instalando[p.id] = true
        onOcupado(true)
        scope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { Loja.instalar(ctx, p) }.getOrNull() }
            instalando.remove(p.id)
            onOcupado(instalando.isNotEmpty())
            versaoInstalados++
            TemplateLibraryUi.version++
            editor.message = when {
                r == null || r.adicionados == 0 -> ctx.getString(R.string.loja_erro_instalar)
                r.falhas > 0 -> ctx.getString(R.string.loja_instalou_falhas, p.nome, r.falhas)
                else -> ctx.getString(R.string.loja_instalou, p.nome)
            }
        }
    }

    LazyColumn(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
    ) {
        item {
            Text(stringResource(R.string.loja_embutidos), color = palette.text.toComposeColor(), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text(stringResource(R.string.loja_embutidos_sub), color = palette.textDim.toComposeColor(), fontSize = 13.sp)
        }
        items(embutidos, key = { "e-" + it.id }) { p -> CartaoPacote(p, instalados[p.id], instalando[p.id] == true) { instalar(p) } }
        item { Text(stringResource(R.string.loja_onde), color = palette.textDim.toComposeColor(), fontSize = 12.sp) }
        if (url != null) {
            item {
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.loja_remoto), color = palette.text.toComposeColor(), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                when {
                    carregandoRemoto -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(stringResource(R.string.loja_remoto_carregando), color = palette.textDim.toComposeColor(), fontSize = 13.sp)
                    }
                    remoto == null || erroRemoto -> Column {
                        if (erroRemoto) Text(stringResource(R.string.loja_remoto_erro), color = palette.textDim.toComposeColor(), fontSize = 13.sp)
                        Spacer(Modifier.height(6.dp))
                        Pilula(stringResource(R.string.loja_remoto_carregar)) {
                            carregandoRemoto = true
                            erroRemoto = false
                            scope.launch {
                                val r = withContext(Dispatchers.IO) { runCatching { Loja.catalogoRemoto(url) } }
                                carregandoRemoto = false
                                r.onSuccess { remoto = it }.onFailure { erroRemoto = true }
                            }
                        }
                    }
                    remoto!!.isEmpty() -> Text(stringResource(R.string.loja_remoto_vazio), color = palette.textDim.toComposeColor(), fontSize = 13.sp)
                }
            }
            items(remoto.orEmpty(), key = { "r-" + it.id }) { p -> CartaoPacote(p, instalados[p.id], instalando[p.id] == true) { instalar(p) } }
        }
    }
}

@Composable
private fun CartaoPacote(p: Catalogo.Pacote, instalado: Loja.Instalado?, instalando: Boolean, onInstalar: () -> Unit) {
    val palette = LocalPalette.current
    Cartao {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(p.nome, color = palette.text.toComposeColor(), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                val tipo = stringResource(
                    when (p.tipo) {
                        Catalogo.Tipo.MODELOS -> R.string.loja_tipo_modelos
                        Catalogo.Tipo.CAPAS -> R.string.loja_tipo_capas
                        Catalogo.Tipo.ADESIVOS -> R.string.loja_tipo_adesivos
                    },
                )
                Text("$tipo · " + pluralStringResource(R.plurals.loja_itens, p.itens.size, p.itens.size), color = palette.textDim.toComposeColor(), fontSize = 12.sp)
            }
            when {
                instalando -> CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                instalado == null -> Pilula(stringResource(R.string.loja_instalar), cheia = true, onClick = onInstalar)
                Catalogo.temAtualizacao(p, instalado.versao) -> Pilula(stringResource(R.string.loja_atualizar), cheia = true, onClick = onInstalar)
                else -> Pilula(stringResource(R.string.loja_instalar_de_novo), onClick = onInstalar)
            }
        }
        if (p.descricao.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(p.descricao, color = palette.text.toComposeColor(), fontSize = 13.sp)
        }
        if (p.autor.isNotBlank() || p.licenca.isNotBlank()) {
            Text(stringResource(R.string.loja_autor, p.autor.ifBlank { "—" }, p.licenca.ifBlank { "—" }), color = palette.textDim.toComposeColor(), fontSize = 11.sp)
        }
        if (instalado != null && !instalando) {
            Text(stringResource(R.string.loja_instalado), color = palette.textDim.toComposeColor(), fontSize = 11.sp, fontWeight = FontWeight.Medium)
        }
        Spacer(Modifier.height(10.dp))
        Vitrine(p)
    }
}

/** Prévia do pacote: os adesivos desenhados ou os modelos em miniatura (só para o catálogo embutido). */
@Composable
private fun Vitrine(p: Catalogo.Pacote) {
    if (!p.embutido) return
    val ctx = LocalContext.current
    val palette = LocalPalette.current
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (item in p.itens) {
            if (p.tipo == Catalogo.Tipo.ADESIVOS) {
                val img by produceState<ImageBitmap?>(null, item.arquivo) {
                    value = withContext(Dispatchers.Default) { Desenho.ler(item.arquivo)?.let { AdesivosDesenhados.desenhar(it, 144)?.asImageBitmap() } }
                }
                Box(Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)).background(if (palette.isDark) Color(0xFF1C1C1F) else Color.White), contentAlignment = Alignment.Center) {
                    img?.let { Image(it, item.nome, Modifier.size(48.dp)) }
                }
            } else {
                val t by produceState<Template?>(null, item.arquivo) {
                    value = withContext(Dispatchers.IO) {
                        runCatching { ctx.assets.open(item.arquivo.removePrefix("asset:")).use { TemplateReader.read(String(it.readBytes(), Charsets.UTF_8)) } }.getOrNull()
                    }
                }
                Column(Modifier.width(76.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    t?.let { MiniModelo(it, "loja-" + item.id, 70.dp) }
                    Text(item.nome, color = palette.textDim.toComposeColor(), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** Miniatura de um modelo em A4 com as cores neutras da prévia. */
@Composable
internal fun MiniModelo(t: Template, key: String, largura: androidx.compose.ui.unit.Dp, valores: TemplateValues = TemplateValues.DEFAULTS, tinta: Rgba = Rgba(120, 130, 145), destaque: Rgba = Rgba(214, 72, 72)) {
    TemplatePreview(t, key, A4, tinta, destaque, Rgba(255, 255, 255), valores, largura)
}

/** A aba "Editar modelos": todos os modelos da biblioteca, com busca; tocar abre o editor. */
@Composable
private fun EditarModelos(editor: Editor) {
    val palette = LocalPalette.current
    var busca by remember { mutableStateOf("") }
    var editando by remember { mutableStateOf<TemplateLibrary.Entry?>(null) }
    val versao = TemplateLibraryUi.version
    val todos = remember(versao) { TemplateLibrary.all() }
    val visiveis = remember(todos, busca) {
        val q = AdesivosIndice.normalizar(busca)
        todos.filter { q.isEmpty() || AdesivosIndice.normalizar(it.template.name + " " + it.template.tags.joinToString(" ")).contains(q) }
    }
    editando?.let { e -> EditorDeModelo(editor, e) { editando = null } }
    LazyColumn(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
    ) {
        item {
            Text(stringResource(R.string.loja_modelos_dica), color = palette.textDim.toComposeColor(), fontSize = 13.sp)
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                busca, { busca = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(stringResource(R.string.loja_modelos_buscar)) },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                shape = RoundedCornerShape(50),
            )
        }
        items(visiveis, key = { it.key }) { e ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).border(1.dp, palette.border.toComposeColor(), RoundedCornerShape(18.dp))
                    .clickable { editando = e }.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MiniModelo(e.template, e.key, 44.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(e.template.name, color = palette.text.toComposeColor(), fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (e.template.kind == TemplateKind.COVER) Text(stringResource(R.string.loja_modelo_capa), color = palette.textDim.toComposeColor(), fontSize = 12.sp)
                }
                Text(stringResource(R.string.loja_editor_titulo), color = palette.textDim.toComposeColor(), fontSize = 13.sp)
            }
        }
    }
}
