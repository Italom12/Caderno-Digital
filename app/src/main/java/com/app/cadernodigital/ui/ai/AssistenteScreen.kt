package com.app.cadernodigital.ui.ai

import android.net.Uri
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.automirrored.rounded.NoteAdd
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.cadernodigital.R
import com.app.cadernodigital.core.ia.Cartao
import com.app.cadernodigital.core.ia.Estudo
import com.app.cadernodigital.core.ia.FuncaoIa
import com.app.cadernodigital.core.ia.No
import com.app.cadernodigital.core.ia.PergunteNotas
import com.app.cadernodigital.core.ia.Prompts
import com.app.cadernodigital.platform.ia.ModeloLocal
import com.app.cadernodigital.platform.ia.TextoDasNotas
import com.app.cadernodigital.ui.Editor
import com.app.cadernodigital.ui.home.HomeData
import com.app.cadernodigital.ui.theme.LocalPalette
import com.app.cadernodigital.ui.theme.toComposeColor
import com.app.cadernodigital.ui.voz.CartaoVoz
import com.app.cadernodigital.ui.voz.Escolha
import com.app.cadernodigital.ui.voz.Pilula
import com.app.cadernodigital.ui.voz.copiar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Quem abre o assistente diz de onde vem o texto. */
object AssistenteIa {
    /**
     * [notas]: (nome, endereço) das notas que podem ser escolhidas; [texto]: um texto pronto
     * (a nota aberta, uma transcrição), chamado [tituloTexto]; [funcao]: a função já escolhida.
     */
    class Pedido(
        val notas: List<Pair<String, String>> = emptyList(),
        val texto: String? = null,
        val tituloTexto: String? = null,
        val funcao: FuncaoIa? = null,
    )

    var aberto by mutableStateOf<Pedido?>(null)
}

/** A linha da aba IA que abre o assistente com as notas recentes. */
@Composable
fun AssistenteCartao(data: HomeData?) {
    val p = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(p.surface.toComposeColor())
            .border(1.dp, p.border.toComposeColor(), RoundedCornerShape(22.dp))
            .clickable {
                val notas = data?.byRecent.orEmpty().map { com.app.cadernodigital.core.util.DocumentKind.stripSuffix(it.entry.name) to it.entry.documentUri }
                AssistenteIa.aberto = AssistenteIa.Pedido(notas = notas)
            }.padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(42.dp).clip(CircleShape).background(Color(0x26A855F7)), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Memory, null, tint = Color(0xFFA855F7), modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.ia_cartao_titulo), color = p.text.toComposeColor(), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text(stringResource(R.string.ia_cartao_sub), color = p.textDim.toComposeColor(), fontSize = 12.sp)
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = p.textDim.toComposeColor())
    }
}

/**
 * O assistente com o modelo de linguagem do aparelho: importar o modelo, escolher o texto (nota
 * aberta, notas escolhidas ou texto colado) e a função; a resposta chega aos poucos. Flashcards e
 * simulados viram cartões que viram ao toque; o mapa mental vira uma árvore desenhada.
 */
