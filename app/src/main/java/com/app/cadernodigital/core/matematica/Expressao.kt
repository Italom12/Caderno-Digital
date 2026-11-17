package com.app.cadernodigital.core.matematica

/**
 * A árvore de uma conta, lida por [Leitor]. Tudo em Kotlin puro, sem Android, para o solucionador
 * (seção 10 da especificação) ser testado na JVM.
 */
sealed interface Expr

/** Um número já conhecido. */
data class Num(val v: Double) : Expr

/** π ou e: mostrados pelo nome, contados pelo valor. */
data class Constante(val nome: String, val latex: String, val v: Double) : Expr {
    companion object {
        val PI = Constante("π", "\\pi", Math.PI)
        val E = Constante("e", "e", Math.E)
    }
}

/** A incógnita x de uma equação. */
data object VarX : Expr

data class Neg(val e: Expr) : Expr

/** As operações de dois lados; [prec] é a precedência (maior = faz antes). */
enum class Op(val simbolo: String, val prec: Int) {
    SOMA("+", 1), SUB("−", 1), MUL("×", 2), DIV("÷", 2), POT("^", 4),
}

data class Bin(val op: Op, val a: Expr, val b: Expr) : Expr

/** As funções aceitas; [nomes] são as grafias que o leitor entende (pt-BR e as de calculadora). */
enum class Funcao(val exibir: String, val nomes: List<String>, val trig: Boolean = false, val inversa: Boolean = false) {
    SEN("sen", listOf("sen", "sin"), trig = true),
    COS("cos", listOf("cos"), trig = true),
    TG("tg", listOf("tg", "tan"), trig = true),
    ARCSEN("arcsen", listOf("arcsen", "arcsin", "asen", "asin"), inversa = true),
    ARCCOS("arccos", listOf("arccos", "acos"), inversa = true),
    ARCTG("arctg", listOf("arctg", "arctan", "atg", "atan"), inversa = true),
    LN("ln", listOf("ln")),
    LOG("log", listOf("log")),
    RAIZ("√", listOf("raiz", "sqrt", "√")),
    RAIZ3("∛", listOf("cbrt", "∛")),
    ABS("abs", listOf("abs", "modulo", "módulo")),
    EXP("exp", listOf("exp")),
}

data class Func(val f: Funcao, val arg: Expr) : Expr

/** [e]% (vale e/100; somado ou subtraído de um número, é a porcentagem dele). */
data class Porcento(val e: Expr) : Expr

data class Fatorial(val e: Expr) : Expr

/** [e]° — o ângulo em graus, qualquer que seja a unidade escolhida. */
data class Graus(val e: Expr) : Expr

/** O que pode dar errado ao ler ou calcular; a tela traduz cada um para uma frase em pt-BR. */
enum class TipoErro {
    VAZIA, SINTAXE, PARENTESES, DESCONHECIDO, DIVISAO_POR_ZERO, RAIZ_NEGATIVA, LOG_INVALIDO,
    FORA_DO_DOMINIO, FATORIAL_INVALIDO, MUITO_GRANDE, GRAU_ALTO, NAO_POLINOMIAL, VARIOS_IGUAIS,
}

class ErroMat(val tipo: TipoErro, val trecho: String? = null) : Exception(tipo.name + (trecho?.let { ": $it" } ?: ""))

/** Uma conta lida: [esquerda] = [direita], ou só [esquerda] quando não há sinal de igual. */
class Leitura(val esquerda: Expr, val direita: Expr?) {
    val temX: Boolean get() = contemX(esquerda) || (direita != null && contemX(direita))
}

fun contemX(e: Expr): Boolean = when (e) {
    is VarX -> true
    is Num, is Constante -> false
    is Neg -> contemX(e.e)
    is Bin -> contemX(e.a) || contemX(e.b)
    is Func -> contemX(e.arg)
    is Porcento -> contemX(e.e)
    is Fatorial -> contemX(e.e)
    is Graus -> contemX(e.e)
}

/**
 * Lê uma conta escrita do jeito que se escreve no caderno (ou que o reconhecimento da escrita
 * devolve): vírgula decimal, × · : ÷, −, ², √, π, "sen", "10% de 200", multiplicação implícita
 * (2x, 3(4+1), 2π). Um "x" entre dois números, numa conta sem "=", é o sinal de vezes.
 */
