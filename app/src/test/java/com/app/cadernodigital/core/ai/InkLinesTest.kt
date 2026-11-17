package com.app.cadernodigital.core.ai

import com.app.cadernodigital.core.model.Stroke
import com.app.cadernodigital.core.stroke.Sample
import com.app.cadernodigital.core.tools.Tool
import com.app.cadernodigital.core.tools.ToolDefaults
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InkLinesTest {
    private fun stroke(tool: Tool, vararg pts: Pair<Double, Double>) =
        Stroke(tool, ToolDefaults.configFor(tool), pts.mapIndexed { i, (x, y) -> Sample(x, y, 1.0, i * 10.0) })

    /** Um traço curto (uma "letra") de 20 px de altura começando em ([x], [y]). */
    private fun letter(x: Float, y: Float) = InkTrace(listOf(InkPoint(x, y, 0), InkPoint(x + 10, y + 20, 10)))

    @Test
    fun converteTracosEPulaMarcaTexto() {
        val traces = InkLines.fromStrokes(
            listOf(
                stroke(Tool.PEN, 0.0 to 0.0, 10.0 to 10.0, 20.0 to 0.0),
                stroke(Tool.HIGHLIGHTER, 0.0 to 0.0, 50.0 to 0.0),
                stroke(Tool.PEN, 30.0 to 0.0, 40.0 to 10.0),
            ),
        )
        assertEquals(2, traces.size)
        assertEquals(3, traces[0].points.size)
        assertEquals(10f, traces[0].points[1].x)
    }

    @Test
    fun tempoSempreCresceEntreTracos() {
        val traces = InkLines.fromArrays(
            listOf(floatArrayOf(0f, 5f, 10f), floatArrayOf(0f, 5f)),
            listOf(floatArrayOf(0f, 5f, 10f), floatArrayOf(20f, 25f)),
            listOf(longArrayOf(0, 8, 16), longArrayOf(0, 8)),
        )
        val times = traces.flatMap { t -> t.points.map { it.t } }
        assertEquals(times.sorted(), times)
        assertTrue(traces[1].points.first().t > traces[0].points.last().t)
    }

    @Test
    fun descartaPontosColados() {
        val traces = InkLines.fromArrays(listOf(floatArrayOf(0f, 0.1f, 0.2f, 10f)), listOf(floatArrayOf(0f, 0f, 0f, 0f)), null)
        // Os dois pontos a menos de 1 px do primeiro saem; o último fica sempre.
        assertEquals(listOf(0f, 10f), traces[0].points.map { it.x })
    }

    @Test
    fun separaEmLinhasDeCimaParaBaixo() {
        // Escrita na ordem: linha de baixo primeiro, depois a de cima.
        val bottom1 = letter(0f, 100f)
        val bottom2 = letter(20f, 102f)
        val top1 = letter(0f, 0f)
        val top2 = letter(20f, 3f)
        val lines = InkLines.group(listOf(bottom1, bottom2, top1, top2))
        assertEquals(2, lines.size)
        assertEquals(listOf(top1, top2), lines[0].traces)
        assertEquals(listOf(bottom1, bottom2), lines[1].traces)
    }

    @Test
    fun mantemOrdemDeEscritaNaLinha() {
        val a = letter(50f, 0f)
        val b = letter(0f, 2f)
        val lines = InkLines.group(listOf(a, b))
        assertEquals(1, lines.size)
        assertEquals(listOf(a, b), lines[0].traces)
    }

    @Test
    fun juntaLinhasSemVazias() {
        assertEquals("olá\nmundo", InkLines.joinLines(listOf(" olá ", "", "mundo")))
    }
}
