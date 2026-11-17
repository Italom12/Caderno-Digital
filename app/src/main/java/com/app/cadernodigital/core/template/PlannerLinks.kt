package com.app.cadernodigital.core.template

import com.app.cadernodigital.core.model.Document
import org.json.JSONArray
import org.json.JSONObject

/**
 * Áreas de toque guardadas no modelo de uma página (a chave `links` do JSON do .xtemplate):
 * retângulos em fração da largura/altura da página que levam à primeira página da nota cujo modelo
 * é `to`. É o que deixa clicáveis o índice e as abas laterais do planejador completo. O leitor de
 * modelos ignora a chave, então o desenho da página não muda.
 */
object PlannerLinks {
    const val KEY = "links"

    data class Area(val x: Double, val y: Double, val w: Double, val h: Double, val to: String) {
        fun contains(fx: Double, fy: Double) = fx >= x && fx <= x + w && fy >= y && fy <= y + h
    }

    fun encode(areas: List<Area>): JSONArray = JSONArray().apply {
        areas.forEach { a ->
            put(JSONObject().put("x", r(a.x)).put("y", r(a.y)).put("w", r(a.w)).put("h", r(a.h)).put("to", a.to))
        }
    }

    private fun r(v: Double) = Math.round(v * 100000.0) / 100000.0

    /** As áreas no JSON de um modelo; vazio quando não há (ou quando o JSON não é lido). */
    fun decode(templateJson: String): List<Area> {
        if (!templateJson.contains("\"$KEY\"")) return emptyList()
        return runCatching {
            val arr = JSONObject(templateJson).optJSONArray(KEY) ?: return emptyList()
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val to = o.optString("to").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                Area(o.optDouble("x"), o.optDouble("y"), o.optDouble("w"), o.optDouble("h"), to)
                    .takeIf { !it.x.isNaN() && !it.y.isNaN() && !it.w.isNaN() && !it.h.isNaN() }
            }
        }.getOrDefault(emptyList())
    }

    private val cache = object : LinkedHashMap<String, List<Area>>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<Area>>?) = size > 256
    }

    private fun areasOf(key: String, json: String): List<Area> = synchronized(cache) {
        cache.getOrPut("$key#${json.length}#${json.hashCode()}") { decode(json) }
    }

    /**
     * A página para onde leva um toque em ([localX], [localY]) (pixels da página) da página [pageIndex],
     * ou null quando ali não há link (ou a página de destino não existe mais).
     */
    fun target(doc: Document, pageIndex: Int, localX: Double, localY: Double): Int? {
        val page = doc.pages.getOrNull(pageIndex) ?: return null
        val key = page.style.template ?: return null
        val json = doc.templates[key] ?: return null
        if (page.width <= 0.0 || page.height <= 0.0) return null
        val fx = localX / page.width
        val fy = localY / page.height
        val hit = areasOf(key, json).lastOrNull { it.contains(fx, fy) } ?: return null
        val to = doc.pages.indexOfFirst { it.style.template == hit.to }
        return to.takeIf { it >= 0 && it != pageIndex }
    }
}
