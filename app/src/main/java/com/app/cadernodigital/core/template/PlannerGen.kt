package com.app.cadernodigital.core.template

import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

/**
 * Planejadores com datas reais: monta, para cada página, um modelo (.xtemplate em JSON) com os dias,
 * as semanas e os feriados nacionais do período escolhido. O texto desenhado é o próprio modelo
 * (fundo da página), por isso a borracha não o apaga.
 */
object PlannerGen {
    enum class Kind { ANUAL, MENSAL, SEMANAL, DIARIO, COMPLETO }

    /** [month] de 1 a 12; o anual e o completo ignoram o mês. [withDays]: o completo inclui uma página por dia. */
    data class Spec(val kind: Kind, val year: Int, val month: Int, val mondayFirst: Boolean = true, val withDays: Boolean = false)

    /** Uma página: a chave do modelo (única por página) e o JSON dele; [cover] quando é a capa da nota. */
    class PageTemplate(val key: String, val json: String, val cover: Boolean = false)

    private val MONTHS = listOf("Janeiro", "Fevereiro", "Março", "Abril", "Maio", "Junho", "Julho", "Agosto", "Setembro", "Outubro", "Novembro", "Dezembro")
    private val DAYS = listOf("Segunda-feira", "Terça-feira", "Quarta-feira", "Quinta-feira", "Sexta-feira", "Sábado", "Domingo")
    private val DAYS_SHORT = listOf("Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom")

    fun monthName(m: Int): String = MONTHS[m - 1]

    /** O nome do arquivo sugerido para o planejador. */
    fun title(s: Spec): String = when (s.kind) {
        Kind.ANUAL -> "Planejador ${s.year}"
        Kind.COMPLETO -> "Planejador completo ${s.year}"
        else -> "Planejador ${MONTHS[s.month - 1].lowercase()} ${s.year}"
    }

    /** As páginas do planejador, na ordem; o completo usa o tamanho da página ([widthMm] × [heightMm]) para os links. */
    fun pages(s: Spec, widthMm: Double = 210.0, heightMm: Double = 297.0): List<PageTemplate> {
        val ym = YearMonth.of(s.year, if (s.kind == Kind.ANUAL || s.kind == Kind.COMPLETO) 1 else s.month)
        return when (s.kind) {
            Kind.ANUAL -> listOf(year(s.year, s.mondayFirst)) + (1..12).map { month(YearMonth.of(s.year, it), s.mondayFirst) }
            Kind.MENSAL -> listOf(month(ym, s.mondayFirst))
            Kind.SEMANAL -> weeksOf(ym, s.mondayFirst).map { week(it, ym) }
            Kind.DIARIO -> (1..ym.lengthOfMonth()).map { day(ym.atDay(it)) }
            Kind.COMPLETO -> PlannerBook.pages(s.year, s.mondayFirst, s.withDays, widthMm, heightMm)
        }
    }

    // Páginas avulsas, para o planejador completo (PlannerBook) montar as dele.
    internal fun yearPage(y: Int, mondayFirst: Boolean) = year(y, mondayFirst)
    internal fun monthPage(ym: YearMonth, mondayFirst: Boolean) = month(ym, mondayFirst)
    internal fun weekPage(start: LocalDate, ym: YearMonth) = week(start, ym)
    internal fun dayPage(d: LocalDate) = day(d)

    // ---- Feriados nacionais ----

    /** Domingo de Páscoa (algoritmo de Meeus/Jones/Butcher, calendário gregoriano). */
    fun easter(year: Int): LocalDate {
        val a = year % 19
        val b = year / 100
        val c = year % 100
        val d = b / 4
        val e = b % 4
        val f = (b + 8) / 25
        val g = (b - f + 1) / 3
        val h = (19 * a + b - d - g + 15) % 30
        val i = c / 4
        val k = c % 4
        val l = (32 + 2 * e + 2 * i - h - k) % 7
        val m = (a + 11 * h + 22 * l) / 451
        val month = (h + l - 7 * m + 114) / 31
        val day = (h + l - 7 * m + 114) % 31 + 1
        return LocalDate.of(year, month, day)
    }

