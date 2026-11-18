package com.app.cadernodigital.core.midia

import com.app.cadernodigital.core.geometry.Rect
import com.app.cadernodigital.core.infinite.Waypoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MidiaTest {

    // ---- Recortes da web ----

    @Test fun navegadorMandaTituloNoAssuntoEOLinkNoTexto() {
        val r = Recortes.de("Receita de bolo", "https://exemplo.com/bolo")!!
        assertEquals("Receita de bolo", r.titulo)
        assertEquals("https://exemplo.com/bolo", r.url)
        assertEquals("Receita de bolo\nhttps://exemplo.com/bolo", Recortes.textoDaCaixa(r))
        assertEquals("https://exemplo.com/bolo", Recortes.textoDaNotaRapida(r))
    }

    @Test fun semAssuntoOTituloEOTextoSemOLink() {
        val r = Recortes.de(null, "Veja isto: https://www.site.com.br/a?b=1.")!!
        assertEquals("https://www.site.com.br/a?b=1", r.url)
        assertEquals("Veja isto", r.titulo)
        assertTrue(Recortes.textoDaNotaRapida(r).contains("https://www.site.com.br/a?b=1"))
    }

    @Test fun soOLinkViraONomeDoSite() {
        val r = Recortes.de("", "https://www.wikipedia.org/wiki/Brasil")!!
        assertEquals("wikipedia.org", r.titulo)
    }

    @Test fun textoSemLink() {
        val r = Recortes.de(null, "Comprar pão\ne leite")!!
        assertNull(r.url)
        assertEquals("Comprar pão", r.titulo)
        assertEquals("Comprar pão\ne leite", Recortes.textoDaCaixa(r))
    }

    @Test fun nadaRecebidoNaoViraRecorte() {
        assertNull(Recortes.de(null, "  "))
    }

    // ---- Imagens soltas ----

    @Test fun imagensAgrupadasPorPastaEmOrdemNatural() {
        val g = ImagensSoltas.porPasta(listOf("fotos/10.jpg", "fotos/2.jpg", "a.png", "fotos/leia.txt", "__MACOSX/fotos/._2.jpg", "fotos/.oculta.png"))
        assertEquals(listOf("", "fotos"), g.keys.toList())
        assertEquals(listOf("fotos/2.jpg", "fotos/10.jpg"), g["fotos"])
        assertEquals(listOf("a.png"), g[""])
        assertTrue(ImagensSoltas.ehImagem("X.WEBP"))
        assertFalse(ImagensSoltas.ehImagem("x.gif"))
    }

    @Test fun encaixeCentralizaSemAumentar() {
        val pequeno = ImagensSoltas.encaixe(100.0, 50.0, 1000.0, 1400.0)
        assertEquals(Rect(450.0, 675.0, 100.0, 50.0), pequeno)
        val grande = ImagensSoltas.encaixe(4000.0, 2000.0, 1000.0, 1400.0)
        assertTrue(grande.w <= 1000.0 - 2 * 60.0 + 1e-6)
        assertEquals(500.0, grande.centerX, 1e-6)
        assertEquals(700.0, grande.centerY, 1e-6)
        assertEquals(2.0, grande.w / grande.h, 1e-6)
    }

    // ---- Vídeos ----

    @Test fun duracaoFormatada() {
        assertEquals("0:00", Videos.duracao(0))
        assertEquals("1:01", Videos.duracao(61_400))
        assertEquals("1:02:03", Videos.duracao(3_723_000))
    }

    @Test fun limitesDeTamanho() {
        assertEquals(Videos.Tamanho.OK, Videos.tamanho(10L * 1024 * 1024))
        assertEquals(Videos.Tamanho.GRANDE, Videos.tamanho(150L * 1024 * 1024))
        assertEquals(Videos.Tamanho.DEMAIS, Videos.tamanho(400L * 1024 * 1024))
    }

    @Test fun extensaoPeloNomeOuPeloTipo() {
        assertEquals("mov", Videos.extensao("Aula.MOV", null))
        assertEquals("webm", Videos.extensao("sem extensao", "video/webm"))
        assertEquals("mp4", Videos.extensao(null, null))
    }

    @Test fun cartaoNaProporcaoDoVideo() {
        val (w, h) = Videos.cartao(1920, 1080, 600.0, 600.0)
        assertEquals(600.0, w, 1e-9)
        assertEquals(337.5, h, 1e-9)
        val (w2, h2) = Videos.cartao(1080, 1920, 600.0, 600.0)
        assertEquals(600.0, h2, 1e-9)
        assertEquals(337.5, w2, 1e-9)
    }

    // ---- Apresentação de tela infinita ----

    @Test fun visaoGeralEDepoisOsPontosDeNavegacao() {
        val q = ApresentacaoCanvas.quadros(
            Rect(0.0, 0.0, 1000.0, 1000.0),
            listOf(Waypoint("Começo", 100.0, 200.0, 2.0)),
            1600.0, 900.0,
        )
        assertEquals(2, q.size)
        assertNull(q[0].nome)
        assertEquals(16.0 / 9.0, q[0].area.w / q[0].area.h, 1e-9)
        assertTrue(q[0].area.w >= 1000.0 && q[0].area.h >= 1000.0)
        assertEquals("Começo", q[1].nome)
        assertEquals(Rect(-300.0, -25.0, 800.0, 450.0), q[1].area)
    }

    @Test fun canvasVazioSemPontosAindaTemUmQuadro() {
        assertEquals(1, ApresentacaoCanvas.quadros(null, emptyList(), 1600.0, 900.0).size)
    }
}
