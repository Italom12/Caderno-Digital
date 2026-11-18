package com.app.cadernodigital.core.matematica

import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.round
import kotlin.math.sqrt

// Os passos novos do solucionador (sistemas, 3º grau e x no denominador). A frase de cada um fica
// na tela, nos recursos de texto; aqui só a matemática já escrita em pt-BR.

/** O sistema como foi entendido, uma equação por linha. */
data class PassoSistema(val linhas: List<String>) : Passo

/** Um determinante da regra de Cramer: [nome] (D, Dx…), a [conta] e o [valor]. */
data class PassoDeterminante(val nome: String, val conta: String, val valor: String) : Passo

/** O valor de uma incógnita: "x = Dx ÷ D = …". */
data class PassoValor(val nome: String, val conta: String, val valor: String) : Passo

/** D = 0: o sistema não tem uma solução só ([impossivel] = nenhuma; senão, infinitas). */
data class PassoSistemaSemUnica(val impossivel: Boolean) : Passo

/** 3º grau: [raiz] é uma raiz racional achada entre os divisores (p(raiz) = 0). */
data class PassoRaizRacional(val raiz: String) : Passo

/** 3º grau: o polinômio dividido por (x − r) (Briot-Ruffini) dá [quociente]. */
data class PassoDivisao(val raiz: String, val quociente: String) : Passo

/** 3º grau sem raiz racional: Cardano com [p], [q] e o discriminante; as raízes são aproximadas. */
data class PassoCardano(val p: String, val q: String, val discriminante: String, val raizes: String) : Passo

/** x no denominador: as [condicoes] (x ≠ …) e a equação depois de multiplicar pelos denominadores. */
data class PassoDenominador(val condicoes: String, val equacao: String) : Passo

/** Uma raiz que zera um denominador e não vale. */
data class PassoDescartada(val valor: String) : Passo

/**
 * Sistemas lineares 2×2 e 3×3 (x, y e z), pela regra de Cramer, com os determinantes no passo a passo.
 * As equações vêm separadas por ";", por linhas ou por " e ": "2x + y = 5; x − y = 1".
 */
object Sistemas {

    private val VARS = listOf('x', 'y', 'z')

    /** Se [entrada] parece um sistema: tem y ou z, ou mais de uma equação. */
    fun pareceSistema(entrada: String): Boolean {
        val s = entrada.lowercase()
        if (!s.contains('=')) return false
        if (partes(s).count { it.contains('=') } >= 2) return true
        // Nomes de função (raiz, tg…) não contam: só y ou z soltos.
        val soltas = s.replace(Regex("""[a-zà-ú]{2,}"""), " ")
        return soltas.contains('y') || soltas.contains('z')
    }

    private fun partes(s: String): List<String> =
        s.split(Regex("""[;\n]|\s+e\s+""")).map { it.trim() }.filter { it.isNotEmpty() }

