package com.app.cadernodigital.core.importer

import com.app.cadernodigital.core.quick.CheckItem
import com.app.cadernodigital.core.quick.QuickLogic
import com.app.cadernodigital.core.quick.QuickNote
import org.json.JSONObject

/**
 * Leitores dos formatos que outros apps de notas exportam. Tudo aqui é lógica pura (sem Android):
 * recebe o texto do arquivo e devolve o que vira nota no Caderno. Quem lê os arquivos e cria as
 * notas é o [com.app.cadernodigital.platform.AppImport].
 */
object Importers {

    /** Uma nota de texto vinda de outro app: o nome, o texto em Markdown e a pasta de origem ("" = raiz). */
    data class TextNote(val title: String, val markdown: String, val folder: String = "", val created: Long = 0L)

    // ---------------- Google Keep (Takeout) ----------------

    /** As cores do Keep para as cores dos cartões das notas rápidas. */
    private val KEEP_COLORS = mapOf(
        "RED" to "rosa", "PINK" to "rosa", "ORANGE" to "pessego", "YELLOW" to "areia", "GREEN" to "menta",
        "TEAL" to "salvia", "BLUE" to "ceu", "CERULEAN" to "ceu", "PURPLE" to "lilas", "BROWN" to "areia", "GRAY" to "grafite",
    )

    /**
     * Uma nota do Keep (um .json do Takeout) como nota rápida, ou null se não for uma nota do Keep.
     * Os rótulos vêm por nome em [labels]; as etiquetas são criadas depois por quem importa.
     */
    fun keepNote(json: String, now: Long = System.currentTimeMillis()): Pair<QuickNote, List<String>>? = runCatching {
        val o = JSONObject(json)
        if (!o.has("textContent") && !o.has("listContent") && !o.has("title")) return null
        val created = o.optLong("createdTimestampUsec", 0L) / 1000
        val edited = o.optLong("userEditedTimestampUsec", 0L) / 1000
        val list = o.optJSONArray("listContent")
        val items = if (list != null) (0 until list.length()).map { i ->
            val it = list.getJSONObject(i)
            CheckItem(QuickLogic.newId(), it.optString("text"), it.optBoolean("isChecked"), 0, now)
        } else emptyList()
        val labels = o.optJSONArray("labels")?.let { a -> (0 until a.length()).map { a.getJSONObject(it).optString("name") }.filter { it.isNotBlank() } }.orEmpty()
        val note = QuickNote(
            uuid = QuickLogic.newId(),
            title = o.optString("title"),
            text = o.optString("textContent"),
            isList = list != null,
            items = items,
            color = KEEP_COLORS[o.optString("color")] ?: "",
            pinned = o.optBoolean("isPinned"),
            archived = o.optBoolean("isArchived"),
            // O que estava na lixeira do Keep chega na lixeira daqui, para o usuário decidir.
            trashedAt = if (o.optBoolean("isTrashed")) now else 0L,
            createdAt = if (created > 0) created else now,
            lastModifiedAt = if (edited > 0) edited else now,
        )
        note to labels
    }.getOrNull()

    // ---------------- Evernote (.enex) ----------------

    /** As notas de um arquivo .enex do Evernote, com o conteúdo convertido para Markdown. */
    fun enex(xml: String): List<TextNote> {
        val out = ArrayList<TextNote>()
        val note = Regex("<note>(.*?)</note>", RegexOption.DOT_MATCHES_ALL)
        for (m in note.findAll(xml)) {
            val body = m.groupValues[1]
            val title = unescape(Regex("<title>(.*?)</title>", RegexOption.DOT_MATCHES_ALL).find(body)?.groupValues?.get(1).orEmpty()).trim()
            val content = Regex("<content>(.*?)</content>", RegexOption.DOT_MATCHES_ALL).find(body)?.groupValues?.get(1).orEmpty()
                .removePrefix("<![CDATA[").let { it.substringBeforeLast("]]>", it) }
                .replace(Regex("<!\\[CDATA\\["), "").replace("]]>", "")
            val created = Regex("<created>(\\d{8}T\\d{6}Z)</created>").find(body)?.groupValues?.get(1)?.let { enexDate(it) } ?: 0L
            out += TextNote(title.ifBlank { "Nota" }, htmlToMarkdown(content), created = created)
        }
        return out
    }

