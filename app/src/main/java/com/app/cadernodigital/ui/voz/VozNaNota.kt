package com.app.cadernodigital.ui.voz

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.SystemClock
import android.speech.SpeechRecognizer
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Article
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CropFree
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.app.cadernodigital.R
import com.app.cadernodigital.core.geometry.Pt
import com.app.cadernodigital.core.geometry.Rect
import com.app.cadernodigital.core.voz.Aula
import com.app.cadernodigital.core.voz.DitadoInteligente
import com.app.cadernodigital.core.voz.Segmento
import com.app.cadernodigital.core.voz.Tempo
import com.app.cadernodigital.platform.voz.LeitorVoz
import com.app.cadernodigital.platform.voz.Reconhecedor
import com.app.cadernodigital.platform.voz.TranscricoesStore
import com.app.cadernodigital.ui.AudioRecording
import com.app.cadernodigital.ui.Editor
import com.app.cadernodigital.ui.ai.AssistenteIa
import com.app.cadernodigital.ui.ai.AssistenteScreen
import com.app.cadernodigital.ui.theme.LocalPalette
import com.app.cadernodigital.ui.theme.toComposeColor
import java.text.DateFormat
import java.util.Date
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Voz dentro da nota: o menu "Voz e IA" (aberto pela bolinha de atalhos), o player de leitura em
 * voz alta, a seleção de área, o ditado e a gravação de aula com transcrição ao vivo. O estado
 * fica aqui, fora da composição, para o ditado e a aula seguirem se o painel for recomposto.
 */
object VozNaNota {
    enum class Painel { NENHUM, MENU, LEITURA, AREA, DITADO, TRANSCRICOES }

    var painel by mutableStateOf(Painel.NENHUM)

    /** Abre o menu de voz (atalho da bolinha). */
    fun abrirMenu() {
        painel = Painel.MENU
    }

    // ---- Ditado ----
    internal var ditadoTexto by mutableStateOf("")
    internal var ditadoParcial by mutableStateOf("")
    internal var ditadoOuvindo by mutableStateOf(false)
    internal var ditadoComandos by mutableStateOf(true)
    internal var nivel by mutableFloatStateOf(0f)
    internal var aviso by mutableStateOf<String?>(null)
    private var ditador: Reconhecedor? = null

    internal fun iniciarDitado(ctx: Context) {
        if (!Reconhecedor.disponivel(ctx)) {
            aviso = ctx.getString(R.string.voz_sem_reconhecedor)
            return
        }
        pararAula()
        ditador?.parar()
        aviso = null
        ditador = Reconhecedor(
            ctx, continuo = true,
            aoParcial = { ditadoParcial = it },
            aoFinal = { falado ->
                val r = DitadoInteligente.aplicar(ditadoTexto, falado, ditadoComandos)
                ditadoTexto = r.texto
                if (r.parar) pararDitado()
            },
            aoErro = { codigo -> ditadoOuvindo = false; aviso = mensagemErro(ctx, codigo) },
            aoNivel = { nivel = it },
        ).also { it.iniciar() }
        ditadoOuvindo = true
    }

    internal fun pararDitado() {
        ditador?.parar()
        ditador = null
        ditadoOuvindo = false
        ditadoParcial = ""
        nivel = 0f
    }

    // ---- Aula ----
    internal var aula by mutableStateOf<Aula?>(null)
    internal var aulaPausada by mutableStateOf(false)
    internal var aulaParcial by mutableStateOf("")
    internal var aulaSegundos by mutableLongStateOf(0L)

    /** Quantas frases a aula tem (a lista em si não é observável). */
    internal var aulaFrases by mutableStateOf(0)
    private var aulaChave: String? = null
    private var aulaTituloNota = ""
    private var aulaAcumulado = 0L
    private var aulaDesde = 0L
    private var transcritor: Reconhecedor? = null
    private val gravador = Executors.newSingleThreadExecutor { r -> Thread(r, "transcricao").apply { isDaemon = true } }

