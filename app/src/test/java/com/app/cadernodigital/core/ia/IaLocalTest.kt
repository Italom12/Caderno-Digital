package com.app.cadernodigital.core.ia

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PergunteNotasTest {

    @Test fun palavrasSemAcentoESemVazias() {
        assertEquals(listOf("fotossintese", "acontece"), PergunteNotas.palavras("Onde a fotossíntese acontece?"))
    }

    @Test fun escolheOTrechoQueCombina() {
        val notas = listOf(
            "Biologia" to "A fotossíntese acontece nos cloroplastos.\n\nA mitose divide a célula.",
            "História" to "A Revolução Francesa começou em 1789.",
        )
        val t = PergunteNotas.escolher("Onde acontece a fotossíntese?", notas)
        assertEquals(1, t.size)
        assertEquals("Biologia", t[0].nota)
        assertTrue(t[0].texto.contains("cloroplastos"))
    }

    @Test fun ordenaPelosPontosERespeitaLimite() {
        val notas = listOf(
            "A" to "célula",
            "B" to "célula mitose célula",
        )
        val t = PergunteNotas.escolher("célula mitose", notas, limite = 1000)
        assertEquals(listOf("B", "A"), t.map { it.nota })
        val curto = PergunteNotas.escolher("célula mitose", notas, limite = 21)
        assertEquals(listOf("B"), curto.map { it.nota })
    }

    @Test fun nadaEncontrado() {
        assertTrue(PergunteNotas.escolher("astronomia", listOf("A" to "biologia")).isEmpty())
        assertTrue(PergunteNotas.escolher("o que é", listOf("A" to "biologia")).isEmpty())
    }

    @Test fun trechosRespeitamTamanho() {
        val texto = (1..50).joinToString("\n") { "Parágrafo número $it com algum texto." }
        val ts = PergunteNotas.trechos("N", texto, tamanho = 200)
        assertTrue(ts.size > 1)
        assertTrue(ts.all { it.texto.length <= 200 })
    }

    @Test fun promptTemTrechosEPergunta() {
        val p = PergunteNotas.montarPrompt("O que é mitose?", listOf(PergunteNotas.Trecho("Bio", "Mitose divide a célula.")))
        assertTrue(p.contains("[1] (nota: Bio)"))
        assertTrue(p.contains("Mitose divide a célula."))
        assertTrue(p.contains("PERGUNTA: O que é mitose?"))
    }
}

class EstudoTest {

    @Test fun cartoesNoFormatoPedido() {
        val t = """
            Pergunta: O que é mitose?
            Resposta: Divisão celular
            que gera duas células iguais.

            **Pergunta 2:** Onde ocorre a fotossíntese?
            **Resposta:** Nos cloroplastos.
            Pergunta: Sem resposta
        """.trimIndent()
        val c = Estudo.cartoes(t)
        assertEquals(2, c.size)
        assertEquals(Cartao("O que é mitose?", "Divisão celular que gera duas células iguais."), c[0])
        assertEquals("Onde ocorre a fotossíntese?", c[1].pergunta)
        assertEquals("Nos cloroplastos.", c[1].resposta)
    }

    @Test fun cartoesAbreviadosENumerados() {
        val c = Estudo.cartoes("1. P: Capital do Brasil?\nR: Brasília\n2) Q: 2+2?\nA: 4")
        assertEquals(listOf(Cartao("Capital do Brasil?", "Brasília"), Cartao("2+2?", "4")), c)
    }

    @Test fun cartoesEmTabela() {
        val c = Estudo.cartoes("| Pergunta | Resposta |\n|---|---|\n| Sol? | Estrela |")
        assertEquals(Cartao("Sol?", "Estrela"), c.last())
    }

    @Test fun simuladoComAlternativasNaPergunta() {
        val c = Estudo.cartoes("Pergunta: Qual é o maior planeta? a) Terra b) Júpiter\nResposta: b) Júpiter, o maior gasoso.")
        assertEquals(1, c.size)
        assertEquals("b) Júpiter, o maior gasoso.", c[0].resposta)
    }

    @Test fun mapaMentalPorRecuo() {
        val t = "Célula\n- Organelas\n  - Mitocôndria\n  - Ribossomo\n- Divisão\n  - Mitose"
        val raiz = Estudo.mapaMental(t, "Mapa")
        assertEquals("Célula", raiz.texto)
        assertEquals(listOf("Organelas", "Divisão"), raiz.filhos.map { it.texto })
        assertEquals(listOf("Mitocôndria", "Ribossomo"), raiz.filhos[0].filhos.map { it.texto })
        assertEquals(6, raiz.contar())
    }

    @Test fun mapaMentalComTitulosEVariasRaizes() {
        val t = "# Tema\n## Ramo A\n- folha 1\n## Ramo B\n* folha 2"
        val raiz = Estudo.mapaMental(t, "Mapa")
        assertEquals("Tema", raiz.texto)
        assertEquals(listOf("Ramo A", "Ramo B"), raiz.filhos.map { it.texto })
        assertEquals("folha 2", raiz.filhos[1].filhos[0].texto)

        val solto = Estudo.mapaMental("- um\n- dois", "Mapa")
        assertEquals("Mapa", solto.texto)
        assertEquals(2, solto.filhos.size)
    }

    @Test fun promptsLevamOTexto() {
        val p = Prompts.para(FuncaoIa.RESUMIR, "texto da nota")
        assertTrue(p.endsWith("TEXTO:\ntexto da nota"))
        val longo = Prompts.para(FuncaoIa.TOPICOS, "x".repeat(Prompts.MAX_TEXTO + 100))
        assertTrue(longo.length < Prompts.MAX_TEXTO + 400)
    }
}