    fun resolver(entrada: String): Solucao {
        val linhas = partes(entrada.lowercase())
        if (linhas.isEmpty()) throw ErroMat(TipoErro.VAZIA)
        val eqs = linhas.map { linha ->
            val lados = linha.split('=')
            if (lados.size != 2 || lados.any { it.isBlank() }) throw ErroMat(TipoErro.SINTAXE, linha)
            val a = Linear(normalizar(lados[0])).tudo()
            val b = Linear(normalizar(lados[1])).tudo()
            // Tudo para a esquerda: coeficientes de x, y, z e o número passa para a direita.
            DoubleArray(4) { i -> if (i < 3) a[i] - b[i] else b[3] - a[3] }
        }
        val usadas = VARS.indices.filter { v -> eqs.any { abs(it[v]) > 1e-12 } }
        val n = usadas.size
        if (n < 2 || n > 3 || eqs.size != n) throw ErroMat(TipoErro.SINTAXE, entrada.trim())
        val nomes = usadas.map { VARS[it].toString() }
        val m = Array(n) { r -> DoubleArray(n) { c -> eqs[r][usadas[c]] } }
        val rhs = DoubleArray(n) { eqs[it][3] }
        val passos = ArrayList<Passo>()
        val textos = eqs.map { linhaTexto(it, usadas, nomes) }
        passos += PassoSistema(textos)
        val enunciado = textos.joinToString("; ")
        val tex = "\\left\\{\\begin{array}{l} " + eqs.joinToString(" \\\\ ") { linhaLatex(it, usadas, nomes) } + " \\end{array}\\right."
        val d = Calculadora.limpo(det(m))
        passos += PassoDeterminante("D", contaDet(m), NumeroBr.formatar(d))
        if (abs(d) < 1e-12) {
            val impossivel = posto(m.map { it.copyOf() }.toTypedArray()) < posto(Array(n) { r -> m[r] + rhs[r] })
            passos += PassoSistemaSemUnica(impossivel)
            return Solucao(
                if (impossivel) TipoSolucao.SISTEMA_IMPOSSIVEL else TipoSolucao.SISTEMA_INDETERMINADO,
                enunciado, tex, passos, tex, nomes = nomes,
            )
        }
        val valores = ArrayList<Double>()
        for (c in 0 until n) {
            val mc = Array(n) { r -> DoubleArray(n) { k -> if (k == c) rhs[r] else m[r][k] } }
            val dc = Calculadora.limpo(det(mc))
            val nome = "D" + nomes[c]
            passos += PassoDeterminante(nome, contaDet(mc), NumeroBr.formatar(dc))
            val v = Calculadora.limpo(dc / d)
            passos += PassoValor(nomes[c], "$nome ÷ D = ${NumeroBr.formatar(dc)} ÷ ${Solucionador.entre(d)}", Solucionador.numeroComFracao(v))
            valores += v
        }
        val resp = nomes.indices.joinToString(",\\quad ") { "${nomes[it]} = ${NumeroBr.latex(valores[it], true)}" }
        return Solucao(TipoSolucao.SISTEMA, enunciado, tex, passos, "$tex \\Rightarrow $resp", raizes = valores, nomes = nomes)
    }

    /** O determinante (2×2 direto, 3×3 por Sarrus). */
    fun det(m: Array<DoubleArray>): Double = when (m.size) {
        2 -> m[0][0] * m[1][1] - m[0][1] * m[1][0]
        3 -> m[0][0] * (m[1][1] * m[2][2] - m[1][2] * m[2][1]) -
            m[0][1] * (m[1][0] * m[2][2] - m[1][2] * m[2][0]) +
            m[0][2] * (m[1][0] * m[2][1] - m[1][1] * m[2][0])
        else -> throw ErroMat(TipoErro.SINTAXE)
    }

    /** O posto de [a] (eliminação de Gauss com tolerância), para separar impossível de indeterminado. */
    fun posto(a: Array<DoubleArray>): Int {
        val rows = a.size
        val cols = a.firstOrNull()?.size ?: return 0
        var rank = 0
        for (c in 0 until cols) {
            if (rank == rows) break
            var piv = rank
            for (r in rank until rows) if (abs(a[r][c]) > abs(a[piv][c])) piv = r
            if (abs(a[piv][c]) < 1e-9) continue
            val t = a[piv]; a[piv] = a[rank]; a[rank] = t
            for (r in 0 until rows) if (r != rank) {
                val f = a[r][c] / a[rank][c]
                for (k in c until cols) a[r][k] -= f * a[rank][k]
            }
            rank++
        }
        return rank
    }

    private fun contaDet(m: Array<DoubleArray>): String {
        val f = { v: Double -> Solucionador.entre(v) }
        return if (m.size == 2) {
            "${f(m[0][0])} × ${f(m[1][1])} − ${f(m[0][1])} × ${f(m[1][0])}"
        } else {
            "|" + m.joinToString("; ") { r -> r.joinToString(" ") { NumeroBr.formatar(it) } } + "|"
        }
    }

