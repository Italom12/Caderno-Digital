package com.app.cadernodigital.core.matematica

import java.math.BigDecimal
import java.math.MathContext
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.round

/** Em que unidade os ângulos das funções trigonométricas vêm (e voltam, nas inversas). */
enum class Angulo { GRAUS, RADIANOS }

/** Calcula uma [Expr] sem x, com os erros de domínio ditos em [TipoErro]. */
class Calculadora(private val angulo: Angulo = Angulo.GRAUS) {

    fun valor(e: Expr): Double = limpo(bruto(e))

    private fun bruto(e: Expr): Double = when (e) {
        is Num -> e.v
        is Constante -> e.v
        is VarX -> throw ErroMat(TipoErro.NAO_POLINOMIAL)
        is Neg -> -valor(e.e)
        is Porcento -> valor(e.e) / 100.0
        is Graus -> valor(e.e)
        is Fatorial -> fatorial(valor(e.e))
        is Func -> funcao(e)
        is Bin -> binaria(e)
    }

    private fun binaria(e: Bin): Double {
        val a = valor(e.a)
        // 200 + 10% é 200 mais 10% de 200, como na calculadora.
        if ((e.op == Op.SOMA || e.op == Op.SUB) && e.b is Porcento) {
            val parte = a * valor(e.b.e) / 100.0
            return if (e.op == Op.SOMA) a + parte else a - parte
        }
        val b = valor(e.b)
        return when (e.op) {
            Op.SOMA -> a + b
            Op.SUB -> a - b
            Op.MUL -> a * b
            Op.DIV -> if (b == 0.0) throw ErroMat(TipoErro.DIVISAO_POR_ZERO) else a / b
            Op.POT -> potencia(a, b)
        }
    }

    private fun potencia(a: Double, b: Double): Double {
        if (a == 0.0 && b < 0) throw ErroMat(TipoErro.DIVISAO_POR_ZERO)
        if (a < 0 && b != floor(b)) {
            // (−8)^(1/3): raiz ímpar de número negativo existe; as outras não são reais.
            val inv = 1.0 / b
            val n = round(inv)
            if (abs(inv - n) < 1e-9 && n.toLong() % 2L != 0L) return -Math.pow(-a, b)
            throw ErroMat(TipoErro.RAIZ_NEGATIVA)
        }
        return Math.pow(a, b)
    }

    private fun fatorial(v: Double): Double {
        if (v < 0 || v != floor(v)) throw ErroMat(TipoErro.FATORIAL_INVALIDO)
        if (v > 170) throw ErroMat(TipoErro.MUITO_GRANDE)
        var r = 1.0
        for (k in 2..v.toInt()) r *= k
        return r
    }

    /** O ângulo de [arg] em radianos: em graus quando vem com ° ou quando essa é a unidade escolhida. */
    private fun emRadianos(arg: Expr): Pair<Double, Double?> {
        val graus = arg is Graus || angulo == Angulo.GRAUS
        val v = valor(arg)
        return if (graus) Math.toRadians(v) to v else v to null
    }

    private fun funcao(e: Func): Double {
        if (e.f.trig) {
            val (rad, graus) = emRadianos(e.arg)
            // Ângulos notáveis em graus saem exatos (sen 180° = 0, não 1,2 × 10⁻¹⁶).
            if (graus != null) {
                val m = ((graus % 360.0) + 360.0) % 360.0
                when (e.f) {
                    Funcao.SEN -> if (m % 180.0 == 0.0) return 0.0
                    Funcao.COS -> if (m % 180.0 == 90.0) return 0.0
                    Funcao.TG -> {
                        if (m % 180.0 == 90.0) throw ErroMat(TipoErro.FORA_DO_DOMINIO)
                        if (m % 180.0 == 0.0) return 0.0
                    }
                    else -> Unit
                }
            }
            return when (e.f) {
                Funcao.SEN -> Math.sin(rad)
                Funcao.COS -> Math.cos(rad)
                else -> {
                    if (abs(Math.cos(rad)) < 1e-12) throw ErroMat(TipoErro.FORA_DO_DOMINIO)
                    Math.tan(rad)
                }
            }
        }
        val x = valor(e.arg)
        val r = when (e.f) {
            Funcao.ARCSEN, Funcao.ARCCOS -> {
                if (x < -1 || x > 1) throw ErroMat(TipoErro.FORA_DO_DOMINIO)
                if (e.f == Funcao.ARCSEN) Math.asin(x) else Math.acos(x)
            }
            Funcao.ARCTG -> Math.atan(x)
            Funcao.LN -> if (x <= 0) throw ErroMat(TipoErro.LOG_INVALIDO) else Math.log(x)
            Funcao.LOG -> if (x <= 0) throw ErroMat(TipoErro.LOG_INVALIDO) else Math.log10(x)
            Funcao.RAIZ -> if (x < 0) throw ErroMat(TipoErro.RAIZ_NEGATIVA) else Math.sqrt(x)
            Funcao.RAIZ3 -> Math.cbrt(x)
            Funcao.ABS -> abs(x)
            Funcao.EXP -> Math.exp(x)
            else -> error("trig")
        }
        return if (e.f.inversa && angulo == Angulo.GRAUS) Math.toDegrees(r) else r
    }

