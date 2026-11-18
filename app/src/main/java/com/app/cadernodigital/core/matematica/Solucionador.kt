package com.app.cadernodigital.core.matematica

import kotlin.math.abs
import kotlin.math.sqrt

/** Que conta foi feita num passo de uma expressão; a tela dá o nome dela em pt-BR. */
enum class TipoOperacao { SOMA, SUBTRACAO, MULTIPLICACAO, DIVISAO, POTENCIA, RAIZ, FUNCAO, PORCENTAGEM, FATORIAL, CONSTANTE, SINAL }

/**
 * Um passo da resolução, com as contas já escritas (números em pt-BR). A frase que explica
 * cada passo fica na tela, nos recursos de texto; aqui só a matemática.
 */
sealed interface Passo {
    /** Uma operação: [conta] ("3 × 4 = 12") e como a expressão ficou depois dela ([depois]). */
    data class Operacao(val tipo: TipoOperacao, val conta: String, val depois: String) : Passo

    /** Sem "=", a expressão com x é igualada a zero. */
    data class IgualarAZero(val equacao: String) : Passo

    /** Tudo passado para o lado esquerdo e os termos juntados: [equacao] já na forma geral. */
    data class FormaGeral(val grau: Int, val equacao: String) : Passo

    /** 1º grau: o número passa para o outro lado com o sinal trocado. */
    data class Isolar(val equacao: String) : Passo

    /** 1º grau: divide pelo número que multiplica o x. */
    data class Dividir(val conta: String, val valor: String) : Passo

    /** 2º grau: os coeficientes a, b e c. */
    data class Coeficientes(val a: String, val b: String, val c: String) : Passo

    /** Δ = b² − 4ac, com os números e o resultado. */
    data class Delta(val conta: String, val valor: String) : Passo

    /** Δ < 0: sem raízes reais; [complexas] são as duas raízes complexas, para quem quiser. */
    data class DeltaNegativo(val complexas: String) : Passo

    /** Δ = 0: uma raiz só (dupla). */
    data class RaizDupla(val conta: String, val valor: String) : Passo

    /** A fórmula de Bhaskara com os números. */
    data class Bhaskara(val formula: String) : Passo

    /** x₁ ou x₂ ([indice] 1 ou 2). */
    data class Raiz(val indice: Int, val conta: String, val valor: String) : Passo

    /** 0 = 0: vale para qualquer x. */
    data object Identidade : Passo

    /** Um número diferente de zero = 0: nenhum x serve. */
    data object Impossivel : Passo
}

enum class TipoSolucao {
    CONTA, VERDADEIRO, FALSO, PRIMEIRO_GRAU, SEGUNDO_GRAU, SEM_RAIZ_REAL, IDENTIDADE, IMPOSSIVEL,
    /** 3º grau: as raízes reais em [Solucao.raizes] (uma a três). */
    TERCEIRO_GRAU,
    /** Sistema linear com uma solução: os valores em [Solucao.raizes], com os nomes em [Solucao.nomes]. */
    SISTEMA, SISTEMA_IMPOSSIVEL, SISTEMA_INDETERMINADO,
}

/**
 * O que o solucionador achou. [valor]/[raizes] são os números; [valorTexto]/[raizesTexto] já escritos
 * (com fração quando o resultado é uma: "2/3"); [latex] é a conta inteira com a resposta, para
 * inserir como fórmula; [enunciado] é a conta como foi entendida.
 */
class Solucao(
    val tipo: TipoSolucao,
    val enunciado: String,
    val enunciadoLatex: String,
    val passos: List<Passo>,
    val latex: String,
    val valor: Double? = null,
    val raizes: List<Double> = emptyList(),
    /** Num sistema, o nome de cada valor de [raizes] (x, y, z). */
    val nomes: List<String> = emptyList(),
    /** Verdadeiro quando as raízes vêm de um método numérico (aproximadas). */
    val aproximado: Boolean = false,
) {
    val valorTexto: String? get() = valor?.let { NumeroBr.formatar(it) }

    /** A fração equivalente ao valor, se ele for uma (0,75 → "3/4"). */
    val valorFracao: String? get() = valor?.let { NumeroBr.fracaoTexto(it) }

    val raizesTexto: List<String> get() = raizes.map { Solucionador.numeroComFracao(it) }
}