    /** "20230105T143000Z" para epoch ms. */
    fun enexDate(s: String): Long = runCatching {
        java.time.LocalDateTime.parse(s, java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'"))
            .toInstant(java.time.ZoneOffset.UTC).toEpochMilli()
    }.getOrDefault(0L)

    // ---------------- HTML / ENML para Markdown ----------------

    /** HTML simples (Evernote, Notion, Keep, Apple Notes) para Markdown: títulos, listas, tarefas, negrito, links. */
    fun htmlToMarkdown(html: String): String {
        var s = html
        s = s.replace(Regex("(?is)<(script|style|head)[^>]*>.*?</\\1>"), "")
        s = s.replace(Regex("(?i)<en-todo[^>]*checked=\"true\"[^>]*/?>"), "- [x] ")
        s = s.replace(Regex("(?i)<en-todo[^>]*/?>"), "- [ ] ")
        s = s.replace(Regex("(?i)<input[^>]*type=\"checkbox\"[^>]*checked[^>]*>"), "- [x] ")
        s = s.replace(Regex("(?i)<input[^>]*type=\"checkbox\"[^>]*>"), "- [ ] ")
        for (n in 1..6) s = s.replace(Regex("(?is)<h$n[^>]*>(.*?)</h$n>")) { "\n" + "#".repeat(n) + " " + it.groupValues[1].trim() + "\n" }
        s = s.replace(Regex("(?is)<(b|strong)[^>]*>(.*?)</\\1>")) { "**" + it.groupValues[2] + "**" }
        s = s.replace(Regex("(?is)<(i|em)[^>]*>(.*?)</\\1>")) { "*" + it.groupValues[2] + "*" }
        s = s.replace(Regex("(?is)<a[^>]*href=\"([^\"]*)\"[^>]*>(.*?)</a>")) { "[" + it.groupValues[2] + "](" + it.groupValues[1] + ")" }
        s = s.replace(Regex("(?is)<li[^>]*>\\s*(- \\[[ x]\\] )")) { "\n" + it.groupValues[1] }
        s = s.replace(Regex("(?i)<li[^>]*>"), "\n- ")
        s = s.replace(Regex("(?i)<br\\s*/?>"), "\n")
        s = s.replace(Regex("(?i)</(p|div|li|ul|ol|tr|h[1-6]|blockquote)>"), "\n")
        s = s.replace(Regex("(?i)<(p|div|ul|ol|tr|blockquote)[^>]*>"), "\n")
        s = s.replace(Regex("<[^>]+>"), "")
        s = unescape(s)
        // No máximo uma linha em branco seguida, e sem espaços sobrando nas pontas das linhas.
        s = s.lines().joinToString("\n") { it.trimEnd() }.replace(Regex("\n{3,}"), "\n\n")
        return s.trim()
    }

    private fun unescape(s: String): String = s
        .replace("&nbsp;", " ").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&#39;", "'").replace("&apos;", "'")
        .replace(Regex("&#(\\d+);")) { m -> m.groupValues[1].toIntOrNull()?.let { String(Character.toChars(it)) } ?: m.value }
        .replace("&amp;", "&")

    // ---------------- Joplin (.jex) ----------------

    /**
     * Um item do Joplin (.md de dentro do .jex): o título na primeira linha, o corpo e, no fim, os
     * metadados "chave: valor". Devolve null para o que não é nota (pastas, etiquetas, recursos).
     */
    fun joplinItem(text: String): TextNote? {
        val lines = text.lines()
        val metaStart = lines.indexOfLast { it.isBlank() }.takeIf { it >= 0 } ?: return null
        val meta = lines.drop(metaStart + 1).mapNotNull { l -> l.indexOf(": ").takeIf { it > 0 }?.let { l.substring(0, it) to l.substring(it + 2) } }.toMap()
        if (meta["type_"] != "1") return null // 1 = nota
        val title = lines.firstOrNull().orEmpty().trim()
        val body = lines.subList(1, metaStart).joinToString("\n").trim()
        val created = meta["created_time"]?.let { runCatching { java.time.Instant.parse(it).toEpochMilli() }.getOrNull() } ?: 0L
        return TextNote(title.ifBlank { "Nota" }, body, created = created)
    }

    /** Os arquivos (nome, bytes) de um .tar sem compressão, como o .jex do Joplin. */
    fun untar(bytes: ByteArray): List<Pair<String, ByteArray>> {
        val out = ArrayList<Pair<String, ByteArray>>()
        var p = 0
        while (p + 512 <= bytes.size) {
            val name = String(bytes, p, 100, Charsets.UTF_8).substringBefore('\u0000')
            if (name.isEmpty()) break
            val sizeText = String(bytes, p + 124, 12, Charsets.US_ASCII).trim('\u0000', ' ')
            val size = sizeText.toLongOrNull(8)?.toInt() ?: 0
            val type = bytes[p + 156].toInt().toChar()
            p += 512
            if (p + size > bytes.size) break
            if (type == '0' || type == '\u0000') out += name to bytes.copyOfRange(p, p + size)
            p += (size + 511) / 512 * 512
        }
        return out
    }

    // ---------------- Word e PowerPoint (texto) ----------------

    /** O texto do word/document.xml de um .docx, um parágrafo por linha (títulos viram "#"). */
    fun docxText(documentXml: String): String {
        val paras = Regex("<w:p[ >].*?</w:p>", RegexOption.DOT_MATCHES_ALL).findAll(documentXml).map { p ->
            val xml = p.value
            val text = Regex("<w:t[^>]*>(.*?)</w:t>", RegexOption.DOT_MATCHES_ALL).findAll(xml).joinToString("") { unescape(it.groupValues[1]) }
            val heading = Regex("<w:pStyle w:val=\"(?:Heading|Ttulo|Titulo|Título)(\\d)\"").find(xml)?.groupValues?.get(1)?.toIntOrNull()
            val bullet = xml.contains("<w:numPr>")
            when {
                text.isBlank() -> ""
                heading != null -> "#".repeat(heading.coerceIn(1, 6)) + " " + text
                bullet -> "- $text"
                else -> text
            }
        }
        return paras.joinToString("\n").replace(Regex("\n{3,}"), "\n\n").trim()
    }

    /** O texto de um slide (ppt/slides/slideN.xml), uma caixa por linha. */
    fun slideText(slideXml: String): String =
        Regex("<a:p>.*?</a:p>", RegexOption.DOT_MATCHES_ALL).findAll(slideXml).map { p ->
            Regex("<a:t>(.*?)</a:t>", RegexOption.DOT_MATCHES_ALL).findAll(p.value).joinToString("") { unescape(it.groupValues[1]) }
        }.filter { it.isNotBlank() }.joinToString("\n")

    // ---------------- Markdown (Notion, Obsidian, Logseq) ----------------

    /** O nome de uma nota a partir do nome do arquivo (o Notion põe um id de 32 letras no fim). */
    fun cleanName(fileName: String): String {
        val stem = fileName.substringAfterLast('/').substringBeforeLast('.')
        return stem.replace(Regex("\\s+[0-9a-f]{32}$"), "").trim().ifBlank { "Nota" }
    }

    /** A pasta de um caminho dentro do zip, sem os ids do Notion ("Trabalho abc…/Ideias.md" -> "Trabalho"). */
    fun cleanFolder(path: String): String =
        path.substringBeforeLast('/', "").split('/').filter { it.isNotBlank() }
            .joinToString("/") { it.replace(Regex("\\s+[0-9a-f]{32}$"), "").trim() }

    /** Uma nota do Obsidian/Logseq/Notion: tira o cabeçalho YAML (--- … ---) do começo. */
    fun markdownBody(text: String): String {
        val t = text.removePrefix("﻿")
        if (!t.startsWith("---")) return t.trim()
        val end = t.indexOf("\n---", 3)
        return if (end < 0) t.trim() else t.substring(end + 4).trim()
    }
}
