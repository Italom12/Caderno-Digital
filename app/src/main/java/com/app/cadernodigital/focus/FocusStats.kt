package com.app.cadernodigital.focus

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

/** As contas das estatísticas de foco (sem Android, para os testes). */
object FocusStats {

    /** Totais de tempo (ms) e de sessões: hoje, nesta semana e neste mês; e a sequência de dias. */
    data class Summary(
        val todayMs: Long, val todayCount: Int,
        val weekMs: Long, val weekCount: Int,
        val monthMs: Long, val monthCount: Int,
        val streak: Int, val bestStreak: Int,
    )

    fun dayOf(ms: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()

    /** [firstDay] é o dia em que a semana começa (domingo no Brasil). */
    fun summary(sessions: List<FocusSession>, now: Long, zone: ZoneId, firstDay: DayOfWeek = DayOfWeek.SUNDAY): Summary {
        val today = dayOf(now, zone)
        val weekStart = today.with(TemporalAdjusters.previousOrSame(firstDay))
        val monthStart = today.withDayOfMonth(1)
        var tMs = 0L; var tN = 0; var wMs = 0L; var wN = 0; var mMs = 0L; var mN = 0
        sessions.forEach { s ->
            val d = dayOf(s.startedAt, zone)
            if (d.isAfter(today)) return@forEach
            if (d == today) { tMs += s.durationMs; tN++ }
            if (!d.isBefore(weekStart)) { wMs += s.durationMs; wN++ }
            if (!d.isBefore(monthStart)) { mMs += s.durationMs; mN++ }
        }
        val days = sessions.map { dayOf(it.startedAt, zone) }.toSet()
        return Summary(tMs, tN, wMs, wN, mMs, mN, streak(days, today), bestStreak(days))
    }

    /**
     * Quantos dias seguidos com foco, terminando hoje. Se hoje ainda não teve foco, a sequência
     * que terminou ontem ainda vale (o dia não acabou).
     */
    fun streak(days: Set<LocalDate>, today: LocalDate): Int {
        var d = if (today in days) today else today.minusDays(1)
        var n = 0
        while (d in days) { n++; d = d.minusDays(1) }
        return n
    }

    /** A maior sequência de dias seguidos com foco, em todo o histórico. */
    fun bestStreak(days: Set<LocalDate>): Int {
        var best = 0
        days.forEach { d ->
            if (d.minusDays(1) in days) return@forEach // só conta a partir do começo de cada sequência
            var n = 0
            var x = d
            while (x in days) { n++; x = x.plusDays(1) }
            if (n > best) best = n
        }
        return best
    }

    /** Tempo de foco em cada um dos últimos [n] dias, do mais antigo até hoje. */
    fun lastDays(sessions: List<FocusSession>, now: Long, zone: ZoneId, n: Int = 7): List<Pair<LocalDate, Long>> {
        val today = dayOf(now, zone)
        val byDay = sessions.groupBy { dayOf(it.startedAt, zone) }.mapValues { e -> e.value.sumOf { it.durationMs } }
        return (n - 1 downTo 0).map { i -> today.minusDays(i.toLong()).let { it to (byDay[it] ?: 0L) } }
    }

    /** Tempo por nota, da que mais teve foco para a que menos teve. Sessões sem nota ficam em [noNote]. */
    fun byNote(sessions: List<FocusSession>, noNote: String): List<Pair<String, Long>> =
        sessions.groupBy { it.noteUri ?: it.noteName ?: "" }
            .map { (key, list) -> (if (key.isEmpty()) noNote else list.last().noteName ?: key) to list.sumOf { it.durationMs } }
            .sortedByDescending { it.second }

    /** O histórico em CSV (separado por vírgula, UTF-8), com as datas no fuso [zone]. */
    fun csv(sessions: List<FocusSession>, zone: ZoneId, header: List<String> = CSV_HEADER): String {
        val fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
        val sb = StringBuilder()
        sb.append(header.joinToString(",") { quote(it) }).append("\r\n")
        sessions.sortedBy { it.startedAt }.forEach { s ->
            val cols = listOf(
                Instant.ofEpochMilli(s.startedAt).atZone(zone).format(fmt),
                String.format(java.util.Locale.ROOT, "%.1f", s.durationMs / 60_000.0),
                s.mode.id,
                s.noteName ?: "",
                s.task ?: "",
                if (s.completed) "sim" else "nao",
                s.uuid,
            )
            sb.append(cols.joinToString(",") { quote(it) }).append("\r\n")
        }
        return sb.toString()
    }

    val CSV_HEADER = listOf("inicio", "duracao_min", "modo", "nota", "tarefa", "concluida", "uuid")

    private fun quote(v: String): String =
        if (v.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + v.replace("\"", "\"\"") + "\"" else v
}
