package com.app.cadernodigital.canvas

import com.app.cadernodigital.core.geometry.Pt
import com.app.cadernodigital.core.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SmartGuidesTest {
    private val page = Rect(0.0, 0.0, 1000.0, 1400.0)
    private val other = Rect(200.0, 300.0, 100.0, 50.0) // esquerda 200, centro 250, direita 300

    @Test fun boxSnapsLeftEdgeToOtherLeftEdge() {
        val g = SmartGuides.build(page, listOf(other))
        val s = SmartGuides.snapBox(Rect(203.0, 700.0, 80.0, 40.0), g, 6.0)
        assertEquals(-3.0, s.dx, 1e-9)
        assertEquals(200.0, s.x!!, 1e-9)
    }

    @Test fun boxSnapsCenterToPageCenter() {
        val g = SmartGuides.build(page, emptyList())
        val s = SmartGuides.snapBox(Rect(452.0, 10.0, 100.0, 100.0), g, 6.0) // centro 502
        assertEquals(-2.0, s.dx, 1e-9)
        assertEquals(500.0, s.x!!, 1e-9)
    }

    @Test fun nothingWithinToleranceLeavesBoxAlone() {
        val g = SmartGuides.build(page, listOf(other))
        val s = SmartGuides.snapBox(Rect(420.0, 820.0, 30.0, 30.0), g, 4.0)
        assertEquals(0.0, s.dx, 1e-9)
        assertEquals(0.0, s.dy, 1e-9)
        assertNull(s.x)
        assertNull(s.y)
    }

    @Test fun nearestGuideWins() {
        val g = SmartGuides.build(page, listOf(other))
        // O topo (349) fica a 1 da base do outro (350); o meio (354) já está a 4: vence o mais perto.
        val s = SmartGuides.snapBox(Rect(600.0, 349.0, 10.0, 10.0), g, 6.0) // topo 349 → base do outro 350
        assertEquals(1.0, s.dy, 1e-9)
        assertEquals(350.0, s.y!!, 1e-9)
    }

    @Test fun pointSnap() {
        val g = SmartGuides.build(page, listOf(other))
        val s = SmartGuides.snapPoint(Pt(298.0, 997.0), g, 5.0)
        assertEquals(2.0, s.dx, 1e-9)
        assertNull(s.y)
    }

    @Test fun angleSnapsToMultiplesOf45() {
        assertEquals(Math.PI / 4, SmartGuides.snapAngle(Math.toRadians(47.0)), 1e-9)
        assertEquals(0.0, SmartGuides.snapAngle(Math.toRadians(-3.0)), 1e-9)
        assertEquals(Math.toRadians(30.0), SmartGuides.snapAngle(Math.toRadians(30.0)), 1e-9)
    }
}
