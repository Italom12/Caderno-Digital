package com.app.cadernodigital.canvas

import com.app.cadernodigital.core.geometry.Pt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Esquadros e transferidor: contorno, lados, ímã (projeção) e ângulo. */
class DraftingToolsTest {

    private fun tool(kind: RulerKind) = Ruler().apply {
        center = Pt(0.0, 0.0)
        angleRad = 0.0
        thicknessPx = 100.0
        sizePx = 300.0
        this.kind = kind
        visible = true
    }

    @Test fun kindCyclesThroughAll() {
        var k = RulerKind.STRAIGHT
        val seen = HashSet<RulerKind>()
        repeat(RulerKind.entries.size) { seen.add(k); k = k.next() }
        assertEquals(RulerKind.entries.toSet(), seen)
        assertEquals(RulerKind.STRAIGHT, k)
        assertFalse(RulerKind.STRAIGHT.finite)
        assertTrue(RulerKind.PROTRACTOR.finite)
    }

    @Test fun square45HasRightAngleAndEqualLegs() {
        val t = tool(RulerKind.SQUARE_45)
        val (a, b, c) = t.outline()
        assertEquals(300.0, a.distanceTo(b), 1e-9)
        assertEquals(300.0, a.distanceTo(c), 1e-9)
        val ab = b - a
        val ac = c - a
        assertEquals(0.0, ab.x * ac.x + ab.y * ac.y, 1e-9)
        assertTrue(t.finiteContains(Pt(0.0, 0.0)))     // o centroide fica dentro
        assertFalse(t.finiteContains(Pt(250.0, -250.0)))
    }

    @Test fun square60HasThirtyDegreeCorner() {
        val t = tool(RulerKind.SQUARE_60)
        val (a, b, c) = t.outline()
        val u = (a - b).normalized()
        val v = (c - b).normalized()
        assertEquals(30.0, Math.toDegrees(kotlin.math.acos(u.x * v.x + u.y * v.y)), 1e-6)
    }

    @Test fun edgeOutwardNormalsPointOut() {
        val t = tool(RulerKind.SQUARE_45)
        for (e in t.edges()) {
            e as RulerEdge.Line
            val mid = (e.a + e.b) * 0.5
            assertTrue(t.outwardOffset(e, mid + e.outward * 5.0) > 0.0)
            assertTrue(t.finiteContains(mid - e.outward * 5.0))
        }
    }

    @Test fun projectOnLegKeepsAlong() {
        val t = tool(RulerKind.SQUARE_45)
        val base = t.edges()[0] as RulerEdge.Line // a → b, a base (y = 100)
        val p = t.projectOnEdge(base, Pt(50.0, 130.0))
        assertEquals(50.0, p.x, 1e-9)
        assertEquals(100.0, p.y, 1e-9)
        assertEquals(0.0, t.beyondEnds(base, Pt(50.0, 130.0)), 1e-9)
        assertEquals(20.0, t.beyondEnds(base, Pt(220.0, 130.0)), 1e-9) // b fica em x = 200
    }

    @Test fun protractorArcProjectsRadially() {
        val t = tool(RulerKind.PROTRACTOR)
        val arc = t.edges().first { it is RulerEdge.Arc }
        val p = t.projectOnEdge(arc, Pt(0.0, -400.0))
        assertEquals(0.0, p.x, 1e-9)
        assertEquals(-300.0, p.y, 1e-9)
        assertEquals(100.0, t.outwardOffset(arc, Pt(0.0, -400.0)), 1e-9)
        assertEquals(10.0, t.beyondEnds(arc, Pt(310.0, 10.0)), 1e-9) // abaixo da base
        assertTrue(t.finiteContains(Pt(0.0, -100.0)))
        assertFalse(t.finiteContains(Pt(0.0, 100.0)))
    }

    @Test fun protractorAngle() {
        val t = tool(RulerKind.PROTRACTOR)
        assertEquals(0.0, t.protractorAngleDeg(Pt(200.0, 0.0)), 1e-9)
        assertEquals(90.0, t.protractorAngleDeg(Pt(0.0, -200.0)), 1e-9)
        assertEquals(45.0, t.protractorAngleDeg(Pt(100.0, -100.0)), 1e-9)
        assertEquals(180.0, t.protractorAngleDeg(Pt(-200.0, 0.0)), 1e-9)
    }

    @Test fun buttonsSitInsideFiniteBodies() {
        for (k in listOf(RulerKind.SQUARE_45, RulerKind.SQUARE_60, RulerKind.PROTRACTOR)) {
            val t = tool(k)
            for ((_, at) in t.buttonCenters()) assertTrue("$k $at", t.finiteContains(at))
        }
    }

    @Test fun nearestEdgeOfStraightIsNull() {
        assertEquals(null, tool(RulerKind.STRAIGHT).nearestEdge(Pt(1.0, 1.0)))
    }
}
