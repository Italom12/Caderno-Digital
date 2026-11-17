package com.app.cadernodigital.core.ai

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HandwritingIndexTest {
    private fun note(uuid: String, at: Long, vararg pages: Pair<Int, String>) =
        NoteHandwriting(uuid, "content://$uuid", "Nota $uuid.xnote", pages.map { (p, t) -> IndexedPage(p, t, at) }, at)

    @Test
    fun trocaEApagaPagina() {
        val n = NoteHandwriting.empty("u1", "uri", "Física")
            .withPage(2, "segunda", 10)
            .withPage(0, "primeira", 20)
            .withPage(2, "nova", 30)
        assertEquals(listOf(0, 2), n.pages.map { it.page })
        assertEquals("nova", n.pages[1].text)
        assertEquals(30L, n.lastModifiedAt)
        assertEquals(listOf(0), n.withPage(2, "  ", 40).pages.map { it.page })
    }

    @Test
    fun idaEVoltaPeloJson() {
        val n = note("abc", 99, 0 to "equação de segundo grau", 3 to "Bhaskara")
        val back = NoteHandwriting.fromJson(JSONObject(n.toJson().toString()))
        assertEquals(n, back)
        assertNull(NoteHandwriting.fromJson(JSONObject().put("paginas", "x")))
    }

    @Test
    fun buscaSemAcentoNemMaiuscula() {
        val notes = listOf(
            note("a", 1, 0 to "Revisão de EQUAÇÃO", 1 to "nada aqui"),
            note("b", 5, 4 to "a equacao do segundo grau"),
        )
        val hits = HandwritingSearch.search(notes, "equação")
        // A nota mexida por último vem primeiro.
        assertEquals(listOf("b" to 4, "a" to 0), hits.map { it.uuid to it.page })
        assertTrue(hits[1].snippet.contains("EQUAÇÃO"))
    }

    @Test
    fun todasAsPalavrasPrecisamAparecer() {
        val notes = listOf(note("a", 1, 0 to "célula animal", 1 to "célula vegetal"))
        assertEquals(listOf(1), HandwritingSearch.search(notes, "celula vegetal").map { it.page })
        assertTrue(HandwritingSearch.search(notes, "   ").isEmpty())
    }

    @Test
    fun trechoCortaComReticencias() {
        val text = "a".repeat(100) + " alvo " + "b".repeat(100)
        val s = HandwritingSearch.snippet(text, HandwritingSearch.fold(text), "alvo", 10)
        assertTrue(s.startsWith("…") && s.endsWith("…") && s.contains("alvo"))
    }
}
