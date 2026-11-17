package com.app.cadernodigital.core.ai

import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer

/** O texto reconhecido na escrita à mão de uma página. [page] começa em 0. */
data class IndexedPage(val page: Int, val text: String, val lastModifiedAt: Long)

/**
 * O índice da escrita à mão de uma nota: o texto que o reconhecedor leu em cada página, para a
 * busca encontrar o que foi escrito com a caneta. [uuid] é o da nota (o mesmo do manifest), e
 * [uri]/[title] servem para listar e abrir a nota sem lê-la.
 */
data class NoteHandwriting(
    val uuid: String,
    val uri: String,
    val title: String,
    val pages: List<IndexedPage>,
    val lastModifiedAt: Long,
) {
    /** Uma cópia com o texto de [page] trocado por [text] (sem a página, se o texto ficou vazio). */
    fun withPage(page: Int, text: String, now: Long, uri: String = this.uri, title: String = this.title): NoteHandwriting {
        val rest = pages.filter { it.page != page }
        val next = if (text.isBlank()) rest else rest + IndexedPage(page, text.trim(), now)
        return copy(uri = uri, title = title, pages = next.sortedBy { it.page }, lastModifiedAt = now)
    }

    fun toJson(): JSONObject {
        val arr = JSONArray()
        for (p in pages) arr.put(JSONObject().put("pagina", p.page).put("texto", p.text).put("lastModifiedAt", p.lastModifiedAt))
        return JSONObject()
            .put("uuid", uuid)
            .put("uri", uri)
            .put("titulo", title)
            .put("lastModifiedAt", lastModifiedAt)
            .put("paginas", arr)
    }

    companion object {
        fun empty(uuid: String, uri: String, title: String): NoteHandwriting = NoteHandwriting(uuid, uri, title, emptyList(), 0L)

        /** Lê o JSON de [toJson]; null se ele não for um índice válido. */
        fun fromJson(o: JSONObject): NoteHandwriting? {
            val uuid = o.optString("uuid").takeIf { it.isNotBlank() } ?: return null
            val arr = o.optJSONArray("paginas") ?: JSONArray()
            val pages = (0 until arr.length()).mapNotNull { i ->
                val p = arr.optJSONObject(i) ?: return@mapNotNull null
                val text = p.optString("texto")
                if (text.isBlank()) null else IndexedPage(p.optInt("pagina"), text, p.optLong("lastModifiedAt"))
            }
            return NoteHandwriting(uuid, o.optString("uri"), o.optString("titulo"), pages.sortedBy { it.page }, o.optLong("lastModifiedAt"))
        }
    }
}

/** Um resultado da busca na escrita: a nota, a página e um trecho com o termo. */
data class HandwritingHit(val uuid: String, val uri: String, val title: String, val page: Int, val snippet: String)

/** Busca na escrita à mão indexada, sem diferenciar maiúsculas nem acentos. */
object HandwritingSearch {
    /** Letras (com o acento tirado) em minúsculas, para comparar "Ação" com "acao". */
    fun fold(s: String): String =
        Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase()

    /**
     * As páginas de [notes] que têm todas as palavras de [query], da nota mexida por último para a
     * mais antiga e, dentro da nota, na ordem das páginas.
     */
    fun search(notes: List<NoteHandwriting>, query: String, snippetRadius: Int = 40): List<HandwritingHit> {
        val words = fold(query).split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return emptyList()
        val out = ArrayList<HandwritingHit>()
        for (note in notes.sortedByDescending { it.lastModifiedAt }) {
            for (p in note.pages) {
                val flat = p.text.replace('\n', ' ')
                val folded = fold(flat)
                if (!words.all { folded.contains(it) }) continue
                out += HandwritingHit(note.uuid, note.uri, note.title, p.page, snippet(flat, folded, words.first(), snippetRadius))
            }
        }
        return out
    }

    /**
     * Um trecho de [text] em volta da primeira ocorrência de [word]. [folded] é [text] dobrado por
     * [fold]; como tirar acentos não muda o número de letras do português, as posições batem.
     */
    fun snippet(text: String, folded: String, word: String, radius: Int): String {
        val at = folded.indexOf(word).coerceAtLeast(0)
        if (folded.length != text.length) return text.take(radius * 2)
        val start = (at - radius).coerceAtLeast(0)
        val end = (at + word.length + radius).coerceAtMost(text.length)
        val core = text.substring(start, end).trim()
        return (if (start > 0) "…" else "") + core + (if (end < text.length) "…" else "")
    }
}
