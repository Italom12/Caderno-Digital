package com.app.cadernodigital.core.ia

/** Um cartão de estudo: pergunta na frente, resposta atrás. */
data class Cartao(val pergunta: String, val resposta: String)

/** Um nó do mapa mental. */
class No(val texto: String, val filhos: MutableList<No> = ArrayList()) {
    fun contar(): Int = 1 + filhos.sumOf { it.contar() }
}

/** Lê as respostas do modelo em formatos que o app desenha (cartões, mapa mental). Lógica pura. */
object Estudo {

    private val marcaPergunta = Regex("^(?:\\d+\\s*[.)\\-]\\s*)?(?:pergunta|p|q|questao|questão)\\s*\\d*\\s*[:\\-]\\s*", RegexOption.IGNORE_CASE)
    private val marcaResposta = Regex("^(?:resposta|r|a|gabarito)\\s*[:\\-]\\s*", RegexOption.IGNORE_CASE)

    /** Tira negrito/itálico de Markdown e marcadores de lista do começo. */
    private fun limpar(linha: String): String =
        linha.replace("**", "").replace("__", "").trim().removePrefix("- ").removePrefix("* ").removePrefix("• ").trim()

    /**
     * Os cartões do texto: blocos "Pergunta: ... / Resposta: ..." (também "P:"/"R:", "Q:"/"A:",
     * numerados ou não); a resposta pode seguir por várias linhas. Também aceita "pergunta | resposta"
     * numa linha só. Pergunta sem resposta fica de fora.
     */
    fun cartoes(texto: String): List<Cartao> {
        val out = ArrayList<Cartao>()
        var pergunta: StringBuilder? = null
        var resposta: StringBuilder? = null
        fun fecha() {
            val p = pergunta?.toString()?.trim().orEmpty()
            val r = resposta?.toString()?.trim().orEmpty()
            if (p.isNotEmpty() && r.isNotEmpty()) out += Cartao(p, r)
            pergunta = null
            resposta = null
        }
        for (bruta in texto.lines()) {
            val linha = limpar(bruta)
            if (linha.isEmpty()) continue
            val mp = marcaPergunta.find(linha)
            val mr = marcaResposta.find(linha)
            when {
                mp != null -> {
                    fecha()
                    pergunta = StringBuilder(linha.substring(mp.range.last + 1).trim())
                }
                mr != null && pergunta != null -> {
                    resposta = StringBuilder(linha.substring(mr.range.last + 1).trim())
                }
                '|' in linha && pergunta == null -> {
                    val partes = linha.split('|').map { it.trim() }.filter { it.isNotEmpty() }
                    if (partes.size >= 2 && partes.none { p -> p.all { it == '-' || it == ':' } }) out += Cartao(partes[0], partes[1])
                }
                resposta != null -> resposta!!.append(' ').append(linha)
                pergunta != null -> pergunta!!.append(' ').append(linha)
            }
        }
        fecha()
        return out
    }

    /**
     * O mapa mental do texto: uma árvore feita pelos recuos (2 espaços ou tab por nível) de listas
     * com "-", "*", "•" ou números, e por títulos Markdown "#". Se houver mais de uma raiz, elas
     * ficam embaixo de um nó [titulo].
     */
    fun mapaMental(texto: String, titulo: String): No {
        class Linha(val nivel: Int, val texto: String)
        val linhas = ArrayList<Linha>()
        for (bruta in texto.lines()) {
            if (bruta.isBlank()) continue
            val expandida = bruta.replace("\t", "  ")
            val recuo = expandida.length - expandida.trimStart().length
            var corpo = expandida.trim()
            var nivel: Int
            val titulo0 = Regex("^(#{1,6})\\s+").find(corpo)
            if (titulo0 != null) {
                nivel = titulo0.groupValues[1].length - 1
                corpo = corpo.substring(titulo0.range.last + 1)
            } else {
                val marcador = Regex("^(?:[-*•+]|\\d+[.)])\\s+").find(corpo)
                // Linha solta (sem marcador) fora de lista vira raiz; dentro, nível pelo recuo.
                nivel = recuo / 2 + if (marcador != null) 10 else 0
                if (marcador != null) corpo = corpo.substring(marcador.range.last + 1)
            }
            corpo = corpo.replace("**", "").replace("__", "").trim().trimEnd(':').trim()
            if (corpo.isNotEmpty()) linhas += Linha(nivel, corpo)
        }
        // Títulos ficam acima das listas: os níveis são renumerados na ordem em que aparecem.
        val niveis = linhas.map { it.nivel }.distinct().sorted()
        val raiz = No(titulo)
        val pilha = ArrayList<Pair<Int, No>>()
        for (l in linhas) {
            val n = niveis.indexOf(l.nivel)
            while (pilha.isNotEmpty() && pilha.last().first >= n) pilha.removeAt(pilha.lastIndex)
            val no = No(l.texto)
            (pilha.lastOrNull()?.second ?: raiz).filhos += no
            pilha += n to no
        }
        return if (raiz.filhos.size == 1) raiz.filhos[0] else raiz
    }
}
