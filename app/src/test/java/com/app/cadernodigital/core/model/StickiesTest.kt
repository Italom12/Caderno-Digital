package com.app.cadernodigital.core.model

import com.app.cadernodigital.core.geometry.Pt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class StickiesTest {

    @Test fun guardarTrocaPeloUuidOuPoeNoFim() {
        val a = Stickies.create(Pt(10.0, 10.0), 1L)
        val b = Stickies.create(Pt(50.0, 50.0), 1L)
        val list = Stickies.put(Stickies.put(emptyList(), a), b)
        assertEquals(2, list.size)
        val a2 = a.copy(text = "oi")
        val after = Stickies.put(list, a2)
        assertEquals(2, after.size)
        assertEquals("oi", after[0].text)
        assertEquals(listOf(b.uuid), Stickies.without(after, a.uuid).map { it.uuid })
    }

    @Test fun oToquePegaANotaDeCima() {
        val a = Stickies.create(Pt(10.0, 10.0), 1L)
        val b = Stickies.create(Pt(14.0, 10.0), 1L)
        val hit = Stickies.hit(listOf(a, b), Pt(12.0, 10.0), 20.0) { it.at }
        assertSame(b, hit)
        assertNull(Stickies.hit(listOf(a, b), Pt(100.0, 100.0), 20.0) { it.at })
    }

    @Test fun desfazerVoltaALista() {
        val page = Page(100.0, 100.0)
        val s = Stickies.create(Pt(1.0, 1.0), 1L)
        val cmd = EditStickies.of(page, listOf(s))
        cmd.redo()
        assertEquals(1, page.stickies.size)
        cmd.undo()
        assertEquals(0, page.stickies.size)
    }

    @Test fun previaPegaAPrimeiraLinhaCurta() {
        val s = Stickies.create(Pt(0.0, 0.0), 1L).copy(text = "\n  Primeira linha bem comprida aqui mesmo, sim senhor\nsegunda")
        assertEquals("Primeira…", Stickies.preview(s, 10))
    }
}
