package com.app.cadernodigital.focus

/** Os três jeitos de cronometrar o foco. [id] é o nome guardado no aparelho e no CSV. */
enum class FocusMode(val id: String) {
    POMODORO("pomodoro"), LIVRE("livre"), TEMPORIZADOR("temporizador");

    companion object {
        fun of(id: String?): FocusMode = entries.firstOrNull { it.id == id } ?: POMODORO
    }
}

/** As fases do Pomodoro. O cronômetro livre e o temporizador ficam sempre em [FOCO]. */
enum class FocusPhase(val id: String) {
    FOCO("foco"), PAUSA_CURTA("pausa_curta"), PAUSA_LONGA("pausa_longa");

    companion object {
        fun of(id: String?): FocusPhase = entries.firstOrNull { it.id == id } ?: FOCO
    }
}

/** Os tempos do Pomodoro, em minutos, e quantos focos vêm antes da pausa longa. */
data class PomodoroConfig(
    val focusMin: Int = 25,
    val shortMin: Int = 5,
    val longMin: Int = 15,
    val cyclesBeforeLong: Int = 4,
) {
    fun minutesOf(p: FocusPhase): Int = when (p) {
        FocusPhase.FOCO -> focusMin
        FocusPhase.PAUSA_CURTA -> shortMin
        FocusPhase.PAUSA_LONGA -> longMin
    }

    fun msOf(p: FocusPhase): Long = minutesOf(p) * 60_000L

    /** Os mesmos tempos, dentro dos limites que a tela permite. */
    fun clamped(): PomodoroConfig = PomodoroConfig(
        focusMin.coerceIn(1, 180), shortMin.coerceIn(1, 60), longMin.coerceIn(1, 90), cyclesBeforeLong.coerceIn(1, 12),
    )

    companion object {
        /** Predefinições: clássico, longo, curto e profundo. */
        val PRESETS = listOf(
            PomodoroConfig(25, 5, 15, 4),
            PomodoroConfig(50, 10, 20, 3),
            PomodoroConfig(15, 3, 10, 4),
            PomodoroConfig(90, 20, 30, 2),
        )
    }
}

/**
 * Uma fase em andamento (imutável). O tempo nunca é contado por tique: sai de [accumulatedMs]
 * (o que já correu antes da última retomada) mais o que passou desde [resumedAt]. Assim, se o
 * aparelho dormir ou o app for fechado, a conta continua certa quando ele volta.
 */
data class FocusRun(
    val mode: FocusMode,
    val phase: FocusPhase = FocusPhase.FOCO,
    /** Focos já terminados na rodada atual (volta a zero depois da pausa longa). */
    val cycle: Int = 0,
    /** Focos concluídos nesta sessão inteira. */
    val focusDone: Int = 0,
    /** Duração da fase; 0 = sem fim (cronômetro livre). */
    val durationMs: Long,
    val accumulatedMs: Long = 0,
    /** Quando a contagem foi retomada pela última vez; null = parada (pausada ou ainda não iniciada). */
    val resumedAt: Long? = null,
    /** Quando a fase começou a contar pela primeira vez; null = ainda não começou. */
    val phaseStartedAt: Long? = null,
    /** Voltas do cronômetro livre: o tempo decorrido em cada toque. */
    val laps: List<Long> = emptyList(),
    /** O cronômetro livre já sugeriu uma pausa nesta sessão. */
    val breakSuggested: Boolean = false,
) {
    val running: Boolean get() = resumedAt != null
    val started: Boolean get() = phaseStartedAt != null

    /** É tempo de foco (conta nas estatísticas), e não de pausa. */
    val isFocus: Boolean get() = phase == FocusPhase.FOCO

    fun elapsed(now: Long): Long = accumulatedMs + (resumedAt?.let { (now - it).coerceAtLeast(0) } ?: 0)

    fun remaining(now: Long): Long = if (durationMs <= 0) 0 else (durationMs - elapsed(now)).coerceAtLeast(0)

    /** 0..1 da fase; no cronômetro livre, a fração até a pausa sugerida. */
    fun progress(now: Long): Float {
        val total = if (durationMs > 0) durationMs else FocusEngine.SUGGEST_BREAK_MS
        return (elapsed(now).toFloat() / total).coerceIn(0f, 1f)
    }

    /** Quando a fase acaba, se estiver contando e tiver fim. */
    fun endsAt(): Long? = if (durationMs > 0 && resumedAt != null) resumedAt + durationMs - accumulatedMs else null

    fun isDone(now: Long): Boolean = durationMs > 0 && elapsed(now) >= durationMs
}