/**
 * O solucionador de matemática (seção 10): contas com passos na ordem das operações, equações de
 * 1º grau (isolando o x) e de 2º grau (Bhaskara), tudo explicado. Só Kotlin puro.
 */
object Solucionador {

    /** Quantos passos de uma expressão aparecem no máximo (os demais são feitos sem mostrar). */
    const val MAX_PASSOS = 40

    fun resolver(entrada: String, angulo: Angulo = Angulo.GRAUS): Solucao {
        // Sistemas lineares (com y/z ou várias equações separadas por ";" ou linhas).
        if (Sistemas.pareceSistema(entrada)) return Sistemas.resolver(entrada)
        val leitura = Leitor.ler(entrada)
        val calc = Calculadora(angulo)
        return when {
            leitura.direita == null && !leitura.temX -> conta(leitura.esquerda, calc)
            leitura.direita == null -> try {
                equacao(leitura.esquerda, Num(0.0), calc, igualada = true)
            } catch (e: ErroMat) {
                if (e.tipo == TipoErro.NAO_POLINOMIAL) Racional.resolver(leitura.esquerda, Num(0.0), calc) else throw e
            }
            !leitura.temX -> verificar(leitura.esquerda, leitura.direita, calc)
            else -> try {
                equacao(leitura.esquerda, leitura.direita, calc, igualada = false)
            } catch (e: ErroMat) {
                // x no denominador: multiplica pelos denominadores e descarta o que os zeraria.
                if (e.tipo == TipoErro.NAO_POLINOMIAL) Racional.resolver(leitura.esquerda, leitura.direita, calc) else throw e
            }
        }
    }

    /** "2/3 (≈ 0,6667)" quando o número é uma fração; senão só o número. */
    fun numeroComFracao(v: Double): String {
        val f = NumeroBr.fracaoTexto(v) ?: return NumeroBr.formatar(v)
        return "$f ≈ ${NumeroBr.formatar(arredonda(v, 4))}"
    }

    private fun arredonda(v: Double, casas: Int): Double =
        java.math.BigDecimal(v).setScale(casas, java.math.RoundingMode.HALF_UP).toDouble()

    // ---------------- contas ----------------

    private fun conta(e: Expr, calc: Calculadora): Solucao {
        val valor = calc.valor(e)
        val passos = reducoes(e, calc)
        val fr = NumeroBr.fracao(valor)
        val resposta = if (fr != null && temDivisao(e)) "${NumeroBr.latex(valor, true)} \\approx ${NumeroBr.latex(arredonda(valor, 4))}" else NumeroBr.latex(valor)
        return Solucao(
            TipoSolucao.CONTA, Escrita.texto(e), Escrita.latex(e), passos,
            "${Escrita.latex(e)} = $resposta", valor = valor,
        )
    }

    private fun temDivisao(e: Expr): Boolean = when (e) {
        is Bin -> e.op == Op.DIV || temDivisao(e.a) || temDivisao(e.b)
        is Neg -> temDivisao(e.e)
        is Func -> temDivisao(e.arg)
        is Porcento -> true
        else -> false
    }

    private fun ehValor(e: Expr): Boolean = when (e) {
        is Num, is Constante -> true
        is Neg -> e.e is Num
        is Porcento -> ehValor(e.e) && e.e !is Porcento
        is Graus -> ehValor(e.e)
        else -> false
    }

    private fun filhos(e: Expr): List<Expr> = when (e) {
        is Bin -> listOf(e.a, e.b)
        is Neg -> listOf(e.e)
        is Func -> listOf(e.arg)
        is Porcento -> listOf(e.e)
        is Fatorial -> listOf(e.e)
        is Graus -> listOf(e.e)
        else -> emptyList()
    }

    /** O primeiro pedaço (da esquerda, de dentro para fora) que já dá para calcular. */
    private fun proximo(e: Expr): Expr? {
        for (c in filhos(e)) proximo(c)?.let { return it }
        return if (!ehValor(e) && filhos(e).all(::ehValor)) e else null
    }

