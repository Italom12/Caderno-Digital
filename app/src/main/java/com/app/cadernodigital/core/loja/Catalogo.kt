package com.app.cadernodigital.core.loja

import org.json.JSONArray
import org.json.JSONObject
import java.net.URI

/**
 * O catálogo da loja (formato em `docs/LOJA.md`): pacotes de modelos, capas ou adesivos, cada um
 * com os seus itens. O mesmo formato serve para o catálogo embutido no app (`assets/loja/catalogo.json`,
 * cujos arquivos são `asset:` ou `desenho:`) e para o catálogo remoto opcional, que só pode apontar
 * para endereços `https:` (ou relativos ao próprio catálogo). Lógica pura, sem Android.
 */
object Catalogo {
    const val FORMATO = 1
    const val MAX_PACOTES = 200
    const val MAX_ITENS = 300

    enum class Tipo(val json: String) {
        MODELOS("modelos"), CAPAS("capas"), ADESIVOS("adesivos");

        companion object {
            fun of(s: String?): Tipo? = entries.firstOrNull { it.json == s }
        }
    }

    /** Um item: [arquivo] já resolvido (endereço absoluto, `asset:caminho` ou `desenho:...`). */
    data class Item(val id: String, val nome: String, val tags: List<String>, val arquivo: String)

    data class Pacote(
        val id: String,
        val nome: String,
        val descricao: String,
        val tipo: Tipo,
        val versao: Int,
        val autor: String,
        val licenca: String,
        val itens: List<Item>,
        /** Se veio do catálogo embutido (pode usar `asset:` e `desenho:`). */
        val embutido: Boolean,
    )

    class ErroCatalogo(msg: String) : Exception(msg)

    private val ID = Regex("[a-z0-9][a-z0-9._-]{0,79}")

    /**
     * Lê o catálogo em [texto]. [base] é o endereço do catálogo remoto (para resolver arquivos
     * relativos); null para o embutido. Pacotes ou itens inválidos são pulados; um texto que nem é
     * catálogo lança [ErroCatalogo].
     */
    fun ler(texto: String, base: String?): List<Pacote> {
        val raiz = runCatching { JSONObject(texto) }.getOrElse { throw ErroCatalogo("não é JSON") }
        val formato = raiz.optInt("formato", -1)
        if (formato < 1) throw ErroCatalogo("sem o campo formato")
        val lista = raiz.optJSONArray("pacotes") ?: throw ErroCatalogo("sem a lista de pacotes")
        val embutido = base == null
        val vistos = HashSet<String>()
        val out = ArrayList<Pacote>()
        for (i in 0 until minOf(lista.length(), MAX_PACOTES)) {
            val p = lista.optJSONObject(i) ?: continue
            val pacote = pacote(p, base, embutido) ?: continue
            if (vistos.add(pacote.id)) out += pacote
        }
        return out
    }

    private fun pacote(p: JSONObject, base: String?, embutido: Boolean): Pacote? {
        val id = p.optString("id").trim().lowercase()
        if (!ID.matches(id)) return null
        val nome = p.optString("nome").trim().take(80).ifEmpty { return null }
        val tipo = Tipo.of(p.optString("tipo")) ?: return null
        val itensJson = p.optJSONArray("itens") ?: return null
        val itens = ArrayList<Item>()
        val ids = HashSet<String>()
        for (i in 0 until minOf(itensJson.length(), MAX_ITENS)) {
            val o = itensJson.optJSONObject(i) ?: continue
            val itemId = o.optString("id").trim().lowercase()
            if (!ID.matches(itemId) || !ids.add(itemId)) continue
            val arquivo = resolver(o.optString("arquivo").trim(), base, embutido) ?: continue
            if (tipo == Tipo.ADESIVOS && arquivo.startsWith("asset:") && !ehImagem(arquivo)) continue
            itens += Item(itemId, o.optString("nome").trim().take(80).ifEmpty { itemId }, tags(o.optJSONArray("tags")), arquivo)
        }
        if (itens.isEmpty()) return null
        return Pacote(
            id = id,
            nome = nome,
            descricao = p.optString("descricao").trim().take(400),
            tipo = tipo,
            versao = p.optInt("versao", 1).coerceAtLeast(1),
            autor = p.optString("autor").trim().take(80),
            licenca = p.optString("licenca").trim().take(40),
            itens = itens,
            embutido = embutido,
        )
    }

    private fun tags(a: JSONArray?): List<String> {
        if (a == null) return emptyList()
        return (0 until minOf(a.length(), 20)).mapNotNull { a.optString(it).trim().lowercase().takeIf { t -> t.isNotEmpty() }?.take(30) }
    }

    private fun ehImagem(caminho: String): Boolean =
        caminho.substringAfterLast('.').lowercase() in setOf("png", "webp", "jpg", "jpeg")

    /**
     * O endereço final de [arquivo]: no embutido, `asset:` (sem `..`) ou `desenho:`; no remoto, só
     * `https:`, absoluto ou relativo a [base]. Null quando não é permitido.
     */
    fun resolver(arquivo: String, base: String?, embutido: Boolean): String? {
        if (arquivo.isEmpty() || arquivo.length > 2000) return null
        if (embutido) {
            return when {
                arquivo.startsWith("desenho:") && arquivo.length > 8 -> arquivo
                arquivo.startsWith("asset:") -> {
                    val c = arquivo.removePrefix("asset:")
                    if (c.isEmpty() || c.startsWith("/") || c.split('/').any { it == ".." }) null else arquivo
                }
                else -> null
            }
        }
        val uri = runCatching {
            val u = URI(arquivo)
            if (u.isAbsolute) u else URI(base ?: return null).resolve(u)
        }.getOrNull() ?: return null
        if (!uri.scheme.equals("https", ignoreCase = true) || uri.host.isNullOrEmpty()) return null
        return uri.toString()
    }

    /** Se o pacote [p] tem versão mais nova que a instalada ([instalada], null se nunca instalou). */
    fun temAtualizacao(p: Pacote, instalada: Int?): Boolean = instalada != null && p.versao > instalada
}
