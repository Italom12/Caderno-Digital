package com.app.cadernodigital.platform

import android.content.Context
import com.app.cadernodigital.core.geometry.Rect
import com.app.cadernodigital.core.model.LinkTarget
import com.app.cadernodigital.core.model.PageLink
import com.app.cadernodigital.core.model.Rgba
import org.json.JSONArray
import org.json.JSONObject

/**
 * Pontas de ligação esperando a sua nota abrir. Quando uma ligação é feita entre duas notas, a ponta
 * da nota que está aberta entra nela na hora; a da outra nota fica aqui, guardada no aparelho pelo
 * uuid dessa nota, e entra nela da próxima vez que ela abrir. Cada entrada tem `uuid` e `lastModifiedAt`.
 */
object LinkInbox {
    private const val PREFS = "caderno_ligacoes_pendentes"

    /** Uma ponta à espera: vai para a página de id [pageId] (ou, sem ela, a de índice [pageIndex]). */
    class Entry(val pageId: String?, val pageIndex: Int, val link: PageLink)

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Guarda [link] para a página [pageId]/[pageIndex] da nota [noteUuid]. */
    fun put(ctx: Context, noteUuid: String, pageId: String?, pageIndex: Int, link: PageLink) {
        val arr = runCatching { JSONArray(prefs(ctx).getString(noteUuid, "[]")) }.getOrElse { JSONArray() }
        arr.put(JSONObject().put("pagina_id", pageId ?: "").put("pagina", pageIndex).put("ligacao", encode(link)))
        prefs(ctx).edit().putString(noteUuid, arr.toString()).apply()
    }

    /** Tira da espera a ponta [linkUuid] da nota [noteUuid] (já entregue direto no arquivo). */
    fun remove(ctx: Context, noteUuid: String, linkUuid: String) {
        val raw = prefs(ctx).getString(noteUuid, null) ?: return
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return
        val kept = JSONArray()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            if (o.optJSONObject("ligacao")?.optString("uuid") != linkUuid) kept.put(o)
        }
        if (kept.length() == 0) prefs(ctx).edit().remove(noteUuid).apply()
        else prefs(ctx).edit().putString(noteUuid, kept.toString()).apply()
    }

    /** Tira e devolve as pontas guardadas para a nota [noteUuid]. */
    fun take(ctx: Context, noteUuid: String): List<Entry> {
        val raw = prefs(ctx).getString(noteUuid, null) ?: return emptyList()
        prefs(ctx).edit().remove(noteUuid).apply()
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            runCatching {
                val o = arr.getJSONObject(i)
                val link = decode(o.getJSONObject("ligacao")) ?: return@runCatching null
                Entry(o.optString("pagina_id").ifBlank { null }, o.optInt("pagina"), link)
            }.getOrNull()
        }
    }

    private fun encode(l: PageLink): JSONObject {
        val o = JSONObject().put("uuid", l.uuid).put("nome", l.name).put("volta", l.back).put("lastModifiedAt", l.lastModifiedAt)
        l.pair?.let { o.put("par", it) }
        l.color?.let { o.put("cor", Rgba.toHex(it)) }
        l.area?.let { a -> o.put("area", JSONArray().put(a.x).put(a.y).put(a.w).put(a.h)) }
        when (val t = l.target) {
            is LinkTarget.Here -> o.put("tipo", "pagina").put("pagina_id", t.pageId)
            is LinkTarget.Note -> o.put("tipo", "nota").put("nota_uuid", t.noteUuid).put("nota_uri", t.noteUri)
                .put("nota_titulo", t.noteTitle).put("pagina_id", t.pageId ?: "").put("pagina", t.pageIndex)
            is LinkTarget.Site -> o.put("tipo", "site").put("url", t.url)
        }
        return o
    }

    private fun decode(o: JSONObject): PageLink? {
        val target = when (o.optString("tipo")) {
            "pagina" -> LinkTarget.Here(o.getString("pagina_id"))
            "nota" -> LinkTarget.Note(o.getString("nota_uuid"), o.getString("nota_uri"), o.optString("nota_titulo"),
                o.optString("pagina_id").ifBlank { null }, o.optInt("pagina"))
            "site" -> LinkTarget.Site(o.getString("url"))
            else -> return null
        }
        val area = o.optJSONArray("area")?.let { a -> Rect(a.getDouble(0), a.getDouble(1), a.getDouble(2), a.getDouble(3)) }
        return PageLink(
            o.getString("uuid"), area, target, o.optString("nome"), Rgba.fromHex(o.optString("cor")),
            o.optBoolean("volta"), o.optString("par").ifBlank { null }, o.optLong("lastModifiedAt"),
        )
    }
}
