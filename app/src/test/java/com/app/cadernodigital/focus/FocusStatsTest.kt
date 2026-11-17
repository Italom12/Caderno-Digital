package com.app.cadernodigital.focus

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class FocusStatsTest {
    private val zone = ZoneId.of("America/Sao_Paulo")
    private val min = 60_000L

    private fun at(y: Int, m: Int, d: Int, h: Int = 10) = LocalDateTime.of(y, m, d, h, 0).atZone(zone).toInstant().toEpochMilli()

    private fun s(start: Long, mins: Long, note: String? = null) =
        FocusSession(lastModifiedAt = start, startedAt = start, durationMs = mins * min, mode = FocusMode.POMODORO, noteUri = note?.let { "uri:$it" }, noteName = note)

    @Test
    fun sequenciaContaAteHojeOuOntem() {
        val today = LocalDate.of(2026, 11, 17)
        val days = setOf(today.minusDays(1), today.minusDays(2), today.minusDays(3), today.minusDays(5))
        // Hoje ainda sem foco: vale a sequência que terminou ontem.
        assertEquals(3, FocusStats.streak(days, today))
        assertEquals(4, FocusStats.streak(days + today, today))
        // Furou anteontem e ontem: zera.
        assertEquals(0, FocusStats.streak(setOf(today.minusDays(3)), today))
        assertEquals(3, FocusStats.bestStreak(days))
        assertEquals(0, FocusStats.bestStreak(emptySet()))
    }

    @Test
    fun resumoHojeSemanaMes() {
        // 17/11/2026 é uma terça; a semana começa no domingo, 15/11.
        val now = at(2026, 11, 17, 18)
        val list = listOf(
            s(at(2026, 11, 17, 9), 25), s(at(2026, 11, 17, 11), 25), // hoje
            s(at(2026, 11, 15), 50), // domingo: mesma semana
            s(at(2026, 11, 14), 30), // sábado: semana anterior, mesmo mês
            s(at(2026, 10, 31), 40), // mês anterior
        )
        val sum = FocusStats.summary(list, now, zone)
        assertEquals(50 * min, sum.todayMs); assertEquals(2, sum.todayCount)
        assertEquals(100 * min, sum.weekMs); assertEquals(3, sum.weekCount)
        assertEquals(130 * min, sum.monthMs); assertEquals(4, sum.monthCount)
        assertEquals(1, sum.streak) // 16/11 sem foco
        assertEquals(2, sum.bestStreak) // 14 e 15/11
    }

    @Test
    fun ultimosSeteDiasEPorNota() {
        val now = at(2026, 11, 17, 18)
        val list = listOf(s(at(2026, 11, 17), 25, "Física"), s(at(2026, 11, 11), 10, "Física"), s(at(2026, 11, 16), 45), s(at(2026, 11, 1), 5, "Química"))
        val days = FocusStats.lastDays(list, now, zone, 7)
        assertEquals(7, days.size)
        assertEquals(LocalDate.of(2026, 11, 11), days.first().first)
        assertEquals(10 * min, days.first().second)
        assertEquals(25 * min, days.last().second)
        val byNote = FocusStats.byNote(list, "Sem nota")
        assertEquals(listOf("Sem nota" to 45 * min, "Física" to 35 * min, "Química" to 5 * min), byNote)
    }

    @Test
    fun csvComAspasECabecalho() {
        val list = listOf(s(at(2026, 11, 17, 9), 25, "Notas, \"aula\" 1"))
        val csv = FocusStats.csv(list, zone)
        val lines = csv.trimEnd().split("\r\n")
        assertEquals("inicio,duracao_min,modo,nota,tarefa,concluida,uuid", lines[0])
        assertTrue(lines[1].startsWith("2026-11-17 09:00:00,25.0,pomodoro,\"Notas, \"\"aula\"\" 1\",,sim,"))
    }

    @Test
    fun historicoSobreviveAoJson() {
        val list = listOf(s(1000, 25, "A"), s(2000, 5).copy(task = "Ler", completed = false))
        assertEquals(list, FocusCodec.sessions(FocusCodec.sessions(list)))
        val st = FocusSettings(FocusMode.TEMPORIZADOR, PomodoroConfig(50, 10, 20, 3), 30, true, false, true, true, false, false)
        assertEquals(st, FocusCodec.settings(FocusCodec.settings(st)))
    }
}