    internal fun aulaMs(): Long = aulaAcumulado + if (aulaPausada || aula == null) 0L else SystemClock.elapsedRealtime() - aulaDesde

    internal fun iniciarAula(ctx: Context, ed: Editor) {
        if (!Reconhecedor.disponivel(ctx)) {
            aviso = ctx.getString(R.string.voz_sem_reconhecedor)
            return
        }
        pararDitado()
        aviso = null
        val nova = Aula(titulo = ctx.getString(R.string.voz_aula_titulo, DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date())))
        aula = nova
        aulaFrases = 0
        aulaChave = ed.recordingKey
        aulaTituloNota = ed.title
        aulaAcumulado = 0L
        aulaDesde = SystemClock.elapsedRealtime()
        aulaPausada = false
        ouvirAula(ctx)
    }

    private fun ouvirAula(ctx: Context) {
        transcritor?.parar()
        transcritor = Reconhecedor(
            ctx, continuo = true,
            aoParcial = { aulaParcial = it },
            aoFinal = { falado -> acrescentarNaAula(ctx, falado) },
            aoErro = { codigo -> aviso = mensagemErro(ctx, codigo); pausarAula() },
            aoNivel = { nivel = it },
        ).also { it.iniciar() }
    }

    private fun acrescentarNaAula(ctx: Context, falado: String) {
        val a = aula ?: return
        // Se a nota também está gravando áudio, a marca de tempo segue a gravação (para casar com a escrita).
        val gravando = AudioRecording.session
        val seg = if (gravando != null) Segmento(ms = gravando.elapsedMs(), texto = falado.trim(), gravacao = gravando.rid)
        else Segmento(ms = aulaMs(), texto = falado.trim())
        a.segmentos += seg
        a.lastModifiedAt = System.currentTimeMillis()
        aulaFrases = a.segmentos.size
        salvarAula(ctx)
    }

    private fun salvarAula(ctx: Context) {
        val a = aula ?: return
        val chave = aulaChave ?: return
        val titulo = aulaTituloNota
        // Uma cópia das frases: a lista segue crescendo na thread principal.
        val copia = Aula(a.uuid, a.lastModifiedAt, a.inicio, a.titulo, ArrayList(a.segmentos))
        val app = ctx.applicationContext
        gravador.execute {
            runCatching {
                val t = TranscricoesStore.ler(app, chave)
                t.tituloNota = titulo
                val i = t.aulas.indexOfFirst { it.uuid == copia.uuid }
                if (i >= 0) t.aulas[i] = copia else t.aulas += copia
                TranscricoesStore.salvar(app, t)
            }
        }
    }

    internal fun pausarAula() {
        if (aula == null || aulaPausada) return
        aulaAcumulado = aulaMs()
        aulaPausada = true
        transcritor?.parar()
        transcritor = null
        aulaParcial = ""
    }

    internal fun continuarAula(ctx: Context) {
        if (aula == null || !aulaPausada) return
        aviso = null
        aulaDesde = SystemClock.elapsedRealtime()
        aulaPausada = false
        ouvirAula(ctx)
    }

    /** Encerra a aula (a transcrição já está salva, frase a frase). */
    internal fun pararAula() {
        if (aula == null) return
        transcritor?.parar()
        transcritor = null
        aula = null
        aulaParcial = ""
        aulaPausada = false
        nivel = 0f
    }

    internal fun mensagemErro(ctx: Context, codigo: Int): String = when (codigo) {
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> ctx.getString(R.string.voz_mic_negado)
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER,
        13 /* ERROR_LANGUAGE_NOT_SUPPORTED */, 12 /* ERROR_LANGUAGE_UNAVAILABLE */ -> ctx.getString(R.string.voz_erro_rede)
        else -> ctx.getString(R.string.voz_erro_reconhecer, codigo)
    }

    /** A nota fechou: para o que usa o microfone ou a voz. */
    internal fun notaFechou() {
        pararDitado()
        pararAula()
        LeitorVoz.fechar()
        painel = Painel.NENHUM
    }
}