    /** [e] com o nó [alvo] (o mesmo objeto) trocado por [novo]. */
    private fun troca(e: Expr, alvo: Expr, novo: Expr): Expr {
        if (e === alvo) return novo
        return when (e) {
            is Bin -> Bin(e.op, troca(e.a, alvo, novo), troca(e.b, alvo, novo))
            is Neg -> Neg(troca(e.e, alvo, novo))
            is Func -> Func(e.f, troca(e.arg, alvo, novo))
            is Porcento -> Porcento(troca(e.e, alvo, novo))
            is Fatorial -> Fatorial(troca(e.e, alvo, novo))
            is Graus -> Graus(troca(e.e, alvo, novo))
            else -> e
        }
    }

    private fun tipoDe(e: Expr): TipoOperacao = when (e) {
        is Bin -> when (e.op) {
            Op.SOMA -> if (e.b is Porcento) TipoOperacao.PORCENTAGEM else TipoOperacao.SOMA
            Op.SUB -> if (e.b is Porcento) TipoOperacao.PORCENTAGEM else TipoOperacao.SUBTRACAO
            Op.MUL -> TipoOperacao.MULTIPLICACAO
            Op.DIV -> TipoOperacao.DIVISAO
            Op.POT -> TipoOperacao.POTENCIA
        }
        is Func -> if (e.f == Funcao.RAIZ || e.f == Funcao.RAIZ3) TipoOperacao.RAIZ else TipoOperacao.FUNCAO
        is Porcento -> TipoOperacao.PORCENTAGEM
        is Fatorial -> TipoOperacao.FATORIAL
        is Constante -> TipoOperacao.CONSTANTE
        else -> TipoOperacao.SINAL
    }

    /** Os passos de uma conta: uma operação por vez, na ordem em que se faz no caderno. */
    private fun reducoes(inicio: Expr, calc: Calculadora): List<Passo> {
        val passos = ArrayList<Passo>()
        var e = inicio
        var voltas = 0
        while (e !is Num && voltas++ < 500) {
            val alvo = proximo(e) ?: e
            val v = calc.valor(alvo)
            val novo = Num(v)
            val silencioso = alvo is Neg && alvo.e is Num
            e = troca(e, alvo, novo)
            if (!silencioso && passos.size < MAX_PASSOS) {
                passos += Passo.Operacao(tipoDe(alvo), "${Escrita.texto(alvo)} = ${NumeroBr.formatar(v)}", Escrita.texto(e))
            }
        }
        return passos
    }

    // ---------------- igualdade sem x ----------------

    private fun verificar(a: Expr, b: Expr, calc: Calculadora): Solucao {
        val va = calc.valor(a)
        val vb = calc.valor(b)
        val iguais = abs(va - vb) <= 1e-9 * maxOf(1.0, abs(va), abs(vb))
        val passos = ArrayList<Passo>()
        passos += reducoes(a, calc)
        passos += reducoes(b, calc)
        val tex = "${Escrita.latex(a)} = ${Escrita.latex(b)}"
        return Solucao(
            if (iguais) TipoSolucao.VERDADEIRO else TipoSolucao.FALSO,
            "${Escrita.texto(a)} = ${Escrita.texto(b)}", tex, passos,
            if (iguais) tex else "${Escrita.latex(a)} \\neq ${Escrita.latex(b)}",
            valor = va,
        )
    }

    // ---------------- equações ----------------

    /** Grau máximo que a conta interna aceita antes de desistir (só 1º e 2º grau são resolvidos). */
    private const val GRAU_LIMITE = 6

    /** Os coeficientes de [e] como polinômio em x (índice = expoente). */
    fun polinomio(e: Expr, calc: Calculadora): DoubleArray {
        if (!contemX(e)) return doubleArrayOf(calc.valor(e))
        return when (e) {
            is VarX -> doubleArrayOf(0.0, 1.0)
            is Neg -> polinomio(e.e, calc).map { -it }.toDoubleArray()
            is Bin -> when (e.op) {
                Op.SOMA -> soma(polinomio(e.a, calc), polinomio(e.b, calc), 1.0)
                Op.SUB -> soma(polinomio(e.a, calc), polinomio(e.b, calc), -1.0)
                Op.MUL -> vezes(polinomio(e.a, calc), polinomio(e.b, calc))
                Op.DIV -> {
                    if (contemX(e.b)) throw ErroMat(TipoErro.NAO_POLINOMIAL)
                    val d = calc.valor(e.b)
                    if (d == 0.0) throw ErroMat(TipoErro.DIVISAO_POR_ZERO)
                    polinomio(e.a, calc).map { it / d }.toDoubleArray()
                }
                Op.POT -> {
                    if (contemX(e.b)) throw ErroMat(TipoErro.NAO_POLINOMIAL)
                    val n = calc.valor(e.b)
                    if (n < 0 || n != Math.floor(n)) throw ErroMat(TipoErro.NAO_POLINOMIAL)
                    if (n > GRAU_LIMITE) throw ErroMat(TipoErro.GRAU_ALTO)
                    val base = polinomio(e.a, calc)
                    var r = doubleArrayOf(1.0)
                    repeat(n.toInt()) { r = vezes(r, base) }
                    r
                }
            }
            else -> throw ErroMat(TipoErro.NAO_POLINOMIAL)
        }
    }