    private fun linhaTexto(e: DoubleArray, usadas: List<Int>, nomes: List<String>): String {
        val sb = StringBuilder()
        usadas.forEachIndexed { i, v ->
            val c = e[v]
            if (c == 0.0) return@forEachIndexed
            val a = abs(c)
            val num = if (a == 1.0) "" else NumeroBr.formatar(a)
            sb.append(if (sb.isEmpty()) (if (c < 0) "−" else "") else if (c < 0) " − " else " + ").append(num).append(nomes[i])
        }
        if (sb.isEmpty()) sb.append("0")
        return "$sb = ${NumeroBr.formatar(e[3])}"
    }

    private fun linhaLatex(e: DoubleArray, usadas: List<Int>, nomes: List<String>): String {
        val sb = StringBuilder()
        usadas.forEachIndexed { i, v ->
            val c = e[v]
            if (c == 0.0) return@forEachIndexed
            val a = abs(c)
            val num = if (a == 1.0) "" else NumeroBr.latex(a)
            sb.append(if (sb.isEmpty()) (if (c < 0) "-" else "") else if (c < 0) " - " else " + ").append(num).append(nomes[i])
        }
        if (sb.isEmpty()) sb.append("0")
        return "$sb = ${NumeroBr.latex(e[3])}"
    }

    /** Grafias do caderno para o leitor linear: vírgula decimal, − × ÷ ·. */
    private fun normalizar(s: String): String = s.trim()
        .replace('−', '-').replace('–', '-').replace('×', '*').replace('·', '*').replace('÷', '/').replace(':', '/')
        .replace(Regex("""(\d),(\d)"""), "$1.$2")

    /**
     * Lê uma expressão linear em x, y, z: [x, y, z, número]. Aceita multiplicação implícita (2x, 3(x+1)),
     * parênteses, e multiplicar ou dividir por números; produto de incógnitas é recusado.
     */
    private class Linear(val s: String) {
        var i = 0

        fun tudo(): DoubleArray {
            val r = soma()
            pular()
            if (i < s.length) throw ErroMat(TipoErro.SINTAXE, s.substring(i))
            return r
        }

        private fun pular() { while (i < s.length && s[i].isWhitespace()) i++ }

        private fun soma(): DoubleArray {
            var r = termo()
            while (true) {
                pular()
                if (i >= s.length) return r
                val c = s[i]
                if (c != '+' && c != '-') return r
                i++
                val t = termo()
                r = DoubleArray(4) { k -> if (c == '+') r[k] + t[k] else r[k] - t[k] }
            }
        }

        private fun constante(v: DoubleArray) = v[0] == 0.0 && v[1] == 0.0 && v[2] == 0.0

        private fun termo(): DoubleArray {
            var r = fator()
            while (true) {
                pular()
                if (i >= s.length) return r
                val c = s[i]
                val implicita = c == '(' || c in "xyz" || c.isDigit()
                if (c != '*' && c != '/' && !implicita) return r
                if (!implicita) i++
                val f = fator()
                r = if (c == '/') {
                    if (!constante(f) || f[3] == 0.0) throw ErroMat(if (constante(f)) TipoErro.DIVISAO_POR_ZERO else TipoErro.NAO_POLINOMIAL)
                    DoubleArray(4) { r[it] / f[3] }
                } else {
                    when {
                        constante(r) -> DoubleArray(4) { f[it] * r[3] }
                        constante(f) -> DoubleArray(4) { r[it] * f[3] }
                        else -> throw ErroMat(TipoErro.NAO_POLINOMIAL)
                    }
                }
            }
        }

