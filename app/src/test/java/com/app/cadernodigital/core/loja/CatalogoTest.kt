package com.app.cadernodigital.core.loja

import com.app.cadernodigital.core.geometry.Rect
import com.app.cadernodigital.core.model.Rgba
import com.app.cadernodigital.core.template.TemplateEval
import com.app.cadernodigital.core.template.TemplateKind
import com.app.cadernodigital.core.template.TemplatePage
import com.app.cadernodigital.format.TemplateReader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CatalogoTest {

    private val assets = File("src/main/assets")

    @Test
    fun catalogoEmbutidoLeTodosOsPacotesEOsArquivosExistem() {
        val pacotes = Catalogo.ler(File(assets, "loja/catalogo.json").readText(), null)
        assertEquals(7, pacotes.size)
        assertTrue(pacotes.all { it.embutido && it.licenca == "MIT" })
        for (p in pacotes) for (item in p.itens) {
            if (item.arquivo.startsWith("asset:")) {
                assertTrue(item.arquivo, File(assets, item.arquivo.removePrefix("asset:")).isFile)
            } else {
                val d = Desenho.ler(item.arquivo)
                assertNotNull(item.arquivo, d)
                assertTrue(item.arquivo, d!!.forma in Desenho.FORMAS)
            }
        }
        val etiquetas = pacotes.first { it.id == "caderno.etiquetas" }
        assertEquals("Dúvida", Desenho.ler(etiquetas.itens.last().arquivo)!!.texto)
    }

    @Test
    fun modelosDaLojaSaoLidosEDesenhamAlgo() {
        val pasta = File(assets, "loja/modelos")
        val arquivos = pasta.listFiles { f -> f.name.endsWith(".xtemplate") }!!.sortedBy { it.name }
        assertEquals(12, arquivos.size)
        val ink = Rgba(0, 0, 0)
        val accent = Rgba(200, 0, 0)
        for (f in arquivos) {
            val t = TemplateReader.read(f.readText())
            assertEquals(f.name, f.name.startsWith("capa-"), t.kind == TemplateKind.COVER)
            for ((w, h) in listOf(210.0 to 297.0, 297.0 to 210.0, 148.0 to 210.0)) {
                val out = TemplateEval().evaluate(t, TemplatePage(w, h, Rect(0.0, 0.0, w, h), ink, accent))
                assertTrue("${f.name} em $w x $h desenha", out.primCount > 5)
            }
        }
    }

    @Test
    fun remotoSoAceitaHttpsEResolveRelativos() {
        val base = "https://exemplo.org/loja/catalogo.json"
        assertEquals("https://exemplo.org/loja/pacotes/a.xtemplate", Catalogo.resolver("pacotes/a.xtemplate", base, false))
        assertEquals("https://cdn.exemplo.org/b.png", Catalogo.resolver("https://cdn.exemplo.org/b.png", base, false))
        assertNull(Catalogo.resolver("http://exemplo.org/a.xtemplate", base, false))
        assertNull(Catalogo.resolver("asset:loja/modelos/fichamento.xtemplate", base, false))
        assertNull(Catalogo.resolver("desenho:estrela", base, false))
        assertNull(Catalogo.resolver("file:///sdcard/a.png", base, false))
    }

    @Test
    fun embutidoNaoAceitaCaminhoParaFora() {
        assertNull(Catalogo.resolver("asset:../segredo", null, true))
        assertNull(Catalogo.resolver("asset:/raiz", null, true))
        assertNull(Catalogo.resolver("https://exemplo.org/a.png", null, true))
        assertEquals("desenho:sol?cor=#fff", Catalogo.resolver("desenho:sol?cor=#fff", null, true))
    }

    @Test
    fun pacotesEItensInvalidosSaoPulados() {
        val json = """{"formato":1,"pacotes":[
            {"id":"bom","nome":"Bom","tipo":"modelos","versao":3,"itens":[
                {"id":"a","nome":"A","arquivo":"a.xtemplate"},
                {"id":"a","nome":"Repetido","arquivo":"b.xtemplate"},
                {"id":"c","nome":"Inseguro","arquivo":"http://x.org/c.xtemplate"}]},
            {"id":"Tipo Ruim","nome":"x","tipo":"modelos","itens":[{"id":"a","arquivo":"a.xtemplate"}]},
            {"id":"sem-itens","nome":"Vazio","tipo":"adesivos","itens":[]},
            {"id":"tipo","nome":"Tipo","tipo":"musicas","itens":[{"id":"a","arquivo":"a.mp3"}]}
        ]}"""
        val ps = Catalogo.ler(json, "https://exemplo.org/c.json")
        assertEquals(1, ps.size)
        assertEquals(1, ps[0].itens.size)
        assertEquals(3, ps[0].versao)
        assertFalse(ps[0].embutido)
        assertTrue(Catalogo.temAtualizacao(ps[0], 2))
        assertFalse(Catalogo.temAtualizacao(ps[0], 3))
        assertFalse(Catalogo.temAtualizacao(ps[0], null))
    }

    @Test(expected = Catalogo.ErroCatalogo::class)
    fun textoQueNaoECatalogoDaErro() {
        Catalogo.ler("""{"pacotes":[]}""", null)
    }

    @Test
    fun desenhoLeCorETexto() {
        val d = Desenho.ler("desenho:etiqueta?cor=#e03131&texto=Revisar%20j%C3%A1")!!
        assertEquals("etiqueta", d.forma)
        assertEquals(0xFFE03131.toInt(), d.cor)
        assertEquals("Revisar já", d.texto)
        assertEquals(0xFFFFAA00.toInt(), Desenho.cor("#fa0"))
        assertNull(Desenho.cor("vermelho"))
        assertNull(Desenho.ler("asset:x.png"))
    }
}
