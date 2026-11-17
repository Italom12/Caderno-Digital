package com.app.cadernodigital.core.template

import com.app.cadernodigital.core.model.Document
import com.app.cadernodigital.core.model.Page
import com.app.cadernodigital.core.model.PageStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PlannerBookTest {
    private val spec = PlannerGen.Spec(PlannerGen.Kind.COMPLETO, 2026, 1)

    @Test
    fun ordemDasPaginas() {
        val pages = PlannerGen.pages(spec)
        val weeks = PlannerBook.weeksOfYear(2026, true)
        assertEquals(1 + 1 + 12 + weeks.size, pages.size)
        assertTrue(pages[0].cover)
        assertEquals(PlannerBook.indexKey(2026), pages[1].key)
        assertEquals(PlannerBook.monthKey(2026, 1), pages[2].key)
        assertEquals(pages.size, pages.map { it.key }.toSet().size)
        val withDays = PlannerGen.pages(spec.copy(withDays = true))
        assertEquals(pages.size + 365, withDays.size)
    }

    @Test
    fun todosOsLinksApontamParaPaginasQueExistem() {
        for (days in listOf(false, true)) {
            val pages = PlannerGen.pages(spec.copy(withDays = days))
            val keys = pages.map { it.key }.toSet()
            pages.forEach { p ->
                val areas = PlannerLinks.decode(p.json)
                assertTrue(p.key, areas.isNotEmpty())
                areas.forEach { a ->
                    assertTrue("${p.key} → ${a.to}", a.to in keys)
                    assertTrue(a.x >= 0 && a.y >= 0 && a.x + a.w <= 1.0001 && a.y + a.h <= 1.0001)
                }
            }
        }
    }

    @Test
    fun oLeitorDeModelosAceitaAsPaginas() {
        PlannerGen.pages(spec.copy(withDays = true)).filterIndexed { i, _ -> i < 20 || i % 50 == 0 }.forEach {
            assertNotNull(it.key, com.app.cadernodigital.format.TemplateReader.read(it.json))
        }
    }

    @Test
    fun toqueNaAbaLevaAoMes() {
        val w = 210.0 * 10
        val h = 297.0 * 10
        val pages = PlannerGen.pages(spec, 210.0, 297.0)
        val doc = Document()
        doc.templates = pages.associate { it.key to it.json }
        pages.forEach { doc.pages.add(Page(w, h, style = PageStyle(template = it.key))) }
        // A aba de março na página de janeiro (índice 2): coluna direita, 4ª aba depois do índice.
        val each = (297.0 - 28.0) / 13
        val y = (14.0 + 3 * each + each / 2) * 10
        val x = (210.0 - 8.0) * 10
        val to = PlannerLinks.target(doc, 2, x, y)
        assertEquals(pages.indexOfFirst { it.key == PlannerBook.monthKey(2026, 3) }, to)
        // O meio da página do índice, num mês, leva ao mês.
        assertNotNull(PlannerLinks.target(doc, 1, 40.0 * 10, 60.0 * 10))
        // Fora de qualquer área: nada.
        assertNull(PlannerLinks.target(doc, 2, 100.0 * 10, 5.0 * 10))
        // Um dia do mês leva à semana dele.
        val firstWeek = PlannerBook.weekKey(LocalDate.of(2025, 12, 29))
        assertTrue(pages.any { it.key == firstWeek })
    }
}