        private fun fator(): DoubleArray {
            pular()
            if (i >= s.length) throw ErroMat(TipoErro.SINTAXE)
            val c = s[i]
            return when {
                c == '-' -> { i++; fator().map { -it }.toDoubleArray() }
                c == '+' -> { i++; fator() }
                c == '(' -> {
                    i++
                    val r = soma()
                    pular()
                    if (i >= s.length || s[i] != ')') throw ErroMat(TipoErro.PARENTESES)
                    i++
                    r
                }
                c in "xyz" -> { i++; DoubleArray(4).also { it["xyz".indexOf(c)] = 1.0 } }
                c.isDigit() || c == '.' -> {
                    val ini = i
                    while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
                    val v = s.substring(ini, i).toDoubleOrNull() ?: throw ErroMat(TipoErro.SINTAXE, s.substring(ini, i))
                    DoubleArray(4).also { it[3] = v }
                }
                else -> throw ErroMat(TipoErro.DESCONHECIDO, c.toString())
            }
        }
    }
}

/**
 * Equações de 3º grau: primeiro procura uma raiz racional (±divisores do termo independente sobre os
 * do coeficiente de x³) e divide por (x − r), caindo em Bhaskara; sem raiz racional, usa a fórmula de
 * Cardano (forma trigonométrica com três raízes reais) e avisa que as raízes são aproximadas.
 */
object Cubica {

    fun resolver(p: DoubleArray, enunciado: String, tex: String, passos: ArrayList<Passo>): Solucao {
        passos += Passo.FormaGeral(3, Solucionador.polinomioTexto(p) + " = 0")
        val r = raizRacional(p)
        if (r != null) {
            passos += PassoRaizRacional(Solucionador.numeroComFracao(r))
            val q = dividir(p, r)
            passos += PassoDivisao(Solucionador.numeroComFracao(r), Solucionador.polinomioTexto(q) + " = 0")
            val sub = ArrayList<Passo>()
            val resto = Solucionador.bhaskara(q[2], q[1], q[0], q, enunciado, tex, sub)
            // A forma geral do quociente já foi mostrada na divisão.
            passos += sub.filterNot { it is Passo.FormaGeral }
            val raizes = (listOf(r) + resto.raizes).map { Calculadora.limpo(it) }.distinctBy { round(it * 1e9) }.sorted()
            return final(enunciado, tex, passos, raizes, aproximado = false)
        }
        val (raizes, cardano) = cardano(p)
        passos += cardano
        return final(enunciado, tex, passos, raizes, aproximado = true)
    }

    private fun final(enunciado: String, tex: String, passos: List<Passo>, raizes: List<Double>, aproximado: Boolean): Solucao {
        val sinal = if (aproximado) "\\approx" else "="
        val resp = raizes.mapIndexed { i, v ->
            val nome = if (raizes.size == 1) "x" else "x_${i + 1}"
            "$nome $sinal ${if (aproximado) NumeroBr.latex(arred(v)) else NumeroBr.latex(v, true)}"
        }.joinToString(",\\quad ")
        return Solucao(TipoSolucao.TERCEIRO_GRAU, enunciado, tex, passos, "$tex \\Rightarrow $resp", raizes = raizes, aproximado = aproximado)
    }

    private fun arred(v: Double) = java.math.BigDecimal(v).setScale(4, java.math.RoundingMode.HALF_UP).toDouble()

    /** Uma raiz racional de [p] (coeficientes que viram inteiros), ou null. */
    fun raizRacional(p: DoubleArray): Double? {
        if (abs(p[0]) < 1e-12) return 0.0
        // Leva os coeficientes a inteiros (até denominador 1000).
        var k = 1L
        var inteiros: LongArray? = null
        while (k <= 1000) {
            val c = p.map { it * k }
            if (c.all { abs(it - round(it)) < 1e-9 && abs(it) < 1e9 }) { inteiros = c.map { round(it).toLong() }.toLongArray(); break }
            k++
        }
        val c = inteiros ?: return null
        val a0 = abs(c[0])
        val a3 = abs(c[3])
        if (a0 == 0L || a3 == 0L) return null
        val ps = divisores(a0) ?: return null
        val qs = divisores(a3) ?: return null
        val candidatos = ArrayList<Double>()
        for (pp in ps) for (qq in qs) { candidatos += pp.toDouble() / qq; candidatos += -pp.toDouble() / qq }
        return candidatos.sortedBy { abs(it) }.firstOrNull { abs(valor(p, it)) < 1e-9 * maxOf(1.0, p.maxOf { abs(it) }) }
    }