object Leitor {

    fun ler(entrada: String): Leitura {
        val texto = normalizar(entrada)
        if (texto.isBlank()) throw ErroMat(TipoErro.VAZIA)
        val partes = texto.split('=')
        if (partes.size > 2) throw ErroMat(TipoErro.VARIOS_IGUAIS)
        val equacao = partes.size == 2
        if (equacao && partes.any { it.isBlank() }) throw ErroMat(TipoErro.SINTAXE, "=")
        val esquerda = Parser(tokens(partes[0], equacao)).tudo()
        val direita = if (equacao) Parser(tokens(partes[1], true)).tudo() else null
        return Leitura(esquerda, direita)
    }

    private val SOBRESCRITOS = mapOf(
        '⁰' to '0', '¹' to '1', '²' to '2', '³' to '3', '⁴' to '4',
        '⁵' to '5', '⁶' to '6', '⁷' to '7', '⁸' to '8', '⁹' to '9', '⁻' to '-',
    )

    /** Troca as grafias do caderno pelas que o leitor entende. */
    fun normalizar(entrada: String): String {
        var s = entrada.trim().lowercase()
        // "= ?" ou "=" no fim pede o resultado: é uma conta, não uma equação.
        s = s.replace(Regex("""=\s*\??\s*$"""), "").replace(Regex("""\?\s*$"""), "")
        s = s.replace(Regex("""%\s*de\b"""), "%*")
        val out = StringBuilder()
        var i = 0
        while (i < s.length) {
            val c = s[i]
            when {
                c in SOBRESCRITOS -> {
                    // x²³ → x^(23); ⁻¹ → ^(-1)
                    out.append("^(")
                    while (i < s.length && s[i] in SOBRESCRITOS) { out.append(SOBRESCRITOS.getValue(s[i])); i++ }
                    out.append(')')
                    continue
                }
                c == '×' || c == '·' || c == '•' || c == '∙' || c == '⋅' || c == '*' -> out.append('*')
                c == '÷' || c == ':' || c == '/' -> out.append('/')
                c == '−' || c == '–' || c == '—' -> out.append('-')
                c == '[' || c == '{' -> out.append('(')
                c == ']' || c == '}' -> out.append(')')
                c == ',' -> out.append('.')
                c == ' ' -> out.append(' ')
                else -> out.append(c)
            }
            i++
        }
        return out.toString()
    }

    private sealed interface Tok
    private data class TNum(val v: Double, val txt: String) : Tok
    private data class TOp(val c: Char) : Tok
    private data class TFunc(val f: Funcao) : Tok
    private data class TConst(val c: Constante) : Tok
    private data object TX : Tok
    private data object TAbre : Tok
    private data object TFecha : Tok

    /** Os nomes conhecidos, do mais comprido ao mais curto (para "exp" ganhar de "e"). */
    private val NOMES: List<Pair<String, Tok>> = buildList {
        for (f in Funcao.entries) for (n in f.nomes) if (n.first().isLetter()) add(n to TFunc(f))
        add("pi" to TConst(Constante.PI))
        add("π" to TConst(Constante.PI))
        add("e" to TConst(Constante.E))
        add("x" to TX)
    }.sortedByDescending { it.first.length }