@Composable
fun AssistenteScreen(ed: Editor, pedido: AssistenteIa.Pedido, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    val scope = rememberCoroutineScope()
    BackHandler(onBack = onClose)

    var versaoModelo by remember { mutableIntStateOf(0) }
    val modelo = remember(versaoModelo) { ModeloLocal.atual(ctx) }
    var copiando by remember { mutableStateOf<String?>(null) }
    var confirmarRemocao by remember { mutableStateOf(false) }

    val importar = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val nome = ModeloLocal.nomeDe(ctx, uri).orEmpty()
        if (ModeloLocal.EXTENSOES.none { nome.endsWith(it, ignoreCase = true) }) {
            ed.message = ctx.getString(R.string.ia_extensao_invalida)
            return@rememberLauncherForActivityResult
        }
        copiando = ""
        scope.launch {
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    ModeloLocal.importar(ctx, uri) { feito, total ->
                        val s = Formatter.formatShortFileSize(ctx, feito) + if (total > 0) " / " + Formatter.formatShortFileSize(ctx, total) else ""
                        scope.launch { copiando = s }
                    }
                }
            }
            copiando = null
            ed.message = ctx.getString(if (r.isSuccess) R.string.ia_importado else R.string.ia_importar_falhou)
            versaoModelo++
        }
    }

    var funcao by remember { mutableStateOf(pedido.funcao ?: FuncaoIa.RESUMIR) }
    var usarTexto by remember { mutableStateOf(pedido.texto != null) }
    var escolhidas by remember { mutableStateOf(if (pedido.texto == null) pedido.notas.take(1).map { it.second }.toSet() else emptySet()) }
    var colado by remember { mutableStateOf("") }
    var colar by remember { mutableStateOf(false) }
    var pergunta by remember { mutableStateOf("") }
    var saida by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }
    var gerando by remember { mutableStateOf(false) }
    var funcaoDaSaida by remember { mutableStateOf<FuncaoIa?>(null) }
    var fontes by remember { mutableStateOf<List<String>>(emptyList()) }
    var tarefa by remember { mutableStateOf<Job?>(null) }

    fun gerar() {
        if (modelo == null) {
            status = ctx.getString(R.string.ia_sem_modelo)
            return
        }
        if (funcao == FuncaoIa.PERGUNTAR && pergunta.isBlank()) {
            status = ctx.getString(R.string.ia_sem_pergunta)
            return
        }
        val alvo = funcao
        tarefa?.cancel()
        tarefa = scope.launch {
            gerando = true
            saida = ""
            fontes = emptyList()
            funcaoDaSaida = alvo
            status = ctx.getString(R.string.ia_lendo_notas)
            // Os textos de partida: (nome, texto).
            val textos = withContext(Dispatchers.IO) {
                buildList {
                    if (usarTexto && !pedido.texto.isNullOrBlank()) add((pedido.tituloTexto ?: "") to pedido.texto)
                    if (colar && colado.isNotBlank()) add(ctx.getString(R.string.ia_fonte_colar) to colado)
                    // "Pergunte às suas notas" sem nota escolhida procura em todas as recentes.
                    val uris = if (alvo == FuncaoIa.PERGUNTAR && escolhidas.isEmpty() && isEmpty()) pedido.notas.take(60).map { it.second } else escolhidas.toList()
                    for (u in uris) {
                        val nome = pedido.notas.firstOrNull { it.second == u }?.first ?: continue
                        val t = TextoDasNotas.ler(ctx, u)
                        if (t.isNotBlank()) add(nome to t)
                    }
                }
            }
            val prompt: String? = if (alvo == FuncaoIa.PERGUNTAR) {
                val trechos = PergunteNotas.escolher(pergunta, textos)
                fontes = trechos.mapIndexed { i, t -> "[${i + 1}] ${t.nota}" }
                if (trechos.isEmpty()) null else PergunteNotas.montarPrompt(pergunta, trechos)
            } else {
                val junto = textos.joinToString("\n\n") { it.second }
                if (junto.isBlank()) null else Prompts.para(alvo, junto)
            }
            if (prompt == null) {
                status = ctx.getString(if (alvo == FuncaoIa.PERGUNTAR && textos.isNotEmpty()) R.string.ia_nada_encontrado else R.string.ia_sem_texto)
                gerando = false
                return@launch
            }
            status = ctx.getString(R.string.ia_carregando)
            val r = runCatching {
                ModeloLocal.gerar(ctx, prompt) { parcial -> scope.launch { saida = parcial; status = null } }
            }
            r.onSuccess { saida = it; status = null }
                .onFailure { e -> if (e !is kotlinx.coroutines.CancellationException) status = ctx.getString(R.string.ia_falhou, e.message ?: e.javaClass.simpleName) }
            gerando = false
        }
    }

    Column(Modifier.fillMaxSize().background(p.bg.toComposeColor())) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onClose), contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.voz_voltar), tint = p.text.toComposeColor())
            }
            Spacer(Modifier.width(6.dp))
            Icon(Icons.Rounded.AutoAwesome, null, tint = Color(0xFFA855F7), modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.ia_titulo), color = p.text.toComposeColor(), fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.widthIn(max = 760.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Shield, null, tint = p.textDim.toComposeColor(), modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.ia_privado), color = p.textDim.toComposeColor(), fontSize = 13.sp)
                }

                // O modelo.
                CartaoVoz {
                    Text(stringResource(R.string.ia_modelo), color = p.text.toComposeColor(), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    if (modelo == null) {
                        Text(stringResource(R.string.ia_modelo_nenhum), color = p.text.toComposeColor(), fontSize = 14.sp)
                        Text(stringResource(R.string.ia_modelo_ajuda), color = p.textDim.toComposeColor(), fontSize = 13.sp)
                    } else {
                        Text("${modelo.nome} · ${Formatter.formatShortFileSize(ctx, modelo.bytes)}", color = p.text.toComposeColor(), fontSize = 14.sp)
                    }
                    copiando?.let { Text(stringResource(R.string.ia_importando, it), color = p.textDim.toComposeColor(), fontSize = 13.sp) }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pilula(stringResource(if (modelo == null) R.string.ia_importar else R.string.ia_trocar), Icons.Rounded.FileOpen, principal = modelo == null, ativo = copiando == null) {
                            importar.launch(arrayOf("*/*"))
                        }
                        if (modelo != null) Pilula(stringResource(R.string.ia_remover), ativo = copiando == null && !gerando) { confirmarRemocao = true }
                    }
                }

                // A função.
                Text(stringResource(R.string.ia_funcao), color = p.textDim.toComposeColor(), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (f in FuncaoIa.entries) Escolha(stringResource(nomeDa(f)), funcao == f) { funcao = f }
                }
                if (funcao == FuncaoIa.PERGUNTAR) {
                    OutlinedTextField(
                        pergunta, { pergunta = it }, Modifier.fillMaxWidth(), placeholder = { Text(stringResource(R.string.ia_pergunta_dica)) },
                        shape = RoundedCornerShape(18.dp), colors = camposCores(),
                    )
                }

                // De onde vem o texto.
                Text(stringResource(R.string.ia_fonte), color = p.textDim.toComposeColor(), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (pedido.texto != null) Escolha(stringResource(R.string.ia_fonte_nota, pedido.tituloTexto.orEmpty()), usarTexto) { usarTexto = !usarTexto }
                    Escolha(stringResource(R.string.ia_fonte_colar), colar) { colar = !colar }
                }
                if (colar) {
                    OutlinedTextField(
                        colado, { colado = it }, Modifier.fillMaxWidth().heightIn(min = 120.dp), placeholder = { Text(stringResource(R.string.ia_colar_dica)) },
                        shape = RoundedCornerShape(18.dp), colors = camposCores(),
                    )
                }
                if (pedido.notas.isNotEmpty()) {
                    Text(stringResource(R.string.ia_notas_escolhidas, escolhidas.size), color = p.textDim.toComposeColor(), fontSize = 13.sp)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        for ((nome, uri) in pedido.notas.take(24)) {
                            Escolha(nome, uri in escolhidas) { escolhidas = if (uri in escolhidas) escolhidas - uri else escolhidas + uri }
                        }
                    }
                }

                Pilula(stringResource(if (gerando) R.string.ia_gerando else R.string.ia_gerar), Icons.Rounded.AutoAwesome, principal = true, ativo = !gerando && copiando == null) { gerar() }
                status?.let { Text(it, color = p.textDim.toComposeColor(), fontSize = 13.sp) }

                if (saida.isNotEmpty()) Resultado(ed, funcaoDaSaida ?: funcao, saida, gerando, fontes)
                Text(stringResource(R.string.ia_creditos), color = p.textDim.toComposeColor(), fontSize = 11.sp)
            }
        }
    }

    if (confirmarRemocao) {
        AlertDialog(
            onDismissRequest = { confirmarRemocao = false },
            title = { Text(stringResource(R.string.ia_remover_pergunta)) },
            text = { Text(stringResource(R.string.ia_remover_texto, modelo?.nome.orEmpty())) },
            confirmButton = {
                TextButton(onClick = {
                    confirmarRemocao = false
                    scope.launch {
                        withContext(Dispatchers.IO) { ModeloLocal.remover(ctx) }
                        versaoModelo++
                    }
                }) { Text(stringResource(R.string.ia_remover)) }
            },
            dismissButton = { TextButton(onClick = { confirmarRemocao = false }) { Text(stringResource(R.string.voz_cancelar)) } },
        )
    }
}

