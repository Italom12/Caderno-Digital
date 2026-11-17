package com.app.cadernodigital.focus

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusEngineTest {
    private val cfg = PomodoroConfig(25, 5, 15, 4)
    private val min = 60_000L

    @Test
    fun pausarCongelaOTempo() {
        var r = FocusEngine.start(FocusEngine.create(FocusMode.POMODORO, cfg, 0), 0)
        r = FocusEngine.pause(r, 10 * min)
        assertEquals(10 * min, r.elapsed(99 * min))
        assertFalse(r.running)
        r = FocusEngine.start(r, 20 * min)
        assertEquals(15 * min, r.elapsed(25 * min))
        assertEquals(10 * min, r.remaining(25 * min))
        // O início da fase não muda ao retomar.
        assertEquals(0L, r.phaseStartedAt)
    }

    @Test
    fun focoVaiParaPausaCurtaEDepoisLongaNoQuartoCiclo() {
        var r: FocusRun = FocusEngine.start(FocusEngine.create(FocusMode.POMODORO, cfg, 0), 0)
        val phases = mutableListOf<FocusPhase>()
        repeat(8) {
            r = FocusEngine.next(r, cfg, 0, autoStart = true)!!
            phases += r.phase
        }
        assertEquals(
            listOf(
                FocusPhase.PAUSA_CURTA, FocusPhase.FOCO, FocusPhase.PAUSA_CURTA, FocusPhase.FOCO,
                FocusPhase.PAUSA_CURTA, FocusPhase.FOCO, FocusPhase.PAUSA_LONGA, FocusPhase.FOCO,
            ),
            phases,
        )
        // Depois da pausa longa, a rodada recomeça.
        assertEquals(0, r.cycle)
        assertEquals(4, r.focusDone)
        assertEquals(25 * min, r.durationMs)
    }

    @Test
    fun semAutoStartAProximaFaseEspera() {
        val r = FocusEngine.start(FocusEngine.create(FocusMode.POMODORO, cfg, 0), 0)
        val adv = FocusEngine.catchUp(r, cfg, 40 * min, autoStart = false)
        assertEquals(1, adv.ended.size)
        assertEquals(25 * min, adv.ended[0].endedAt)
        val next = adv.run!!
        assertEquals(FocusPhase.PAUSA_CURTA, next.phase)
        assertFalse(next.running)
        assertFalse(next.started)
        assertEquals(5 * min, next.remaining(40 * min))
    }

    @Test
    fun comAutoStartAlcancaVariasFases() {
        val r = FocusEngine.start(FocusEngine.create(FocusMode.POMODORO, cfg, 0), 0)
        // 25 foco + 5 pausa + 25 foco = 55; aos 58 min está na 2ª pausa curta, com 3 min corridos.
        val adv = FocusEngine.catchUp(r, cfg, 58 * min, autoStart = true)
        assertEquals(3, adv.ended.size)
        assertEquals(listOf(25 * min, 30 * min, 55 * min), adv.ended.map { it.endedAt })
        val cur = adv.run!!
        assertEquals(FocusPhase.PAUSA_CURTA, cur.phase)
        assertEquals(3 * min, cur.elapsed(58 * min))
        assertEquals(2, cur.focusDone)
    }

    @Test
    fun pularFocoAvancaOCicloSemContar() {
        val r = FocusEngine.start(FocusEngine.create(FocusMode.POMODORO, cfg, 0), 0)
        val n = FocusEngine.next(r, cfg, 3 * min, autoStart = true, completed = false)!!
        assertEquals(FocusPhase.PAUSA_CURTA, n.phase)
        assertEquals(1, n.cycle)
        assertEquals(0, n.focusDone)
    }

    @Test
    fun temporizadorTerminaSemProximaFase() {
        val r = FocusEngine.start(FocusEngine.create(FocusMode.TEMPORIZADOR, cfg, 10 * min), 1_000)
        assertFalse(r.isDone(5 * min))
        val adv = FocusEngine.catchUp(r, cfg, 11 * min, autoStart = true)
        assertNull(adv.run)
        assertEquals(1, adv.ended.size)
        assertEquals(10 * min + 1_000, adv.ended[0].endedAt)
    }

    @Test
    fun cronometroLivreNuncaTerminaEGuardaVoltas() {
        var r = FocusEngine.start(FocusEngine.create(FocusMode.LIVRE, cfg, 0), 0)
        assertFalse(r.isDone(10 * 60 * min))
        r = FocusEngine.lap(r, 2 * min)
        r = FocusEngine.lap(r, 7 * min)
        assertEquals(listOf(2 * min, 7 * min), r.laps)
        assertNull(r.endsAt())
        assertTrue(FocusEngine.catchUp(r, cfg, 999 * min, true).ended.isEmpty())
        // O progresso vai até a pausa sugerida.
        assertEquals(0.5f, r.progress(25 * min), 0.001f)
    }

    @Test
    fun relogio() {
        assertEquals("25:00", FocusEngine.clock(25 * min))
        assertEquals("25:00", FocusEngine.clock(25 * min - 400)) // arredonda para cima
        assertEquals("1:05:09", FocusEngine.clock(3909_000))
        assertEquals("00:59", FocusEngine.clockUp(59_999))
    }

    @Test
    fun sessaoAtivaSobreviveAoJson() {
        val r = FocusRun(FocusMode.POMODORO, FocusPhase.PAUSA_LONGA, 4, 7, 15 * min, 3 * min, 1234L, 1000L, listOf(5L), true)
        val l = FocusLink("content://x", "Cálculo", "t1", "Lista 3")
        val (r2, l2) = FocusCodec.active(FocusCodec.active(r, l))!!
        assertEquals(r, r2)
        assertEquals(l, l2)
    }
}
