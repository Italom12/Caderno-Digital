package com.app.cadernodigital.settings

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class BubblePrefsTest {
    @Test
    fun padroesDaBolinhaEDoGestoDeQuatroDedos() {
        val p = Preferences.fromJson(JSONObject())
        assertEquals(Preferences.BUBBLE_DEFAULT, p.bubbleShortcuts)
        assertEquals(Preferences.FOCUS_MODE, p.fourFingerTap)
        assertEquals("m", p.bubbleSize)
    }

    @Test
    fun atalhosEscolhidosVoltamNaMesmaOrdem() {
        val p = Preferences().copy(bubbleShortcuts = listOf("marcador", "caneta", "borracha", "leitura"), bubbleSize = "g", fourFingerTap = "undo")
        val back = Preferences.fromJson(p.toJson())
        assertEquals(listOf("marcador", "caneta", "borracha", "leitura"), back.bubbleShortcuts)
        assertEquals("g", back.bubbleSize)
        assertEquals("undo", back.fourFingerTap)
    }

    @Test
    fun listaCurtaDemaisVoltaAoPadrao() {
        val o = JSONObject().put("bubble_shortcuts", JSONArray(listOf("caneta", "caneta", "")))
        assertEquals(Preferences.BUBBLE_DEFAULT, Preferences.fromJson(o).bubbleShortcuts)
    }
}
