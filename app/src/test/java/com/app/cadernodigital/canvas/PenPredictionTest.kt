package com.app.cadernodigital.canvas

import com.app.cadernodigital.core.geometry.Pt
import com.app.cadernodigital.core.model.Rgba
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PenPredictionTest {

    private val cor = Rgba(0, 0, 0)

    @Test fun semPontosPrevistosNaoHaPonta() {
        assertNull(PenPrediction.tip(Pt(0.0, 0.0), 2.0, emptyList(), 50.0, cor, 0.1))
        assertNull(PenPrediction.tip(Pt(0.0, 0.0), 2.0, listOf(Pt(0.0, 0.0)), 50.0, cor, 0.1))
    }

    @Test fun aPontaFicaCortadaNoComprimentoMaximo() {
        val part = PenPrediction.tip(Pt(0.0, 0.0), 1.0, listOf(Pt(100.0, 0.0)), 10.0, cor, 0.1)
        assertNotNull(part)
        val m = part!!.mesh
        for (i in 0 until m.vertexCount) {
            // O fio vai até x = 10, mais a meia largura do disco da ponta.
            assertTrue(m.positions[2 * i] <= 11.0 + 1e-6)
            assertTrue(m.positions[2 * i] >= -1.0 - 1e-6)
        }
    }
}
