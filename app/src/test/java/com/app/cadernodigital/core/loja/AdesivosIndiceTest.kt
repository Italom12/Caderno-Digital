package com.app.cadernodigital.core.loja

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AdesivosIndiceTest {

    private fun m(a: String, nome: String, pacote: String = "p", fav: Boolean = false, tags: List<String> = emptyList()) =
        AdesivoMeta(a, "u-$a", nome, pacote, if (pacote == AdesivosIndice.PACOTE_MEUS) "Meus adesivos" else "Pacote $pacote", tags, fav, 1L)

    private val lista = listOf(
        m("1", "Coração", tags = listOf("amor")),
        m("2", "Estrela", fav = true),
        m("3", "", pacote = AdesivosIndice.PACOTE_MEUS),
        m("4", "Relógio", pacote = "q", tags = listOf("prazo", "hora")),
    )

    @Test
    fun buscaIgnoraAcentosEMaiusculas() {
        assertEquals(listOf("1"), AdesivosIndice.filtrar(lista, "CORACAO", null, false).map { it.arquivo })
        assertEquals(listOf("4"), AdesivosIndice.filtrar(lista, "relogio prazo", null, false).map { it.arquivo })
        assertEquals(listOf("1"), AdesivosIndice.filtrar(lista, "amor", null, false).map { it.arquivo })
        assertTrue(AdesivosIndice.filtrar(lista, "coração prazo", null, false).isEmpty())
    }

    @Test
    fun filtraPorPacoteEFavoritosComFavoritosPrimeiro() {
        assertEquals(listOf("2", "1", "3", "4"), AdesivosIndice.filtrar(lista, "", null, false).map { it.arquivo })
        assertEquals(listOf("2"), AdesivosIndice.filtrar(lista, "", null, true).map { it.arquivo })
        assertEquals(listOf("4"), AdesivosIndice.filtrar(lista, " ", "q", false).map { it.arquivo })
        // O nome do pacote também conta na busca.
        assertEquals(listOf("4"), AdesivosIndice.filtrar(lista, "pacote q", null, false).map { it.arquivo })
    }

    @Test
    fun pacotesComOsDoUsuarioPrimeiro() {
        assertEquals(listOf(AdesivosIndice.PACOTE_MEUS, "p", "q"), AdesivosIndice.pacotes(lista).map { it.first })
    }

    @Test
    fun juntarCriaDadosParaArquivosNovosETiraOsQueSumiram() {
        val guardados = mapOf("1" to lista[0], "sumiu" to m("sumiu", "X"))
        var n = 0
        val r = AdesivosIndice.juntar(listOf("1", "novo"), guardados, "Meus adesivos", 99L) { "id${n++}" }
        assertEquals(listOf("1", "novo"), r.map { it.arquivo })
        assertEquals(lista[0], r[0])
        assertEquals(AdesivosIndice.PACOTE_MEUS, r[1].pacote)
        assertEquals("id0", r[1].uuid)
        assertEquals(99L, r[1].lastModifiedAt)
    }

    @Test
    fun jsonIdaEVolta() {
        val volta = AdesivosIndice.deJson(AdesivosIndice.paraJson(lista))
        assertEquals(lista, volta.values.toList())
        assertTrue(AdesivosIndice.deJson("lixo").isEmpty())
        assertTrue(AdesivosIndice.deJson("""{"adesivos":[{"arquivo":"../fora"}]}""").isEmpty())
    }
}
