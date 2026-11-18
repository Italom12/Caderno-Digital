package com.app.cadernodigital.core.template

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * "Templates editáveis": muda um `.xtemplate` existente (o JSON) e devolve o texto do modelo novo.
 * O que se edita: o nome, a cor das linhas (`ink`) e a de destaque (`accent`), trocadas por cores
 * fixas quando o usuário escolhe uma; a espessura padrão das linhas; e o valor padrão de cada
 * parâmetro (espaçamento, quantidades, cores). O resto do desenho fica como estava. O modelo novo
 * ganha `id` próprio, `uuid` e `lastModifiedAt` (o leitor ignora campos que não conhece).
 * Lógica pura, sem Android.
 */
object EdicaoModelo {

    data class Ajustes(
        val nome: String,
        /** Cor fixa no lugar de `ink` ("#rrggbb"); null mantém a cor de padrão da página. */
        val corLinhas: String? = null,
        /** Cor fixa no lugar de `accent`; null mantém a cor de destaque da página. */
        val corDestaque: String? = null,
        /** Espessura padrão das linhas em mm; null mantém. */
        val espessuraMm: Double? = null,
        /** Novo padrão de cada parâmetro: número (mm para comprimentos) ou "#rrggbb" para cor. */
        val valores: Map<String, Any> = emptyMap(),
    )

    private val COR = Regex("#[0-9a-fA-F]{6}")

    fun aplicar(texto: String, a: Ajustes, novoId: String, uuid: String, agora: Long): String {
        val o = JSONObject(texto)
        o.put("name", a.nome.trim().ifEmpty { o.optString("name") }.take(80))
        o.put("id", novoId)
        o.put("uuid", uuid)
        o.put("lastModifiedAt", agora)
        a.espessuraMm?.let { o.put("strokeWidth", mm(it.coerceIn(0.05, 3.0))) }
        a.corLinhas?.takeIf { COR.matches(it) }?.let { cor ->
            trocar(o, "ink", cor)
            // O traço padrão (sem stroke escrito) também é `ink`: fixa no topo.
            if (!o.has("stroke") || o.optString("stroke") == "ink") o.put("stroke", cor)
        }
        a.corDestaque?.takeIf { COR.matches(it) }?.let { trocar(o, "accent", it) }
        val params = o.optJSONObject("params")
        if (params != null) {
            for ((nome, v) in a.valores) {
                val p = params.optJSONObject(nome) ?: continue
                when (p.optString("type")) {
                    "length" -> (v as? Number)?.let { p.put("default", mm(it.toDouble())) }
                    "number" -> (v as? Number)?.let { p.put("default", it.toDouble()) }
                    "integer" -> (v as? Number)?.let { p.put("default", Math.round(it.toDouble()).toInt()) }
                    "color" -> (v as? String)?.takeIf { COR.matches(it) }?.let { p.put("default", it.lowercase(Locale.ROOT)) }
                }
            }
        }
        return o.toString(2)
    }

    /** Um comprimento em mm como o formato escreve ("8.5mm"), sem casas desnecessárias. */
    fun mm(v: Double): String {
        val r = Math.round(v * 1000.0) / 1000.0
        val s = if (r == Math.floor(r)) r.toLong().toString() else r.toString()
        return s + "mm"
    }

    /** Troca, em toda a árvore, os valores [de] das chaves de cor (`stroke`, `fill`) por [para]. */
    private fun trocar(o: JSONObject, de: String, para: String) {
        for (k in o.keys().asSequence().toList()) {
            when (val v = o.opt(k)) {
                is JSONObject -> if (k != "params") trocar(v, de, para)
                is JSONArray -> trocar(v, de, para)
                is String -> if ((k == "stroke" || k == "fill") && v == de) o.put(k, para)
            }
        }
    }

    private fun trocar(a: JSONArray, de: String, para: String) {
        for (i in 0 until a.length()) {
            when (val v = a.opt(i)) {
                is JSONObject -> trocar(v, de, para)
                is JSONArray -> trocar(v, de, para)
            }
        }
    }

    /** O valor atual (padrão) de [p] para o editor começar: mm, número ou cor "#rrggbb". */
    fun valorInicial(p: TemplateParam): Any = when (p.type) {
        ParamType.COLOR -> p.defaultColor?.let { String.format(Locale.ROOT, "#%02x%02x%02x", it.r, it.g, it.b) } ?: "#000000"
        else -> p.default
    }
}
