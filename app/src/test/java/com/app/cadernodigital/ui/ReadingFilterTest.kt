package com.app.cadernodigital.ui

import com.app.cadernodigital.settings.Preferences
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadingFilterTest {

    @Test
    fun desligadoNaoPintaNada() {
        assertEquals(0f, readingAlpha("off", 90), 0f)
        assertEquals(0f, readingAlpha("outro", 50), 0f)
    }

    @Test
    fun maisIntensidadeEscureceMais() {
        assertTrue(readingAlpha("dim", 80) > readingAlpha("dim", 20))
        assertTrue(readingAlpha("warm", 80) > readingAlpha("warm", 20))
        // Nem no máximo a tela fica totalmente coberta.
        assertTrue(readingAlpha("dim", 100) < 1f)
    }

    @Test
    fun aEscolhaSobreviveAoSalvarEAbrir() {
        val p = Preferences(readingFilter = "warm", readingIntensity = 65)
        val back = Preferences.fromJson(JSONObject(p.toJson().toString()))
        assertEquals("warm", back.readingFilter)
        assertEquals(65, back.readingIntensity)
    }

    @Test
    fun valoresInvalidosVoltamAoPadrao() {
        val o = JSONObject().put("reading_filter", "neon").put("reading_intensity", 500)
        val p = Preferences.fromJson(o)
        assertEquals("off", p.readingFilter)
        assertEquals(Preferences.READING_MAX, p.readingIntensity)
    }
}
