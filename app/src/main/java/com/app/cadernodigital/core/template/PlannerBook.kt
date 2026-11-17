package com.app.cadernodigital.core.template

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.IsoFields

/**
 * O planejador completo do ano: capa, índice (o ano numa página, cada mês clicável), os 12 meses,
 * todas as semanas e, se pedido, todos os dias. Toda página (menos a capa) tem abas laterais com os
 * meses e o índice. Os pontos clicáveis ficam no próprio modelo de cada página, na chave `links`
 * (ver [PlannerLinks]): retângulos em fração da página que levam à página cujo modelo é `to`.
 * Assim os links viajam com a nota e não dependem da ordem das páginas.
 */
object PlannerBook {

    /** Largura da coluna de abas na borda direita, em mm. */
    const val TAB_COLUMN_MM = 16.0

    private val SHORT = listOf("Jan", "Fev", "Mar", "Abr", "Mai", "Jun", "Jul", "Ago", "Set", "Out", "Nov", "Dez")

    fun coverKey(year: Int) = "planejador-capa-$year"
    fun indexKey(year: Int) = "planejador-ano-$year"
    fun monthKey(year: Int, month: Int) = "planejador-$year-${"%02d".format(month)}"
    fun weekKey(start: LocalDate) = "planejador-semana-$start"
    fun dayKey(d: LocalDate) = "planejador-dia-$d"

    /** As semanas do ano: toda semana que toca algum dia dele, sem repetir. */
    fun weeksOfYear(year: Int, mondayFirst: Boolean): List<LocalDate> =
        (1..12).flatMap { PlannerGen.weeksOf(YearMonth.of(year, it), mondayFirst) }.distinct()

    /** Um retângulo clicável em mm na página, levando ao modelo [to]. */
    class Link(val x: Double, val y: Double, val w: Double, val h: Double, val to: String)

    /** As páginas na ordem: capa, índice, meses, semanas e (se [withDays]) dias. */
    fun pages(year: Int, mondayFirst: Boolean, withDays: Boolean, widthMm: Double, heightMm: Double): List<PlannerGen.PageTemplate> {
        val w = widthMm
        val h = heightMm
        val cw = w - TAB_COLUMN_MM // largura útil, deixando a coluna das abas
        val weeks = weeksOfYear(year, mondayFirst)
        fun weekOf(d: LocalDate): LocalDate = weeks.last { !it.isAfter(d) }
        val out = ArrayList<PlannerGen.PageTemplate>()

        // Capa: o ano grande e um botão que leva ao índice.
        run {
            val items = JSONArray()
            items.put(JSONObject().put("type", "rect").put("fill", "accent").put("opacity", 0.12).put("stroke", "none"))
            items.put(JSONObject().put("type", "rect").put("w", "14mm").put("fill", "accent").put("opacity", 0.55).put("stroke", "none"))
            items.put(text("Planejador", "50% + 7mm", "38%", "9mm", bold = true, align = "middle"))
            items.put(text("$year", "50% + 7mm", "38% + 26mm", "24mm", bold = true, accent = true, align = "middle"))
            val bx = w / 2 + 7 - 30
            val by = h * 0.62
            items.put(rectMm(bx, by, 60.0, 14.0, rx = 7.0, fill = "accent", opacity = 0.9))
            items.put(text("Abrir o índice", "${mm(bx + 30)}", "${mm(by + 9.3)}", "4.6mm", bold = true, align = "middle", fill = "#ffffff"))
            out += page(coverKey(year), "Capa $year", items, listOf(Link(bx, by, 60.0, 14.0, indexKey(year))), w, h, cover = true)
        }

        // Índice: o ano numa página; cada mesinho leva ao mês.
        run {
            val base = PlannerGen.yearPage(year, mondayFirst)
            val links = ArrayList<Link>()
            val gw = cw - 24
            val gh = h - 46
            for (m in 1..12) {
                val col = (m - 1) % 3
                val row = (m - 1) / 3
                links += Link(12 + col * gw / 3 + 2, 34 + row * gh / 4 + 2, gw / 3 - 4, gh / 4 - 4, monthKey(year, m))
            }
            val extra = JSONArray().put(text("Índice · toque num mês para abrir", "14mm", "31mm", "3.4mm", accent = true))
            out += framed(base, "Índice $year", extra, links, w, h, year, current = 0)
        }

        // Meses: cada dia leva ao dia (ou à semana dele) e o rótulo de cada linha leva à semana.
        for (m in 1..12) {
            val ym = YearMonth.of(year, m)
            val base = PlannerGen.monthPage(ym, mondayFirst)
            val links = ArrayList<Link>()
            val extra = JSONArray()
            val gx = 12.0
            val gy = 30.0 + 7.0
            val gw = cw - 24
            val gh = h - 44 - 7
            val start = weekOf(ym.atDay(1))
            for (r in 0 until 6) {
                val rowStart = start.plusWeeks(r.toLong())
                val inMonth = (0 until 7).map { rowStart.plusDays(it.toLong()) }.filter { it.monthValue == m && it.year == year }
                if (inMonth.isEmpty()) continue
                val cy = gy + r * gh / 6
                // Rótulo da semana na margem esquerda.
                val wk = rowStart.plusDays(3).get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)
                extra.put(rectMm(2.0, cy + 2, 9.0, 8.0, rx = 2.0, fill = "accent", opacity = 0.15))
                extra.put(text("S$wk", mm(6.5), mm(cy + 7.3), "2.6mm", bold = true, accent = true, align = "middle"))
                links += Link(2.0, cy + 2, 9.0, 8.0, weekKey(rowStart))
                for (c in 0 until 7) {
                    val d = rowStart.plusDays(c.toLong())
                    if (d.monthValue != m || d.year != year) continue
                    links += Link(gx + c * gw / 7, cy, gw / 7, gh / 6, if (withDays) dayKey(d) else weekKey(weekOf(d)))
                }
            }
            out += framed(base, "${PlannerGen.monthName(m)} $year", extra, links, w, h, year, current = m)
        }

