package com.app.cadernodigital.core.cloud

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.URLDecoder

class DriveApiTest {

    private fun query(url: String, key: String): String? =
        url.substringAfter('?').split('&').firstOrNull { it.startsWith("$key=") }
            ?.substringAfter('=')?.let { URLDecoder.decode(it, "UTF-8") }

    @Test fun escopoEhSoDriveFile() {
        assertEquals("https://www.googleapis.com/auth/drive.file", DriveApi.SCOPE)
    }

    @Test fun aspasEBarrasSaoEscapadasNaBusca() {
        assertEquals("'d\\'água'", DriveApi.quote("d'água"))
        assertEquals("'a\\\\b'", DriveApi.quote("a\\b"))
    }

    @Test fun buscaDaPastaNaRaizForaDaLixeira() {
        val url = DriveApi.folderSearchUrl()
        assertTrue(url.startsWith("https://www.googleapis.com/drive/v3/files?"))
        assertFalse(url.contains(" "))
        val q = query(url, "q")!!
        assertTrue(q.contains("name = 'Caderno Digital Backup'"))
        assertTrue(q.contains("mimeType = 'application/vnd.google-apps.folder'"))
        assertTrue(q.contains("'root' in parents"))
        assertTrue(q.contains("trashed = false"))
    }

    @Test fun corpoDaPasta() {
        val o = JSONObject(DriveApi.folderCreateBody())
        assertEquals("Caderno Digital Backup", o.getString("name"))
        assertEquals(DriveApi.FOLDER_MIME, o.getString("mimeType"))
        assertEquals("root", o.getJSONArray("parents").getString(0))
    }

    @Test fun listagemDaPastaComPagina() {
        val url = DriveApi.listUrl("abc123", "tok en")
        assertEquals("'abc123' in parents and trashed = false", query(url, "q"))
        assertEquals("tok en", query(url, "pageToken"))
        assertTrue(query(url, "fields")!!.contains("appProperties"))
        assertNull(query(DriveApi.listUrl("abc123"), "pageToken"))
    }

    @Test fun envioResumableEMetadados() {
        assertEquals("https://www.googleapis.com/upload/drive/v3/files?uploadType=resumable&fields=id", DriveApi.uploadInitUrl())
        val o = JSONObject(DriveApi.uploadMetadata("caderno-backup-2026-11-17_10-30-00.zip", "pasta1", "Xiaomi Pad 7"))
        assertEquals("caderno-backup-2026-11-17_10-30-00.zip", o.getString("name"))
        assertEquals("pasta1", o.getJSONArray("parents").getString(0))
        assertEquals("Xiaomi Pad 7", o.getJSONObject("appProperties").getString(DriveApi.PROP_DEVICE))
        assertEquals("https://www.googleapis.com/drive/v3/files/id%2F1?alt=media", DriveApi.downloadUrl("id/1"))
    }

    @Test fun leAPastaEOIdCriado() {
        assertEquals("F1", DriveApi.parseFolderId("""{"files":[{"id":"F1","name":"Caderno Digital Backup"}]}"""))
        assertNull(DriveApi.parseFolderId("""{"files":[]}"""))
        assertEquals("N9", DriveApi.parseCreatedId("""{"id":"N9"}"""))
    }

    @Test fun leAListagemEFiltraOsBackups() {
        val json = """
            {"nextPageToken":"p2","files":[
              {"id":"a","name":"caderno-backup-2026-11-10_08-00-00.zip","size":"1024","modifiedTime":"2026-11-10T11:00:00.000Z","mimeType":"application/zip","appProperties":{"aparelho":"Xiaomi Pad 7"}},
              {"id":"b","name":"caderno-backup-2026-11-17_10-30-00.zip","size":"2048","modifiedTime":"2026-11-17T13:30:00Z","mimeType":"application/zip"},
              {"id":"c","name":"outra coisa.pdf","size":"5","modifiedTime":"2026-11-18T00:00:00Z","mimeType":"application/pdf"},
              {"id":"d","name":"sub","mimeType":"application/vnd.google-apps.folder"}
            ]}
        """.trimIndent()
        val (items, next) = DriveApi.parseList(json)
        assertEquals("p2", next)
        assertEquals(3, items.size) // a pasta fica de fora
        val a = items.first { it.id == "a" }
        assertEquals(1024L, a.size)
        assertEquals("Xiaomi Pad 7", a.device)
        assertEquals(DriveApi.parseRfc3339("2026-11-10T11:00:00Z"), a.modified)
        assertEquals("", items.first { it.id == "b" }.device)
        val backups = DriveApi.backupsIn(items)
        assertEquals(listOf("b", "a"), backups.map { it.id })
        assertNull(DriveApi.parseList("""{"files":[]}""").second)
    }

    @Test fun dataRfc3339() {
        assertEquals(0L, DriveApi.parseRfc3339(null))
        assertEquals(0L, DriveApi.parseRfc3339("ontem"))
        assertEquals(1_000L, DriveApi.parseRfc3339("1970-01-01T00:00:01.500Z"))
    }

    @Test fun classificaOsErros() {
        assertEquals(DriveApi.Problem.API_DISABLED, DriveApi.classify(403, """{"error":{"errors":[{"reason":"accessNotConfigured"}]}}"""))
        assertEquals(DriveApi.Problem.NO_SPACE, DriveApi.classify(403, "storageQuotaExceeded"))
        assertEquals(DriveApi.Problem.NOT_REGISTERED, DriveApi.classify(400, "UNREGISTERED_ON_API_CONSOLE"))
        assertEquals(DriveApi.Problem.AUTH, DriveApi.classify(401, ""))
        assertEquals(DriveApi.Problem.NOT_FOUND, DriveApi.classify(404, null))
        assertEquals(DriveApi.Problem.OTHER, DriveApi.classify(500, "x"))
    }

    @Test fun reconheceAppNaoRegistrado() {
        assertTrue(DriveApi.isUnregisteredAuthError(10, null))
        assertTrue(DriveApi.isUnregisteredAuthError(null, "Error: UNREGISTERED_ON_API_CONSOLE"))
        assertFalse(DriveApi.isUnregisteredAuthError(7, "network error"))
        assertFalse(DriveApi.isUnregisteredAuthError(null, null))
    }
}
