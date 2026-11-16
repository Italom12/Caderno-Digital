package com.app.cadernodigital.platform

import android.content.Context
import org.json.JSONObject

/**
 * Onde você parou em cada nota: a página, quantas páginas ela tem e quando foi. Alimenta o
 * "Continuar lendo" da tela inicial (o zoom e a rolagem exatos ficam no ViewStateStore).
 */
object ReadingProgress {
    private const val PREFS = "caderno_leitura"
    private const val MAX = 40

    class Entry(val page: Int, val pages: Int, val at: Long) {
        /** Fração lida (0..1): a página atual sobre o total. */
        val fraction: Float get() = if (pages <= 1) 1f else (page + 1).toFloat() / pages
    }

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun put(ctx: Context, key: String, page: Int, pages: Int) {
        val p = prefs(ctx)
        val e = p.edit().putString(key, JSONObject().put("pagina", page).put("paginas", pages).put("em", System.currentTimeMillis()).toString())
        // Guarda só as mais recentes.
        val all = p.all.keys
        if (all.size > MAX) all.mapNotNull { k -> get(ctx, k)?.let { k to it.at } }.sortedBy { it.second }.take(all.size - MAX).forEach { e.remove(it.first) }
        e.apply()
    }

    fun get(ctx: Context, key: String): Entry? = runCatching {
        val o = JSONObject(prefs(ctx).getString(key, null) ?: return null)
        Entry(o.optInt("pagina"), o.optInt("paginas", 1), o.optLong("em"))
    }.getOrNull()
}