    internal fun soma(a: DoubleArray, b: DoubleArray, s: Double): DoubleArray =
        DoubleArray(maxOf(a.size, b.size)) { (a.getOrElse(it) { 0.0 }) + s * (b.getOrElse(it) { 0.0 }) }

    internal fun vezes(a: DoubleArray, b: DoubleArray): DoubleArray {
        val r = DoubleArray(a.size + b.size - 1)
        for (i in a.indices) for (j in b.indices) r[i + j] += a[i] * b[j]
        if (grau(r) > GRAU_LIMITE) throw ErroMat(TipoErro.GRAU_ALTO)
        return r
    }

    internal fun grau(c: DoubleArray): Int {
        for (i in c.indices.reversed()) if (c[i] != 0.0) return i
        return 0
    }

    private fun equacao(esq: Expr, dir: Expr, calc: Calculadora, igualada: Boolean): Solucao {
        val p = soma(polinomio(esq, calc), polinomio(dir, calc), -1.0).map { Calculadora.limpo(it) }.toDoubleArray()
        val enunciado = "${Escrita.texto(esq)} = ${Escrita.texto(dir)}"
        val enunciadoTex = "${Escrita.latex(esq)} = ${Escrita.latex(dir)}"
        val passos = ArrayList<Passo>()
        if (igualada) passos += Passo.IgualarAZero(enunciado)
        return porCoeficientes(p, enunciado, enunciadoTex, passos)
    }

    /** Resolve o polinômio [p] = 0 (até o 3º grau), com os passos a partir da forma geral. */
    internal fun porCoeficientes(p: DoubleArray, enunciado: String, enunciadoTex: String, passos: ArrayList<Passo>): Solucao {
        val g = grau(p)
        if (g > 3) throw ErroMat(TipoErro.GRAU_ALTO)
        if (g == 3) return Cubica.resolver(p, enunciado, enunciadoTex, passos)
        val c = p.getOrElse(0) { 0.0 }
        val b = p.getOrElse(1) { 0.0 }
        val a = p.getOrElse(2) { 0.0 }
        return when (g) {
            0 -> {
                passos += Passo.FormaGeral(0, "${NumeroBr.formatar(c)} = 0")
                if (c == 0.0) {
                    passos += Passo.Identidade
                    Solucao(TipoSolucao.IDENTIDADE, enunciado, enunciadoTex, passos, enunciadoTex)
                } else {
                    passos += Passo.Impossivel
                    Solucao(TipoSolucao.IMPOSSIVEL, enunciado, enunciadoTex, passos, enunciadoTex)
                }
            }
            1 -> {
                passos += Passo.FormaGeral(1, polinomioTexto(p) + " = 0")
                val direita = Calculadora.limpo(-c)
                if (c != 0.0) passos += Passo.Isolar("${monomio(b, 1, true)} = ${NumeroBr.formatar(direita)}")
                val x = Calculadora.limpo(direita / b)
                if (b != 1.0) passos += Passo.Dividir("x = ${NumeroBr.formatar(direita)} ÷ ${entre(b)}", numeroComFracao(x))
                Solucao(TipoSolucao.PRIMEIRO_GRAU, enunciado, enunciadoTex, passos, "$enunciadoTex \\Rightarrow x = ${NumeroBr.latex(x, true)}", raizes = listOf(x))
            }
            else -> bhaskara(a, b, c, p, enunciado, enunciadoTex, passos)
        }
    }

