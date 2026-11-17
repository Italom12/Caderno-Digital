package com.app.cadernodigital.core.matematica

/**
 * Escreve uma [Expr] de volta: como texto para ler na tela ([texto]) e como LaTeX para virar
 * fórmula na página ([latex]). Os parênteses saem só onde fazem falta.
 */
object Escrita {

    private const val PREC_NEG = 3
    private const val PREC_POS = 5

    private fun prec(e: Expr): Int = when (e) {
        is Bin -> if (e.op == Op.MUL && implicita(e)) 3 else e.op.prec
        is Neg -> PREC_NEG
        is Num -> if (e.v < 0) PREC_NEG else 9
        else -> 9
    }

    /** 2x, 3x², 2π: o número colado no que multiplica. */
    private fun implicita(e: Bin): Boolean =
        (e.a is Num || (e.a is Neg && e.a.e is Num)) && (e.b is VarX || e.b is Constante || (e.b is Bin && e.b.op == Op.POT && e.b.a is VarX))

    fun texto(e: Expr): String = when (e) {
        is Num -> NumeroBr.formatar(e.v)
        is Constante -> e.nome
        is VarX -> "x"
        is Neg -> "−" + filho(e.e, PREC_NEG + 1)
        is Porcento -> filho(e.e, PREC_POS) + "%"
        is Fatorial -> filho(e.e, PREC_POS) + "!"
        is Graus -> filho(e.e, PREC_POS) + "°"
        is Func -> when (e.f) {
            Funcao.RAIZ, Funcao.RAIZ3 -> e.f.exibir + (if (simples(e.arg)) texto(e.arg) else "(" + texto(e.arg) + ")")
            Funcao.ABS -> "|" + texto(e.arg) + "|"
            else -> e.f.exibir + "(" + texto(e.arg) + ")"
        }
        is Bin -> {
            val p = prec(e)
            when {
                e.op == Op.MUL && implicita(e) -> texto(e.a) + texto(e.b)
                e.op == Op.POT -> filho(e.a, PREC_POS) + (sobrescrito(e.b) ?: ("^" + filho(e.b, PREC_POS)))
                else -> {
                    // À direita de − e ÷ a mesma precedência precisa de parênteses: 5 − (2 + 1).
                    val direita = if (e.op == Op.SUB || e.op == Op.DIV) p + 1 else p
                    // Um negativo à direita vai entre parênteses: 2 × (−3), 5 − (−1).
                    val b = if (negativo(e.b)) "(" + texto(e.b) + ")" else filho(e.b, direita)
                    filho(e.a, p) + " " + e.op.simbolo + " " + b
                }
            }
        }
    }

    /** Expoente inteiro pequeno escrito no alto: x², 10³. */
    private fun sobrescrito(e: Expr): String? {
        if (e !is Num || e.v < 0 || e.v > 99 || e.v != Math.floor(e.v)) return null
        return e.v.toInt().toString().map { "⁰¹²³⁴⁵⁶⁷⁸⁹"[it - '0'] }.joinToString("")
    }

    private fun negativo(e: Expr): Boolean = e is Neg || (e is Num && e.v < 0)

    private fun simples(e: Expr): Boolean = (e is Num && e.v >= 0) || e is Constante || e is VarX

    private fun filho(e: Expr, minimo: Int): String = if (prec(e) < minimo) "(" + texto(e) + ")" else texto(e)

    fun latex(e: Expr): String = when (e) {
        is Num -> NumeroBr.latex(e.v)
        is Constante -> e.latex
        is VarX -> "x"
        is Neg -> "-" + filhoL(e.e, PREC_NEG + 1)
        is Porcento -> filhoL(e.e, PREC_POS) + "\\%"
        is Fatorial -> filhoL(e.e, PREC_POS) + "!"
        is Graus -> filhoL(e.e, PREC_POS) + "^{\\circ}"
        is Func -> when (e.f) {
            Funcao.RAIZ -> "\\sqrt{" + latex(e.arg) + "}"
            Funcao.RAIZ3 -> "\\sqrt[3]{" + latex(e.arg) + "}"
            Funcao.ABS -> "\\left|" + latex(e.arg) + "\\right|"
            Funcao.SEN, Funcao.TG, Funcao.ARCSEN, Funcao.ARCTG -> "\\mathrm{${e.f.exibir}}\\left(" + latex(e.arg) + "\\right)"
            else -> "\\${e.f.exibir}\\left(" + latex(e.arg) + "\\right)"
        }
        is Bin -> {
            val p = prec(e)
            when {
                e.op == Op.DIV -> "\\frac{" + latex(e.a) + "}{" + latex(e.b) + "}"
                e.op == Op.MUL && implicita(e) -> latex(e.a) + latex(e.b)
                e.op == Op.POT -> filhoL(e.a, PREC_POS) + "^{" + latex(e.b) + "}"
                else -> {
                    val direita = if (e.op == Op.SUB) p + 1 else p
                    val sinal = when (e.op) { Op.SOMA -> " + "; Op.SUB -> " - "; else -> " \\cdot " }
                    val b = if (negativo(e.b)) "\\left(" + latex(e.b) + "\\right)" else filhoL(e.b, direita)
                    filhoL(e.a, p) + sinal + b
                }
            }
        }
    }

    private fun filhoL(e: Expr, minimo: Int): String =
        if (prec(e) < minimo) "\\left(" + latex(e) + "\\right)" else latex(e)
}
