package com.app.cadernodigital.core.export

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SiteEstaticoTest {

    private val r = SiteEstatico.Rotulos(
        tituloSite = "Meu caderno",
        geradoEm = "Gerado em %s",
        pagina = "Página %d",
        paginas = "%d página(s)",
        voltar = "Voltar",
        textoCorrido = "Texto",
        buscar = "Buscar",
        nadaEncontrado = "Nada",
    )

    @Test
    fun escapaHtml() {
        assertEquals("&lt;b&gt; &amp; &quot;x&quot; &#39;y&#39;", SiteEstatico.escapar("<b> & \"x\" 'y'"))
    }

    @Test
    fun pastasSemAcentoEUnicas() {
        val usados = HashSet<String>()
        assertEquals("aula-de-calculo", SiteEstatico.pasta("Aula de Cálculo!", usados))
        assertEquals("aula-de-calculo-2", SiteEstatico.pasta("aula de calculo", usados))
        assertEquals("nota", SiteEstatico.pasta("???", usados))
        assertEquals("pagina-007.jpg", SiteEstatico.imagemDaPagina(6))
    }

    @Test
    fun indiceListaAsNotasComBusca() {
        val notas = listOf(
            SiteEstatico.Nota("Física <1>", "fisica-1", listOf(SiteEstatico.Pagina("pagina-001.jpg", "Leis de Newton")), ""),
            SiteEstatico.Nota("Química", "quimica", emptyList(), "Tabela periódica"),
        )
        val html = SiteEstatico.indice(notas, r, "18/11/2026")
        assertTrue(html.startsWith("<!doctype html>"))
        assertTrue(html.contains("""href="fisica-1/index.html""""))
        assertTrue(html.contains("""src="fisica-1/pagina-001.jpg""""))
        assertTrue(html.contains("Física &lt;1&gt;"))
        assertFalse(html.contains("Física <1>"))
        assertTrue(html.contains("Gerado em 18/11/2026"))
        assertTrue(html.contains("1 página(s)"))
        assertTrue(html.contains("leis de newton"))
        assertTrue(html.contains("tabela periódica"))
        // Nenhum recurso de fora: o site abre sem internet.
        assertFalse(html.contains("http://") || html.contains("https://"))
    }

    @Test
    fun paginaDaNotaTemImagensETexto() {
        val n = SiteEstatico.Nota(
            "Biologia", "biologia",
            listOf(SiteEstatico.Pagina("pagina-001.jpg", "Célula\n\nNúcleo <e> membrana"), SiteEstatico.Pagina("pagina-002.jpg", "")),
            "Resumo final",
        )
        val html = SiteEstatico.paginaDaNota(n, r)
        assertTrue(html.contains("""href="../estilo.css""""))
        assertTrue(html.contains("""href="../index.html""""))
        assertTrue(html.contains("""src="pagina-002.jpg""""))
        assertTrue(html.contains("<p>Célula</p>"))
        assertTrue(html.contains("Núcleo &lt;e&gt; membrana"))
        assertTrue(html.contains("Página 2"))
        assertTrue(html.contains("Resumo final"))
        assertFalse(html.contains("http://") || html.contains("https://"))
    }
}
