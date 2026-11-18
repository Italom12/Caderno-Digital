package com.app.cadernodigital.ui.matematica

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.cadernodigital.R
import com.app.cadernodigital.core.geometry.Pt
import com.app.cadernodigital.core.geometry.Rect
import com.app.cadernodigital.core.matematica.Angulo
import com.app.cadernodigital.core.matematica.ErroMat
import com.app.cadernodigital.core.matematica.Passo
import com.app.cadernodigital.core.matematica.PassoCardano
import com.app.cadernodigital.core.matematica.PassoDenominador
import com.app.cadernodigital.core.matematica.PassoDescartada
import com.app.cadernodigital.core.matematica.PassoDeterminante
import com.app.cadernodigital.core.matematica.PassoDivisao
import com.app.cadernodigital.core.matematica.PassoRaizRacional
import com.app.cadernodigital.core.matematica.PassoSistema
import com.app.cadernodigital.core.matematica.PassoSistemaSemUnica
import com.app.cadernodigital.core.matematica.PassoValor
import com.app.cadernodigital.core.matematica.Solucao
import com.app.cadernodigital.core.matematica.Solucionador
import com.app.cadernodigital.core.matematica.TipoErro
import com.app.cadernodigital.core.matematica.TipoOperacao
import com.app.cadernodigital.core.matematica.TipoSolucao
import com.app.cadernodigital.platform.MathRendering
import com.app.cadernodigital.ui.AlertDialog
import com.app.cadernodigital.ui.Editor
import com.app.cadernodigital.ui.theme.LocalPalette
import com.app.cadernodigital.ui.theme.toComposeColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/** Onde o resultado vai: a nota de [editor], a página [pageIndex], logo abaixo de [bounds] (espaço da página). */
class AlvoMat(
    val editor: Editor,
    val pageIndex: Int,
    val bounds: Rect?,
    val texto: String,
    /** Reedição: a fórmula (imagem) a trocar pela nova, no mesmo lugar. */
    val substituir: com.app.cadernodigital.core.model.ImageItem? = null,
)

/**
 * O solucionador de matemática e o editor de fórmulas LaTeX (seções 4 e 10 da especificação).
 * Abertos pelo menu Inserir, pela IA da seleção do laço ou da página; o [MatematicaHost] de cada
 * painel mostra o diálogo do seu editor.
 */
object Matematica {
    var solucionador by mutableStateOf<AlvoMat?>(null)
    var formula by mutableStateOf<AlvoMat?>(null)

    fun abrirSolucionador(editor: Editor, pageIndex: Int = editor.state.currentPageIndex(), bounds: Rect? = null, texto: String = "") {
        solucionador = AlvoMat(editor, pageIndex, bounds, texto.trim())
    }

    fun abrirFormula(editor: Editor, latex: String = "", pageIndex: Int = editor.state.currentPageIndex(), bounds: Rect? = null) {
        formula = AlvoMat(editor, pageIndex, bounds, latex)
    }

    /** Um toque de dedo em [local] da página: numa fórmula inserida como imagem, reabre o editor com o LaTeX dela. */
    fun tocarFormula(editor: Editor, pageIndex: Int, items: List<com.app.cadernodigital.core.model.CanvasItem>, local: Pt): Boolean {
        val img = items.lastOrNull { it is com.app.cadernodigital.core.model.ImageItem && it.latex != null && it.contains(local) }
            as? com.app.cadernodigital.core.model.ImageItem ?: return false
        if (img.locked) return false
        formula = AlvoMat(editor, pageIndex, img.bounds(), img.latex.orEmpty(), substituir = img)
        return true
    }

    /** Tamanho (pt) da fórmula que entra como imagem. */
    private const val TAMANHO_PT = 16.0

    /** O bitmap da fórmula sai a 3 px por px da página (a escala de exportação do [MathRendering]). */
    private const val ESCALA_BITMAP = 3.0

