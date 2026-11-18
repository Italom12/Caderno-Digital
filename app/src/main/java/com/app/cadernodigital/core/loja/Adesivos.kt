package com.app.cadernodigital.core.loja

import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer
import java.util.Locale

/**
 * Os dados da biblioteca de adesivos (o arquivo de cada adesivo fica numa pasta do app; aqui só o
 * que vai além do arquivo): nome, pacote, etiquetas de busca e favorito, cada um com `uuid` e
 * `lastModifiedAt`. Também a busca e os filtros. Lógica pura, sem Android.
 */
data class AdesivoMeta(
    /** O nome do arquivo na pasta dos adesivos (a chave). */
    val arquivo: String,
    val uuid: String,
    val nome: String,
    /** O pacote: [AdesivosIndice.PACOTE_MEUS] para os importados pelo usuário. */
    val pacote: String,
    val pacoteNome: String,
    val tags: List<String>,
    val favorito: Boolean,
    val lastModifiedAt: Long,
)

object AdesivosIndice {
    const val PACOTE_MEUS = "meus"

    /** Minúsculas e sem acentos, para "coração" achar "coracao" e vice-versa. */
    fun normalizar(s: String): String =
        Normalizer.normalize(s.lowercase(Locale.ROOT), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").trim()

    /**
     * Os adesivos que passam no filtro: do [pacote] (null = todos), só favoritos se [soFavoritos], e
     * com todas as palavras de [busca] no nome, nas etiquetas ou no nome do pacote. Favoritos primeiro,
     * depois a ordem original.
     */
    fun filtrar(lista: List<AdesivoMeta>, busca: String, pacote: String?, soFavoritos: Boolean): List<AdesivoMeta> {
        val palavras = normalizar(busca).split(Regex("\\s+")).filter { it.isNotEmpty() }
        return lista.filter { m ->
            (pacote == null || m.pacote == pacote) && (!soFavoritos || m.favorito) &&
                (palavras.isEmpty() || run {
                    val texto = normalizar(m.nome + " " + m.tags.joinToString(" ") + " " + m.pacoteNome)
                    palavras.all { it in texto }
                })
        }.sortedByDescending { it.favorito }
    }

    /** Os pacotes presentes, na ordem em que aparecem, com o pacote do usuário primeiro: (id, nome). */
    fun pacotes(lista: List<AdesivoMeta>): List<Pair<String, String>> {
        val vistos = LinkedHashMap<String, String>()
        lista.firstOrNull { it.pacote == PACOTE_MEUS }?.let { vistos[it.pacote] = it.pacoteNome }
        for (m in lista) if (m.pacote !in vistos) vistos[m.pacote] = m.pacoteNome
        return vistos.entries.map { it.key to it.value }
    }

    /**
     * Junta os [arquivos] da pasta (em ordem) com os dados guardados [guardados]: arquivo sem dados
     * ganha dados novos no pacote do usuário; dados de arquivo que sumiu saem.
     */
    fun juntar(
        arquivos: List<String>,
        guardados: Map<String, AdesivoMeta>,
        nomeMeus: String,
        agora: Long,
        novoUuid: () -> String,
    ): List<AdesivoMeta> = arquivos.map { a ->
        guardados[a] ?: AdesivoMeta(a, novoUuid(), "", PACOTE_MEUS, nomeMeus, emptyList(), false, agora)
    }

    fun paraJson(lista: Collection<AdesivoMeta>): String {
        val arr = JSONArray()
        for (m in lista) {
            arr.put(
                JSONObject().put("arquivo", m.arquivo).put("uuid", m.uuid).put("nome", m.nome)
                    .put("pacote", m.pacote).put("pacoteNome", m.pacoteNome).put("tags", JSONArray(m.tags))
                    .put("favorito", m.favorito).put("lastModifiedAt", m.lastModifiedAt),
            )
        }
        return JSONObject().put("formato", 1).put("adesivos", arr).toString()
    }

    fun deJson(texto: String?): Map<String, AdesivoMeta> {
        if (texto.isNullOrBlank()) return emptyMap()
        val arr = runCatching { JSONObject(texto).getJSONArray("adesivos") }.getOrNull() ?: return emptyMap()
        val out = LinkedHashMap<String, AdesivoMeta>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val a = o.optString("arquivo").takeIf { it.isNotEmpty() && '/' !in it && '\\' !in it } ?: continue
            val tags = o.optJSONArray("tags")?.let { t -> (0 until t.length()).map { t.optString(it) }.filter { it.isNotEmpty() } }.orEmpty()
            out[a] = AdesivoMeta(
                arquivo = a,
                uuid = o.optString("uuid").ifEmpty { java.util.UUID.randomUUID().toString() },
                nome = o.optString("nome"),
                pacote = o.optString("pacote").ifEmpty { PACOTE_MEUS },
                pacoteNome = o.optString("pacoteNome"),
                tags = tags,
                favorito = o.optBoolean("favorito"),
                lastModifiedAt = o.optLong("lastModifiedAt"),
            )
        }
        return out
    }
}

/**
 * Um adesivo desenhado por código, escrito no catálogo embutido como
 * `desenho:forma?cor=#rrggbb&texto=...`. Lógica pura: só a leitura do endereço.
 */
data class Desenho(val forma: String, val cor: Int?, val texto: String?) {
    companion object {
        /** As formas que o app sabe desenhar (ver `platform/loja/AdesivosDesenhados`). */
        val FORMAS = setOf(
            "estrela", "coracao", "check", "exclamacao", "interrogacao", "seta", "lampada", "relogio", "bandeira", "alvo",
            "sol", "nuvem", "chuva", "lua", "arcoiris", "feliz", "neutro", "triste", "etiqueta",
        )

        fun ler(arquivo: String): Desenho? {
            if (!arquivo.startsWith("desenho:")) return null
            val resto = arquivo.removePrefix("desenho:")
            val forma = resto.substringBefore('?').trim().lowercase()
            if (forma.isEmpty()) return null
            val params = resto.substringAfter('?', "").split('&').filter { '=' in it }.associate {
                it.substringBefore('=') to java.net.URLDecoder.decode(it.substringAfter('='), "UTF-8")
            }
            return Desenho(forma, params["cor"]?.let(::cor), params["texto"]?.takeIf { it.isNotBlank() })
        }

        /** `#rrggbb` (ou `#rgb`) em ARGB opaco; null se não for cor. */
        fun cor(s: String): Int? {
            val h = s.trim().removePrefix("#")
            val full = when (h.length) {
                3 -> h.map { "$it$it" }.joinToString("")
                6 -> h
                else -> return null
            }
            val v = full.toLongOrNull(16) ?: return null
            return (0xFF000000 or v).toInt()
        }
    }
}
