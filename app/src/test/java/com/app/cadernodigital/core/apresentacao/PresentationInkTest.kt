package com.app.cadernodigital.core.apresentacao

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PresentationInkTest {

    @Test
    fun navegarNaoDesenha() {
        val ink = PresentationInk()
        ink.down(0.5f, 0.5f, 0)
        assertTrue(ink.laser.isEmpty() && ink.strokes.isEmpty())
    }

    @Test
    fun laserSomeDepoisDeSolto() {
        val ink = PresentationInk().apply { mode = PresentationInk.Mode.LASER }
        ink.down(0.1f, 0.1f, 0)
        ink.move(0.2f, 0.2f, 16)
        assertEquals(1f, ink.laserAlpha(5_000), 0f) // enquanto encostado, fica
        ink.up(100)
        assertEquals(1f, ink.laserAlpha(100 + PresentationInk.LASER_HOLD_MS), 0f)
        assertTrue(ink.laserAlpha(100 + PresentationInk.LASER_HOLD_MS + PresentationInk.LASER_FADE_MS / 2) in 0.4f..0.6f)
        val gone = 100 + PresentationInk.LASER_HOLD_MS + PresentationInk.LASER_FADE_MS
        assertEquals(0f, ink.laserAlpha(gone), 0f)
        assertTrue(ink.sweep(gone))
        assertFalse(ink.animating(gone))
    }

    @Test
    fun rastroDoLaserEncurta() {
        val ink = PresentationInk().apply { mode = PresentationInk.Mode.LASER }
        ink.down(0f, 0f, 0)
        for (t in 1..100) ink.move(t / 100f, 0f, t * 20L)
        assertTrue(ink.laser.first().t >= 2000 - PresentationInk.LASER_TRAIL_MS)
    }

    @Test
    fun canetaTemporariaSomeTodaJunto() {
        val ink = PresentationInk().apply { mode = PresentationInk.Mode.PEN }
        ink.down(0f, 0f, 0); ink.move(0.5f, 0.5f, 10); ink.up(20)
        ink.down(0.2f, 0f, 1000); ink.move(0.3f, 0.1f, 1010)
        assertEquals(1f, ink.penAlpha(10_000), 0f) // desenhando: nada some
        ink.up(1020)
        assertEquals(2, ink.strokes.size)
        val end = 1020 + PresentationInk.PEN_HOLD_MS + PresentationInk.PEN_FADE_MS
        assertEquals(0f, ink.penAlpha(end), 0f)
        ink.sweep(end)
        assertTrue(ink.strokes.isEmpty())
    }

    @Test
    fun trocarDeModoLimpa() {
        val ink = PresentationInk().apply { mode = PresentationInk.Mode.PEN }
        ink.down(0f, 0f, 0)
        ink.mode = PresentationInk.Mode.LASER
        assertTrue(ink.strokes.isEmpty())
    }

    @Test
    fun paginasPresasNosLimites() {
        assertEquals(0, PresentationInk.step(0, -1, 5))
        assertEquals(4, PresentationInk.step(4, 1, 5))
        assertEquals(2, PresentationInk.step(1, 1, 5))
        assertEquals(0, PresentationInk.step(3, 1, 0))
    }
}
