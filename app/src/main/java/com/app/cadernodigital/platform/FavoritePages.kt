package com.app.cadernodigital.platform

import android.content.Context
import com.app.cadernodigital.core.model.Rgba
import org.json.JSONArray
import org.json.JSONObject

/**
 * As páginas favoritas de todas as notas, num índice no aparelho, para a tela inicial listá-las
 * sem abrir cada nota. Cada nota atualiza o seu pedaço quando os favoritos dela mudam ou quando
 * ela é fechada.
 */
object FavoritePages {
    private const val PREFS = "caderno_paginas_favoritas"

    class Fav(val uri: String, val noteName: String, val page: Int, val label: String, val color: Rgba?, val at: Long)

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Troca os favoritos guardados da nota [key] (em [uri], chamada [name]) por [marks]: (página, nome, cor). */
    fun update(ctx: Context, key: String, uri: String, name: String, marks: List<Triple<Int, String, Rgba?>>) {
        if (marks.isEmpty()) {
            prefs(ctx).edit().remove(key).apply()
            return
        }
        val arr = JSONArray()
        marks.forEach { (page, label, color) ->
            arr.put(JSONObject().put("pagina", page).put("nome", label).apply { color?.let { put("cor", Rgba.toHex(it)) } })
        }
        val o = JSONObject().put("uri", uri).put("nota", name).put("em", System.currentTimeMillis()).put("favoritos", arr)
        prefs(ctx).edit().putString(key, o.toString()).apply()
    }

    /** Todos os favoritos, da nota mexida por último para a mais antiga. */
    fun all(ctx: Context): List<Fav> = prefs(ctx).all.values.mapNotNull { v ->
        runCatching {
            val o = JSONObject(v as String)
            val arr = o.getJSONArray("favoritos")
            (0 until arr.length()).map { i ->
                val f = arr.getJSONObject(i)
                Fav(o.getString("uri"), o.optString("nota"), f.optInt("pagina"), f.optString("nome"), Rgba.fromHex(f.optString("cor")), o.optLong("em"))
            }
        }.getOrNull()
    }.flatten().sortedWith(compareByDescending<Fav> { it.at }.thenBy { it.page })
}