/**
 * Tudo de voz e do assistente desenhado por cima do app (chamado uma vez, na raiz da tela).
 */
@Composable
fun VozOverlay(ed: Editor) {
    val ctx = LocalContext.current
    // Pede o microfone e, se der, roda o que estava esperando.
    var aposPermissao by remember { mutableStateOf<(() -> Unit)?>(null) }
    val pedirMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        val acao = aposPermissao
        aposPermissao = null
        if (ok) acao?.invoke() else ed.message = ctx.getString(R.string.voz_mic_negado)
    }
    val comMic: (() -> Unit) -> Unit = { acao ->
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) acao()
        else {
            aposPermissao = acao
            pedirMic.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(ed.noteOpen) { if (!ed.noteOpen) VozNaNota.notaFechou() }

    if (ed.noteOpen) {
        val painel = VozNaNota.painel
        Box(Modifier.fillMaxSize()) {
            when (painel) {
                VozNaNota.Painel.MENU -> MenuVoz(ed, comMic)
                VozNaNota.Painel.AREA -> SelecaoDeArea(ed)
                VozNaNota.Painel.TRANSCRICOES -> TranscricoesScreen(ed) { VozNaNota.painel = VozNaNota.Painel.NENHUM }
                else -> Unit
            }
            // O player e o ditado ficam embaixo; a aula, num cartão pequeno em cima.
            AnimatedVisibility(
                painel == VozNaNota.Painel.LEITURA, Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically(spring(dampingRatio = 0.8f)) { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut(),
            ) { PlayerLeitura() }
            AnimatedVisibility(
                painel == VozNaNota.Painel.DITADO, Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically(spring(dampingRatio = 0.8f)) { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut(),
            ) { PainelDitado(ed, comMic) }
            AnimatedVisibility(
                VozNaNota.aula != null && painel != VozNaNota.Painel.TRANSCRICOES, Modifier.align(Alignment.TopEnd),
                enter = fadeIn(), exit = fadeOut(),
            ) { CartaoAula(comMic) }
        }
    }
    AssistenteIa.aberto?.let { pedido -> AssistenteScreen(ed, pedido) { AssistenteIa.aberto = null } }
}

@Composable
private fun MenuVoz(ed: Editor, comMic: (() -> Unit) -> Unit) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    val fechar = { VozNaNota.painel = VozNaNota.Painel.NENHUM }
    BackHandler(onBack = fechar)
    val lerFaixa: (IntRange) -> Unit = { faixa ->
        if (ed.canvasOpen) ed.message = ctx.getString(R.string.voz_so_paginas)
        else {
            VozNaNota.painel = VozNaNota.Painel.LEITURA
            ed.vozTexto(faixa, null) { texto -> LeitorVoz.ler(ctx, texto) }
        }
    }
    Box(
        Modifier.fillMaxSize().background(Color(0x33000000)).clickable(remember { MutableInteractionSource() }, indication = null, onClick = fechar),
        contentAlignment = Alignment.Center,
    ) {
        PainelFlutuante(Modifier.widthIn(max = 380.dp).fillMaxWidth().padding(horizontal = 16.dp).clickable(remember { MutableInteractionSource() }, indication = null) {}) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.RecordVoiceOver, null, tint = p.text.toComposeColor(), modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.voz_menu_titulo), color = p.text.toComposeColor(), fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                BotaoRedondo(Icons.Rounded.Close, stringResource(R.string.voz_fechar), tamanho = 36, onClick = fechar)
            }
            Spacer(Modifier.size(8.dp))
            val pagina = ed.vozPaginaAtual()
            ItemMenu(Icons.AutoMirrored.Rounded.VolumeUp, stringResource(R.string.voz_ler_pagina)) { lerFaixa(pagina..pagina) }
            ItemMenu(Icons.AutoMirrored.Rounded.Article, stringResource(R.string.voz_ler_daqui)) { lerFaixa(pagina..pagina + 29) }
            ItemMenu(Icons.Rounded.CropFree, stringResource(R.string.voz_ler_area)) {
                if (ed.canvasOpen) ed.message = ctx.getString(R.string.voz_so_paginas) else VozNaNota.painel = VozNaNota.Painel.AREA
            }
            ItemMenu(Icons.Rounded.Mic, stringResource(R.string.voz_ditado)) {
                if (ed.canvasOpen) ed.message = ctx.getString(R.string.voz_so_paginas)
                else comMic {
                    VozNaNota.painel = VozNaNota.Painel.DITADO
                    VozNaNota.iniciarDitado(ctx)
                }
            }
            ItemMenu(Icons.Rounded.School, stringResource(R.string.voz_gravar_aula)) {
                comMic {
                    VozNaNota.painel = VozNaNota.Painel.NENHUM
                    if (VozNaNota.aula == null) VozNaNota.iniciarAula(ctx, ed)
                    VozNaNota.aviso?.let { ed.message = it }
                }
            }
            ItemMenu(Icons.AutoMirrored.Rounded.Article, stringResource(R.string.voz_transcricoes)) { VozNaNota.painel = VozNaNota.Painel.TRANSCRICOES }
            ItemMenu(Icons.Rounded.AutoAwesome, stringResource(R.string.voz_assistente_nota)) {
                VozNaNota.painel = VozNaNota.Painel.NENHUM
                ed.vozTexto(0..Int.MAX_VALUE - 1, null) { texto ->
                    AssistenteIa.aberto = AssistenteIa.Pedido(texto = texto, tituloTexto = ed.title)
                }
            }
        }
    }
}

