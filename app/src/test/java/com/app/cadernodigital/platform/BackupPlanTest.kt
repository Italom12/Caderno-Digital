package com.app.cadernodigital.platform

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class BackupPlanTest {
    private val zone = ZoneId.of("America/Sao_Paulo")
    private fun at(y: Int, m: Int, d: Int, h: Int, min: Int) = ZonedDateTime.of(y, m, d, h, min, 0, 0, zone)
    private fun hours(ms: Long) = ms / 3_600_000.0

    @Test fun todoDiaMaisTardeHojeEsperaSoAteLa() {
        // 16/11/2026 é segunda. Agora 10:00, plano 22:30 → 12h30.
        val ms = LocalBackups.delayUntilNext(LocalBackups.Plan(hour = 22, minute = 30), at(2026, 11, 16, 10, 0))
        assertEquals(12.5, hours(ms), 1e-9)
    }

    @Test fun todoDiaHorarioJaPassouFicaParaAmanha() {
        val ms = LocalBackups.delayUntilNext(LocalBackups.Plan(hour = 2, minute = 0), at(2026, 11, 16, 10, 0))
        assertEquals(16.0, hours(ms), 1e-9)
    }

    @Test fun semanalVaiAteODiaEscolhido() {
        // Segunda 10:00 → quarta (3) 08:00 = 2 dias menos 2 horas.
        val ms = LocalBackups.delayUntilNext(LocalBackups.Plan(weekly = true, day = 3, hour = 8), at(2026, 11, 16, 10, 0))
        assertEquals(46.0, hours(ms), 1e-9)
    }

    @Test fun semanalNoMesmoDiaJaPassadoVaiParaASemanaSeguinte() {
        val ms = LocalBackups.delayUntilNext(LocalBackups.Plan(weekly = true, day = 1, hour = 8), at(2026, 11, 16, 10, 0))
        assertEquals(7 * 24 - 2.0, hours(ms), 1e-9)
    }
}
