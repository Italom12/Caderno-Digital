package com.app.cadernodigital.platform

/**
 * Qualidade escolhida para a exportação de PDF em andamento. Máxima (o padrão): texto e traços em
 * vetor e imagens sem perda. Compacta: as fotos sem transparência viram JPEG, para um arquivo menor;
 * o resto continua igual. Só uma exportação roda por vez, então um valor global basta.
 */
object PdfQuality {
    @Volatile var compact: Boolean = false

    /** Se a área estendida das páginas (as bordas puxadas para fora) entra no PDF. */
    @Volatile var includeExtra: Boolean = true

    /** Se as camadas ocultas entram no PDF. Por padrão não: sai o que se vê. */
    @Volatile var includeHidden: Boolean = false

    private const val PREFS = "caderno_pdf"

    /** A escolha lembrada da área estendida, ou null se o app deve perguntar. */
    fun rememberedExtra(ctx: android.content.Context): Boolean? =
        ctx.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE).let { if (it.contains("area_extra")) it.getBoolean("area_extra", true) else null }

    fun rememberExtra(ctx: android.content.Context, include: Boolean?) {
        val e = ctx.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE).edit()
        if (include == null) e.remove("area_extra") else e.putBoolean("area_extra", include)
        e.apply()
    }

    /** Qualidade do JPEG no modo compacto. */
    const val JPEG_QUALITY = 0.82f
}
