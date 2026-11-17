package com.app.cadernodigital.core.template

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class PlannerGenTest {
    @Test
    fun pascoaEFeriadosMoveis() {
        assertEquals(LocalDate.of(2026, 4, 5), PlannerGen.easter(2026))
        assertEquals(LocalDate.of(2027, 3, 28), PlannerGen.easter(2027))
        val h = PlannerGen.holidays(2026)
        assertEquals("Carnaval", h[LocalDate.of(2026, 2, 17)])
        assertEquals("Sexta-feira Santa", h[LocalDate.of(2026, 4, 3)])
        assertEquals("Corpus Christi", h[LocalDate.of(2026, 6, 4)])
        assertEquals("Consciência Negra", h[LocalDate.of(2026, 11, 20)])
    }

    @Test
    fun semanasCobremOMesInteiro() {
        val w = PlannerGen.weeksOf(YearMonth.of(2026, 11), mondayFirst = true)
        assertEquals(LocalDate.of(2026, 10, 26), w.first())
        assertTrue(w.last().plusDays(6) >= LocalDate.of(2026, 11, 30))
        assertEquals(6, w.size)
    }

    @Test
    fun cadaTipoGeraAsPaginasCertas() {
        assertEquals(13, PlannerGen.pages(PlannerGen.Spec(PlannerGen.Kind.ANUAL, 2027, 1)).size)
        assertEquals(1, PlannerGen.pages(PlannerGen.Spec(PlannerGen.Kind.MENSAL, 2026, 11)).size)
        assertEquals(28, PlannerGen.pages(PlannerGen.Spec(PlannerGen.Kind.DIARIO, 2027, 2)).size)
        val keys = PlannerGen.pages(PlannerGen.Spec(PlannerGen.Kind.SEMANAL, 2026, 11)).map { it.key }
        assertEquals(keys.size, keys.toSet().size)
    }

    @Test
    fun oModeloGeradoEhLidoPeloLeitorDeModelos() {
        PlannerGen.pages(PlannerGen.Spec(PlannerGen.Kind.ANUAL, 2026, 1)).forEach { p ->
            assertNotNull(p.key, com.app.cadernodigital.format.TemplateReader.read(p.json))
        }
        PlannerGen.pages(PlannerGen.Spec(PlannerGen.Kind.SEMANAL, 2026, 11)).forEach { assertNotNull(com.app.cadernodigital.format.TemplateReader.read(it.json)) }
        PlannerGen.pages(PlannerGen.Spec(PlannerGen.Kind.DIARIO, 2026, 11)).take(2).forEach { assertNotNull(com.app.cadernodigital.format.TemplateReader.read(it.json)) }
    }
}