@Composable
private fun PlayerLeitura() {
    val p = LocalPalette.current
    val frases = LeitorVoz.frases
    val atual = LeitorVoz.atual
    val estado = LeitorVoz.estado
    val lista = rememberLazyListState()
    LaunchedEffect(atual, frases) { if (frases.isNotEmpty()) lista.animateScrollToItem(atual.coerceIn(0, frases.lastIndex)) }
    val fechar = {
        LeitorVoz.fechar()
        VozNaNota.painel = VozNaNota.Painel.NENHUM
    }
    PainelFlutuante(Modifier.navigationBarsPadding().padding(12.dp).widthIn(max = 620.dp).fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, tint = p.text.toComposeColor(), modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                when {
                    estado == LeitorVoz.Estado.PREPARANDO -> stringResource(R.string.voz_preparando)
                    frases.isEmpty() -> stringResource(R.string.voz_lendo_texto)
                    else -> stringResource(R.string.voz_frase_de, atual + 1, frases.size)
                },
                color = p.textDim.toComposeColor(), fontSize = 13.sp, modifier = Modifier.weight(1f),
            )
            BotaoRedondo(Icons.Rounded.Close, stringResource(R.string.voz_fechar), tamanho = 34, onClick = fechar)
        }
        LeitorVoz.aviso?.let { Text(it, color = p.textDim.toComposeColor(), fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp)) }
        // As frases, com a que está sendo lida em destaque; tocar numa frase pula para ela.
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 150.dp).padding(vertical = 8.dp), state = lista) {
            itemsIndexed(frases) { i, f ->
                val lida = i == atual
                Text(
                    f,
                    color = if (lida) p.text.toComposeColor() else p.textDim.toComposeColor(),
                    fontSize = if (lida) 16.sp else 14.sp,
                    fontWeight = if (lida) FontWeight.SemiBold else FontWeight.Normal,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                        .background(if (lida) p.text.toComposeColor().copy(alpha = 0.08f) else Color.Transparent)
                        .clickable { LeitorVoz.irPara(i) }.padding(horizontal = 8.dp, vertical = 5.dp),
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BotaoRedondo(Icons.Rounded.SkipPrevious, stringResource(R.string.voz_anterior), onClick = LeitorVoz::anterior)
            val tocando = estado == LeitorVoz.Estado.FALANDO
            BotaoRedondo(if (tocando) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, stringResource(if (tocando) R.string.voz_pausar else R.string.voz_tocar), principal = true, tamanho = 52) {
                if (tocando) LeitorVoz.pausar() else LeitorVoz.continuar()
            }
            BotaoRedondo(Icons.Rounded.SkipNext, stringResource(R.string.voz_proxima), onClick = LeitorVoz::proxima)
            Spacer(Modifier.width(6.dp))
            Column(Modifier.weight(1f)) {
                var v by remember { mutableFloatStateOf(LeitorVoz.velocidade) }
                Text(stringResource(R.string.voz_velocidade, "%.2f".format(v).trimEnd('0').trimEnd(',', '.')), color = p.textDim.toComposeColor(), fontSize = 12.sp)
                Slider(
                    v, { v = (it * 4).let(Math::round) / 4f }, valueRange = 0.5f..3f, steps = 9,
                    onValueChangeFinished = { LeitorVoz.mudarVelocidade(v) },
                    colors = SliderDefaults.colors(thumbColor = p.text.toComposeColor(), activeTrackColor = p.text.toComposeColor(), inactiveTrackColor = p.border.toComposeColor()),
                )
            }
        }
    }
}