    /** Feriados nacionais (e o Carnaval, ponto facultativo) do ano. */
    fun holidays(year: Int): Map<LocalDate, String> {
        val p = easter(year)
        val out = sortedMapOf<LocalDate, String>(
            LocalDate.of(year, 1, 1) to "Confraternização Universal",
            LocalDate.of(year, 4, 21) to "Tiradentes",
            LocalDate.of(year, 5, 1) to "Dia do Trabalho",
            LocalDate.of(year, 9, 7) to "Independência",
            LocalDate.of(year, 10, 12) to "Nossa Senhora Aparecida",
            LocalDate.of(year, 11, 2) to "Finados",
            LocalDate.of(year, 11, 15) to "Proclamação da República",
            LocalDate.of(year, 12, 25) to "Natal",
            p.minusDays(47) to "Carnaval",
            p.minusDays(2) to "Sexta-feira Santa",
            p.plusDays(60) to "Corpus Christi",
        )
        // Consciência Negra é feriado nacional desde 2024.
        if (year >= 2024) out[LocalDate.of(year, 11, 20)] = "Consciência Negra"
        return out
    }

    // ---- Semanas ----

    private fun weekStart(d: LocalDate, mondayFirst: Boolean): LocalDate {
        val first = if (mondayFirst) DayOfWeek.MONDAY else DayOfWeek.SUNDAY
        var x = d
        while (x.dayOfWeek != first) x = x.minusDays(1)
        return x
    }

    /** O primeiro dia de cada semana que toca o mês. */
    fun weeksOf(ym: YearMonth, mondayFirst: Boolean): List<LocalDate> {
        val out = mutableListOf<LocalDate>()
        var w = weekStart(ym.atDay(1), mondayFirst)
        while (!w.isAfter(ym.atEndOfMonth())) { out += w; w = w.plusWeeks(1) }
        return out
    }

    private fun headers(mondayFirst: Boolean, names: List<String>) = if (mondayFirst) names else listOf(names[6]) + names.take(6)

    // ---- Montagem do JSON ----

    private fun base(id: String, name: String, items: JSONArray) = JSONObject()
        .put("xtemplate", 1).put("id", "com.app.cadernodigital.planejador.$id").put("name", name)
        .put("license", "MIT").put("tags", JSONArray(listOf("planejador"))).put("items", items)

    private fun text(t: String, x: String, y: String, size: String, bold: Boolean = false, accent: Boolean = false, align: String? = null) =
        JSONObject().put("type", "text").put("text", t.replace("{", "{{").replace("}", "}}")).put("x", x).put("y", y).put("size", size).apply {
            if (bold) put("weight", "bold")
            if (accent) put("fill", "accent")
            if (align != null) put("align", align)
        }

    private fun rect(x: String, y: String, w: String, h: String, rx: String = "0", opacity: Double? = null) =
        JSONObject().put("type", "rect").put("x", x).put("y", y).put("w", w).put("h", h).put("rx", rx).apply { opacity?.let { put("opacity", it) } }

    private fun hline(y: String, x1: String = "0", x2: String = "100%", opacity: Double? = null) =
        JSONObject().put("type", "hline").put("y", y).put("x1", x1).put("x2", x2).apply { opacity?.let { put("opacity", it) } }

    private fun pct(v: Double) = "${"%.4f".format(java.util.Locale.ROOT, v)}%"