    /**
     * Põe [latex] na página: dentro do texto digitado, onde está o cursor, se ele estiver aberto (fica
     * uma fórmula de verdade, editável); senão como imagem logo abaixo de [AlvoMat.bounds].
     */
    suspend fun inserirFormula(alvo: AlvoMat, latex: String): Boolean {
        val ed = alvo.editor
        if (ed.flowEditingActive && alvo.substituir == null) {
            ed.flowInsertMath(latex)
            return true
        }
        val cor = ed.flowDefaultColor()
        val png = withContext(Dispatchers.Default) {
            MathRendering.formulaBitmap(latex, TAMANHO_PT, cor, true)?.first?.let { bmp ->
                ByteArrayOutputStream().also { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
            }
        } ?: return false
        val antiga = alvo.substituir
        val nova = if (antiga != null) ed.replaceImageWith(antiga, png, 1.0 / ESCALA_BITMAP) else ed.insertImageAt(png, pontoAbaixo(alvo), 1.0 / ESCALA_BITMAP)
        nova?.latex = latex
        return nova != null
    }

    /** Vive mais que o diálogo, que fecha antes de a fórmula ser desenhada. */
    private val escopo = kotlinx.coroutines.MainScope()

    /** [inserirFormula] depois de o diálogo fechar, avisando no fim com [ok] ou [falhou]. */
    fun inserirFormulaDepois(alvo: AlvoMat, latex: String, ok: String, falhou: String) {
        escopo.launch { alvo.editor.say(if (inserirFormula(alvo, latex)) ok else falhou) }
    }

    /** Logo abaixo da seleção, no espaço do conteúdo; null põe no meio da página atual. */
    private fun pontoAbaixo(alvo: AlvoMat): Pt? {
        val b = alvo.bounds ?: return null
        val ed = alvo.editor
        val pr = ed.state.pageRects.getOrNull(alvo.pageIndex) ?: return null
        val page = ed.state.document.pages.getOrNull(alvo.pageIndex) ?: return null
        val cover = ed.state.footprint(page)
        return Pt(b.center.x + pr.left - cover.left, b.bottom + 48.0 + pr.top - cover.top)
    }
}

/** Os diálogos de matemática do painel de [editor]. */
@Composable
fun MatematicaHost(editor: Editor) {
    Matematica.solucionador?.takeIf { it.editor === editor }?.let { SolucionadorDialog(it) { Matematica.solucionador = null } }
    Matematica.formula?.takeIf { it.editor === editor }?.let { FormulaDialog(it) { Matematica.formula = null } }
}

// ---------------- solucionador ----------------

private sealed interface Estado {
    data object Vazio : Estado
    class Ok(val s: Solucao) : Estado
    class Erro(val e: ErroMat) : Estado
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SolucionadorDialog(alvo: AlvoMat, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val palette = LocalPalette.current
    val clipboard = LocalClipboardManager.current
    var campo by remember { mutableStateOf(TextFieldValue(alvo.texto, TextRange(alvo.texto.length))) }
    var angulo by remember { mutableStateOf(Angulo.GRAUS) }
    // Resolve a cada letra: o avaliador é instantâneo.
    val estado = remember(campo.text, angulo) {
        if (campo.text.isBlank()) Estado.Vazio
        else runCatching { Estado.Ok(Solucionador.resolver(campo.text, angulo)) }
            .getOrElse { if (it is ErroMat) Estado.Erro(it) else Estado.Erro(ErroMat(TipoErro.SINTAXE)) }
    }
    val ok = (estado as? Estado.Ok)?.s
    val inseridoMsg = stringResource(R.string.mat_inserido)
    val falhouMsg = stringResource(R.string.mat_formula_falhou)

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.mat_resolver_titulo)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()).animateContentSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = campo,
                    onValueChange = { campo = it },
                    label = { Text(stringResource(R.string.mat_campo)) },
                    placeholder = { Text(stringResource(R.string.mat_campo_exemplo), fontSize = 13.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (tecla in TECLAS) Pilula(tecla.first) { campo = inserir(campo, tecla.second) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Pilula(stringResource(R.string.mat_graus), ativo = angulo == Angulo.GRAUS) { angulo = Angulo.GRAUS }
                    Pilula(stringResource(R.string.mat_radianos), ativo = angulo == Angulo.RADIANOS) { angulo = Angulo.RADIANOS }
                }
                when (estado) {
                    Estado.Vazio -> Text(stringResource(R.string.mat_dica), color = palette.textDim.toComposeColor(), fontSize = 13.sp)
                    is Estado.Erro -> Text(mensagemErro(ctx, estado.e), color = palette.textDim.toComposeColor(), fontSize = 14.sp)
                    is Estado.Ok -> Resultado(estado.s, ctx) {
                        clipboard.setText(AnnotatedString(textoParaInserir(ctx, estado.s)))
                        alvo.editor.say(ctx.getString(R.string.mat_copiado))
                    }
                }
            }
        },
        confirmButton = {
            Row {
                TextButton(enabled = ok != null, onClick = {
                    val s = ok ?: return@TextButton
                    alvo.editor.aiInsertText(textoParaInserir(ctx, s), alvo.pageIndex, alvo.bounds)
                    alvo.editor.say(inseridoMsg)
                    onClose()
                }) { Text(stringResource(R.string.mat_inserir_texto)) }
                TextButton(enabled = ok != null, onClick = {
                    val s = ok ?: return@TextButton
                    onClose()
                    Matematica.inserirFormulaDepois(alvo, s.latex, inseridoMsg, falhouMsg)
                }) { Text(stringResource(R.string.mat_inserir_formula)) }
            }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.mat_fechar)) } },
    )
}

