package com.app.cadernodigital.core.capas

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FiltroImagemTest {

    private fun canais(argb: Int) = listOf((argb shr 16) and 0xFF, (argb shr 8) and 0xFF, argb and 0xFF)

    @Test
    fun semFiltroESemContrasteNaoMudaNada() {
        assertNull(FiltroImagem.matriz(FiltroImagem.Tipo.NENHUM, 0f))
    }

    @Test
    fun pretoEBrancoDeixaOsTresCanaisIguais() {
        val m = FiltroImagem.matriz(FiltroImagem.Tipo.PRETO_E_BRANCO, 0f)!!
        val (r, g, b) = canais(FiltroImagem.aplicar(m, 0xFFC03A2B.toInt()))
        assertEquals(r, g)
        assertEquals(g, b)
    }

    @Test
    fun sepiaPuxaParaOQuente() {
        val m = FiltroImagem.matriz(FiltroImagem.Tipo.SEPIA, 0f)!!
        val (r, g, b) = canais(FiltroImagem.aplicar(m, 0xFF808080.toInt()))
        assertTrue(r > g && g > b)
    }

    @Test
    fun contrasteAfastaDoCinzaMedio() {
        val m = FiltroImagem.matriz(FiltroImagem.Tipo.NENHUM, 1f)!!
        assertTrue(canais(FiltroImagem.aplicar(m, 0xFFA0A0A0.toInt()))[0] > 0xA0)
        assertTrue(canais(FiltroImagem.aplicar(m, 0xFF606060.toInt()))[0] < 0x60)
        val menos = FiltroImagem.matriz(FiltroImagem.Tipo.NENHUM, -1f)!!
        val v = canais(FiltroImagem.aplicar(menos, 0xFF000000.toInt()))[0]
        assertTrue(v in 1..127)
    }

    @Test
    fun alfaFicaComoEstava() {
        val m = FiltroImagem.matriz(FiltroImagem.Tipo.SEPIA, 0.5f)!!
        assertEquals(0x80, FiltroImagem.aplicar(m, 0x80336699.toInt()) ushr 24)
    }

    @Test
    fun comporComIdentidadeDevolveAMesma() {
        val m = FiltroImagem.matriz(FiltroImagem.Tipo.SEPIA, 0.3f)!!
        val c = FiltroImagem.compor(FiltroImagem.identidade(), m)
        for (i in m.indices) assertEquals(m[i], c[i], 1e-5f)
    }

    @Test
    fun posicaoLivreMantemOBlocoDentroDaCapa() {
        val (x, y) = FiltroImagem.posicaoLivre(0f, 1f, 0.6f, 0.2f)
        assertEquals(0.3f, x, 1e-6f)
        assertEquals(0.9f, y, 1e-6f)
        val (cx, cy) = FiltroImagem.posicaoLivre(0.5f, 0.4f, 0.6f, 0.2f)
        assertEquals(0.5f, cx, 1e-6f)
        assertEquals(0.4f, cy, 1e-6f)
    }
}
