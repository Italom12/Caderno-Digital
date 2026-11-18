package com.app.cadernodigital.core.template

import com.app.cadernodigital.core.model.Rgba
import com.app.cadernodigital.format.TemplateReader
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class EdicaoModeloTest {

    private val cornell = File("src/main/assets/templates/examples/cornell.xtemplate").readText()

    @Test
    fun nomeIdUuidEDataEntramNoModeloNovo() {
        val out = EdicaoModelo.aplicar(cornell, EdicaoModelo.Ajustes("Meu Cornell"), "id.novo", "uuid-1", 1234L)
        val o = JSONObject(out)
        assertEquals("Meu Cornell", o.getString("name"))
        assertEquals("id.novo", o.getString("id"))
        assertEquals("uuid-1", o.getString("uuid"))
        assertEquals(1234L, o.getLong("lastModifiedAt"))
        assertEquals("Meu Cornell", TemplateReader.read(out).name)
    }

    @Test
    fun parametrosGanhamNovosPadroes() {
        val a = EdicaoModelo.Ajustes("x", valores = mapOf("spacing" to 10.5, "cue" to 0.4, "summary" to 30.0))
        val t = TemplateReader.read(EdicaoModelo.aplicar(cornell, a, "i", "u", 0L))
        assertEquals(10.5, t.param("spacing")!!.default, 1e-9)
        assertEquals(0.4, t.param("cue")!!.default, 1e-9)
        assertEquals(30.0, t.param("summary")!!.default, 1e-9)
        assertEquals("10.5mm", JSONObject(EdicaoModelo.aplicar(cornell, a, "i", "u", 0L)).getJSONObject("params").getJSONObject("spacing").getString("default"))
    }

    @Test
    fun corDeDestaqueFixaTiraOAccent() {
        val antes = TemplateReader.read(cornell)
        assertTrue(antes.usesAccent)
        val t = TemplateReader.read(EdicaoModelo.aplicar(cornell, EdicaoModelo.Ajustes("x", corDestaque = "#2563eb"), "i", "u", 0L))
        assertFalse(t.usesAccent)
    }

    @Test
    fun corDasLinhasFixaTiraOInk() {
        val t = TemplateReader.read(EdicaoModelo.aplicar(cornell, EdicaoModelo.Ajustes("x", corLinhas = "#123456"), "i", "u", 0L))
        assertFalse(t.usesInk)
        assertTrue(t.usesAccent)
    }

    @Test
    fun corInvalidaEIgnorada() {
        val t = TemplateReader.read(EdicaoModelo.aplicar(cornell, EdicaoModelo.Ajustes("x", corLinhas = "azul"), "i", "u", 0L))
        assertTrue(t.usesInk)
    }

    @Test
    fun espessuraEParametroDeCor() {
        val capa = File("src/main/assets/loja/modelos/capa-listras.xtemplate").readText()
        val out = EdicaoModelo.aplicar(capa, EdicaoModelo.Ajustes("x", espessuraMm = 0.5, valores = mapOf("fundo" to "#AABBCC")), "i", "u", 0L)
        assertEquals("0.5mm", JSONObject(out).getString("strokeWidth"))
        assertEquals(Rgba(0xAA, 0xBB, 0xCC), TemplateReader.read(out).param("fundo")!!.defaultColor)
        assertEquals("#aabbcc", EdicaoModelo.valorInicial(TemplateReader.read(out).param("fundo")!!))
    }

    @Test
    fun mmEscreveSemCasasSobrando() {
        assertEquals("8mm", EdicaoModelo.mm(8.0))
        assertEquals("8.25mm", EdicaoModelo.mm(8.25))
        assertEquals("0.333mm", EdicaoModelo.mm(1.0 / 3.0))
    }
}