/** Arrastar um retângulo sobre a página; ao soltar, lê só o texto que está dentro dele. */
@Composable
private fun SelecaoDeArea(ed: Editor) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    var inicio by remember { mutableStateOf<Offset?>(null) }
    var fim by remember { mutableStateOf<Offset?>(null) }
    var origem by remember { mutableStateOf(Offset.Zero) }
    val cancelar = { VozNaNota.painel = VozNaNota.Painel.NENHUM }
    BackHandler(onBack = cancelar)
    Box(
        Modifier.fillMaxSize().background(Color(0x14000000))
            .onGloballyPositioned { origem = it.positionInWindow() }
            .pointerInput(Unit) {
                detectDragGestures(
                onDragStart = { inicio = it; fim = it },
                onDragCancel = { inicio = null; fim = null },
                onDragEnd = {
                    val a = inicio
                    val b = fim
                    inicio = null
                    fim = null
                    if (a != null && b != null && abs(a.x - b.x) > 12 && abs(a.y - b.y) > 12) {
                        // Da janela para a área da nota: a tela da nota pode não começar no canto.
                        val loc = IntArray(2).also { ed.view.getLocationInWindow(it) }
                        fun vp(o: Offset) = Pt((o.x + origem.x - loc[0]).toDouble(), (o.y + origem.y - loc[1]).toDouble())
                        val c1 = ed.vozPontoNaPagina(vp(Offset(min(a.x, b.x), min(a.y, b.y))))
                        if (c1 != null) {
                            val c2 = ed.vozPontoNaPagina(vp(Offset(max(a.x, b.x), max(a.y, b.y))), c1.first)!!
                            val r = Rect(min(c1.second.x, c2.second.x), min(c1.second.y, c2.second.y), abs(c2.second.x - c1.second.x), abs(c2.second.y - c1.second.y))
                            VozNaNota.painel = VozNaNota.Painel.LEITURA
                            ed.vozTexto(c1.first..c1.first, r) { texto -> LeitorVoz.ler(ctx, texto) }
                        }
                    }
                },
                ) { c, _ -> c.consume(); fim = c.position }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val a = inicio
            val b = fim
            if (a != null && b != null) {
                val tl = Offset(min(a.x, b.x), min(a.y, b.y))
                val sz = Size(abs(a.x - b.x), abs(a.y - b.y))
                drawRect(Color(0x332F80ED), tl, sz)
                drawRect(Color(0xFF2F80ED), tl, sz, style = Stroke(2.dp.toPx()))
            }
        }
        Row(
            Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 16.dp).clip(CircleShape)
                .background(p.bg.toComposeColor()).padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.voz_area_dica), color = p.text.toComposeColor(), fontSize = 14.sp)
            Spacer(Modifier.width(10.dp))
            Pilula(stringResource(R.string.voz_cancelar), onClick = cancelar)
        }
    }
}

