package com.app.cadernodigital.platform.webdav

import android.util.Base64
import com.app.cadernodigital.core.webdav.WebDavXml
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.ProtocolException
import java.net.URL

/**
 * Um cliente WebDAV mínimo sobre [HttpURLConnection] (sem bibliotecas de fora): testar, criar a
 * pasta, enviar (PUT), listar (PROPFIND) e baixar (GET). Autenticação básica, que é o que
 * Nextcloud, ownCloud e Koofr aceitam com "senha de app". Tudo IO; chame fora da thread principal.
 */
class WebDavClient(private val config: WebDavSettings.Config) {

    /** Um erro do servidor com o código HTTP, para a tela explicar (401 = usuário ou senha). */
    class HttpError(val code: Int) : IOException("HTTP $code")

    private val base: String = WebDavXml.normalizeBase(config.url) ?: throw IllegalArgumentException("endereço")
    val folder: String = WebDavXml.folderUrl(base)

    /** Confere endereço, usuário e senha (PROPFIND com profundidade 0 no endereço base). */
    fun test() {
        val c = open(base, "PROPFIND")
        try {
            c.setRequestProperty("Depth", "0")
            sendXml(c, WebDavXml.PROPFIND_BODY)
            val code = c.responseCode
            if (code != 207 && code != 200) throw HttpError(code)
        } finally { c.disconnect() }
    }

    /** Cria a pasta dos backups, se ainda não existir (405 = já existe). */
    fun ensureFolder() {
        val c = open(folder, "MKCOL")
        try {
            val code = c.responseCode
            if (code !in 200..299 && code != 405 && code != 301) throw HttpError(code)
        } finally { c.disconnect() }
    }

    /** Envia [input] (de [length] bytes) como o arquivo [name] na pasta dos backups. */
    fun upload(name: String, input: InputStream, length: Long, progress: (Long, Long) -> Unit = { _, _ -> }) {
        ensureFolder()
        val c = open(WebDavXml.fileUrl(folder, name), "PUT")
        try {
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/zip")
            if (length > 0) c.setFixedLengthStreamingMode(length) else c.setChunkedStreamingMode(1 shl 16)
            c.outputStream.use { out ->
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
            val code = c.responseCode
            if (code !in 200..299) throw HttpError(code)
        } finally { c.disconnect() }
    }

    /** Os backups do Caderno Digital na pasta, mais novos primeiro (lista vazia se a pasta não existe). */
    fun listBackups(): List<WebDavXml.Item> {
        val c = open(folder, "PROPFIND")
        try {
            c.setRequestProperty("Depth", "1")
            sendXml(c, WebDavXml.PROPFIND_BODY)
            val code = c.responseCode
            if (code == 404) return emptyList()
            if (code != 207 && code != 200) throw HttpError(code)
            return c.inputStream.use { WebDavXml.backupsIn(WebDavXml.parseMultistatus(it)) }
        } finally { c.disconnect() }
    }

    /** Baixa o backup [name] para [dest] (um arquivo temporário do app). */
    fun download(name: String, dest: File, progress: (Long, Long) -> Unit = { _, _ -> }) {
        val c = open(WebDavXml.fileUrl(folder, name), "GET")
        try {
            val code = c.responseCode
            if (code !in 200..299) throw HttpError(code)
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
        c.connectTimeout = 20_000
        c.readTimeout = 60_000
        c.instanceFollowRedirects = true
        c.useCaches = false
        setMethod(c, method)
        val token = Base64.encodeToString("${config.user}:${config.password}".toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        c.setRequestProperty("Authorization", "Basic $token")
        return c
    }

    private fun sendXml(c: HttpURLConnection, body: String) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        c.doOutput = true
        c.setRequestProperty("Content-Type", "application/xml; charset=utf-8")
        c.setFixedLengthStreamingMode(bytes.size)
        c.outputStream.use { it.write(bytes) }
    }

    companion object {
        /**
         * [HttpURLConnection] só aceita os métodos do HTTP básico; PROPFIND e MKCOL entram pelo campo
         * protegido `method` (na conexão e, no HTTPS do Android, também na conexão interna que ela embrulha).
         */
        internal fun setMethod(c: HttpURLConnection, method: String) {
            try {
                c.requestMethod = method
                return
            } catch (_: ProtocolException) { }
            val field = HttpURLConnection::class.java.getDeclaredField("method").apply { isAccessible = true }
            field.set(c, method)
            // A conexão HTTPS do Android repassa tudo a outra conexão guardada num campo "delegate".
            var k: Class<*>? = c.javaClass
            while (k != null && k != Any::class.java) {
                val d = runCatching { k.getDeclaredField("delegate") }.getOrNull()
                if (d != null) {
                    d.isAccessible = true
                    (d.get(c) as? HttpURLConnection)?.let { inner -> field.set(inner, method) }
                    break
                }
                k = k.superclass
            }
        }
    }
}
