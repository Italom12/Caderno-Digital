package com.app.cadernodigital.core.ia

/** O que o assistente sabe fazer com um texto. */
enum class FuncaoIa { RESUMIR, CORRIGIR, TOPICOS, PERGUNTAR, FLASHCARDS, SIMULADO, MAPA_MENTAL }

/** Os pedidos ao modelo local, em português. Lógica pura. */
object Prompts {

    /** Quanto texto da nota entra no pedido (o modelo tem pouca memória de contexto). */
    const val MAX_TEXTO = 6000

    fun para(funcao: FuncaoIa, texto: String): String {
        val t = texto.trim().let { if (it.length > MAX_TEXTO) it.take(MAX_TEXTO) + "…" else it }
        val instrucao = when (funcao) {
            FuncaoIa.RESUMIR -> "Resuma o texto abaixo em português do Brasil, em um parágrafo curto seguido de até 5 pontos principais em lista com \"- \"."
            FuncaoIa.CORRIGIR -> "Corrija a ortografia, a gramática e a pontuação do texto abaixo, em português do Brasil, sem mudar o sentido. Responda só com o texto corrigido."
            FuncaoIa.TOPICOS -> "Reescreva o texto abaixo como tópicos organizados em português do Brasil: títulos curtos e itens com \"- \", sub-itens com dois espaços antes do \"- \"."
            FuncaoIa.FLASHCARDS -> "Crie de 5 a 10 cartões de estudo sobre o texto abaixo, em português do Brasil. Use exatamente este formato, um cartão por bloco:\nPergunta: ...\nResposta: ..."
            FuncaoIa.SIMULADO -> "Crie um simulado com 5 questões sobre o texto abaixo, em português do Brasil. Para cada questão escreva as alternativas a) b) c) d) dentro da linha da pergunta e use exatamente este formato:\nPergunta: ... a) ... b) ... c) ... d) ...\nResposta: letra correta e uma frase explicando."
            FuncaoIa.MAPA_MENTAL -> "Monte um mapa mental do texto abaixo em português do Brasil, como lista com recuo: a primeira linha é o tema central sem marcador; depois use \"- \" para os ramos principais e dois espaços a mais antes do \"- \" para cada nível abaixo. Itens curtos, de 1 a 5 palavras."
            FuncaoIa.PERGUNTAR -> return t // montado à parte, por PergunteNotas.montarPrompt
        }
        return "$instrucao\n\nTEXTO:\n$t"
    }
}
