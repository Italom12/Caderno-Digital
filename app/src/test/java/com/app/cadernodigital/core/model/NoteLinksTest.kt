package com.app.cadernodigital.core.model

import com.app.cadernodigital.core.geometry.Pt
import com.app.cadernodigital.core.geometry.Rect
import com.app.cadernodigital.core.history.EditLinks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class NoteLinksTest {

    @Test fun oIdDaPaginaECriadoUmaVezEAchaAPaginaMesmoDepoisDeReordenar() {
        val doc = Document.blank(count = 3)
        val id = NoteLinks.pageIdOf(doc.pages[2])
        assertEquals(id, NoteLinks.pageIdOf(doc.pages[2]))
        val moved = doc.pages.removeAt(2)
        doc.pages.add(0, moved)
        assertEquals(0, NoteLinks.indexOf(doc, id))
        assertEquals(-1, NoteLinks.indexOf(doc, "outro"))
        assertEquals(-1, NoteLinks.indexOf(doc, null))
    }

    @Test fun aLigacaoDeIdaEVoltaApontaUmaParaAOutra() {
        val (go, back) = NoteLinks.pairHere("a", Rect(0.0, 0.0, 10.0, 10.0), "b", "Nome", null, 5L)
        assertEquals(LinkTarget.Here("b"), go.target)
        assertEquals(LinkTarget.Here("a"), back.target)
        assertEquals(back.uuid, go.pair)
        assertEquals(go.uuid, back.pair)
        assertTrue(back.back)
        assertFalse(go.back)
        assertNull(back.area)
        assertEquals(setOf(go.uuid, back.uuid), NoteLinks.withPair(go))
    }

    @Test fun umaLigacaoParaUmaPaginaQueSumiuFicaQuebrada() {
        val doc = Document.blank(count = 2)
        val to = NoteLinks.pageIdOf(doc.pages[1])
        val (go, _) = NoteLinks.pairHere(NoteLinks.pageIdOf(doc.pages[0]), Rect(0.0, 0.0, 1.0, 1.0), to, "", null, 0L)
        assertFalse(NoteLinks.isBroken(doc, go))
        doc.removePage(doc.pages[1])
        assertTrue(NoteLinks.isBroken(doc, go))
    }

    @Test fun oToqueAchaAsLigacoesDaAreaComFolga() {
        val page = Page(100.0, 100.0)
        val l = PageLink("x", Rect(10.0, 10.0, 20.0, 20.0), LinkTarget.Site("https://a.b"), "", null, false, null, 0L)
        page.links = listOf(l)
        assertSame(l, NoteLinks.hits(page, Pt(15.0, 15.0), 0.0).single())
        assertTrue(NoteLinks.hits(page, Pt(33.0, 15.0), 0.0).isEmpty())
        assertSame(l, NoteLinks.hits(page, Pt(33.0, 15.0), 4.0).single())
    }

    @Test fun enderecosSemEsquemaGanhamHttpsEOsInvalidosSaoRecusados() {
        assertEquals("https://exemplo.com", NoteLinks.normalizeUrl(" exemplo.com "))
        assertEquals("http://a.b/c", NoteLinks.normalizeUrl("http://a.b/c"))
        assertNull(NoteLinks.normalizeUrl("sem ponto"))
        assertNull(NoteLinks.normalizeUrl("palavra"))
        assertNull(NoteLinks.normalizeUrl(""))
    }

    @Test fun editarLigacoesDesfazENaoMexeNosItens() {
        val a = Page(10.0, 10.0)
        val b = Page(10.0, 10.0)
        val (go, back) = NoteLinks.pairHere("a", Rect(0.0, 0.0, 1.0, 1.0), "b", "", null, 0L)
        val cmd = EditLinks.of(mapOf(a to listOf(go), b to listOf(back)))
        cmd.redo()
        assertEquals(listOf(go), a.links)
        assertEquals(listOf(back), b.links)
        cmd.undo()
        assertTrue(a.links.isEmpty() && b.links.isEmpty())
        assertTrue(cmd.touched { null }.isEmpty())
    }
}
