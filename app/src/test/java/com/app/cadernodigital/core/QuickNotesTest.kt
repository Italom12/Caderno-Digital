package com.app.cadernodigital.core

import com.app.cadernodigital.core.quick.CheckItem
import com.app.cadernodigital.core.quick.QuickData
import com.app.cadernodigital.core.quick.QuickJson
import com.app.cadernodigital.core.quick.QuickLabel
import com.app.cadernodigital.core.quick.QuickLogic
import com.app.cadernodigital.core.quick.QuickNote
import com.app.cadernodigital.core.quick.Reminder
import com.app.cadernodigital.core.quick.Repeat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class QuickNotesTest {
    private fun note(id: String, mod: Long, title: String = id, pinned: Boolean = false) =
        QuickNote(uuid = id, title = title, pinned = pinned, createdAt = 0, lastModifiedAt = mod)

    private fun item(id: String, checked: Boolean) = CheckItem(id, id, checked, lastModifiedAt = 0)

    @Test
    fun juntaPorUuidMantendoAMaisNovaSemApagar() {
        val mine = QuickData(
            notes = listOf(note("a", 100, "a-aparelho"), note("b", 500, "b-aparelho"), note("so-aqui", 1)),
            labels = listOf(QuickLabel("l1", "Casa", 10)),
            reminders = listOf(Reminder("r1", "a", 1000, lastModifiedAt = 50)),
        )
        val theirs = QuickData(
            notes = listOf(note("a", 200, "a-backup"), note("b", 400, "b-backup"), note("so-backup", 1)),
            labels = listOf(QuickLabel("l1", "Casa velha", 5), QuickLabel("l2", "Trabalho", 5)),
            reminders = listOf(Reminder("r1", "a", 2000, done = true, lastModifiedAt = 60)),
        )
        val m = QuickLogic.merge(mine, theirs)
        assertEquals(listOf("a", "b", "so-aqui", "so-backup"), m.notes.map { it.uuid })
        assertEquals("a-backup", m.note("a")!!.title)
        assertEquals("b-aparelho", m.note("b")!!.title)
        assertEquals(listOf("Casa", "Trabalho"), m.labels.map { it.name })
        assertTrue(m.reminders.single().done)
    }

    @Test
    fun empateFicaComODoAparelho() {
        val m = QuickLogic.mergeByUuid(listOf(note("x", 5, "meu")), listOf(note("x", 5, "deles")), { it.uuid }, { it.lastModifiedAt })
        assertEquals("meu", m.single().title)
    }

    @Test
    fun fixadasPrimeiroDepoisAMaisRecente() {
        val o = QuickLogic.ordered(listOf(note("velha", 1), note("fixa-velha", 2, pinned = true), note("nova", 9), note("fixa-nova", 8, pinned = true)))
        assertEquals(listOf("fixa-nova", "fixa-velha", "nova", "velha"), o.map { it.uuid })
    }

    @Test
    fun marcadosVaoParaBaixoMantendoAOrdem() {
        val items = listOf(item("1", true), item("2", false), item("3", true), item("4", false))
        assertEquals(listOf("2", "4", "1", "3"), QuickLogic.orderedItems(items).map { it.uuid })
        assertEquals(0.5f, QuickLogic.progress(items), 0.0001f)
    }

    @Test
    fun proximoDisparoSemRepeticao() {
        val zone = ZoneId.of("America/Sao_Paulo")
        val at = LocalDateTime.of(2026, 11, 17, 9, 0).atZone(zone).toInstant().toEpochMilli()
        assertEquals(at, QuickLogic.nextFire(at, Repeat.NONE, at - 1, zone))
        assertNull(QuickLogic.nextFire(at, Repeat.NONE, at, zone))
    }

    @Test
    fun proximoDisparoDiarioESemanal() {
        val zone = ZoneId.of("America/Sao_Paulo")
        fun ms(d: LocalDateTime) = d.atZone(zone).toInstant().toEpochMilli()
        val at = ms(LocalDateTime.of(2026, 1, 5, 8, 30)) // segunda-feira
        val now = ms(LocalDateTime.of(2026, 11, 17, 10, 0)) // terça
        assertEquals(ms(LocalDateTime.of(2026, 11, 18, 8, 30)), QuickLogic.nextFire(at, Repeat.DAILY, now, zone))
        val earlier = ms(LocalDateTime.of(2026, 11, 17, 7, 0))
        assertEquals(ms(LocalDateTime.of(2026, 11, 17, 8, 30)), QuickLogic.nextFire(at, Repeat.DAILY, earlier, zone))
        assertEquals(ms(LocalDateTime.of(2026, 11, 23, 8, 30)), QuickLogic.nextFire(at, Repeat.WEEKLY, now, zone))
    }

    @Test
    fun repeticaoMantemOHorarioDeRelogioNoHorarioDeVerao() {
        val zone = ZoneId.of("America/New_York")
        fun ms(d: LocalDateTime) = d.atZone(zone).toInstant().toEpochMilli()
        val at = ms(LocalDateTime.of(2026, 3, 7, 9, 0))
        val now = ms(LocalDateTime.of(2026, 3, 8, 12, 0)) // o horário de verão começou em 8/3
        assertEquals(ms(LocalDateTime.of(2026, 3, 9, 9, 0)), QuickLogic.nextFire(at, Repeat.DAILY, now, zone))
    }

    @Test
    fun textoEListaIdaEVolta() {
        var n = 0
        val items = QuickLogic.textToItems("- Leite\n☑ Pão\n  [ ] Fermento\n\n", 1) { "i${n++}" }
        assertEquals(listOf("Leite", "Pão", "Fermento"), items.map { it.text })
        assertEquals(listOf(false, true, false), items.map { it.checked })
        assertEquals(listOf(0, 0, 1), items.map { it.indent })
        assertEquals("Leite\nPão\n  Fermento", QuickLogic.itemsToText(items))
    }

    @Test
    fun compartilharComCaixinhas() {
        val n = QuickNote(uuid = "n", title = "Compras", isList = true, items = listOf(item("Pão", true), item("Leite", false)), createdAt = 0, lastModifiedAt = 0)
        assertEquals("Compras\n\n☐ Leite\n☑ Pão", QuickLogic.shareText(n))
    }

    @Test
    fun buscaIgnoraAcentosEOlhaEtiquetas() {
        val n = QuickNote(uuid = "n", title = "Reunião", labels = listOf("l"), createdAt = 0, lastModifiedAt = 0)
        assertTrue(QuickLogic.matches(n, "reuniao"))
        assertTrue(QuickLogic.matches(n, "trab", mapOf("l" to "Trabalho")))
    }

    @Test
    fun jsonIdaEVolta() {
        val d = QuickData(
            notes = listOf(QuickNote(uuid = "n", title = "T", isList = true, items = listOf(CheckItem("i", "x", true, 1, 7)), color = "menta",
                pinned = true, labels = listOf("l"), createdAt = 3, lastModifiedAt = 9)),
            labels = listOf(QuickLabel("l", "Casa", 4)),
            reminders = listOf(Reminder("r", "n", 123, Repeat.WEEKLY, false, 8)),
        )
        assertEquals(d, QuickJson.decode(QuickJson.encode(d)))
    }
}
