package com.app.cadernodigital.platform

import android.content.Context
import com.app.cadernodigital.core.model.Rgba
import com.app.cadernodigital.core.tools.Tool
import org.json.JSONArray
import org.json.JSONObject

/**
 * Canetas favoritas: tipo de caneta + cor + espessura, salvas pelo "+" do menu circular e
 * aplicadas com um toque. Ficam no aparelho (e entram no backup das configurações do app).
 */
object PenPresets {
    const val MAX = 8
    private const val PREFS = "caderno_canetas"
    private const val KEY = "favoritas"

    data class Preset(val tool: Tool, val color: Rgba, val width: Double)

    fun list(ctx: Context): List<Preset> = runCatching {
        val arr = JSONArray(ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "[]"))
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.getJSONObject(i)
            val tool = Tool.fromId(o.optString("tool")) ?: return@mapNotNull null
            val color = (Rgba.fromHex(o.optString("cor")) ?: return@mapNotNull null).withAlpha(o.optInt("alfa", 255))
            Preset(tool, color, o.optDouble("espessura", 3.0))
        }
    }.getOrDefault(emptyList())

    private fun save(ctx: Context, items: List<Preset>) {
        val arr = JSONArray()
        items.forEach { arr.put(JSONObject().put("tool", it.tool.id).put("cor", Rgba.toHex(it.color)).put("alfa", it.color.a).put("espessura", it.width)) }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply()
    }

    /** Guarda [p] na frente (sem repetir uma igual); passa de [MAX], sai a mais antiga. */
    fun add(ctx: Context, p: Preset): List<Preset> {
        val next = (listOf(p) + list(ctx).filter { it != p }).take(MAX)
        save(ctx, next)
        return next
    }

    fun remove(ctx: Context, index: Int): List<Preset> {
        val next = list(ctx).toMutableList().apply { if (index in indices) removeAt(index) }
        save(ctx, next)
        return next
    }
}