/** As teclas rápidas: o que mostram e o que escrevem. */
private val TECLAS = listOf(
    "x" to "x", "x²" to "²", "√" to "√", "π" to "π", "(" to "(", ")" to ")",
    "×" to " × ", "÷" to " ÷ ", "^" to "^", "%" to "%", "=" to " = ",
)

private fun inserir(v: TextFieldValue, s: String): TextFieldValue {
    val ini = minOf(v.selection.start, v.selection.end)
    val fim = maxOf(v.selection.start, v.selection.end)
    val novo = v.text.substring(0, ini) + s + v.text.substring(fim)
    return TextFieldValue(novo, TextRange(ini + s.length))
}

@Composable
private fun Pilula(rotulo: String, ativo: Boolean = false, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(if (ativo) palette.accent.toComposeColor() else palette.surface.toComposeColor())
            .border(1.dp, palette.border.toComposeColor(), RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(rotulo, fontSize = 14.sp, color = if (ativo) palette.bg.toComposeColor() else palette.text.toComposeColor())
    }
}

@Composable
private fun Resultado(s: Solucao, ctx: Context, onCopiar: () -> Unit) {
    val palette = LocalPalette.current
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .border(1.dp, palette.border.toComposeColor(), RoundedCornerShape(20.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(s.enunciado, color = palette.textDim.toComposeColor(), fontSize = 14.sp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(resposta(ctx, s), color = palette.text.toComposeColor(), fontSize = 22.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            TextButton(onClick = onCopiar) { Text(stringResource(R.string.mat_copiar)) }
        }
        val linhas = s.passos.flatMap { passoTexto(ctx, it) }
        if (linhas.isNotEmpty()) {
            Text(stringResource(R.string.mat_passo_a_passo), color = palette.text.toComposeColor(), fontSize = 14.sp, fontWeight = FontWeight.Medium)
            linhas.forEachIndexed { i, l ->
                Text("${i + 1}. $l", color = palette.text.toComposeColor(), fontSize = 14.sp)
            }
        }
    }
}

/** A resposta em uma linha, em pt-BR. */
internal fun resposta(ctx: Context, s: Solucao): String = when (s.tipo) {
    TipoSolucao.CONTA -> s.valorFracao?.let { ctx.getString(R.string.mat_resp_fracao, s.valorTexto, it) }
        ?: ctx.getString(R.string.mat_resp_conta, s.valorTexto)
    TipoSolucao.VERDADEIRO -> ctx.getString(R.string.mat_resp_verdadeiro, s.valorTexto)
    TipoSolucao.FALSO -> ctx.getString(R.string.mat_resp_falso)
    TipoSolucao.PRIMEIRO_GRAU, TipoSolucao.SEGUNDO_GRAU, TipoSolucao.TERCEIRO_GRAU -> {
        val r = s.raizesTexto
        val base = when (r.size) {
            0 -> ctx.getString(R.string.mat_resp_impossivel)
            1 -> ctx.getString(R.string.mat_resp_x, r[0])
            2 -> ctx.getString(R.string.mat_resp_x1x2, r[0], r[1])
            else -> r.mapIndexed { i, v -> "x${"₁₂₃₄₅₆".getOrElse(i) { ' ' }} = $v" }.joinToString("   ·   ")
        }
        if (s.aproximado) ctx.getString(R.string.acab_mat_aproximado, base) else base
    }
    TipoSolucao.SISTEMA -> s.nomes.indices.joinToString("   ·   ") { "${s.nomes[it]} = ${s.raizesTexto[it]}" }
    TipoSolucao.SISTEMA_IMPOSSIVEL -> ctx.getString(R.string.acab_mat_sist_impossivel)
    TipoSolucao.SISTEMA_INDETERMINADO -> ctx.getString(R.string.acab_mat_sist_indeterminado)
    TipoSolucao.SEM_RAIZ_REAL -> ctx.getString(R.string.mat_resp_sem_raiz)
    TipoSolucao.IDENTIDADE -> ctx.getString(R.string.mat_resp_identidade)
    TipoSolucao.IMPOSSIVEL -> ctx.getString(R.string.mat_resp_impossivel)
}

/** O que vai para a página como texto: a conta e a resposta. */
internal fun textoParaInserir(ctx: Context, s: Solucao): String = when (s.tipo) {
    TipoSolucao.CONTA -> ctx.getString(R.string.mat_texto_conta, s.enunciado, s.valorTexto)
    else -> ctx.getString(R.string.mat_texto_equacao, s.enunciado, resposta(ctx, s))
}

private fun nomeOperacao(ctx: Context, t: TipoOperacao): String = ctx.getString(
    when (t) {
        TipoOperacao.SOMA -> R.string.mat_op_soma
        TipoOperacao.SUBTRACAO -> R.string.mat_op_subtracao
        TipoOperacao.MULTIPLICACAO -> R.string.mat_op_multiplicacao
        TipoOperacao.DIVISAO -> R.string.mat_op_divisao
        TipoOperacao.POTENCIA -> R.string.mat_op_potencia
        TipoOperacao.RAIZ -> R.string.mat_op_raiz
        TipoOperacao.FUNCAO -> R.string.mat_op_funcao
        TipoOperacao.PORCENTAGEM -> R.string.mat_op_porcentagem
        TipoOperacao.FATORIAL -> R.string.mat_op_fatorial
        TipoOperacao.CONSTANTE -> R.string.mat_op_constante
        TipoOperacao.SINAL -> R.string.mat_op_sinal
    },
)

/** Cada passo vira uma ou duas linhas explicadas. */
internal fun passoTexto(ctx: Context, p: Passo): List<String> = when (p) {
    is Passo.Operacao -> buildList {
        add(ctx.getString(R.string.mat_passo_operacao, nomeOperacao(ctx, p.tipo), p.conta))
        // "Fica: 14" repetiria a resposta; só mostra quando ainda sobra conta.
        if (!p.conta.endsWith("= ${p.depois}")) add(ctx.getString(R.string.mat_passo_fica, p.depois))
    }
    is Passo.IgualarAZero -> listOf(ctx.getString(R.string.mat_passo_igualar, p.equacao))
    is Passo.FormaGeral -> listOf(
        ctx.getString(
            when (p.grau) { 0 -> R.string.mat_passo_forma0; 1 -> R.string.mat_passo_forma1; 2 -> R.string.mat_passo_forma2; else -> R.string.acab_mat_forma3 },
            p.equacao,
        ),
    )
    is Passo.Isolar -> listOf(ctx.getString(R.string.mat_passo_isolar, p.equacao))
    is Passo.Dividir -> listOf(ctx.getString(R.string.mat_passo_dividir, p.conta, p.valor))
    is Passo.Coeficientes -> listOf(ctx.getString(R.string.mat_passo_coef, p.a, p.b, p.c))
    is Passo.Delta -> listOf(ctx.getString(R.string.mat_passo_delta, p.conta, p.valor))
    is Passo.DeltaNegativo -> listOf(ctx.getString(R.string.mat_passo_delta_neg, p.complexas))
    is Passo.RaizDupla -> listOf(ctx.getString(R.string.mat_passo_raiz_dupla, p.conta, p.valor))
    is Passo.Bhaskara -> listOf(ctx.getString(R.string.mat_passo_bhaskara, p.formula))
    is Passo.Raiz -> listOf(ctx.getString(R.string.mat_passo_raiz, if (p.indice == 1) "₁" else "₂", p.conta, p.valor))
    Passo.Identidade -> listOf(ctx.getString(R.string.mat_passo_identidade))
    Passo.Impossivel -> listOf(ctx.getString(R.string.mat_passo_impossivel))
    is PassoSistema -> listOf(ctx.getString(R.string.acab_mat_sistema, p.linhas.joinToString("; ")))
    is PassoDeterminante -> listOf(ctx.getString(R.string.acab_mat_det, p.nome, p.conta, p.valor))
    is PassoValor -> listOf(ctx.getString(R.string.acab_mat_valor, p.nome, p.conta, p.valor))
    is PassoSistemaSemUnica -> listOf(ctx.getString(if (p.impossivel) R.string.acab_mat_sist_impossivel else R.string.acab_mat_sist_indeterminado))
    is PassoRaizRacional -> listOf(ctx.getString(R.string.acab_mat_raiz_racional, p.raiz))
    is PassoDivisao -> listOf(ctx.getString(R.string.acab_mat_divisao, p.raiz, p.quociente))
    is PassoCardano -> listOf(ctx.getString(R.string.acab_mat_cardano, p.p, p.q, p.discriminante), ctx.getString(R.string.acab_mat_cardano_raizes, p.raizes))
    is PassoDenominador -> listOf(ctx.getString(R.string.acab_mat_denominador, p.condicoes, p.equacao))
    is PassoDescartada -> listOf(ctx.getString(R.string.acab_mat_descartada, p.valor))
}

internal fun mensagemErro(ctx: Context, e: ErroMat): String = when (e.tipo) {
    TipoErro.VAZIA -> ctx.getString(R.string.mat_erro_vazia)
    TipoErro.SINTAXE -> e.trecho?.let { ctx.getString(R.string.mat_erro_sintaxe_em, it) } ?: ctx.getString(R.string.mat_erro_sintaxe)
    TipoErro.PARENTESES -> ctx.getString(R.string.mat_erro_parenteses)
    TipoErro.DESCONHECIDO -> ctx.getString(R.string.mat_erro_desconhecido, e.trecho.orEmpty())
    TipoErro.DIVISAO_POR_ZERO -> ctx.getString(R.string.mat_erro_div_zero)
    TipoErro.RAIZ_NEGATIVA -> ctx.getString(R.string.mat_erro_raiz_negativa)
    TipoErro.LOG_INVALIDO -> ctx.getString(R.string.mat_erro_log)
    TipoErro.FORA_DO_DOMINIO -> ctx.getString(R.string.mat_erro_dominio)
    TipoErro.FATORIAL_INVALIDO -> ctx.getString(R.string.mat_erro_fatorial)
    TipoErro.MUITO_GRANDE -> ctx.getString(R.string.mat_erro_grande)
    TipoErro.GRAU_ALTO -> ctx.getString(R.string.acab_mat_erro_grau)
    TipoErro.NAO_POLINOMIAL -> ctx.getString(R.string.acab_mat_erro_nao_polinomial)
    TipoErro.VARIOS_IGUAIS -> ctx.getString(R.string.mat_erro_iguais)
}

// ---------------- fórmula LaTeX ----------------

/** Atalhos de LaTeX: o rótulo e o trecho que entra no cursor. */
private val SIMBOLOS = listOf(
    "a/b" to "\\frac{a}{b}", "√" to "\\sqrt{x}", "ⁿ√" to "\\sqrt[n]{x}", "x²" to "^{2}", "xᵢ" to "_{i}",
    "Σ" to "\\sum_{i=1}^{n}", "∫" to "\\int_{a}^{b}", "lim" to "\\lim_{x \\to 0}",
    "π" to "\\pi", "α" to "\\alpha", "β" to "\\beta", "θ" to "\\theta", "Δ" to "\\Delta",
    "±" to "\\pm", "·" to "\\cdot", "≤" to "\\leq", "≥" to "\\geq", "≠" to "\\neq", "∞" to "\\infty", "→" to "\\to",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FormulaDialog(alvo: AlvoMat, onClose: () -> Unit) {
    val palette = LocalPalette.current
    var campo by remember { mutableStateOf(TextFieldValue(alvo.texto, TextRange(alvo.texto.length))) }
    var previa by remember { mutableStateOf<ImageBitmap?>(null) }
    var falhou by remember { mutableStateOf(false) }
    val corTexto = palette.text
    val inseridoMsg = stringResource(R.string.mat_inserido)
    val falhouMsg = stringResource(R.string.mat_formula_falhou)

    // A prévia é desenhada fora da tela principal, um pouco depois da última letra.
    LaunchedEffect(campo.text, corTexto) {
        val latex = campo.text.trim()
        if (latex.isEmpty()) { previa = null; falhou = false; return@LaunchedEffect }
        delay(250)
        val bmp = withContext(Dispatchers.Default) { MathRendering.formulaBitmap(latex, 14.0, corTexto, true)?.first }
        previa = bmp?.asImageBitmap()
        falhou = bmp == null
    }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.mat_formula_titulo)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = campo,
                    onValueChange = { campo = it },
                    label = { Text(stringResource(R.string.mat_formula_campo)) },
                    placeholder = { Text(stringResource(R.string.mat_formula_exemplo), fontSize = 13.sp) },
                    textStyle = androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.Monospace, fontSize = 15.sp, color = palette.text.toComposeColor()),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for ((rotulo, trecho) in SIMBOLOS) Pilula(rotulo) { campo = inserir(campo, trecho) }
                }
                Text(stringResource(R.string.mat_formula_previa), color = palette.textDim.toComposeColor(), fontSize = 13.sp)
                Box(
                    Modifier.fillMaxWidth().heightIn(min = 64.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .border(1.dp, palette.border.toComposeColor(), RoundedCornerShape(20.dp))
                        .padding(12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val img = previa
                    when {
                        img != null -> Image(img, null, contentScale = ContentScale.Fit, modifier = Modifier.heightIn(max = 140.dp))
                        falhou -> Text(stringResource(R.string.mat_formula_erro), color = palette.textDim.toComposeColor(), fontSize = 13.sp)
                        else -> Text(stringResource(R.string.mat_formula_vazia), color = palette.textDim.toComposeColor(), fontSize = 13.sp)
                    }
                }
                Text(stringResource(R.string.mat_formula_dica), color = palette.textDim.toComposeColor(), fontSize = 12.sp)
            }
        },
        confirmButton = {
            TextButton(enabled = campo.text.isNotBlank() && !falhou, onClick = {
                val latex = campo.text.trim()
                onClose()
                Matematica.inserirFormulaDepois(alvo, latex, inseridoMsg, falhouMsg)
            }) { Text(stringResource(if (alvo.substituir != null) R.string.acab_mat_formula_atualizar else R.string.mat_formula_inserir)) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.mat_fechar)) } },
    )
}