@Composable
private fun PainelDitado(ed: Editor, comMic: (() -> Unit) -> Unit) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    val ouvindo = VozNaNota.ditadoOuvindo
    val fechar = {
        VozNaNota.pararDitado()
        VozNaNota.ditadoTexto = ""
        VozNaNota.painel = VozNaNota.Painel.NENHUM
    }
    val pulso by animateFloatAsState(if (ouvindo) 1f + VozNaNota.nivel * 0.35f else 1f, spring(stiffness = Spring.StiffnessMediumLow), label = "pulso")
    val rolagem = rememberScrollState()
    LaunchedEffect(VozNaNota.ditadoTexto, VozNaNota.ditadoParcial) { rolagem.animateScrollTo(rolagem.maxValue) }
    PainelFlutuante(Modifier.navigationBarsPadding().padding(12.dp).widthIn(max = 620.dp).fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(46.dp).graphicsLayer { scaleX = pulso; scaleY = pulso }.clip(CircleShape)
                    .background(if (ouvindo) Color(0xFFE5484D) else p.surface.toComposeColor())
                    .clickable { if (ouvindo) VozNaNota.pararDitado() else comMic { VozNaNota.iniciarDitado(ctx) } },
                contentAlignment = Alignment.Center,
            ) {
                Icon(if (ouvindo) Icons.Rounded.Mic else Icons.Rounded.MicOff, stringResource(if (ouvindo) R.string.voz_pausar else R.string.voz_retomar),
                    tint = if (ouvindo) Color.White else p.text.toComposeColor(), modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.width(12.dp))
            Text(stringResource(if (ouvindo) R.string.voz_ditado_ouvindo else R.string.voz_ditado_pausado), color = p.text.toComposeColor(), fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            BotaoRedondo(Icons.Rounded.Close, stringResource(R.string.voz_fechar), tamanho = 34, onClick = fechar)
        }
        VozNaNota.aviso?.let { Text(it, color = Color(0xFFE5484D), fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp)) }
        Box(
            Modifier.fillMaxWidth().padding(vertical = 10.dp).heightIn(min = 60.dp, max = 160.dp).clip(RoundedCornerShape(16.dp))
                .background(p.surface.toComposeColor()).verticalScroll(rolagem).padding(12.dp),
        ) {
            val texto = VozNaNota.ditadoTexto
            val parcial = VozNaNota.ditadoParcial
            if (texto.isEmpty() && parcial.isEmpty()) Text(stringResource(R.string.voz_ditado_vazio), color = p.textDim.toComposeColor(), fontSize = 14.sp)
            else Text(
                androidx.compose.ui.text.buildAnnotatedString {
                    append(texto)
                    if (parcial.isNotEmpty()) {
                        pushStyle(androidx.compose.ui.text.SpanStyle(color = p.textDim.toComposeColor()))
                        append(if (texto.isEmpty() || texto.endsWith("\n")) parcial else " $parcial")
                        pop()
                    }
                },
                color = p.text.toComposeColor(), fontSize = 15.sp,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.voz_ditado_comandos), color = p.text.toComposeColor(), fontSize = 14.sp, modifier = Modifier.weight(1f))
            Switch(VozNaNota.ditadoComandos, { VozNaNota.ditadoComandos = it }, colors = SwitchDefaults.colors(
                checkedTrackColor = p.text.toComposeColor(), checkedThumbColor = p.bg.toComposeColor(), checkedBorderColor = p.text.toComposeColor(),
            ))
        }
        if (VozNaNota.ditadoComandos) Text(stringResource(R.string.voz_ditado_ajuda), color = p.textDim.toComposeColor(), fontSize = 12.sp)
        Spacer(Modifier.size(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Pilula(stringResource(R.string.voz_inserir), principal = true, ativo = VozNaNota.ditadoTexto.isNotBlank()) {
                if (ed.vozInserirTexto(VozNaNota.ditadoTexto)) {
                    ed.message = ctx.getString(R.string.voz_inserido)
                    VozNaNota.ditadoTexto = ""
                }
            }
            Pilula(stringResource(R.string.voz_limpar), ativo = VozNaNota.ditadoTexto.isNotEmpty()) { VozNaNota.ditadoTexto = "" }
        }
    }
}