        // Semanas: o título leva ao mês; cada dia, ao dia (quando há dias).
        for (start in weeks) {
            val month = if (start.year < year) 1 else if (start.year > year) 12 else start.monthValue
            val base = PlannerGen.weekPage(start, YearMonth.of(year, month))
            val links = ArrayList<Link>()
            links += Link(10.0, 8.0, cw - 20, 14.0, monthKey(year, month))
            if (withDays) {
                val bw = (cw - 20) / 2
                val bh = (h - 34) / 4
                for (k in 0 until 7) {
                    val d = start.plusDays(k.toLong())
                    if (d.year != year) continue
                    links += Link(10 + (k % 2) * bw + 2, 24 + (k / 2) * bh + 2, bw - 4, 12.0, dayKey(d))
                }
            }
            out += framed(base, "Semana de $start", JSONArray(), links, w, h, year, current = month)
        }

        // Dias: o título leva de volta à semana.
        if (withDays) {
            var d = LocalDate.of(year, 1, 1)
            while (d.year == year) {
                val base = PlannerGen.dayPage(d)
                out += framed(base, "$d", JSONArray(), listOf(Link(12.0, 8.0, cw - 24, 14.0, weekKey(weekOf(d)))), w, h, year, current = d.monthValue)
                d = d.plusDays(1)
            }
        }
        return out
    }

    /**
     * Uma página de [PlannerGen] encolhida para caber ao lado das abas, mais [extra] por cima,
     * as abas (o índice e os 12 meses, com [current] em destaque; 0 = índice) e os [links].
     */
    private fun framed(
        base: PlannerGen.PageTemplate, name: String, extra: JSONArray, links: List<Link>,
        w: Double, h: Double, year: Int, current: Int,
    ): PlannerGen.PageTemplate {
        val src = JSONObject(base.json)
        val items = JSONArray()
        items.put(JSONObject().put("type", "group").put("w", "100% - ${fmt(TAB_COLUMN_MM)}mm").put("children", src.getJSONArray("items")))
        for (i in 0 until extra.length()) items.put(extra.get(i))
        val all = ArrayList(links)
        // Abas: uma coluna na borda direita, do índice até dezembro.
        val top = 14.0
        val each = (h - 2 * top) / 13
        for (k in 0..12) {
            val y = top + k * each
            val on = k == current
            val x = w - TAB_COLUMN_MM + 2
            val tw = TAB_COLUMN_MM - 2
            items.put(rectMm(x, y + 0.6, tw + 4, each - 1.2, rx = 2.5, fill = "accent", opacity = if (on) 0.9 else 0.14))
            val label = if (k == 0) "Índ." else SHORT[k - 1]
            items.put(
                text(label, mm(x + tw / 2), mm(y + each / 2 + 1.1), "3mm", bold = true, align = "middle", fill = if (on) "#ffffff" else null, accent = !on),
            )
            all += Link(x, y, tw, each, if (k == 0) indexKey(year) else monthKey(year, k))
        }
        return page(base.key, name, items, all, w, h)
    }

    private fun page(key: String, name: String, items: JSONArray, links: List<Link>, w: Double, h: Double, cover: Boolean = false): PlannerGen.PageTemplate {
        val o = JSONObject()
            .put("xtemplate", 1).put("id", "com.app.cadernodigital.planejador.$key").put("name", name)
            .put("license", "MIT").put("tags", JSONArray(listOf("planejador"))).put("items", items)
        if (cover) o.put("kind", "cover")
        o.put(PlannerLinks.KEY, PlannerLinks.encode(links.map { PlannerLinks.Area(it.x / w, it.y / h, it.w / w, it.h / h, it.to) }))
        return PlannerGen.PageTemplate(key, o.toString(), cover)
    }

    // ---- JSON ----

    private fun fmt(v: Double) = "%.3f".format(java.util.Locale.ROOT, v)
    private fun mm(v: Double) = "${fmt(v)}mm"

    private fun rectMm(x: Double, y: Double, w: Double, h: Double, rx: Double = 0.0, fill: String? = null, opacity: Double? = null) =
        JSONObject().put("type", "rect").put("x", mm(x)).put("y", mm(y)).put("w", mm(w)).put("h", mm(h)).put("rx", mm(rx)).apply {
            if (fill != null) { put("fill", fill); put("stroke", "none") }
            opacity?.let { put("opacity", it) }
        }

    private fun text(
        t: String, x: String, y: String, size: String, bold: Boolean = false, accent: Boolean = false,
        align: String? = null, fill: String? = null,
    ) = JSONObject().put("type", "text").put("text", t.replace("{", "{{").replace("}", "}}")).put("x", x).put("y", y).put("size", size).apply {
        if (bold) put("weight", "bold")
        if (fill != null) put("fill", fill) else if (accent) put("fill", "accent")
        if (align != null) put("align", align)
    }
}
