package com.app.cadernodigital.platform

/**
 * Qualidade escolhida para a exportação de PDF em andamento. Máxima (o padrão): texto e traços em
 * vetor e imagens sem perda. Compacta: as fotos sem transparência viram JPEG, para um arquivo menor;
 * o resto continua igual. Só uma exportação roda por vez, então um valor global basta.
 */
object PdfQuality {
    @Volatile var compact: Boolean = false

    /** Qualidade do JPEG no modo compacto. */
    const val JPEG_QUALITY = 0.82f
}