    private fun divisores(n: Long): List<Long>? {
        if (n > 1_000_000L) return null
        val out = ArrayList<Long>()
        var d = 1L
        while (d * d <= n) {
            if (n % d == 0L) { out += d; if (d != n / d) out += n / d }
            d++
        }
        return out
    }

    fun valor(p: DoubleArray, x: Double): Double {
        var r = 0.0
        for (i in p.indices.reversed()) r = r * x + p[i]
        return r
    }

    /** [p] ÷ (x − [r]) por Briot-Ruffini: o quociente (um grau a menos). */
    fun dividir(p: DoubleArray, r: Double): DoubleArray {
        val n = Solucionador.grau(p)
        val q = DoubleArray(n)
        var acc = 0.0
        for (i in n downTo 1) {
            acc = acc * r + p[i]
            q[i - 1] = Calculadora.limpo(acc)
        }
        return q
    }

    /** As raízes reais pela fórmula de Cardano (com a forma trigonométrica quando são três), refinadas por Newton. */
    fun cardano(p: DoubleArray): Pair<List<Double>, PassoCardano> {
        val a = p[3]
        val b = p[2] / a
        val c = p[1] / a
        val d = p[0] / a
        val pp = c - b * b / 3.0
        val qq = 2 * b * b * b / 27.0 - b * c / 3.0 + d
        val disc = (qq / 2) * (qq / 2) + (pp / 3) * (pp / 3) * (pp / 3)
        val ts = when {
            abs(disc) < 1e-12 -> if (abs(pp) < 1e-12) listOf(0.0) else listOf(3 * qq / pp, -3 * qq / (2 * pp))
            disc > 0 -> listOf(cbrt(-qq / 2 + sqrt(disc)) + cbrt(-qq / 2 - sqrt(disc)))
            else -> {
                val m = 2 * sqrt(-pp / 3)
                val th = acos((3 * qq / (2 * pp)) * sqrt(-3 / pp)) / 3
                (0..2).map { k -> m * cos(th - 2 * Math.PI * k / 3) }
            }
        }
        val raizes = ts.map { polir(p, it - b / 3) }.map { Calculadora.limpo(it) }.distinctBy { round(it * 1e7) }.sorted()
        val txt = raizes.joinToString("; ") { NumeroBr.formatar(arred(it)) }
        return raizes to PassoCardano(NumeroBr.formatar(arred(pp)), NumeroBr.formatar(arred(qq)), NumeroBr.formatar(arred(disc)), txt)
    }

    private fun polir(p: DoubleArray, x0: Double): Double {
        var x = x0
        repeat(8) {
            val f = valor(p, x)
            val df = 3 * p[3] * x * x + 2 * p[2] * x + p[1]
            if (abs(df) < 1e-14) return x
            x -= f / df
        }
        return x
    }
}

/**
 * Equações com x no denominador (frações simples): cada lado vira numerador/denominador, a equação é
 * multiplicada pelos denominadores e as raízes que zeram algum deles são descartadas.
 */
object Racional {

    /** Uma fração de polinômios em x. */
    class Fr(val n: DoubleArray, val d: DoubleArray)

