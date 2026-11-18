package com.app.cadernodigital.core.model

import com.app.cadernodigital.core.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PageLinkExportTest {

    private val area = Rect(10.0, 20.0, 30.0, 40.0)

    @Test fun ligacaoEntrePaginasViraSaltoEAVoltaFicaDeFora() {
        val doc = Document.blank(count = 3)
        val (go, back) = NoteLinks.pairHere(NoteLinks.pageIdOf(doc.pages[0]), area, NoteLinks.pageIdOf(doc.pages[2]), "", null, 1L)
        doc.pages[0].links = listOf(go)
        doc.pages[2].links = listOf(back)
        val out = PageLinkExport.of(doc)
        assertEquals(1, out.size)
        assertEquals(0, out[0].pageIndex)
        assertEquals(2, out[0].toPage)
        assertNull(out[0].url)
        assertEquals(area, out[0].area)
    }

    @Test fun siteViraEnderecoQuebradaEOutraNotaFicamDeFora() {
        val doc = Document.blank(count = 2)
        doc.pages[1].links = listOf(
            PageLink("a", area, LinkTarget.Site("https://exemplo.com"), "", null, false, null, 1L),
            PageLink("b", area, LinkTarget.Here("sumiu"), "", null, false, null, 1L),
            PageLink("c", area, LinkTarget.Note("outra", "content://x", "Outra", null, 0), "", null, false, null, 1L),
            PageLink("d", Rect(0.0, 0.0, 0.0, 5.0), LinkTarget.Site("https://vazio.com"), "", null, false, null, 1L),
        )
        val out = PageLinkExport.of(doc)
        assertEquals(1, out.size)
        assertEquals("https://exemplo.com", out[0].url)
        assertEquals(1, out[0].pageIndex)
    }

    @Test fun ligacaoParaAMesmaNotaPorUuidViraSalto() {
        val doc = Document.blank(count = 2)
        val id = NoteLinks.pageIdOf(doc.pages[1])
        doc.pages[0].links = listOf(PageLink("a", area, LinkTarget.Note(doc.uuid, "", "", id, 9), "", null, false, null, 1L))
        assertEquals(1, PageLinkExport.of(doc).single().toPage)
    }

    @Test fun editarTrocaNomeECorDasDuasPontas() {
        val (go, back) = NoteLinks.pairHere("a", area, "b", "Antes", null, 1L)
        val other = PageLink("x", area, LinkTarget.Site("https://a.com"), "Fica", null, false, null, 1L)
        val cor = Rgba(1, 2, 3)
        val out = PageLinkEdit.restyled(listOf(go, back, other), NoteLinks.withPair(go), "  Depois ", cor, 9L)
        assertEquals("Depois", out[0].name)
        assertEquals("Depois", out[1].name)
        assertEquals(cor, out[0].color)
        assertEquals(9L, out[1].lastModifiedAt)
        assertEquals("Fica", out[2].name)
        assertEquals(1L, out[2].lastModifiedAt)
    }
}
