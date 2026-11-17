package com.app.cadernodigital.platform

import android.content.Context
import org.json.JSONObject

/**
 * O marcador de leitura ("fita de livro") de cada nota: uma página só, que você marca para voltar
 * depois. Diferente dos favoritos (vários, com nome), o marcador é um por nota e anda com você.
 */
object ReadingMarker {
    private const val PREFS = "caderno_marcador"

    class Mark(val uuid: String, val page: Int, val lastModifiedAt: Long)

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun get(ctx: Context, key: String): Mark? = runCatching {
        val o = JSONObject(prefs(ctx).getString(key, null) ?: return null)
        Mark(o.optString("uuid"), o.getInt("pagina"), o.optLong("alterado"))
    }.getOrNull()

    /** Põe o marcador na página [page] (null tira). */
    fun set(ctx: Context, key: String, page: Int?) {
        if (page == null) { prefs(ctx).edit().remove(key).apply(); return }
        val uuid = get(ctx, key)?.uuid?.takeIf { it.isNotEmpty() } ?: java.util.UUID.randomUUID().toString()
        val o = JSONObject().put("uuid", uuid).put("pagina", page).put("alterado", System.currentTimeMillis())
        prefs(ctx).edit().putString(key, o.toString()).apply()
    }
}
