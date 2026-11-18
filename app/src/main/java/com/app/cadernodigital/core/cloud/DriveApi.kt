package com.app.cadernodigital.core.cloud

import com.app.cadernodigital.core.webdav.WebDavXml
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * As partes do Google Drive (REST v3) que não dependem do Android: montar os endereços e os
 * corpos das requisições, ler as listagens e entender os erros. Com o escopo `drive.file` o app
 * só enxerga o que ele mesmo criou: a pasta "Caderno Digital Backup" e os .zip dentro dela.
 */
object DriveApi {

    /** O único escopo pedido ao Google: arquivos criados pelo próprio app. */
    const val SCOPE = "https://www.googleapis.com/auth/drive.file"
    const val FOLDER = WebDavXml.FOLDER
    const val FOLDER_MIME = "application/vnd.google-apps.folder"
    const val FILES = "https://www.googleapis.com/drive/v3/files"
    const val UPLOAD = "https://www.googleapis.com/upload/drive/v3/files"

    /** Chave em `appProperties` com o nome do aparelho que fez o backup. */
    const val PROP_DEVICE = "aparelho"

    /** Um backup guardado no Drive. [device] vem das `appProperties` (vazio se não houver). */
    data class Item(val id: String, val name: String, val size: Long, val modified: Long, val device: String)

    private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8").replace("+", "%20")

    /** Texto entre aspas simples na linguagem de busca do Drive (barra e aspas escapadas). */
    fun quote(s: String): String = "'" + s.replace("\\", "\\\\").replace("'", "\\'") + "'"

    /** Busca da pasta dos backups (na raiz do Meu Drive, fora da lixeira). */
    fun folderSearchUrl(): String {
        val q = "name = ${quote(FOLDER)} and mimeType = ${quote(FOLDER_MIME)} and 'root' in parents and trashed = false"
        return "$FILES?spaces=drive&pageSize=10&fields=${enc("files(id,name)")}&q=${enc(q)}"
    }

    /** Corpo para criar a pasta dos backups na raiz do Meu Drive. */
    fun folderCreateBody(): String =
        JSONObject().put("name", FOLDER).put("mimeType", FOLDER_MIME).put("parents", JSONArray().put("root")).toString()

    fun folderCreateUrl(): String = "$FILES?fields=id"

    /** Lista os arquivos da pasta [folderId] (uma página; [pageToken] para as seguintes). */
    fun listUrl(folderId: String, pageToken: String? = null): String {
        val q = "${quote(folderId)} in parents and trashed = false"
        val fields = "nextPageToken,files(id,name,size,modifiedTime,mimeType,appProperties)"
        val base = "$FILES?spaces=drive&pageSize=100&orderBy=${enc("modifiedTime desc")}&fields=${enc(fields)}&q=${enc(q)}"
        return if (pageToken.isNullOrEmpty()) base else base + "&pageToken=" + enc(pageToken)
    }

    /** Início do envio "resumable": o Drive devolve no cabeçalho Location o endereço para mandar os bytes. */
    fun uploadInitUrl(): String = "$UPLOAD?uploadType=resumable&fields=id"

    /** Os metadados do arquivo novo: nome, pasta e o aparelho que fez o backup. */
    fun uploadMetadata(name: String, folderId: String, device: String): String =
        JSONObject()
            .put("name", name)
            .put("mimeType", "application/zip")
            .put("parents", JSONArray().put(folderId))
            .put("appProperties", JSONObject().put(PROP_DEVICE, device))
            .toString()

    fun downloadUrl(fileId: String): String = "$FILES/${enc(fileId)}?alt=media"

    /** O id da primeira pasta numa resposta de busca, ou null. */
    fun parseFolderId(json: String): String? {
        val arr = JSONObject(json).optJSONArray("files") ?: return null
        return if (arr.length() > 0) arr.getJSONObject(0).optString("id").ifEmpty { null } else null
    }

    fun parseCreatedId(json: String): String = JSONObject(json).getString("id")

    /** Uma página da listagem: os itens e o token da próxima (null se acabou). */
    fun parseList(json: String): Pair<List<Item>, String?> {
        val o = JSONObject(json)
        val arr = o.optJSONArray("files") ?: JSONArray()
        val out = ArrayList<Item>()
        for (i in 0 until arr.length()) {
            val f = arr.getJSONObject(i)
            if (f.optString("mimeType") == FOLDER_MIME) continue
            val props = f.optJSONObject("appProperties")
            out += Item(
                id = f.getString("id"),
                name = f.optString("name"),
                size = f.optString("size").toLongOrNull() ?: f.optLong("size", 0L),
                modified = parseRfc3339(f.optString("modifiedTime")),
                device = props?.optString(PROP_DEVICE).orEmpty(),
            )
        }
        val next = o.optString("nextPageToken").ifEmpty { null }
        return out to next
    }

    /** Só os backups do Caderno Digital, mais novos primeiro (pela data do nome, ou a do Drive). */
    fun backupsIn(items: List<Item>): List<Item> =
        items.filter { it.name.startsWith("caderno-backup-") && it.name.endsWith(".zip", ignoreCase = true) }
            .sortedWith(compareByDescending<Item> { WebDavXml.dateFromName(it.name) ?: it.modified }.thenByDescending { it.name })

    /** Data RFC 3339 do Drive ("2026-11-17T10:30:00.123Z"); 0 se não der para ler. */
    fun parseRfc3339(s: String?): Long {
        if (s.isNullOrBlank() || s.length < 19) return 0L
        return runCatching {
            SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.ROOT).apply { timeZone = TimeZone.getTimeZone("UTC") }.parse(s.substring(0, 19))?.time ?: 0L
        }.getOrDefault(0L)
    }

    /** O que deu errado, para a tela explicar em português. */
    enum class Problem { NOT_REGISTERED, API_DISABLED, NO_SPACE, AUTH, NOT_FOUND, OTHER }

    /** Classifica um erro HTTP do Drive pelo código e pelo corpo da resposta. */
    fun classify(code: Int, body: String?): Problem {
        val b = body.orEmpty()
        return when {
            b.contains("UNREGISTERED_ON_API_CONSOLE", ignoreCase = true) -> Problem.NOT_REGISTERED
            code == 403 && (b.contains("accessNotConfigured") || b.contains("SERVICE_DISABLED")) -> Problem.API_DISABLED
            code == 403 && b.contains("storageQuotaExceeded") -> Problem.NO_SPACE
            code == 401 -> Problem.AUTH
            code == 404 -> Problem.NOT_FOUND
            else -> Problem.OTHER
        }
    }

    /**
     * Um erro do login do Google (Google Identity) que indica falta do cliente OAuth Android
     * (pacote + SHA-1) no Google Cloud. Status 10 = DEVELOPER_ERROR.
     */
    fun isUnregisteredAuthError(statusCode: Int?, message: String?): Boolean {
        val m = message.orEmpty()
        return statusCode == 10 || m.contains("UNREGISTERED_ON_API_CONSOLE", true) || m.contains("DEVELOPER_ERROR", true) ||
            m.contains("Unknown calling package", true)
    }
}