private fun nomeDa(f: FuncaoIa): Int = when (f) {
    FuncaoIa.RESUMIR -> R.string.ia_resumir
    FuncaoIa.CORRIGIR -> R.string.ia_corrigir
    FuncaoIa.TOPICOS -> R.string.ia_topicos
    FuncaoIa.PERGUNTAR -> R.string.ia_perguntar
    FuncaoIa.FLASHCARDS -> R.string.ia_flashcards
    FuncaoIa.SIMULADO -> R.string.ia_simulado
    FuncaoIa.MAPA_MENTAL -> R.string.ia_mapa
}

@Composable
private fun camposCores() = LocalPalette.current.let { p ->
    OutlinedTextFieldDefaults.colors(
        focusedBorderColor = p.text.toComposeColor(), unfocusedBorderColor = p.border.toComposeColor(),
        focusedTextColor = p.text.toComposeColor(), unfocusedTextColor = p.text.toComposeColor(), cursorColor = p.text.toComposeColor(),
    )
}

@Composable
private fun Resultado(ed: Editor, funcao: FuncaoIa, saida: String, gerando: Boolean, fontes: List<String>) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    CartaoVoz(Modifier.animateContentSize()) {
        Text(stringResource(R.string.ia_resultado), color = p.text.toComposeColor(), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        val pronto = !gerando
        when {
            pronto && (funcao == FuncaoIa.FLASHCARDS || funcao == FuncaoIa.SIMULADO) -> {
                val cartoes = remember(saida) { Estudo.cartoes(saida) }
                if (cartoes.isEmpty()) {
                    Text(stringResource(R.string.ia_sem_cartoes), color = p.textDim.toComposeColor(), fontSize = 13.sp)
                    TextoSelecionavel(saida)
                } else {
                    Text(stringResource(R.string.ia_cartoes, cartoes.size), color = p.textDim.toComposeColor(), fontSize = 13.sp)
                    for (c in cartoes) CartaoVirar(c)
                }
            }
            pronto && funcao == FuncaoIa.MAPA_MENTAL -> {
                val raiz = remember(saida) { Estudo.mapaMental(saida, ctx.getString(R.string.ia_mapa)) }
                Box(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) { NoMapa(raiz, 0) }
            }
            else -> TextoSelecionavel(saida)
        }
        if (fontes.isNotEmpty()) Text(stringResource(R.string.ia_fontes, fontes.joinToString("  ")), color = p.textDim.toComposeColor(), fontSize = 12.sp)
        if (pronto) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Pilula(stringResource(R.string.ia_copiar), Icons.Rounded.ContentCopy) {
                    copiar(ctx, saida)
                    ed.message = ctx.getString(R.string.voz_copiado)
                }
                if (ed.noteOpen && !ed.canvasOpen) Pilula(stringResource(R.string.ia_inserir_nota), Icons.AutoMirrored.Rounded.NoteAdd) {
                    if (ed.vozInserirTexto(saida)) {
                        ed.message = ctx.getString(R.string.voz_inserido)
                        AssistenteIa.aberto = null
                    }
                }
            }
        }
    }
}

