package com.app.cadernodigital.core.voz

import java.text.Normalizer

/**
 * O "ditado inteligente": junta o que foi falado ao texto já ditado, com pontuação, maiúsculas e
 * espaços certos, e entende comandos de voz simples em português ("vírgula", "ponto", "nova linha",
 * "apagar última palavra", "parar ditado"...). Lógica pura, sem Android, para poder ser testada.
 */
object DitadoInteligente {

    class Resultado(val texto: String, val parar: Boolean)

    private sealed interface Acao
    private class Pontuacao(val sinal: String) : Acao
    private object NovaLinha : Acao
    private object NovoParagrafo : Acao
    private object ApagarPalavra : Acao
    private object ApagarFrase : Acao
    private object Parar : Acao

    /** Os comandos, pelas palavras sem acento e em minúsculas; os mais longos são tentados primeiro. */
    private val comandos: List<Pair<List<String>, Acao>> = listOf(
        "ponto de interrogacao" to Pontuacao("?"),
        "ponto de exclamacao" to Pontuacao("!"),
        "ponto e virgula" to Pontuacao(";"),
        "ponto final" to Pontuacao("."),
        "dois pontos" to Pontuacao(":"),
        "reticencias" to Pontuacao("…"),
        "virgula" to Pontuacao(","),
        "ponto" to Pontuacao("."),
        "nova linha" to NovaLinha,
        "proxima linha" to NovaLinha,
        "novo paragrafo" to NovoParagrafo,
        "apagar ultima palavra" to ApagarPalavra,
        "apagar a ultima palavra" to ApagarPalavra,
        "apagar ultima frase" to ApagarFrase,
        "apagar a ultima frase" to ApagarFrase,
        "parar ditado" to Parar,
        "parar o ditado" to Parar,
    ).map { (frase, acao) -> frase.split(' ') to acao }.sortedByDescending { it.first.size }

    /**
     * O texto [atual] com a fala [falado] acrescentada. Com [comandos] desligado, tudo é ditado como
     * palavra; as maiúsculas e os espaços continuam automáticos.
     */
    fun aplicar(atual: String, falado: String, comandos: Boolean = true): Resultado {
        val sb = StringBuilder(atual)
        val palavras = falado.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        val chaves = palavras.map(::chave)
        var i = 0
        while (i < palavras.size) {
            val achado = if (comandos) comandoEm(chaves, i) else null
            if (achado == null) {
                acrescentarPalavra(sb, palavras[i])
                i++
                continue
            }
            val (tamanho, acao) = achado
            i += tamanho
            when (acao) {
                is Pontuacao -> acrescentarSinal(sb, acao.sinal)
                NovaLinha -> {
                    tirarEspacosDoFim(sb)
                    sb.append('\n')
                }
                NovoParagrafo -> {
                    tirarEspacosDoFim(sb)
                    sb.append("\n\n")
                }
                ApagarPalavra -> apagarUltimaPalavra(sb)
                ApagarFrase -> apagarUltimaFrase(sb)
                Parar -> return Resultado(sb.toString(), parar = true)
            }
        }
        return Resultado(sb.toString(), parar = false)
    }

    /** A palavra sem acento, em minúsculas e sem a pontuação que o reconhecedor às vezes cola nela. */
    fun chave(palavra: String): String =
        Normalizer.normalize(palavra.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .trim { !it.isLetterOrDigit() }

    private fun comandoEm(chaves: List<String>, i: Int): Pair<Int, Acao>? {
        for ((frase, acao) in this.comandos) {
            if (i + frase.size > chaves.size) continue
            var igual = true
            for (k in frase.indices) if (chaves[i + k] != frase[k]) { igual = false; break }
            if (igual) return frase.size to acao
        }
        return null
    }

    /** Se a próxima palavra começa frase: no começo, depois de quebra de linha ou de ". ? ! …". */
    private fun comecaFrase(sb: CharSequence): Boolean {
        var k = sb.length - 1
        while (k >= 0 && sb[k] == ' ') k--
        if (k < 0) return true
        return sb[k] == '\n' || sb[k] == '.' || sb[k] == '?' || sb[k] == '!' || sb[k] == '…'
    }

    private fun acrescentarPalavra(sb: StringBuilder, palavra: String) {
        val maiuscula = comecaFrase(sb)
        if (sb.isNotEmpty() && sb.last() != ' ' && sb.last() != '\n') sb.append(' ')
        sb.append(if (maiuscula) palavra.replaceFirstChar { it.uppercaseChar() } else palavra)
    }

    private fun acrescentarSinal(sb: StringBuilder, sinal: String) {
        tirarEspacosDoFim(sb)
        // Sinal sem palavra antes (no começo ou logo após outra pontuação igual) não entra.
        if (sb.isEmpty() || sb.endsWith(sinal)) return
        sb.append(sinal)
    }

    private fun tirarEspacosDoFim(sb: StringBuilder) {
        while (sb.isNotEmpty() && sb.last() == ' ') sb.setLength(sb.length - 1)
    }

    private fun apagarUltimaPalavra(sb: StringBuilder) {
        var k = sb.length
        while (k > 0 && sb[k - 1].isWhitespace()) k--
        while (k > 0 && !sb[k - 1].isWhitespace()) k--
        sb.setLength(k)
        tirarEspacosDoFim(sb)
    }

    private fun apagarUltimaFrase(sb: StringBuilder) {
        var k = sb.length
        while (k > 0 && (sb[k - 1].isWhitespace() || sb[k - 1] in FIM_DE_FRASE)) k--
        while (k > 0 && sb[k - 1] !in FIM_DE_FRASE && sb[k - 1] != '\n') k--
        sb.setLength(k)
        tirarEspacosDoFim(sb)
    }

    private const val FIM_DE_FRASE = ".?!…"
}
