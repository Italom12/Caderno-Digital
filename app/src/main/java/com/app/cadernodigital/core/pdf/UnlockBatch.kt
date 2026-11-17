package com.app.cadernodigital.core.pdf

/** Como ficou um PDF na ferramenta "Desbloquear PDFs". */
enum class UnlockResult { WAITING, OK, NOT_LOCKED, WRONG_PASSWORD, FAILED }

/** Regras puras do desbloqueio em lote (nome da cópia, relatório), para os testes de JVM. */
object UnlockBatch {

    /** O nome da cópia sem senha de [name]: "Aula.pdf" vira "Aula (sem senha).pdf". */
    fun outputName(name: String, suffix: String): String {
        val dot = name.lastIndexOf('.')
        val stem = if (dot > 0) name.substring(0, dot) else name
        return "${stem.trim()} ${suffix.trim()}.pdf"
    }

    /** Um nome que ainda não está em [taken] (ignorando maiúsculas), com " 2", " 3"... antes da extensão. */
    fun unique(name: String, taken: Set<String>): String {
        val lower = taken.mapTo(HashSet()) { it.lowercase() }
        if (name.lowercase() !in lower) return name
        val dot = name.lastIndexOf('.')
        val stem = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        var n = 2
        while ("$stem $n$ext".lowercase() in lower) n++
        return "$stem $n$ext"
    }

    /** Se [name] é de um PDF. */
    fun isPdf(name: String?, mime: String?): Boolean =
        mime == "application/pdf" || name?.lowercase()?.endsWith(".pdf") == true

    /** O relatório: (desbloqueados ou sem senha, senha errada, outro problema). */
    fun summary(results: Collection<UnlockResult>): Triple<Int, Int, Int> = Triple(
        results.count { it == UnlockResult.OK || it == UnlockResult.NOT_LOCKED },
        results.count { it == UnlockResult.WRONG_PASSWORD },
        results.count { it == UnlockResult.FAILED },
    )

    /** O que tentar de novo com outra senha: os que falharam pela senha. */
    fun retryable(result: UnlockResult): Boolean = result == UnlockResult.WRONG_PASSWORD
}