    /** Um mês: título, cabeçalho dos dias e a grade de 6 semanas com os números e os feriados. */
    private fun month(ym: YearMonth, mondayFirst: Boolean): PageTemplate {
        val hol = holidays(ym.year)
        val items = JSONArray()
        items.put(text("${MONTHS[ym.monthValue - 1]} ${ym.year}", "14mm", "22mm", "9mm", bold = true))
        val grid = JSONArray()
        val names = headers(mondayFirst, DAYS_SHORT)
        names.forEachIndexed { c, n -> grid.put(text(n, pct(c * 100.0 / 7 + 1.2), "4mm", "3.2mm", bold = true, accent = true)) }
        val cells = JSONObject().put("type", "group").put("y", "7mm").put("h", "100% - 7mm").put("children", JSONArray().apply {
            val start = weekStart(ym.atDay(1), mondayFirst)
            for (r in 0 until 6) for (c in 0 until 7) {
                val d = start.plusDays((r * 7 + c).toLong())
                val x = c * 100.0 / 7
                val y = r * 100.0 / 6
                put(rect(pct(x), pct(y), pct(100.0 / 7), pct(100.0 / 6), opacity = if (d.month == ym.month) 1.0 else 0.25))
                if (d.month != ym.month) continue
                val h = hol[d]
                put(text(d.dayOfMonth.toString(), "${pct(x)} + 2mm", "${pct(y)} + 6mm", "4.2mm", bold = true, accent = h != null))
                if (h != null) put(text(h, "${pct(x)} + 2mm", "${pct(y)} + 10.5mm", "2.3mm", accent = true))
            }
        })
        grid.put(cells)
        items.put(JSONObject().put("type", "group").put("inset", JSONArray(listOf("30mm", "12mm", "14mm", "12mm"))).put("children", grid))
        return PageTemplate("planejador-${ym.year}-${"%02d".format(ym.monthValue)}", base("${ym.year}-${ym.monthValue}", "${MONTHS[ym.monthValue - 1]} ${ym.year}", items).toString())
    }

    /** Uma semana: sete quadros com o dia e a data (e o feriado), mais um de anotações. */
    private fun week(start: LocalDate, ym: YearMonth): PageTemplate {
        val hol = holidays(start.year) + holidays(start.plusDays(6).year)
        val end = start.plusDays(6)
        val items = JSONArray()
        val range = if (start.month == end.month) "${start.dayOfMonth} a ${end.dayOfMonth} de ${MONTHS[end.monthValue - 1].lowercase()}"
        else "${start.dayOfMonth} de ${MONTHS[start.monthValue - 1].lowercase()} a ${end.dayOfMonth} de ${MONTHS[end.monthValue - 1].lowercase()}"
        items.put(text("Semana de $range de ${end.year}", "14mm", "18mm", "6mm", bold = true))
        val boxes = JSONArray()
        for (k in 0 until 8) {
            val col = k % 2
            val row = k / 2
            val x = pct(col * 50.0)
            val y = pct(row * 25.0)
            boxes.put(rect("$x + 2mm", "$y + 2mm", "50% - 4mm", "25% - 4mm", rx = "2mm"))
            if (k == 7) { boxes.put(text("Anotações", "$x + 6mm", "$y + 9mm", "3.5mm", bold = true, accent = true)); continue }
            val d = start.plusDays(k.toLong())
            val h = hol[d]
            val dayName = DAYS[d.dayOfWeek.value - 1]
            boxes.put(text("$dayName, ${d.dayOfMonth}", "$x + 6mm", "$y + 9mm", "3.5mm", bold = true, accent = true))
            if (h != null) boxes.put(text(h, "$x + 6mm", "$y + 13.5mm", "2.6mm", accent = true))
            for (l in 1..5) boxes.put(hline("$y + ${10 + l * 7}mm", "$x + 6mm", "$x + 50% - 6mm", opacity = 0.4))
        }
        items.put(JSONObject().put("type", "group").put("inset", JSONArray(listOf("24mm", "10mm", "10mm", "10mm"))).put("children", boxes))
        return PageTemplate("planejador-semana-$start", base("semana-$start", "Semana de $range", items).toString())
    }