@Composable
private fun TextoSelecionavel(texto: String) {
    val p = LocalPalette.current
    SelectionContainer { Text(texto, color = p.text.toComposeColor(), fontSize = 15.sp, lineHeight = 22.sp) }
}

/** Um cartão de estudo: toque vira entre pergunta e resposta. */
@Composable
private fun CartaoVirar(c: Cartao) {
    val p = LocalPalette.current
    var virado by remember { mutableStateOf(false) }
    val giro by animateFloatAsState(if (virado) 180f else 0f, tween(380), label = "cartão")
    val frente = giro <= 90f
    Box(
        Modifier.fillMaxWidth().heightIn(min = 96.dp)
            .graphicsLayer { rotationY = giro; cameraDistance = 12f * density }
            .clip(RoundedCornerShape(20.dp))
            .background(if (frente) p.bg.toComposeColor() else p.text.toComposeColor())
            .border(1.dp, p.border.toComposeColor(), RoundedCornerShape(20.dp))
            .clickable { virado = !virado }.padding(16.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            if (frente) c.pergunta else c.resposta,
            color = if (frente) p.text.toComposeColor() else p.bg.toComposeColor(),
            fontSize = 15.sp, fontWeight = if (frente) FontWeight.SemiBold else FontWeight.Normal,
            // O verso aparece espelhado sem isto.
            modifier = Modifier.graphicsLayer { rotationY = if (frente) 0f else 180f },
        )
    }
}