    companion object {
        /** Tira o ruído do ponto flutuante (0,1 + 0,2 = 0,3) e recusa infinitos. */
        fun limpo(v: Double): Double {
            if (v.isNaN()) throw ErroMat(TipoErro.FORA_DO_DOMINIO)
            if (v.isInfinite()) throw ErroMat(TipoErro.MUITO_GRANDE)
            if (v == 0.0) return 0.0
            if (abs(v) < 1e-13) return 0.0
            if (abs(v) >= 1e15) return v
            return BigDecimal(v).round(MathContext(13)).toDouble()
        }
    }
}

/** Números como se escreve no Brasil: vírgula decimal, sinal de menos de verdade, sem ruído. */
object NumeroBr {

    /** [v] com até 10 algarismos significativos; muito grande ou muito pequeno em notação científica. */
    fun formatar(v: Double, menos: String = "−"): String {
        if (v == 0.0) return "0"
        val sinal = if (v < 0) menos else ""
        val a = abs(v)
        if (a >= 1e15 || a < 1e-9) {
            val exp = floor(Math.log10(a)).toInt()
            val mant = a / Math.pow(10.0, exp.toDouble())
            return "$sinal${simples(mant, 6)} × 10^$exp"
        }
        return sinal + simples(a, 10)
    }

    private fun simples(a: Double, digitos: Int): String =
        BigDecimal(a).round(MathContext(digitos)).stripTrailingZeros().toPlainString().replace('.', ',')

    /** [v] como fração p/q (q ≤ [maxDen]) quando é exatamente uma, senão null. Inteiros dão null. */
    fun fracao(v: Double, maxDen: Long = 1000): Pair<Long, Long>? {
        if (v == floor(v) || abs(v) > 1e9) return null
        // Frações contínuas: o primeiro convergente que bate com o número é a fração mais simples.
        var h0 = 0L; var h1 = 1L; var k0 = 1L; var k1 = 0L
        var x = abs(v)
        repeat(30) {
            val a = floor(x).toLong()
            val h2 = a * h1 + h0
            val k2 = a * k1 + k0
            if (k2 > maxDen) return null
            h0 = h1; h1 = h2; k0 = k1; k1 = k2
            if (abs(h1.toDouble() / k1 - abs(v)) < 1e-9 * maxOf(1.0, abs(v))) return (if (v < 0) -h1 else h1) to k1
            val resto = x - a
            if (resto < 1e-12) return null
            x = 1.0 / resto
        }
        return null
    }

    fun fracaoTexto(v: Double, menos: String = "−"): String? =
        fracao(v)?.let { (p, q) -> (if (p < 0) menos else "") + "${abs(p)}/$q" }

    /** O número em LaTeX: fração vira \frac, vírgula decimal protegida. */
    fun latex(v: Double, comoFracao: Boolean = false): String {
        if (comoFracao) fracao(v)?.let { (p, q) -> return (if (p < 0) "-" else "") + "\\frac{${abs(p)}}{$q}" }
        return formatar(v, "-").replace(",", "{,}").replace(" × 10^", " \\times 10^").let {
            if ("\\times 10^" in it) it.replace(Regex("""10\^(-?\d+)"""), "10^{$1}") else it
        }
    }
}
