package com.app.cadernodigital.core.ia

import java.text.Normalizer

/**
 * "Pergunte às suas notas": acha, por palavras em comum, os trechos das notas que mais têm a ver
 * com a pergunta e monta o contexto que vai para o modelo local. Busca simples, sem índice.
 */
object PergunteNotas {

    /** Um pedaço de uma nota: [nota] é o nome dela, mostrado na resposta como fonte. */
    class Trecho(val nota: String, val texto: String, val pontos: Int = 0)

    /** Palavras que não ajudam a achar o assunto. */
    private val vazias = setOf(
        "a", "o", "as", "os", "um", "uma", "uns", "umas", "de", "do", "da", "dos", "das", "em", "no", "na",
        "nos", "nas", "por", "para", "pra", "com", "sem", "que", "qual", "quais", "quem", "como", "onde",
        "quando", "porque", "porquê", "se", "e", "ou", "mas", "nao", "sim", "ao", "aos", "sobre", "entre",
        "isso", "isto", "esse", "essa", "este", "esta", "aquele", "aquela", "meu", "minha", "seu", "sua",
        "eu", "voce", "ele", "ela", "nós", "nos", "eles", "elas", "ser", "foi", "sao", "era", "tem", "ter",
        "esta", "estao", "mais", "menos", "muito", "pouco", "ja", "tambem", "ate", "the", "of", "and",
        "me", "diga", "explique", "fale", "nota", "notas", "minhas",
    )

    /** As palavras de [texto] que contam na busca: sem acento, minúsculas, de 3 letras ou mais. */
    fun palavras(texto: String): List<String> =
        Normalizer.normalize(texto.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .split(Regex("[^\\p{L}\\p{N}]+"))
            .filter { it.length >= 3 && it !in vazias }

    /** O texto de uma nota em trechos de até [tamanho] caracteres, juntando parágrafos inteiros. */
    fun trechos(nota: String, texto: String, tamanho: Int = 700): List<Trecho> {
        val out = ArrayList<Trecho>()
        val atual = StringBuilder()
        for (par in texto.split(Regex("\\n\\s*\\n|\\n")).map { it.trim() }.filter { it.isNotEmpty() }) {
            if (atual.isNotEmpty() && atual.length + par.length + 1 > tamanho) {
                out += Trecho(nota, atual.toString())
                atual.setLength(0)
            }
            if (par.length > tamanho) {
                // Parágrafo enorme: em pedaços, cortando em espaços.
                var resto = par
                while (resto.length > tamanho) {
                    val corte = resto.lastIndexOf(' ', tamanho).takeIf { it > tamanho / 2 } ?: tamanho
                    out += Trecho(nota, resto.substring(0, corte).trim())
                    resto = resto.substring(corte).trim()
                }
                if (resto.isNotEmpty()) atual.append(resto)
                continue
            }
            if (atual.isNotEmpty()) atual.append('\n')
            atual.append(par)
        }
        if (atual.isNotEmpty()) out += Trecho(nota, atual.toString())
        return out
    }

    /**
     * Os trechos de [notas] (nome, texto) que mais combinam com [pergunta], do melhor para o pior,
     * somando no máximo [limite] caracteres. Cada palavra da pergunta achada vale 3 pontos, e cada
     * vez que se repete vale mais 1. Trechos sem nenhuma palavra ficam de fora.
     */
    fun escolher(pergunta: String, notas: List<Pair<String, String>>, limite: Int = 4000): List<Trecho> {
        val busca = palavras(pergunta).toSet()
        if (busca.isEmpty()) return emptyList()
        val pontuados = ArrayList<Trecho>()
        for ((nome, texto) in notas) {
            for (t in trechos(nome, texto)) {
                val ditas = palavras(t.texto)
                val achadas = ditas.filter { it in busca }
                if (achadas.isEmpty()) continue
                val pontos = achadas.toSet().size * 3 + (achadas.size - achadas.toSet().size)
                pontuados += Trecho(t.nota, t.texto, pontos)
            }
        }
        pontuados.sortByDescending { it.pontos }
        val out = ArrayList<Trecho>()
        var total = 0
        for (t in pontuados) {
            if (total + t.texto.length > limite) {
                if (out.isEmpty()) out += Trecho(t.nota, t.texto.take(limite), t.pontos)
                break
            }
            out += t
            total += t.texto.length
        }
        return out
    }

    /** O pedido ao modelo: os trechos numerados com a nota de cada um, e a pergunta. */
    fun montarPrompt(pergunta: String, trechos: List<Trecho>): String = buildString {
        append("Você é um assistente de estudos. Responda em português do Brasil, de forma curta e clara, ")
        append("usando SOMENTE as anotações abaixo. Se a resposta não estiver nelas, diga que não encontrou ")
        append("nas notas. No fim, cite entre colchetes o número dos trechos usados, por exemplo [1].\n\n")
        append("ANOTAÇÕES:\n")
        trechos.forEachIndexed { i, t ->
            append("[").append(i + 1).append("] (nota: ").append(t.nota).append(")\n")
            append(t.texto).append("\n\n")
        }
        append("PERGUNTA: ").append(pergunta.trim()).append("\n\nRESPOSTA:")
    }
}