/** O cartão da aula sendo gravada: tempo, a última frase ouvida e os controles. */
@Composable
private fun CartaoAula(comMic: (() -> Unit) -> Unit) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    val aula = VozNaNota.aula ?: return
    LaunchedEffect(aula, VozNaNota.aulaPausada) {
        while (true) {
            VozNaNota.aulaSegundos = VozNaNota.aulaMs() / 1000
            kotlinx.coroutines.delay(500)
        }
    }
    PainelFlutuante(Modifier.statusBarsPadding().padding(top = 64.dp, end = 12.dp, start = 12.dp).widthIn(max = 340.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val pisca by animateFloatAsState(if (VozNaNota.aulaPausada) 0.3f else 1f, label = "aula")
            Box(Modifier.size(10.dp).graphicsLayer { alpha = pisca }.clip(CircleShape).background(Color(0xFFE5484D)))
            Spacer(Modifier.width(8.dp))
            Text(
                stringResource(if (VozNaNota.aulaPausada) R.string.voz_aula_pausada else R.string.voz_aula_gravando) + "  " + Tempo.formatar(VozNaNota.aulaSegundos * 1000),
                color = p.text.toComposeColor(), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f),
            )
        }
        val ultima = VozNaNota.aulaParcial.ifEmpty { if (VozNaNota.aulaFrases > 0) aula.segmentos.last().texto else "" }
        Text(
            ultima.ifEmpty { stringResource(R.string.voz_aula_vazia) },
            color = if (ultima.isEmpty() || VozNaNota.aulaParcial.isNotEmpty()) p.textDim.toComposeColor() else p.text.toComposeColor(),
            fontSize = 13.sp, maxLines = 3, modifier = Modifier.padding(vertical = 8.dp),
        )
        if (AudioRecording.session != null) Text(stringResource(R.string.voz_aula_com_gravacao), color = p.textDim.toComposeColor(), fontSize = 11.sp)
        VozNaNota.aviso?.let { Text(it, color = Color(0xFFE5484D), fontSize = 12.sp) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (VozNaNota.aulaPausada) BotaoRedondo(Icons.Rounded.PlayArrow, stringResource(R.string.voz_retomar), tamanho = 38) { comMic { VozNaNota.continuarAula(ctx) } }
            else BotaoRedondo(Icons.Rounded.Pause, stringResource(R.string.voz_pausar), tamanho = 38) { VozNaNota.pausarAula() }
            BotaoRedondo(Icons.Rounded.Stop, stringResource(R.string.voz_aula_encerrar), tamanho = 38) {
                VozNaNota.pararAula()
                android.widget.Toast.makeText(ctx, ctx.getString(R.string.voz_aula_salva), android.widget.Toast.LENGTH_SHORT).show()
            }
            Pilula(stringResource(R.string.voz_aula_ver)) { VozNaNota.painel = VozNaNota.Painel.TRANSCRICOES }
        }
    }
}