    internal fun bhaskara(a: Double, b: Double, c: Double, p: DoubleArray, enunciado: String, tex: String, passos: ArrayList<Passo>): Solucao {
        passos += Passo.FormaGeral(2, polinomioTexto(p) + " = 0")
        val fa = NumeroBr.formatar(a)
        val fb = NumeroBr.formatar(b)
        val fc = NumeroBr.formatar(c)
        passos += Passo.Coeficientes(fa, fb, fc)
        val delta = Calculadora.limpo(b * b - 4 * a * c)
        val fd = NumeroBr.formatar(delta)
        passos += Passo.Delta("Δ = b² − 4ac = ${entre(b)}² − 4 × ${entre(a)} × ${entre(c)}", fd)
        val menosB = NumeroBr.formatar(Calculadora.limpo(-b))
        val doisA = "2 × ${entre(a)}"
        return when {
            delta < 0 -> {
                val re = Calculadora.limpo(-b / (2 * a))
                val im = Calculadora.limpo(sqrt(-delta) / abs(2 * a))
                val reTxt = if (re == 0.0) "" else NumeroBr.formatar(re) + " "
                val imTxt = if (im == 1.0) "" else NumeroBr.formatar(im)
                passos += Passo.DeltaNegativo("x = $reTxt± ${imTxt}i")
                Solucao(TipoSolucao.SEM_RAIZ_REAL, enunciado, tex, passos, "$tex \\Rightarrow \\Delta = ${NumeroBr.latex(delta)} < 0")
            }
            delta == 0.0 -> {
                val x = Calculadora.limpo(-b / (2 * a))
                passos += Passo.RaizDupla("x = −b ÷ 2a = $menosB ÷ ($doisA)", numeroComFracao(x))
                Solucao(TipoSolucao.SEGUNDO_GRAU, enunciado, tex, passos, "$tex \\Rightarrow x = ${NumeroBr.latex(x, true)}", raizes = listOf(x))
            }
            else -> {
                val rd = sqrt(delta)
                val raizTxt = NumeroBr.formatar(Calculadora.limpo(rd))
                val raizD = if (rd == Math.floor(rd)) raizTxt else "√$fd"
                passos += Passo.Bhaskara("x = (−b ± √Δ) ÷ 2a = ($menosB ± √$fd) ÷ ($doisA)")
                val x1 = Calculadora.limpo((-b + rd) / (2 * a))
                val x2 = Calculadora.limpo((-b - rd) / (2 * a))
                passos += Passo.Raiz(1, "($menosB + $raizD) ÷ ${NumeroBr.formatar(2 * a).let { if (a < 0) "($it)" else it }}", numeroComFracao(x1))
                passos += Passo.Raiz(2, "($menosB − $raizD) ÷ ${NumeroBr.formatar(2 * a).let { if (a < 0) "($it)" else it }}", numeroComFracao(x2))
                Solucao(
                    TipoSolucao.SEGUNDO_GRAU, enunciado, tex, passos,
                    "$tex \\Rightarrow x_1 = ${NumeroBr.latex(x1, true)},\\quad x_2 = ${NumeroBr.latex(x2, true)}",
                    raizes = listOf(x1, x2),
                )
            }
        }
    }

    /** O número entre parênteses quando é negativo: (−5). */
    internal fun entre(v: Double): String = NumeroBr.formatar(v).let { if (v < 0) "($it)" else it }

    /** a·x^n escrito como no caderno: x, −x, 3x², 0,5x. */
    private fun monomio(coef: Double, n: Int, primeiro: Boolean): String {
        val x = when (n) { 0 -> ""; 1 -> "x"; 2 -> "x²"; else -> "x^$n" }
        val a = abs(coef)
        val num = if (n > 0 && a == 1.0) "" else NumeroBr.formatar(a)
        val sinal = when {
            primeiro -> if (coef < 0) "−" else ""
            coef < 0 -> " − "
            else -> " + "
        }
        return sinal + num + x
    }

    /** O polinômio em ordem decrescente: 2x² − 5x + 3. */
    fun polinomioTexto(c: DoubleArray): String {
        val sb = StringBuilder()
        for (i in c.indices.reversed()) {
            if (c[i] == 0.0) continue
            sb.append(monomio(c[i], i, sb.isEmpty()))
        }
        return if (sb.isEmpty()) "0" else sb.toString()
    }
}
