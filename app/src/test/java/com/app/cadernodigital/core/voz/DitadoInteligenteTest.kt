package com.app.cadernodigital.core.voz

import com.app.cadernodigital.core.pdf.PageText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DitadoInteligenteTest {

    private fun dita(vararg falas: String, comandos: Boolean = true): String {
        var t = ""
        for (f in falas) t = DitadoInteligente.aplicar(t, f, comandos).texto
        return t
    }

    @Test fun maiusculaNoComecoEPontuacao() {
        assertEquals("Olá, tudo bem? Sim.", dita("olá vírgula tudo bem ponto de interrogação sim ponto"))
    }

    @Test fun juntaFalasComEspaco() {
        assertEquals("Hoje vamos estudar biologia", dita("hoje vamos", "estudar biologia"))
    }

    @Test fun maiusculaDepoisDePontoEmOutraFala() {
        assertEquals("Fim. Começo", dita("fim ponto final", "começo"))
    }

    @Test fun novaLinhaEParagrafo() {
        assertEquals("Item um\nItem dois\n\nOutro", dita("item um nova linha item dois novo parágrafo outro"))
    }

    @Test fun apagarUltimaPalavra() {
        assertEquals("Isto está", dita("isto está errado", "apagar última palavra"))
    }

    @Test fun apagarUltimaFrase() {
        assertEquals("Primeira.", dita("primeira ponto segunda frase errada", "apagar última frase"))
    }

    @Test fun pararDitado() {
        val r = DitadoInteligente.aplicar("", "anota isso parar ditado e mais")
        assertTrue(r.parar)
        assertEquals("Anota isso", r.texto)
        assertFalse(DitadoInteligente.aplicar("", "nada").parar)
    }

    @Test fun comandosDesligadosViramPalavras() {
        assertEquals("Ponto e vírgula", dita("ponto e vírgula", comandos = false))
    }

    @Test fun comandoReconheceMaiusculaEAcento() {
        assertEquals("Sim, não", dita("sim Vírgula não"))
        assertEquals("Ok; certo", dita("ok ponto e virgula certo"))
    }

    @Test fun sinalSemPalavraNaoEntra() {
        assertEquals("", dita("vírgula"))
        assertEquals("Oi.", dita("oi ponto ponto"))
    }
}

class LeituraTest {

    @Test fun frasesSeparadas() {
        assertEquals(listOf("Olá mundo.", "Tudo bem?", "Sim!"), Leitura.frases("Olá mundo. Tudo bem? Sim!"))
    }

    @Test fun linhasQuebradasNoMeioSaoJuntadas() {
        assertEquals(listOf("Uma frase que quebra no meio.", "Outra"), Leitura.frases("Uma frase que\nquebra no meio.\nOutra"))
    }

    @Test fun itensDeListaFicamSeparados() {
        assertEquals(listOf("Lista", "- um", "- dois"), Leitura.frases("Lista\n- um\n- dois"))
    }

    @Test fun fraseLongaEQuebrada() {
        val longa = (1..600).joinToString(" ") { "palavra" }
        val fs = Leitura.frases(longa)
        assertTrue(fs.size > 1)
        assertTrue(fs.all { it.length <= Leitura.MAX_FRASE })
    }

    @Test fun pdfSoNaArea() {
        // "AB\nCD": A e B na linha de cima, C e D embaixo; a área pega só a coluna da direita.
        val cps = intArrayOf('A'.code, 'B'.code, '\n'.code, 'C'.code, 'D'.code)
        val boxes = floatArrayOf(
            0f, 0f, 10f, 10f,
            20f, 0f, 30f, 10f,
            0f, 0f, 0f, 0f,
            0f, 20f, 10f, 30f,
            20f, 20f, 30f, 30f,
        )
        val t = PageText(cps, boxes, ByteArray(5), null)
        assertEquals("B\nD", Leitura.textoPdfNaArea(t, 15f, 0f, 40f, 40f))
        assertEquals("AB", Leitura.textoPdfNaArea(t, 0f, 0f, 40f, 12f))
    }
}

class TranscricaoTest {

    @Test fun idaEVoltaPeloJson() {
        val t = Transcricoes(nota = "note|x", tituloNota = "Bio")
        val a = Aula(titulo = "Aula 1")
        a.segmentos += Segmento(ms = 1500, texto = "Olá turma")
        a.segmentos += Segmento(ms = 65_000, texto = "Mitose", gravacao = 3)
        t.aulas += a
        val volta = Transcricoes.deJson(org.json.JSONObject(t.paraJson().toString()))
        assertEquals(t.uuid, volta.uuid)
        assertEquals(t.lastModifiedAt, volta.lastModifiedAt)
        assertEquals("note|x", volta.nota)
        assertEquals(1, volta.aulas.size)
        val b = volta.aulas[0]
        assertEquals(a.uuid, b.uuid)
        assertEquals(2, b.segmentos.size)
        assertEquals(3, b.segmentos[1].gravacao)
        assertEquals(null, b.segmentos[0].gravacao)
        assertEquals("[0:01] Olá turma\n[1:05] Mitose", b.textoComTempo())
    }

    @Test fun formatoDoTempo() {
        assertEquals("0:00", Tempo.formatar(0))
        assertEquals("2:05", Tempo.formatar(125_000))
        assertEquals("1:00:01", Tempo.formatar(3_601_000))
    }
}
