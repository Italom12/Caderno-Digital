package com.app.cadernodigital.core.webdav

import org.w3c.dom.Element
import java.io.InputStream
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import javax.xml.parsers.DocumentBuilderFactory

/**
 * As partes do WebDAV que não dependem do Android: montar os endereços, ler a resposta do
 * PROPFIND (multistatus) e escolher os backups do Caderno Digital entre os arquivos da pasta.
 * Serve para Nextcloud, ownCloud, Koofr e qualquer servidor WebDAV comum.
 */
object WebDavXml {

    /** Nome da pasta criada no servidor para guardar os backups. */
    const val FOLDER = "Caderno Digital Backup"

    /** Um arquivo (ou pasta) listado pelo PROPFIND. [href] vem decodificado (com espaços etc.). */
    data class Item(val href: String, val name: String, val isDir: Boolean, val size: Long, val modified: Long)

    /**
     * Normaliza o endereço digitado: tira espaços, põe https:// quando falta o esquema e garante a
     * barra no fim (o WebDAV trata pasta com barra). Null se não for um endereço http(s) válido.
     */
    fun normalizeBase(raw: String): String? {
        var s = raw.trim()
        if (s.isEmpty()) return null
        if (!s.contains("://")) s = "https://$s"
        val uri = runCatching { URI(s) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase() ?: return null
        if (scheme != "http" && scheme != "https") return null
        if (uri.host.isNullOrBlank()) return null
        return if (s.endsWith("/")) s else "$s/"
    }

    /** Um segmento de caminho codificado para URL (espaço vira %20, não +). */
    fun encodeSegment(segment: String): String =
        URLEncoder.encode(segment, "UTF-8").replace("+", "%20")

    /** A pasta dos backups dentro do endereço [base] (já normalizado). */
    fun folderUrl(base: String): String = base + encodeSegment(FOLDER) + "/"

    /** O endereço de um arquivo [name] dentro da [folder]. */
    fun fileUrl(folder: String, name: String): String = folder + encodeSegment(name)

    /** Corpo do PROPFIND: só o que a tela usa (tamanho, data, se é pasta). */
    const val PROPFIND_BODY = """<?xml version="1.0" encoding="utf-8"?>
<d:propfind xmlns:d="DAV:"><d:prop><d:resourcetype/><d:getcontentlength/><d:getlastmodified/></d:prop></d:propfind>"""

    /** Lê a resposta 207 (multistatus) do PROPFIND. Respostas que não sejam 200 dentro dela ficam de fora. */
    fun parseMultistatus(input: InputStream): List<Item> {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            // Nada de entidades externas vindas do servidor.
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            runCatching { isExpandEntityReferences = false }
        }
        val doc = factory.newDocumentBuilder().parse(input)
        val out = ArrayList<Item>()
        val responses = doc.getElementsByTagNameNS("DAV:", "response")
        for (i in 0 until responses.length) {
            val r = responses.item(i) as? Element ?: continue
            val href = r.child("href")?.textContent?.trim().orEmpty()
            if (href.isEmpty()) continue
            var isDir = false
            var size = 0L
            var modified = 0L
            var ok = false
            val stats = r.getElementsByTagNameNS("DAV:", "propstat")
            for (j in 0 until stats.length) {
                val ps = stats.item(j) as? Element ?: continue
                val status = ps.child("status")?.textContent.orEmpty()
                if (!status.contains(" 200")) continue
                ok = true
                val prop = ps.child("prop") ?: continue
                prop.child("resourcetype")?.let { rt -> if (rt.getElementsByTagNameNS("DAV:", "collection").length > 0) isDir = true }
                prop.child("getcontentlength")?.textContent?.trim()?.toLongOrNull()?.let { size = it }
                prop.child("getlastmodified")?.textContent?.trim()?.let { modified = parseHttpDate(it) }
            }
            if (!ok) continue
            val path = decodePath(href)
            val name = path.trimEnd('/').substringAfterLast('/')
            out += Item(path, name, isDir, size, modified)
        }
        return out
    }

    /** Os backups do Caderno Digital na listagem (arquivos .zip com o nome que o app usa), mais novos primeiro. */
    fun backupsIn(items: List<Item>): List<Item> =
        items.filter { !it.isDir && it.name.startsWith("caderno-backup-") && it.name.endsWith(".zip", ignoreCase = true) }
            .sortedWith(compareByDescending<Item> { dateFromName(it.name) ?: it.modified }.thenByDescending { it.name })

    /** A data no nome "caderno-backup-2026-11-17_10-30-00.zip", ou null. */
    fun dateFromName(name: String): Long? = runCatching {
        val stamp = name.removePrefix("caderno-backup-").removeSuffix(".zip")
        SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.ROOT).parse(stamp)?.time
    }.getOrNull()

    /** Data no formato HTTP (RFC 1123), como o WebDAV manda; 0 se não der para ler. */
    fun parseHttpDate(s: String): Long = runCatching {
        SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss zzz", Locale.US).apply { timeZone = TimeZone.getTimeZone("GMT") }.parse(s)?.time ?: 0L
    }.getOrDefault(0L)

    /** O caminho de um href (pode vir com o servidor na frente), decodificado. */
    fun decodePath(href: String): String {
        val path = runCatching { URI(href).rawPath }.getOrNull() ?: href
        return runCatching { URLDecoder.decode(path.replace("+", "%2B"), "UTF-8") }.getOrDefault(path)
    }

    private fun Element.child(local: String): Element? {
        val nodes = getElementsByTagNameNS("DAV:", local)
        return if (nodes.length > 0) nodes.item(0) as? Element else null
    }
}
