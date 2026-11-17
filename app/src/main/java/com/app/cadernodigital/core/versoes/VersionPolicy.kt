package com.app.cadernodigital.core.versoes

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * As regras do histórico de versões, sem Android: quando guardar uma versão nova, quais apagar
 * para caber nos limites (as versões são cache do app, cópias das notas; a nota nunca é tocada)
 * e o nome da cópia restaurada.
 */
object VersionPolicy {

    /** Uma versão guardada: de qual nota ([noteKey]), quando e quanto ocupa. */
    data class Stored(val noteKey: String, val id: String, val createdAt: Long, val bytes: Long)

    /** Os limites escolhidos nas configurações. */
    data class Limits(val intervalMinutes: Int = 10, val maxPerNote: Int = 20, val maxTotalBytes: Long = 300L * 1024 * 1024)

    /** Guardar outra versão agora? Só uma a cada [Limits.intervalMinutes] por nota. */
    fun due(lastAt: Long?, now: Long, limits: Limits): Boolean =
        lastAt == null || now - lastAt >= limits.intervalMinutes.coerceAtLeast(1) * 60_000L || now < lastAt

    /**
     * As versões que saem para respeitar os limites: primeiro as que passam de [Limits.maxPerNote]
     * em cada nota (as mais antigas), depois as mais antigas de todas até o total caber. A versão
     * mais nova de cada nota só sai se ela sozinha passar do espaço todo.
     */
    fun toPrune(all: List<Stored>, limits: Limits): List<Stored> {
        val out = LinkedHashSet<Stored>()
        val perNote = limits.maxPerNote.coerceAtLeast(1)
        for ((_, list) in all.groupBy { it.noteKey }) {
            list.sortedByDescending { it.createdAt }.drop(perNote).forEach { out += it }
        }
        var total = all.filter { it !in out }.sumOf { it.bytes }
        if (total > limits.maxTotalBytes) {
            val newest = all.filter { it !in out }.groupBy { it.noteKey }.mapValues { (_, l) -> l.maxByOrNull { it.createdAt } }
            val candidates = all.filter { it !in out && newest[it.noteKey] != it }.sortedBy { it.createdAt }
            for (s in candidates) {
                if (total <= limits.maxTotalBytes) break
                out += s
                total -= s.bytes
            }
            if (total > limits.maxTotalBytes) {
                for (s in all.filter { it !in out }.sortedBy { it.createdAt }) {
                    if (total <= limits.maxTotalBytes) break
                    out += s
                    total -= s.bytes
                }
            }
        }
        return out.toList()
    }

    /**
     * "Aula.xnote" + data + [prefix] "versão de" → "Aula (versão de 17-11 10h30).xnote". "/" e ":" não podem ir em nome de
     * arquivo no armazenamento do Android (viram "_"), por isso o traço e o "h".
     */
    fun copyName(fileName: String, at: Long, prefix: String, locale: Locale = Locale("pt", "BR")): String {
        val label = "$prefix " + SimpleDateFormat("dd-MM HH'h'mm", locale).format(Date(at))
        val dot = fileName.lastIndexOf('.')
        return if (dot <= 0) "$fileName ($label)" else fileName.substring(0, dot) + " ($label)" + fileName.substring(dot)
    }

    /** Troca o primeiro "uuid" do manifesto (o da nota) por [newUuid], para a cópia ser outra nota. */
    fun replaceNoteUuid(manifest: String, newUuid: String): String {
        val m = Regex("\"uuid\"\\s*:\\s*\"[^\"]*\"").find(manifest) ?: return manifest
        return manifest.substring(0, m.range.first) + "\"uuid\":\"" + newUuid + "\"" + manifest.substring(m.range.last + 1)
    }
}