    private fun tokens(s: String, equacao: Boolean): List<Tok> {
        val out = ArrayList<Tok>()
        var i = 0
        while (i < s.length) {
            val c = s[i]
            when {
                c.isWhitespace() -> i++
                c.isDigit() || (c == '.' && i + 1 < s.length && s[i + 1].isDigit()) -> {
                    val ini = i
                    var ponto = false
                    while (i < s.length && (s[i].isDigit() || (s[i] == '.' && !ponto))) {
                        if (s[i] == '.') ponto = true
                        i++
                    }
                    val txt = s.substring(ini, i)
                    out += TNum(txt.toDoubleOrNull() ?: throw ErroMat(TipoErro.SINTAXE, txt), txt)
                }
                c in "+-*/^%!°" -> { out += TOp(c); i++ }
                c == '(' -> { out += TAbre; i++ }
                c == ')' -> { out += TFecha; i++ }
                c == '√' -> { out += TFunc(Funcao.RAIZ); i++ }
                c == '∛' -> { out += TFunc(Funcao.RAIZ3); i++ }
                c == 'π' -> { out += TConst(Constante.PI); i++ }
                c == '|' -> throw ErroMat(TipoErro.DESCONHECIDO, "|")
                c.isLetter() -> {
                    val achado = NOMES.firstOrNull { s.startsWith(it.first, i) }
                        ?: throw ErroMat(TipoErro.DESCONHECIDO, s.substring(i).takeWhile { it.isLetter() })
                    out += achado.second
                    i += achado.first.length
                }
                else -> throw ErroMat(TipoErro.DESCONHECIDO, c.toString())
            }
        }
        if (!equacao) {
            // Sem "=", um x entre um número (ou parêntese) e um número é o sinal de vezes: 3x4, (2)x5.
            for (k in out.indices) {
                if (out[k] != TX) continue
                val antes = out.getOrNull(k - 1)
                val depois = out.getOrNull(k + 1)
                if ((antes is TNum || antes == TFecha || antes is TConst) && depois is TNum) out[k] = TOp('*')
            }
        }
        return out
    }

    private class Parser(val t: List<Tok>) {
        var p = 0

        fun tudo(): Expr {
            val e = soma()
            if (p < t.size) throw if (t[p] == TFecha) ErroMat(TipoErro.PARENTESES) else ErroMat(TipoErro.SINTAXE)
            return e
        }

        private fun olha(): Tok? = t.getOrNull(p)
        private fun eOp(c: Char) = (olha() as? TOp)?.c == c

        private fun soma(): Expr {
            var e = termo()
            while (true) {
                e = when {
                    eOp('+') -> { p++; Bin(Op.SOMA, e, termo()) }
                    eOp('-') -> { p++; Bin(Op.SUB, e, termo()) }
                    else -> return e
                }
            }
        }

        /** Algo que pode começar um fator, para a multiplicação implícita (2x, 3(1+2), 2π). */
        private fun comecaFator(k: Tok?): Boolean = k == TX || k == TAbre || k is TFunc || k is TConst

        private fun termo(): Expr {
            var e = unario()
            while (true) {
                e = when {
                    eOp('*') -> { p++; Bin(Op.MUL, e, unario()) }
                    eOp('/') -> { p++; Bin(Op.DIV, e, unario()) }
                    comecaFator(olha()) -> Bin(Op.MUL, e, potencia())
                    olha() is TNum -> throw ErroMat(TipoErro.SINTAXE, (olha() as TNum).txt)
                    else -> return e
                }
            }
        }

        private fun unario(): Expr = when {
            eOp('-') -> { p++; Neg(unario()) }
            eOp('+') -> { p++; unario() }
            else -> potencia()
        }

        private fun potencia(): Expr {
            val base = posfixo()
            if (eOp('^')) {
                p++
                return Bin(Op.POT, base, unario())
            }
            return base
        }

        private fun posfixo(): Expr {
            var e = primario()
            while (true) {
                e = when {
                    eOp('%') -> { p++; Porcento(e) }
                    eOp('!') -> { p++; Fatorial(e) }
                    eOp('°') -> { p++; Graus(e) }
                    else -> return e
                }
            }
        }

        private fun primario(): Expr {
            val k = olha() ?: throw ErroMat(TipoErro.SINTAXE)
            p++
            return when (k) {
                is TNum -> Num(k.v)
                is TConst -> k.c
                TX -> VarX
                TAbre -> {
                    val e = soma()
                    if (olha() != TFecha) throw ErroMat(TipoErro.PARENTESES)
                    p++
                    e
                }
                // sen(30)² eleva o seno; sem parênteses o argumento vai até a potência: √4², sen 30°.
                is TFunc -> Func(
                    k.f,
                    when {
                        olha() == TAbre -> primario()
                        eOp('-') -> { p++; Neg(potencia()) }
                        else -> potencia()
                    },
                )
                TFecha -> throw ErroMat(TipoErro.PARENTESES)
                is TOp -> throw ErroMat(TipoErro.SINTAXE, k.c.toString())
            }
        }
    }
}