    fun resolver(esq: Expr, dir: Expr, calc: Calculadora): Solucao {
        val proibidos = ArrayList<DoubleArray>()
        val a = fr(esq, calc, proibidos)
        val b = fr(dir, calc, proibidos)
        val p = Solucionador.soma(Solucionador.vezes(a.n, b.d), Solucionador.vezes(b.n, a.d), -1.0)
            .map { Calculadora.limpo(it) }.toDoubleArray()
        val enunciado = "${Escrita.texto(esq)} = ${Escrita.texto(dir)}"
        val tex = "${Escrita.latex(esq)} = ${Escrita.latex(dir)}"
        val proibidas = proibidos.filter { Solucionador.grau(it) >= 1 || it.all { v -> v == 0.0 } }
        val condicoes = proibidas.joinToString("; ") { Solucionador.polinomioTexto(it) + " ≠ 0" }
        val passos = ArrayList<Passo>()
        passos += PassoDenominador(condicoes, Solucionador.polinomioTexto(p) + " = 0")
        val s = Solucionador.porCoeficientes(p, enunciado, tex, passos)
        if (s.raizes.isEmpty()) return s
        val boas = s.raizes.filter { r -> proibidas.none { abs(Cubica.valor(it, r)) < 1e-9 } }
        if (boas.size == s.raizes.size) return s
        val todos = ArrayList(s.passos)
        for (r in s.raizes - boas.toSet()) todos += PassoDescartada(Solucionador.numeroComFracao(r))
        if (boas.isEmpty()) {
            todos += Passo.Impossivel
            return Solucao(TipoSolucao.IMPOSSIVEL, enunciado, tex, todos, tex)
        }
        val resp = boas.joinToString(",\\quad ") { "x = ${NumeroBr.latex(it, true)}" }
        val tipo = if (s.tipo == TipoSolucao.TERCEIRO_GRAU) TipoSolucao.TERCEIRO_GRAU else if (boas.size == 1 && s.tipo == TipoSolucao.SEGUNDO_GRAU) TipoSolucao.SEGUNDO_GRAU else s.tipo
        return Solucao(tipo, enunciado, tex, todos, "$tex \\Rightarrow $resp", raizes = boas, aproximado = s.aproximado)
    }

    private fun fr(e: Expr, calc: Calculadora, proibidos: MutableList<DoubleArray>): Fr {
        if (!contemX(e)) return Fr(doubleArrayOf(calc.valor(e)), doubleArrayOf(1.0))
        return when (e) {
            is VarX -> Fr(doubleArrayOf(0.0, 1.0), doubleArrayOf(1.0))
            is Neg -> fr(e.e, calc, proibidos).let { Fr(it.n.map { v -> -v }.toDoubleArray(), it.d) }
            is Bin -> {
                val a = fr(e.a, calc, proibidos)
                val b = fr(e.b, calc, proibidos)
                when (e.op) {
                    Op.SOMA -> Fr(Solucionador.soma(Solucionador.vezes(a.n, b.d), Solucionador.vezes(b.n, a.d), 1.0), Solucionador.vezes(a.d, b.d))
                    Op.SUB -> Fr(Solucionador.soma(Solucionador.vezes(a.n, b.d), Solucionador.vezes(b.n, a.d), -1.0), Solucionador.vezes(a.d, b.d))
                    Op.MUL -> Fr(Solucionador.vezes(a.n, b.n), Solucionador.vezes(a.d, b.d))
                    Op.DIV -> {
                        if (Solucionador.grau(b.n) == 0 && b.n[0] == 0.0) throw ErroMat(TipoErro.DIVISAO_POR_ZERO)
                        proibidos += b.n
                        Fr(Solucionador.vezes(a.n, b.d), Solucionador.vezes(a.d, b.n))
                    }
                    Op.POT -> {
                        if (contemX(e.b)) throw ErroMat(TipoErro.NAO_POLINOMIAL)
                        val k = calc.valor(e.b)
                        if (k != Math.floor(k) || abs(k) > 6) throw ErroMat(TipoErro.NAO_POLINOMIAL)
                        var n = doubleArrayOf(1.0)
                        var d = doubleArrayOf(1.0)
                        repeat(abs(k).toInt()) { n = Solucionador.vezes(n, a.n); d = Solucionador.vezes(d, a.d) }
                        if (k < 0) { proibidos += a.n; Fr(d, n) } else Fr(n, d)
                    }
                }
            }
            else -> throw ErroMat(TipoErro.NAO_POLINOMIAL)
        }
    }
}