/** As regras do cronômetro de foco, sem Android: tudo recebe o "agora" de fora, para os testes. */
object FocusEngine {
    /** O cronômetro livre sugere uma pausa depois deste tempo. */
    const val SUGGEST_BREAK_MS = 50 * 60_000L

    /** Uma sessão nova, parada, no começo. [timerMs] é a duração do temporizador. */
    fun create(mode: FocusMode, config: PomodoroConfig, timerMs: Long): FocusRun = when (mode) {
        FocusMode.POMODORO -> FocusRun(mode, FocusPhase.FOCO, durationMs = config.msOf(FocusPhase.FOCO))
        FocusMode.LIVRE -> FocusRun(mode, durationMs = 0)
        FocusMode.TEMPORIZADOR -> FocusRun(mode, durationMs = timerMs.coerceAtLeast(1_000))
    }

    fun start(run: FocusRun, now: Long): FocusRun =
        if (run.running) run else run.copy(resumedAt = now, phaseStartedAt = run.phaseStartedAt ?: now)

    fun pause(run: FocusRun, now: Long): FocusRun =
        if (!run.running) run else run.copy(accumulatedMs = run.elapsed(now), resumedAt = null)

    fun lap(run: FocusRun, now: Long): FocusRun = if (!run.started) run else run.copy(laps = run.laps + run.elapsed(now))

    /**
     * A fase seguinte do Pomodoro, ou null quando a sessão acaba (temporizador e cronômetro livre
     * não têm fase seguinte). [at] é quando a fase anterior terminou; com [autoStart] a nova já
     * começa a contar dali, senão fica esperando o toque em Iniciar. [completed] diz se o foco que
     * terminou vale como concluído (pular um foco avança o ciclo, mas não conta).
     */
    fun next(run: FocusRun, config: PomodoroConfig, at: Long, autoStart: Boolean, completed: Boolean = true): FocusRun? {
        if (run.mode != FocusMode.POMODORO) return null
        val startAt = if (autoStart) at else null
        return if (run.phase == FocusPhase.FOCO) {
            val c = run.cycle + 1
            val p = if (c >= config.cyclesBeforeLong) FocusPhase.PAUSA_LONGA else FocusPhase.PAUSA_CURTA
            FocusRun(
                FocusMode.POMODORO, p, cycle = c, focusDone = run.focusDone + if (completed) 1 else 0,
                durationMs = config.msOf(p), resumedAt = startAt, phaseStartedAt = startAt,
            )
        } else {
            FocusRun(
                FocusMode.POMODORO, FocusPhase.FOCO, cycle = if (run.phase == FocusPhase.PAUSA_LONGA) 0 else run.cycle,
                focusDone = run.focusDone, durationMs = config.msOf(FocusPhase.FOCO), resumedAt = startAt, phaseStartedAt = startAt,
            )
        }
    }

    /** Uma fase que terminou: como ela ficou e a hora exata em que acabou. */
    data class Ended(val run: FocusRun, val endedAt: Long)

    /** O resultado de [catchUp]: a fase atual (null = sessão encerrada) e as que terminaram no caminho. */
    data class Advance(val run: FocusRun?, val ended: List<Ended>)

    /**
     * Avança por todas as fases que já acabaram até [now] (o app pode ter ficado parado por um
     * tempo). Sem [autoStart], para na primeira fase nova, esperando o usuário.
     */
    fun catchUp(run: FocusRun, config: PomodoroConfig, now: Long, autoStart: Boolean): Advance {
        var cur: FocusRun? = run
        val ended = mutableListOf<Ended>()
        var guard = 0
        while (cur != null && cur.running && cur.isDone(now) && guard++ < 10_000) {
            val end = cur.endsAt() ?: break
            ended += Ended(cur.copy(accumulatedMs = cur.durationMs, resumedAt = null), end)
            cur = next(cur, config, end, autoStart)
        }
        return Advance(cur, ended)
    }

    /** O tempo como no relógio: "25:00" ou "1:05:09". */
    fun clock(ms: Long): String {
        val total = (ms.coerceAtLeast(0) + 999) / 1000 // arredonda para cima: 24:59,4 aparece 25:00
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        return if (h > 0) String.format(java.util.Locale.ROOT, "%d:%02d:%02d", h, m, s) else String.format(java.util.Locale.ROOT, "%02d:%02d", m, s)
    }

    /** O tempo decorrido (contando para frente), sem arredondar para cima. */
    fun clockUp(ms: Long): String = clock((ms.coerceAtLeast(0) / 1000) * 1000)
}
