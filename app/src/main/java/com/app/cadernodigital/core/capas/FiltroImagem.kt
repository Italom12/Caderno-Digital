package com.app.cadernodigital.core.capas

/**
 * Filtros da imagem da capa: preto e branco, sépia e contraste, montados numa matriz de cor 4×5
 * (o formato do `ColorMatrix` do Android: linhas R, G, B, A; colunas R, G, B, A e o deslocamento
 * em 0..255). Lógica pura, para testar sem o aparelho.
 */
object FiltroImagem {
    enum class Tipo { NENHUM, PRETO_E_BRANCO, SEPIA }

    /** Pesos de luminância (Rec. 709), os mesmos de [com.app.cadernodigital.core.model.Rgba.luminance]. */
    private const val LR = 0.2126f
    private const val LG = 0.7152f
    private const val LB = 0.0722f

    /** A matriz identidade (não muda nada). */
    fun identidade(): FloatArray = floatArrayOf(
        1f, 0f, 0f, 0f, 0f,
        0f, 1f, 0f, 0f, 0f,
        0f, 0f, 1f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    )

    /**
     * A matriz do filtro [tipo] seguido do [contraste], de -1 (bem lavado) a 1 (bem forte).
     * Devolve null quando nada muda, para quem desenha pular o filtro.
     */
    fun matriz(tipo: Tipo, contraste: Float): FloatArray? {
        val c = contraste.coerceIn(-1f, 1f)
        if (tipo == Tipo.NENHUM && c == 0f) return null
        val cor = when (tipo) {
            Tipo.NENHUM -> identidade()
            Tipo.PRETO_E_BRANCO -> floatArrayOf(
                LR, LG, LB, 0f, 0f,
                LR, LG, LB, 0f, 0f,
                LR, LG, LB, 0f, 0f,
                0f, 0f, 0f, 1f, 0f,
            )
            // Sépia: tons de cinza puxados para o marrom-claro.
            Tipo.SEPIA -> floatArrayOf(
                0.393f, 0.769f, 0.189f, 0f, 0f,
                0.349f, 0.686f, 0.168f, 0f, 0f,
                0.272f, 0.534f, 0.131f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f,
            )
        }
        if (c == 0f) return cor
        // Contraste em volta do cinza médio (128): fator de 0,4 a 2.
        val k = if (c >= 0f) 1f + c else 1f + c * 0.6f
        val t = 128f * (1f - k)
        val contr = floatArrayOf(
            k, 0f, 0f, 0f, t,
            0f, k, 0f, 0f, t,
            0f, 0f, k, 0f, t,
            0f, 0f, 0f, 1f, 0f,
        )
        return compor(contr, cor)
    }

    /** [a] depois de [b]: a matriz que aplica [b] e então [a]. */
    fun compor(a: FloatArray, b: FloatArray): FloatArray {
        val out = FloatArray(20)
        for (lin in 0 until 4) {
            for (col in 0 until 5) {
                var s = 0f
                for (k in 0 until 4) s += a[lin * 5 + k] * b[k * 5 + col]
                if (col == 4) s += a[lin * 5 + 4]
                out[lin * 5 + col] = s
            }
        }
        return out
    }

    /** Aplica [m] a uma cor ARGB (para testes e prévias pequenas). */
    fun aplicar(m: FloatArray, argb: Int): Int {
        val a = (argb ushr 24) and 0xFF
        val r = (argb shr 16) and 0xFF
        val g = (argb shr 8) and 0xFF
        val b = argb and 0xFF
        fun canal(lin: Int): Int {
            val v = m[lin * 5] * r + m[lin * 5 + 1] * g + m[lin * 5 + 2] * b + m[lin * 5 + 3] * a + m[lin * 5 + 4]
            return Math.round(v).coerceIn(0, 255)
        }
        return (canal(3) shl 24) or (canal(0) shl 16) or (canal(1) shl 8) or canal(2)
    }

    /**
     * A posição livre do título (o centro do bloco, de 0 a 1 em cada eixo) presa de modo que um
     * bloco de [largura]×[altura] (também em fração da capa) caiba inteiro na capa.
     */
    fun posicaoLivre(x: Float, y: Float, largura: Float, altura: Float): Pair<Float, Float> {
        val mx = (largura / 2f).coerceIn(0f, 0.5f)
        val my = (altura / 2f).coerceIn(0f, 0.5f)
        return x.coerceIn(mx, 1f - mx) to y.coerceIn(my, 1f - my)
    }
}
