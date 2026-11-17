package com.app.cadernodigital.core.shapes

import com.app.cadernodigital.core.geometry.Pt
import com.app.cadernodigital.core.model.Rgba
import com.app.cadernodigital.core.model.ShapeItem
import com.app.cadernodigital.core.model.deepCopy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FillStyleTest {
    @Test fun idsRoundTripAndUnknownIsSolid() {
        for (s in FillStyle.entries) assertEquals(s, FillStyle.fromId(s.id))
        assertEquals(FillStyle.SOLID, FillStyle.fromId("qualquer"))
        assertEquals(FillStyle.SOLID, FillStyle.fromId(null))
        assertTrue(FillStyle.DOTS.isPattern)
        assertFalse(FillStyle.GRADIENT.isPattern)
    }

    @Test fun tintGoesTowardWhiteKeepingAlpha() {
        val t = FillPainter.tint(Rgba(0, 100, 255, 90))
        assertTrue(t.r > 200)
        assertEquals(255, t.b)
        assertEquals(90, t.a)
    }

    @Test fun lerpEnds() {
        val a = Rgba(0, 0, 0, 255)
        val b = Rgba(200, 100, 50, 255)
        assertEquals(a, FillPainter.lerp(a, b, 0.0))
        assertEquals(b, FillPainter.lerp(a, b, 1.0))
        assertEquals(Rgba(100, 50, 25, 255), FillPainter.lerp(a, b, 0.5))
    }

    @Test fun ringArea() {
        val sq = listOf(Pt(0.0, 0.0), Pt(10.0, 0.0), Pt(10.0, 10.0), Pt(0.0, 10.0))
        assertEquals(100.0, kotlin.math.abs(FillPainter.area(sq)), 1e-9)
    }

    @Test fun copyKeepsFillStyle() {
        val s = ShapeItem(ShapeKind.RECTANGLE, Pt(0.0, 0.0), Pt(5.0, 5.0), Rgba(1, 2, 3, 255), 2.0, Rgba(1, 2, 3, 80))
        s.fillStyle = FillStyle.RADIAL
        val c = s.deepCopy(com.app.cadernodigital.core.FakeTextMeasurer()) as ShapeItem
        assertEquals(FillStyle.RADIAL, c.fillStyle)
    }
}
