package com.app.cadernodigital.core.matematica

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AvancadoTest {

    private fun perto(esperado: List<Double>, achado: List<Double>, tol: Double = 1e-6) {
        assertEquals(esperado.size, achado.size)
        esperado.sorted().zip(achado.sorted()).forEach { (a, b) -> assertEquals(a, b, tol) }
    }

    @Test fun sistema2x2() {
        val s = Solucionador.resolver("2x + y = 5; x − y = 1")
        assertEquals(TipoSolucao.SISTEMA, s.tipo)
        assertEquals(listOf("x", "y"), s.nomes)
        perto(listOf(2.0, 1.0), s.raizes)
        assertEquals("-3", s.passos.filterIsInstance<PassoDeterminante>().first().valor.replace('−', '-'))
    }

    @Test fun sistema3x3ComLinhasEVirgula() {
        val s = Solucionador.resolver("x + y + z = 6\n2x − y + z = 3\nx + 2y − z = 2")
        assertEquals(TipoSolucao.SISTEMA, s.tipo)
        perto(listOf(1.0, 2.0, 3.0), s.raizes)
        val s2 = Solucionador.resolver("0,5x + y = 2 e x − 2(y − 1) = 4")
        perto(listOf(3.0, 0.5), s2.raizes)
    }

    @Test fun sistemaImpossivelEIndeterminado() {
        assertEquals(TipoSolucao.SISTEMA_IMPOSSIVEL, Solucionador.resolver("x + y = 1; 2x + 2y = 5").tipo)
        assertEquals(TipoSolucao.SISTEMA_INDETERMINADO, Solucionador.resolver("x + y = 1; 2x + 2y = 2").tipo)
    }

    @Test fun terceiroGrauComRaizRacional() {
        val s = Solucionador.resolver("x³ − 6x² + 11x − 6 = 0")
        assertEquals(TipoSolucao.TERCEIRO_GRAU, s.tipo)
        assertFalse(s.aproximado)
        perto(listOf(1.0, 2.0, 3.0), s.raizes)
        assertTrue(s.passos.any { it is PassoRaizRacional })
        perto(listOf(2.0), Solucionador.resolver("x³ = 8").raizes)
        perto(listOf(0.5), Solucionador.resolver("2x³ − x² = 0").raizes.filter { it != 0.0 })
    }

    @Test fun terceiroGrauSemRaizRacionalUsaCardano() {
        val s = Solucionador.resolver("x³ − 2 = 0")
        assertTrue(s.aproximado)
        perto(listOf(Math.cbrt(2.0)), s.raizes)
        val tres = Solucionador.resolver("x³ − 3x + 1 = 0")
        assertEquals(3, tres.raizes.size)
        for (r in tres.raizes) assertEquals(0.0, r * r * r - 3 * r + 1, 1e-9)
        assertTrue(tres.passos.any { it is PassoCardano })
    }

    @Test fun xNoDenominador() {
        perto(listOf(0.5), Solucionador.resolver("1/x = 2").raizes)
        perto(listOf(3.0), Solucionador.resolver("(x + 1)/(x − 1) = 2").raizes)
        val d = Solucionador.resolver("x²/(x − 1) = 1/(x − 1)")
        perto(listOf(-1.0), d.raizes)
        assertTrue(d.passos.any { it is PassoDescartada })
        assertEquals(TipoSolucao.IMPOSSIVEL, Solucionador.resolver("x/(x − 2) = 2/(x − 2)").tipo)
    }

    @Test fun naoConfundeComSistema() {
        assertFalse(Sistemas.pareceSistema("2x + 3 = 7"))
        assertFalse(Sistemas.pareceSistema("2 + y"))
        assertTrue(Sistemas.pareceSistema("x + y = 2"))
    }
}