private val coresMapa = listOf(Color(0xFFA855F7), Color(0xFF3B82F6), Color(0xFF10B981), Color(0xFFF59E0B), Color(0xFFEF4444))

/** Um nó do mapa mental e, abaixo e à direita, os filhos, ligados por linhas. */
@Composable
private fun NoMapa(no: No, nivel: Int) {
    val p = LocalPalette.current
    val cor = coresMapa[nivel % coresMapa.size]
    Column {
        Box(
            Modifier.clip(RoundedCornerShape(14.dp)).background(if (nivel == 0) cor else cor.copy(alpha = 0.14f))
                .border(1.dp, cor.copy(alpha = 0.6f), RoundedCornerShape(14.dp)).padding(horizontal = 12.dp, vertical = 7.dp),
        ) {
            Text(no.texto, color = if (nivel == 0) Color.White else p.text.toComposeColor(), fontSize = if (nivel == 0) 16.sp else 14.sp,
                fontWeight = if (nivel <= 1) FontWeight.SemiBold else FontWeight.Normal, modifier = Modifier.widthIn(max = 260.dp))
        }
        if (no.filhos.isNotEmpty()) {
            Row(Modifier.height(IntrinsicSize.Min)) {
                Spacer(Modifier.width(16.dp))
                Column(Modifier.padding(top = 4.dp)) {
                    no.filhos.forEachIndexed { i, filho ->
                        val ultimo = i == no.filhos.lastIndex
                        Row(Modifier.height(IntrinsicSize.Min)) {
                            // O traço que desce pela lateral e entra no filho.
                            Box(
                                Modifier.width(18.dp).fillMaxHeight().drawBehind {
                                    val c = cor.copy(alpha = 0.55f)
                                    val y = 18.dp.toPx()
                                    val w = 1.5.dp.toPx()
                                    drawLine(c, Offset(0f, 0f), Offset(0f, if (ultimo) y else size.height), w)
                                    drawLine(c, Offset(0f, y), Offset(size.width, y), w)
                                },
                            )
                            Column(Modifier.padding(top = 4.dp, bottom = 4.dp)) { NoMapa(filho, nivel + 1) }
                        }
                    }
                }
            }
        }
    }
}
