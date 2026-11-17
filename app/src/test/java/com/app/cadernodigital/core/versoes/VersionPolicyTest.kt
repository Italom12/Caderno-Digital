package com.app.cadernodigital.core.versoes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Locale

class VersionPolicyTest {
    private val min = 60_000L

    @Test
    fun umaVersaoPorIntervalo() {
        val l = VersionPolicy.Limits(intervalMinutes = 10)
        assertTrue(VersionPolicy.due(null, 1000, l))
        assertFalse(VersionPolicy.due(0, 9 * min, l))
        assertTrue(VersionPolicy.due(0, 10 * min, l))
        assertTrue(VersionPolicy.due(10 * min, 0, l)) // relógio voltou: guarda de novo
    }

    @Test
    fun limitePorNotaTiraAsMaisAntigas() {
        val all = (1..5).map { VersionPolicy.Stored("a", "a$it", it * min, 10) } + VersionPolicy.Stored("b", "b1", 1, 10)
        val out = VersionPolicy.toPrune(all, VersionPolicy.Limits(maxPerNote = 3, maxTotalBytes = 1_000))
        assertEquals(setOf("a1", "a2"), out.map { it.id }.toSet())
    }

    @Test
    fun limiteDeEspacoPreservaAMaisNovaDeCadaNota() {
        val all = listOf(
            VersionPolicy.Stored("a", "a1", 1, 100),
            VersionPolicy.Stored("a", "a2", 2, 100),
            VersionPolicy.Stored("b", "b1", 3, 100),
            VersionPolicy.Stored("b", "b2", 4, 100),
        )
        val out = VersionPolicy.toPrune(all, VersionPolicy.Limits(maxPerNote = 10, maxTotalBytes = 250))
        assertEquals(listOf("a1", "b1"), out.map { it.id })
    }

    @Test
    fun nomeDaCopia() {
        val at = Calendar.getInstance().apply { set(2026, Calendar.NOVEMBER, 17, 10, 30) }.timeInMillis
        assertEquals("Aula (versão de 17-11 10h30).xnote", VersionPolicy.copyName("Aula.xnote", at, "versão de", Locale.ROOT))
        assertEquals("Aula (versão de 17-11 10h30)", VersionPolicy.copyName("Aula", at, "versão de", Locale.ROOT))
    }

    @Test
    fun trocaSoOPrimeiroUuid() {
        val m = """{"version":3,"uuid": "velho","links":[{"uuid":"link1"}]}"""
        val r = VersionPolicy.replaceNoteUuid(m, "novo")
        assertEquals("""{"version":3,"uuid":"novo","links":[{"uuid":"link1"}]}""", r)
    }
}
