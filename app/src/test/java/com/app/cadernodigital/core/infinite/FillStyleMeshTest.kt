package com.app.cadernodigital.core.infinite

import com.app.cadernodigital.core.geometry.Pt
import com.app.cadernodigital.core.model.Rgba
import com.app.cadernodigital.core.shapes.FillStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FillStyleMeshTest {

    private val square = listOf(Pt(0.0, 0.0), Pt(100.0, 0.0), Pt(100.0, 100.0), Pt(0.0, 100.0))
    private val red = Rgba(200, 0, 0)

    @Test fun lisoNaoMudaNada() {
        assertNull(FillStyleMesh.parts(listOf(square), FillStyle.SOLID, red, 0.5))
    }

    @Test fun degradeLinearVaiDaCorEmCimaAoTomClaroEmBaixo() {
        val part = FillStyleMesh.parts(listOf(square), FillStyle.GRADIENT, red, 0.5)!!.single()
        val m = part.mesh
        val colors = m.colors!!
        for (i in 0 until m.vertexCount) {
            val y = m.positions[2 * i + 1]
            val g = (colors[i] shr 8) and 0xFF
            if (y == 0.0) assertEquals(0, g)
            if (y == 100.0) assertTrue(g > 150)
        }
    }

    @Test fun degradeRadialSubdivideEClareiaOCentro() {
        val part = FillStyleMesh.parts(listOf(square), FillStyle.RADIAL, red, 0.5)!!.single()
        assertTrue(part.mesh.triangleCount > 100)
        val m = part.mesh
        var centerG = -1
        for (i in 0 until m.vertexCount) if (m.positions[2 * i] == 50.0 && m.positions[2 * i + 1] == 50.0) centerG = (m.colors!![i] shr 8) and 0xFF
        assertTrue(centerG > 150)
    }

    @Test fun hachuraFicaDentroDaForma() {
        val part = FillStyleMesh.parts(listOf(square), FillStyle.HATCH, red, 0.5)!!.single()
        val m = part.mesh
        assertFalse(m.isEmpty)
        for (i in 0 until m.vertexCount) {
            assertTrue(m.positions[2 * i] in -2.0..102.0)
            assertTrue(m.positions[2 * i + 1] in -2.0..102.0)
        }
    }

    @Test fun recorteDoSegmentoPeloAnel() {
        val segs = FillStyleMesh.clipSegment(Pt(-50.0, 50.0), Pt(150.0, 50.0), square)
        assertEquals(1, segs.size)
        assertEquals(0.0, segs[0].first.x, 1e-9)
        assertEquals(100.0, segs[0].second.x, 1e-9)
        assertTrue(FillStyleMesh.inside(Pt(10.0, 10.0), square))
        assertFalse(FillStyleMesh.inside(Pt(-1.0, 10.0), square))
    }

    @Test fun pontosSoDentro() {
        val tri = listOf(Pt(0.0, 0.0), Pt(100.0, 0.0), Pt(0.0, 100.0))
        val part = FillStyleMesh.parts(listOf(tri), FillStyle.DOTS, red, 0.5)!!.single()
        assertFalse(part.mesh.isEmpty)
    }
}
