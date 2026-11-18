package com.app.cadernodigital.core.matematica

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class SolucionadorTest {

    private fun valor(s: String, angulo: Angulo = Angulo.GRAUS): Double {
        val r = Solucionador.resolver(s, angulo)
        assertEquals("tipo de \"$s\"", TipoSolucao.CONTA, r.tipo)
        return r.valor!!
    }

    private fun igual(esperado: Double, s: String, angulo: Angulo = Angulo.GRAUS) =
        assertEquals("\"$s\"", esperado, valor(s, angulo), 1e-9 * maxOf(1.0, Math.abs(esperado)))

    private fun erro(tipo: TipoErro, s: String) {
        try {
            Solucionador.resolver(s)
            fail("\"$s\" deveria dar $tipo")
        } catch (e: ErroMat) {
            assertEquals("\"$s\"", tipo, e.tipo)
        }
    }

    // ---------------- aritmética ----------------

    @Test fun ordemDasOperacoes() {
        igual(14.0, "2 + 3 × 4")
        igual(20.0, "(2 + 3) × 4")
        igual(2.0, "10 - 4 - 4")
        igual(1.0, "8 / 4 / 2")
        igual(-4.0, "-2^2")
        igual(4.0, "(-2)^2")
        igual(512.0, "2^3^2")
        igual(0.5, "2^-1")
        igual(7.0, "1 + 2 * 3")
        igual(-1.0, "--1 - 2")
    }

    @Test fun grafiasDoCaderno() {
        igual(12.0, "3 x 4")
        igual(12.0, "3x4")
        igual(12.0, "3·4")
        igual(5.0, "10 ÷ 2")
        igual(5.0, "10 : 2")
        igual(-1.0, "2 − 3")
        igual(2.5, "1,5 + 1")
        igual(9.0, "3²")
        igual(16.0, "2⁴")
        igual(0.5, "2⁻¹")
        igual(6.0, "[1 + 2] × {2}")
        igual(14.0, "2 + 3 × 4 =")
        igual(14.0, "2 + 3 × 4 = ?")
        igual(3.0, "  1+2  ")
    }

    @Test fun multiplicacaoImplicita() {
        igual(15.0, "3(4 + 1)")
        igual(6.0, "(1 + 2)(1 + 1)")
        igual(2 * Math.PI, "2π")
        igual(2 * Math.PI, "2pi")
        igual(6.0, "2√9")
        igual(2 * Math.E, "2e")
    }

    @Test fun raizesEPotencias() {
        igual(4.0, "√16")
        igual(5.0, "√(9 + 16)")
        igual(5.0, "raiz(25)")
        igual(3.0, "sqrt(9)")
        igual(2.0, "∛8")
        igual(-2.0, "cbrt(-8)")
        igual(-2.0, "(-8)^(1/3)")
        igual(4.0, "√4^2")
        igual(1.0, "5^0")
    }

    @Test fun trigonometriaEmGraus() {
        igual(0.5, "sen(30)")
        igual(0.5, "sin 30")
        igual(0.0, "sen(180)")
        igual(0.0, "cos(90)")
        igual(-1.0, "cos(180)")
        igual(1.0, "tg(45)")
        igual(30.0, "arcsen(0,5)")
        igual(45.0, "arctg(1)")
        igual(0.25, "sen(30)^2")
        erro(TipoErro.FORA_DO_DOMINIO, "tg(90)")
        erro(TipoErro.FORA_DO_DOMINIO, "arcsen(2)")
    }

    @Test fun trigonometriaEmRadianos() {
        igual(0.0, "sen(π)", Angulo.RADIANOS)
        igual(1.0, "sen(π/2)", Angulo.RADIANOS)
        igual(0.5, "sen(30°)", Angulo.RADIANOS)
        igual(Math.PI / 2, "arcsen(1)", Angulo.RADIANOS)
    }

    @Test fun logaritmos() {
        igual(2.0, "log(100)")
        igual(1.0, "ln(e)")
        igual(3.0, "log 1000")
        igual(1.0, "exp(0)")
        erro(TipoErro.LOG_INVALIDO, "log(0)")
        erro(TipoErro.LOG_INVALIDO, "ln(-1)")
    }

    @Test fun porcentagem() {
        igual(0.5, "50%")
        igual(220.0, "200 + 10%")
        igual(180.0, "200 - 10%")
        igual(20.0, "10% de 200")
        igual(20.0, "200 × 10%")
        igual(30.0, "15% × 200")
    }

    @Test fun fatorialEAbsoluto() {
        igual(120.0, "5!")
        igual(1.0, "0!")
        igual(3.0, "abs(-3)")
        erro(TipoErro.FATORIAL_INVALIDO, "2,5!")
        erro(TipoErro.FATORIAL_INVALIDO, "(-1)!")
    }

    @Test fun ruidoDoPontoFlutuanteSome() {
        igual(0.3, "0,1 + 0,2")
        assertEquals("0,3", Solucionador.resolver("0,1 + 0,2").valorTexto)
        assertEquals("1", Solucionador.resolver("sen(30) × 2").valorTexto)
    }

    @Test fun errosDeLeitura() {
        erro(TipoErro.VAZIA, "   ")
        erro(TipoErro.PARENTESES, "(1 + 2")
        erro(TipoErro.PARENTESES, "1 + 2)")
        erro(TipoErro.SINTAXE, "1 + ")
        erro(TipoErro.SINTAXE, "* 2")
        erro(TipoErro.DESCONHECIDO, "2 + y")
        erro(TipoErro.DESCONHECIDO, "2 & 3")
        erro(TipoErro.VARIOS_IGUAIS, "1 = 1 = 1")
        erro(TipoErro.SINTAXE, "1,2,3")
    }

    @Test fun errosDeConta() {
        erro(TipoErro.DIVISAO_POR_ZERO, "1 / 0")
        erro(TipoErro.DIVISAO_POR_ZERO, "5 ÷ (2 - 2)")
        erro(TipoErro.RAIZ_NEGATIVA, "√(-4)")
        erro(TipoErro.RAIZ_NEGATIVA, "(-4)^0,5")
        erro(TipoErro.MUITO_GRANDE, "10^400")
        erro(TipoErro.MUITO_GRANDE, "200!")
    }

    // ---------------- passos ----------------

    @Test fun passosSeguemAOrdemDasOperacoes() {
        val r = Solucionador.resolver("2 + 3 × 4")
        val ops = r.passos.filterIsInstance<Passo.Operacao>()
        assertEquals(2, ops.size)
        assertEquals(TipoOperacao.MULTIPLICACAO, ops[0].tipo)
        assertEquals("3 × 4 = 12", ops[0].conta)
        assertEquals("2 + 12", ops[0].depois)
        assertEquals(TipoOperacao.SOMA, ops[1].tipo)
        assertEquals("2 + 12 = 14", ops[1].conta)
        assertEquals("14", ops[1].depois)
    }

    @Test fun passosDentroDosParentesesPrimeiro() {
        val ops = Solucionador.resolver("(2 + 3) × (4 − 1)").passos.filterIsInstance<Passo.Operacao>()
        assertEquals(listOf("2 + 3 = 5", "4 − 1 = 3", "5 × 3 = 15"), ops.map { it.conta })
        assertEquals("5 × (4 − 1)", ops[0].depois)
    }

    @Test fun passosDePorcentagemERaiz() {
        val ops = Solucionador.resolver("200 + 10%").passos.filterIsInstance<Passo.Operacao>()
        assertEquals(1, ops.size)
        assertEquals(TipoOperacao.PORCENTAGEM, ops[0].tipo)
        assertEquals("200 + 10% = 220", ops[0].conta)
        val raiz = Solucionador.resolver("√16 + 1").passos.filterIsInstance<Passo.Operacao>()
        assertEquals(TipoOperacao.RAIZ, raiz[0].tipo)
        assertEquals("√16 = 4", raiz[0].conta)
    }

    @Test fun numeroSozinhoNaoTemPassos() {
        val r = Solucionador.resolver("42")
        assertTrue(r.passos.isEmpty())
        assertEquals("42", r.valorTexto)
        assertTrue(Solucionador.resolver("-5").passos.isEmpty())
    }

    @Test fun negativosAparecemEntreParenteses() {
        val ops = Solucionador.resolver("2 × (1 − 4)").passos.filterIsInstance<Passo.Operacao>()
        assertEquals("1 − 4 = −3", ops[0].conta)
        assertEquals("2 × (−3)", ops[0].depois)
    }

    // ---------------- igualdades sem x ----------------

    @Test fun igualdadeSemXEVerificada() {
        assertEquals(TipoSolucao.VERDADEIRO, Solucionador.resolver("2 + 2 = 4").tipo)
        assertEquals(TipoSolucao.FALSO, Solucionador.resolver("2 + 2 = 5").tipo)
        assertEquals(TipoSolucao.VERDADEIRO, Solucionador.resolver("0,1 + 0,2 = 0,3").tipo)
    }

    // ---------------- 1º grau ----------------

    @Test fun primeiroGrau() {
        val r = Solucionador.resolver("2x + 3 = 7")
        assertEquals(TipoSolucao.PRIMEIRO_GRAU, r.tipo)
        assertEquals(listOf(2.0), r.raizes)
        assertEquals("2x + 3 = 7", r.enunciado)
        val passos = r.passos
        assertEquals(Passo.FormaGeral(1, "2x − 4 = 0"), passos[0])
        assertEquals(Passo.Isolar("2x = 4"), passos[1])
        assertEquals(Passo.Dividir("x = 4 ÷ 2", "2"), passos[2])
        assertTrue(r.latex.endsWith("\\Rightarrow x = 2"))
    }

    @Test fun primeiroGrauComXDosDoisLados() {
        val r = Solucionador.resolver("5x - 2 = 3x + 8")
        assertEquals(listOf(5.0), r.raizes)
        val r2 = Solucionador.resolver("3(x + 2) = 12")
        assertEquals(listOf(2.0), r2.raizes)
        val r3 = Solucionador.resolver("x/2 + 1 = 4")
        assertEquals(listOf(6.0), r3.raizes)
    }

    @Test fun primeiroGrauComFracao() {
        val r = Solucionador.resolver("3x = 2")
        assertEquals(2.0 / 3.0, r.raizes[0], 1e-12)
        assertEquals(listOf("2/3 ≈ 0,6667"), r.raizesTexto)
        assertTrue(r.latex.endsWith("x = \\frac{2}{3}"))
        val neg = Solucionador.resolver("-2x = 3")
        assertEquals(listOf("−3/2 ≈ −1,5"), neg.raizesTexto)
    }

    @Test fun xSemCoeficienteNaoDivide() {
        val r = Solucionador.resolver("x + 5 = 2")
        assertEquals(listOf(-3.0), r.raizes)
        assertTrue(r.passos.none { it is Passo.Dividir })
    }

    @Test fun expressaoComXSemIgualEIgualadaAZero() {
        val r = Solucionador.resolver("2x - 8")
        assertEquals(TipoSolucao.PRIMEIRO_GRAU, r.tipo)
        assertTrue(r.passos.first() is Passo.IgualarAZero)
        assertEquals(listOf(4.0), r.raizes)
    }

    @Test fun identidadeEImpossivel() {
        assertEquals(TipoSolucao.IDENTIDADE, Solucionador.resolver("2x + 2 = 2(x + 1)").tipo)
        assertEquals(TipoSolucao.IMPOSSIVEL, Solucionador.resolver("x + 1 = x + 2").tipo)
    }

    // ---------------- 2º grau ----------------

    @Test fun bhaskaraDuasRaizes() {
        val r = Solucionador.resolver("x² - 5x + 6 = 0")
        assertEquals(TipoSolucao.SEGUNDO_GRAU, r.tipo)
        assertEquals(listOf(3.0, 2.0), r.raizes)
        assertTrue(Passo.FormaGeral(2, "x² − 5x + 6 = 0") in r.passos)
        assertTrue(Passo.Coeficientes("1", "−5", "6") in r.passos)
        val delta = r.passos.filterIsInstance<Passo.Delta>().single()
        assertEquals("1", delta.valor)
        assertEquals("Δ = b² − 4ac = (−5)² − 4 × 1 × 6", delta.conta)
        val raizes = r.passos.filterIsInstance<Passo.Raiz>()
        assertEquals("(5 + 1) ÷ 2", raizes[0].conta)
        assertEquals("3", raizes[0].valor)
        assertEquals("(5 − 1) ÷ 2", raizes[1].conta)
        assertTrue(r.latex.contains("x_1 = 3"))
        assertTrue(r.latex.contains("x_2 = 2"))
    }

    @Test fun bhaskaraComXAoQuadradoEscritoDeVariosJeitos() {
        assertEquals(listOf(3.0, 2.0), Solucionador.resolver("x^2 - 5x + 6 = 0").raizes)
        assertEquals(listOf(3.0, 2.0), Solucionador.resolver("x*x + 6 = 5x").raizes)
        assertEquals(listOf(3.0, 2.0), Solucionador.resolver("(x - 2)(x - 3) = 0").raizes)
        assertEquals(listOf(2.0, -2.0), Solucionador.resolver("x² = 4").raizes)
        assertEquals(listOf(0.0, -3.0), Solucionador.resolver("x² + 3x = 0").raizes)
    }

    @Test fun bhaskaraRaizesFracionarias() {
        val r = Solucionador.resolver("2x² - 3x + 1 = 0")
        assertEquals(listOf(1.0, 0.5), r.raizes)
        assertEquals(listOf("1", "1/2 ≈ 0,5"), r.raizesTexto)
    }

    @Test fun bhaskaraRaizIrracional() {
        val r = Solucionador.resolver("x² - 2 = 0")
        assertEquals(Math.sqrt(2.0), r.raizes[0], 1e-9)
        assertEquals(-Math.sqrt(2.0), r.raizes[1], 1e-9)
        assertTrue(r.passos.filterIsInstance<Passo.Raiz>()[0].conta.contains("√8"))
    }

    @Test fun bhaskaraComANegativo() {
        val r = Solucionador.resolver("-x² + 4 = 0")
        assertEquals(setOf(2.0, -2.0), r.raizes.toSet())
        assertTrue(r.passos.filterIsInstance<Passo.Raiz>()[0].conta.endsWith("÷ (−2)"))
    }

    @Test fun deltaZero() {
        val r = Solucionador.resolver("x² - 4x + 4 = 0")
        assertEquals(TipoSolucao.SEGUNDO_GRAU, r.tipo)
        assertEquals(listOf(2.0), r.raizes)
        assertTrue(r.passos.any { it is Passo.RaizDupla })
    }

    @Test fun deltaNegativo() {
        val r = Solucionador.resolver("x² + 1 = 0")
        assertEquals(TipoSolucao.SEM_RAIZ_REAL, r.tipo)
        assertTrue(r.raizes.isEmpty())
        assertEquals("x = ± i", r.passos.filterIsInstance<Passo.DeltaNegativo>().single().complexas)
        val r2 = Solucionador.resolver("x² + 2x + 5 = 0")
        assertEquals("x = −1 ± 2i", r2.passos.filterIsInstance<Passo.DeltaNegativo>().single().complexas)
    }

    @Test fun equacoesQueNaoSabeResolver() {
        erro(TipoErro.GRAU_ALTO, "x⁴ = 8")
        erro(TipoErro.NAO_POLINOMIAL, "sen(x) = 0")
        erro(TipoErro.NAO_POLINOMIAL, "raiz(x) = 2")
        erro(TipoErro.NAO_POLINOMIAL, "2^x = 8")
        erro(TipoErro.SINTAXE, "= 3")
        // "=" no fim pede o resultado; com x, a expressão é igualada a zero.
        assertEquals(listOf(-1.0), Solucionador.resolver("x + 1 =").raizes)
    }

    // ---------------- números e escrita ----------------

    @Test fun formatoBrasileiro() {
        assertEquals("1,5", NumeroBr.formatar(1.5))
        assertEquals("−2", NumeroBr.formatar(-2.0))
        assertEquals("0", NumeroBr.formatar(-0.0))
        assertEquals("0,3333333333", NumeroBr.formatar(1.0 / 3))
        assertEquals("1234567", NumeroBr.formatar(1234567.0))
        assertEquals("1 × 10^20", NumeroBr.formatar(1e20))
        assertEquals("2,5 × 10^-10", NumeroBr.formatar(2.5e-10))
    }

    @Test fun fracoes() {
        assertEquals(3L to 4L, NumeroBr.fracao(0.75))
        assertEquals(-1L to 3L, NumeroBr.fracao(-1.0 / 3))
        assertNull(NumeroBr.fracao(2.0))
        assertNull(NumeroBr.fracao(Math.PI))
        assertEquals("\\frac{3}{4}", NumeroBr.latex(0.75, true))
        assertEquals("0{,}75", NumeroBr.latex(0.75))
    }

    @Test fun latexDasContas() {
        assertEquals("2 + 3 \\cdot 4 = 14", Solucionador.resolver("2 + 3 × 4").latex)
        assertEquals("\\frac{1}{3} = \\frac{1}{3} \\approx 0{,}3333", Solucionador.resolver("1/3").latex)
        assertEquals("\\sqrt{16} = 4", Solucionador.resolver("√16").latex)
        assertEquals("2^{10} = 1024", Solucionador.resolver("2^10").latex)
        assertEquals("\\mathrm{sen}\\left(30\\right) = 0{,}5", Solucionador.resolver("sen(30)").latex)
        assertEquals("2x + 3 = 7 \\Rightarrow x = 2", Solucionador.resolver("2x+3=7").latex)
    }

    @Test fun textoDoEnunciado() {
        assertEquals("2 + 3 × 4", Solucionador.resolver("2+3*4").enunciado)
        assertEquals("(2 + 3) × 4", Solucionador.resolver("(2+3)*4").enunciado)
        assertEquals("10 − (2 + 1)", Solucionador.resolver("10-(2+1)").enunciado)
        assertEquals("(−2)²", Solucionador.resolver("(-2)^2").enunciado)
        assertEquals("2^(1 + 1)", Solucionador.resolver("2^(1+1)").enunciado)
        assertEquals("x² − 5x + 6 = 0", Solucionador.resolver("x²-5x+6=0").enunciado)
        assertEquals("3x² = 12", Solucionador.resolver("3x^2=12").enunciado)
        assertEquals("−2x = 3", Solucionador.resolver("-2x=3").enunciado)
        assertEquals("sen(30°)", Solucionador.resolver("sen 30°").enunciado)
    }

    @Test fun polinomioEscrito() {
        assertEquals("x² − 5x + 6", Solucionador.polinomioTexto(doubleArrayOf(6.0, -5.0, 1.0)))
        assertEquals("−x + 0,5", Solucionador.polinomioTexto(doubleArrayOf(0.5, -1.0)))
        assertEquals("0", Solucionador.polinomioTexto(doubleArrayOf(0.0)))
    }
}
