package com.app.cadernodigital.core.export

/**
 * O texto de uma nota para exportar como .txt ou .md: o texto digitado (o corrido da nota e as caixas
 * de texto de cada página) e, quando existe, o texto já reconhecido (por exemplo o texto do PDF).
 */
object TextExport {

    /** O texto de uma página: o digitado nela e o reconhecido (pode ficar vazio). */
    class PageText(val typed: List<String>, val recognized: String = "")

    /** Rótulos que o arquivo usa (vêm das strings do app, para não ter texto fixo). */
    class Labels(val page: String, val recognized: String)

    /**
     * Monta o arquivo. [flow] é o texto corrido da nota (parágrafos), que vem primeiro; depois cada
     * página com conteúdo. Em [markdown] o título e as páginas viram cabeçalhos.
     */
    fun build(title: String, flow: List<String>, pages: List<PageText>, labels: Labels, markdown: Boolean): String = buildString {
        if (title.isNotBlank()) {
            if (markdown) append("# ").append(title.trim()).append("\n\n")
            else append(title.trim()).append('\n').append("=".repeat(title.trim().length.coerceIn(3, 60))).append("\n\n")
        }
        val body = flow.map { it.trimEnd() }.dropWhile { it.isBlank() }.dropLastWhile { it.isBlank() }
        if (body.isNotEmpty()) {
            body.forEach { append(it).append('\n') }
            append('\n')
        }
        pages.forEachIndexed { i, p ->
            val typed = p.typed.map { it.trim() }.filter { it.isNotEmpty() }
            val rec = p.recognized.trim()
            if (typed.isEmpty() && rec.isEmpty()) return@forEachIndexed
            val head = String.format(labels.page, i + 1)
            if (markdown) append("## ").append(head).append("\n\n") else append("— ").append(head).append(" —\n\n")
            typed.forEach { append(it).append("\n\n") }
            if (rec.isNotEmpty()) {
                if (markdown) append("### ").append(labels.recognized).append("\n\n") else append(labels.recognized).append(":\n")
                append(rec).append("\n\n")
            }
        }
    }.trimEnd() + "\n"

    /** O texto de uma página em uma linha só por parágrafo, para ir abaixo da imagem no Word. */
    fun pageLines(p: PageText): String =
        (p.typed.map { it.trim() }.filter { it.isNotEmpty() } + listOfNotNull(p.recognized.trim().takeIf { it.isNotEmpty() })).joinToString("\n")
}
