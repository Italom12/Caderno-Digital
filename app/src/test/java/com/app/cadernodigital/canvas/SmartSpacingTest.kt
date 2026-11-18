package com.app.cadernodigital.canvas

import com.app.cadernodigital.core.geometry.Pt
import com.app.cadernodigital.core.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class SmartSpacingTest {

    // Dois quadrados com 20 de vão entre eles, na mesma fileira.
    private val a = Rect(0.0, 0.0, 10.0, 10.0)
    private val b = Rect(30.0, 0.0, 10.0, 10.0)

    @Test fun aCaixaEncostaComOMesmoVaoDepoisDoVizinho() {
        val box = Rect(62.0, 0.0, 10.0, 10.0) // vão de 22 até b; o certo é 20
        val s = SmartSpacing.snapX(box, listOf(a, b), 5.0)
        assertNotNull(s)
        assertEquals(-2.0, s!!.delta, 1e-9)
        assertEquals(2, s.gaps.size)
        assertEquals(20.0, s.gaps[0].length, 1e-9)
        assertEquals(20.0, s.gaps[1].length, 1e-9)
    }

    @Test fun foraDaFileiraOuLongeNaoPuxa() {
        assertNull(SmartSpacing.snapX(Rect(62.0, 50.0, 10.0, 10.0), listOf(a, b), 5.0))
        assertNull(SmartSpacing.snapX(Rect(80.0, 0.0, 10.0, 10.0), listOf(a, b), 5.0))
    }

    @Test fun noMeioExatoEntreDoisVizinhos() {
        val left = Rect(0.0, 0.0, 10.0, 10.0)
        val right = Rect(50.0, 0.0, 10.0, 10.0)
        val s = SmartSpacing.snapX(Rect(24.0, 0.0, 10.0, 10.0), listOf(left, right), 3.0)!!
        assertEquals(1.0, s.delta, 1e-9)
        assertEquals(s.gaps[0].length, s.gaps[1].length, 1e-9)
    }

    @Test fun oEspacamentoVerticalUsaAColuna() {
        val top = Rect(0.0, 0.0, 10.0, 10.0)
        val mid = Rect(0.0, 25.0, 10.0, 10.0)
        val s = SmartSpacing.snapY(Rect(0.0, 52.0, 10.0, 10.0), listOf(top, mid), 4.0)!!
        assertEquals(-2.0, s.delta, 1e-9)
        assertEquals(false, s.gaps[0].horizontal)
        assertEquals(35.0, s.gaps[0].from, 1e-9)
    }

    @Test fun mesmoTamanhoMantemOLadoParado() {
        val start = Rect(100.0, 100.0, 20.0, 20.0)
        val other = Rect(0.0, 0.0, 40.0, 15.0)
        val z = SmartSpacing.snapSize(Pt(138.0, 117.0), start, listOf(other), 3.0)
        assertEquals(2.0, z.dx, 1e-9)
        assertEquals(-2.0, z.dy, 1e-9)
        assertSame(other, z.sameW)
        assertSame(other, z.sameH)
    }

    @Test fun margensEspelhadas() {
        val page = Rect(0.0, 0.0, 100.0, 200.0)
        val (xs, ys) = SmartSpacing.mirrorMargins(page, listOf(Rect(10.0, 20.0, 5.0, 5.0)))
        assertEquals(listOf(85.0, 90.0), xs)
        assertEquals(listOf(175.0, 180.0), ys)
    }
}
