package com.app.cadernodigital.core.gallery

import com.app.cadernodigital.core.pdf.LinkFinder
import org.json.JSONArray
import org.json.JSONObject

/** O que a galeria de conteúdo mostra de cada nota. */
enum class GalleryKind(val id: String) {
    IMAGE("imagem"), AUDIO("audio"), PDF("pdf"), LINK("link");

    companion object {
        fun fromId(id: String?): GalleryKind? = entries.firstOrNull { it.id == id }
    }
}

/**
 * Um conteúdo encontrado numa nota: o tipo, a página (0 = primeira), um rótulo (nome do áudio, o
 * endereço do link, o nome do PDF), a miniatura guardada em cache (imagens) e a duração (áudios).
 */
data class GalleryItem(
    val kind: GalleryKind,
    val uri: String,
    val note: String,
    val page: Int,
    val label: String = "",
    val thumb: String? = null,
    val durationMs: Int = 0,
)

/** O que foi lido de uma nota, com a data de modificação do arquivo (para saber quando ler de novo). */
data class GalleryNote(
    val uuid: String,
    val uri: String,
    val lastModifiedAt: Long,
    val items: List<GalleryItem>,
)

object GalleryModel {
    /** Os links de um texto, sem repetir, com o endereço como o leitor o abriria. */
    fun linksIn(text: String): List<String> = LinkFinder.find(text).map { it.uri }.distinct()

    /** Filtra por tipo ([kinds] vazio = todos) e por texto no nome da nota ou no rótulo. */
    fun filter(items: List<GalleryItem>, kinds: Set<GalleryKind>, query: String): List<GalleryItem> {
        val q = query.trim().lowercase()
        return items.filter { (kinds.isEmpty() || it.kind in kinds) && (q.isEmpty() || it.note.lowercase().contains(q) || it.label.lowercase().contains(q)) }
    }

    fun encode(notes: Collection<GalleryNote>): String = JSONObject().put("versao", 1).put("notas", JSONArray().apply {
        notes.forEach { n ->
            put(JSONObject().put("uuid", n.uuid).put("uri", n.uri).put("lastModifiedAt", n.lastModifiedAt).put("itens", JSONArray().apply {
                n.items.forEach { i ->
                    put(JSONObject().put("tipo", i.kind.id).put("nota", i.note).put("pagina", i.page).put("rotulo", i.label)
                        .put("duracao", i.durationMs).apply { i.thumb?.let { put("miniatura", it) } })
                }
            }))
        }
    }).toString()

    fun decode(text: String): List<GalleryNote> = runCatching {
        val arr = JSONObject(text).optJSONArray("notas") ?: return emptyList()
        (0 until arr.length()).mapNotNull { k ->
            val o = arr.optJSONObject(k) ?: return@mapNotNull null
            val uri = o.optString("uri").takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val its = o.optJSONArray("itens") ?: JSONArray()
            GalleryNote(
                o.optString("uuid").ifEmpty { java.util.UUID.randomUUID().toString() }, uri, o.optLong("lastModifiedAt"),
                (0 until its.length()).mapNotNull { j ->
                    val i = its.optJSONObject(j) ?: return@mapNotNull null
                    val kind = GalleryKind.fromId(i.optString("tipo")) ?: return@mapNotNull null
                    GalleryItem(kind, uri, i.optString("nota"), i.optInt("pagina"), i.optString("rotulo"), i.optString("miniatura").ifEmpty { null }, i.optInt("duracao"))
                },
            )
        }
    }.getOrDefault(emptyList())
}