    /** Um dia: data por extenso, agenda por hora, tarefas e anotações. */
    private fun day(d: LocalDate): PageTemplate {
        val h = holidays(d.year)[d]
        val items = JSONArray()
        items.put(text("${DAYS[d.dayOfWeek.value - 1]}, ${d.dayOfMonth} de ${MONTHS[d.monthValue - 1].lowercase()} de ${d.year}", "12mm", "17mm", "5.5mm", bold = true))
        if (h != null) items.put(text(h, "100% - 12mm", "17mm", "3.5mm", accent = true, align = "end"))
        items.put(hline("21mm", "12mm", "100% - 12mm"))
        val agenda = JSONArray()
        for (i in 0 until 15) {
            val y = pct(i * 100.0 / 15)
            agenda.put(hline(y))
            agenda.put(hline("$y + ${pct(50.0 / 15)}", "14mm", opacity = 0.35))
            agenda.put(text("%02d:00".format(7 + i), "0", "$y + 4mm", "3mm"))
        }
        agenda.put(hline("100%"))
        items.put(JSONObject().put("type", "group").put("x", "12mm").put("y", "28mm").put("w", "62% - 12mm").put("h", "100% - 40mm").put("children", agenda))
        val side = JSONArray()
        side.put(text("Tarefas", "0", "4mm", "3.4mm", bold = true, accent = true))
        for (i in 0 until 10) {
            side.put(rect("0", "${10 + i * 8}mm", "4mm", "4mm", rx = "0.6mm"))
            side.put(hline("${14 + i * 8}mm", "6mm"))
        }
        side.put(text("Anotações", "0", "55% + 4mm", "3.4mm", bold = true, accent = true))
        for (i in 1..10) side.put(hline("55% + ${4 + i * 8}mm", opacity = 0.5))
        items.put(JSONObject().put("type", "group").put("x", "62% + 6mm").put("y", "28mm").put("w", "38% - 18mm").put("h", "100% - 40mm").put("children", side))
        return PageTemplate("planejador-dia-$d", base("dia-$d", "$d", items).toString())
    }

    /** O ano numa página: doze mesinhos com os dias, feriados em destaque. */
    private fun year(y: Int, mondayFirst: Boolean): PageTemplate {
        val hol = holidays(y)
        val items = JSONArray()
        items.put(text("$y", "14mm", "24mm", "12mm", bold = true))
        val months = JSONArray()
        val names = headers(mondayFirst, DAYS_SHORT).map { it.take(1) }
        for (m in 1..12) {
            val col = (m - 1) % 3
            val row = (m - 1) / 3
            val ym = YearMonth.of(y, m)
            val box = JSONArray()
            box.put(text(MONTHS[m - 1], "0", "4mm", "3.6mm", bold = true, accent = true))
            names.forEachIndexed { c, n -> box.put(text(n, pct(c * 100.0 / 7 + 4), "10mm", "2.4mm", bold = true)) }
            val start = weekStart(ym.atDay(1), mondayFirst)
            for (k in 0 until 42) {
                val d = start.plusDays(k.toLong())
                if (d.month != ym.month) continue
                box.put(text(d.dayOfMonth.toString(), pct((k % 7) * 100.0 / 7 + 4), "${15 + (k / 7) * 5}mm", "2.4mm", accent = d in hol, bold = d in hol))
            }
            months.put(JSONObject().put("type", "group").put("x", "${pct(col * 100.0 / 3)} + 2mm").put("y", "${pct(row * 25.0)} + 2mm")
                .put("w", "${pct(100.0 / 3)} - 4mm").put("h", "25% - 4mm").put("children", box))
        }
        items.put(JSONObject().put("type", "group").put("inset", JSONArray(listOf("34mm", "12mm", "12mm", "12mm"))).put("children", months))
        return PageTemplate("planejador-ano-$y", base("ano-$y", "$y", items).toString())
    }
}
