package com.app.cadernodigital.core.voz

import com.app.cadernodigital.core.pdf.PageText

/** O que a leitura em voz alta precisa preparar no texto, sem Android. */
object Leitura {

    /** O TextToSpeech recusa textos maiores que uns 4000 caracteres; cada frase fica bem abaixo disso. */
    const val MAX_FRASE = 1500

    /**
     * O texto em frases, na ordem: corta depois de ". ! ? …" seguidos de espaço e em cada quebra de
     * linha dupla ou de item; frases muito longas são quebradas no último espaço antes de [MAX_FRASE].
     */
    fun frases(texto: String): List<String> {
        val limpo = juntarLinhas(texto)
        val out = ArrayList<String>()
        val atual = StringBuilder()
        fun fecha() {
            val f = atual.toString().trim()
            if (f.isNotEmpty()) out += f
            atual.setLength(0)
        }
        var i = 0
        while (i < limpo.length) {
            val c = limpo[i]
            if (c == '\n') {
                fecha()
                i++
                continue
            }
            atual.append(c)
            val fim = c == '.' || c == '!' || c == '?' || c == '…'
            if (fim && (i + 1 >= limpo.length || limpo[i + 1].isWhitespace())) fecha()
            else if (atual.length >= MAX_FRASE) {
                val corte = atual.lastIndexOf(" ").takeIf { it > MAX_FRASE / 2 } ?: atual.length
                val resto = atual.substring(corte)
                atual.setLength(corte)
                fecha()
                atual.append(resto)
            }
            i++
        }
        fecha()
        return out
    }

    /**
     * Junta as linhas quebradas no meio da frase (como num PDF), mantendo as quebras que separam
     * parágrafos ou itens: uma linha vazia, ou uma linha que termina em ". ! ? :".
     */
    fun juntarLinhas(texto: String): String {
        val linhas = texto.replace("\r\n", "\n").replace('\r', '\n').split('\n')
        val sb = StringBuilder()
        for (bruta in linhas) {
            val linha = bruta.trim()
            if (linha.isEmpty()) {
                if (sb.isNotEmpty() && !sb.endsWith("\n")) sb.append('\n')
                continue
            }
            if (sb.isNotEmpty() && !sb.endsWith("\n")) {
                val antes = sb.last()
                val item = linha.first() in "•-*–" || linha.first().isDigit() && linha.length > 1 && linha[1] in ".)"
                if (antes in ".!?:…" || item) sb.append('\n') else sb.append(' ')
            }
            sb.append(linha)
        }
        return sb.toString()
    }

    /**
     * O texto de um PDF que cai na área ([l], [t], [r], [b], em pontos, origem no alto à esquerda):
     * os caracteres cujo centro está dentro dela, na ordem do PDF; onde a área pula um trecho, entra
     * um espaço (ou quebra de linha, se o trecho pulado tinha uma).
     */
    fun textoPdfNaArea(text: PageText, l: Float, t: Float, r: Float, b: Float): String {
        val sb = StringBuilder()
        var pulou = false
        var pulouLinha = false
        for (i in 0 until text.length) {
            val cp = text.codepoint(i)
            val dentro = text.hasBox(i) && run {
                val cx = (text.left(i) + text.right(i)) / 2
                val cy = (text.top(i) + text.bottom(i)) / 2
                cx in l..r && cy in t..b
            }
            if (!dentro) {
                if (sb.isNotEmpty()) {
                    pulou = true
                    if (text.isLineBreak(i)) pulouLinha = true
                }
                continue
            }
            if (cp == 0) continue
            if (pulou) {
                if (!sb.last().isWhitespace()) sb.append(if (pulouLinha) '\n' else ' ')
                pulou = false
                pulouLinha = false
            }
            sb.appendCodePoint(cp)
        }
        return sb.toString()
    }

    /** Vira texto o que o PDF guarda caractere a caractere, já com as quebras de linha normalizadas. */
    fun textoPdf(text: PageText): String = text.text()
}
