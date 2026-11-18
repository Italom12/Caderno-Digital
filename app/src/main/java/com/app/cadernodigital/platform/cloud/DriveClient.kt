package com.app.cadernodigital.platform.cloud

import com.app.cadernodigital.core.cloud.DriveApi
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Um cliente mínimo do Google Drive REST v3 sobre [HttpURLConnection] (sem SDK pesado):
 * achar/criar a pasta dos backups, enviar (upload "resumable"), listar e baixar.
 * [token] é o token de acesso do Google Identity. Tudo IO; chame fora da thread principal.
 */
class DriveClient(private val token: String) {

    /** Um erro do Drive com o código HTTP e o tipo do problema, para a tela explicar. */
    class HttpError(val code: Int, val problem: DriveApi.Problem) : IOException("HTTP $code")

    /** O id da pasta "Caderno Digital Backup" no Meu Drive; cria se ainda não existir. */
    fun ensureFolder(): String {
        findFolder()?.let { return it }
        val c = open(DriveApi.folderCreateUrl(), "POST")
        sendJson(c, DriveApi.folderCreateBody())
        return DriveApi.parseCreatedId(read(c))
    }

    /** O id da pasta, ou null se ela ainda não existe (nada foi enviado). */
    fun findFolder(): String? = DriveApi.parseFolderId(read(open(DriveApi.folderSearchUrl(), "GET")))

    /** Envia [input] ([length] bytes) como [name] na pasta dos backups, guardando o [device]. */
    fun upload(name: String, input: InputStream, length: Long, device: String, progress: (Long, Long) -> Unit = { _, _ -> }) {
        val folder = ensureFolder()
        // 1) Abre a sessão de envio com os metadados.
        val init = open(DriveApi.uploadInitUrl(), "POST")
        init.setRequestProperty("X-Upload-Content-Type", "application/zip")
        if (length > 0) init.setRequestProperty("X-Upload-Content-Length", length.toString())
        sendJson(init, DriveApi.uploadMetadata(name, folder, device))
        // O cabeçalho é lido antes de read(), que fecha a conexão (e lança se for erro).
        val location = init.getHeaderField("Location")
        read(init)
        val session = location ?: throw IOException("sem sessão de envio")
        // 2) Manda os bytes de uma vez para o endereço da sessão.
        val u = URL(session).openConnection() as HttpURLConnection
        u.requestMethod = "PUT"
        u.connectTimeout = 30_000
        u.readTimeout = 300_000
        u.useCaches = false
        u.doOutput = true
        u.setRequestProperty("Content-Type", "application/zip")
        if (length > 0) u.setFixedLengthStreamingMode(length) else u.setChunkedStreamingMode(1 shl 16)
        u.outputStream.use { out ->
            val buf = ByteArray(1 shl 16)
            var sent = 0L
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                out.write(buf, 0, n)
                sent += n
                progress(sent, length)
            }
        }
        read(u)
    }

    /** Os backups do Caderno Digital no Drive, mais novos primeiro (vazio se a pasta não existe). */
    fun listBackups(): List<DriveApi.Item> {
        val folder = findFolder() ?: return emptyList()
        val all = ArrayList<DriveApi.Item>()
        var page: String? = null
        do {
            val (items, next) = DriveApi.parseList(read(open(DriveApi.listUrl(folder, page), "GET")))
            all += items
            page = next
        } while (page != null && all.size < 2000)
        return DriveApi.backupsIn(all)
    }

    /** Baixa o arquivo [fileId] para [dest]. */
    fun download(fileId: String, dest: File, progress: (Long, Long) -> Unit = { _, _ -> }) {
        val c = open(DriveApi.downloadUrl(fileId), "GET")
        try {
            val code = c.responseCode
            if (code >= 400) read(c)
            val total = c.contentLengthLong
            c.inputStream.use { input ->
                dest.outputStream().use { out ->
                    val buf = ByteArray(1 shl 16)
                    var got = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        out.write(buf, 0, n)
                        got += n
                        progress(got, total)
                    }
                }
            }
        } finally { c.disconnect() }
    }

    private fun open(url: String, method: String): HttpURLConnection {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = method
        c.connectTimeout = 30_000
        c.readTimeout = 120_000
        c.useCaches = false
        c.setRequestProperty("Authorization", "Bearer $token")
        return c
    }

    private fun sendJson(c: HttpURLConnection, body: String) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        c.doOutput = true
        c.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        c.setFixedLengthStreamingMode(bytes.size)
        c.outputStream.use { it.write(bytes) }
    }

    /** O corpo da resposta; erro HTTP vira [HttpError] (o corpo só serve para classificar, não vai para a tela). */
    private fun read(c: HttpURLConnection): String {
        try {
            val code = c.responseCode
            val stream = if (code >= 400) c.errorStream else c.inputStream
            val body = stream?.use { s ->
                val bo = ByteArrayOutputStream()
                s.copyTo(bo)
                bo.toString("UTF-8")
            }.orEmpty()
            if (code >= 400) throw HttpError(code, DriveApi.classify(code, body))
            return body
        } finally { c.disconnect() }
    }
}
