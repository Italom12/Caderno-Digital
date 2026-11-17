package com.app.cadernodigital.canvas

import com.app.cadernodigital.core.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WritingLensMathTest {
    private val page = Rect(0.0, 0.0, 1000.0, 1400.0) // margem = 60

    @Test fun startsAtLeftMarginOnFirstVisibleLine() {
        val w = WritingLensMath.start(page, -500.0, 300.0, 100.0)
        assertEquals(60.0, w.x, 1e-9)
        assertEquals(60.0, w.y, 1e-9)
        val lower = WritingLensMath.start(page, 400.0, 300.0, 100.0)
        assertEquals(460.0, lower.y, 1e-9)
    }

    @Test fun advanceMovesRightThenWrapsToNextLine() {
        var w = Rect(60.0, 60.0, 300.0, 100.0)
        w = WritingLensMath.advance(page, w)
        assertEquals(60.0 + 165.0, w.x, 1e-9)
        assertEquals(60.0, w.y, 1e-9)
        repeat(10) { if (w.y == 60.0) w = WritingLensMath.advance(page, w) }
        // Chegou à margem direita e desceu uma linha, voltando à margem esquerda.
        assertEquals(60.0, w.x, 1e-9)
        assertEquals(160.0, w.y, 1e-9)
    }

    @Test fun advanceNeverPassesRightMargin() {
        val w = WritingLensMath.advance(page, Rect(600.0, 60.0, 300.0, 100.0))
        assertEquals(1000.0 - 60.0 - 300.0, w.x, 1e-9)
    }

    @Test fun backGoesToPreviousLineEnd() {
        val w = WritingLensMath.back(page, Rect(60.0, 160.0, 300.0, 100.0))
        assertEquals(640.0, w.x, 1e-9)
        assertEquals(60.0, w.y, 1e-9)
    }

    @Test fun staysInsidePage() {
        val w = WritingLensMath.newLine(page, Rect(60.0, 1300.0, 300.0, 100.0))
        assertTrue(w.bottom <= 1400.0 - 60.0 + 1e-9)
        assertTrue(WritingLensMath.atLastLine(page, w))
        assertFalse(WritingLensMath.atLastLine(page, Rect(60.0, 60.0, 300.0, 100.0)))
    }

    @Test fun windowSizeFollowsBoxAspectAndClampsZoom() {
        val (w, h) = WritingLensMath.windowSize(page, 0.32, 0.25)
        assertEquals(320.0, w, 1e-9)
        assertEquals(80.0, h, 1e-9)
        val (wMin, _) = WritingLensMath.windowSize(page, 0.01, 0.25)
        assertEquals(1000.0 * WritingLensMath.MIN_WIDTH_FRAC, wMin, 1e-9)
    }

    @Test fun advanceThreshold() {
        assertTrue(WritingLensMath.shouldAdvance(0.8))
        assertFalse(WritingLensMath.shouldAdvance(0.5))
    }
}
