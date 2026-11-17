package com.app.cadernodigital.core.webdav

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WebDavXmlTest {

    @Test
    fun normalizaEndereco() {
        assertEquals("https://nuvem.exemplo.com/dav/", WebDavXml.normalizeBase(" nuvem.exemplo.com/dav "))
        assertEquals("http://192.168.0.2:8080/", WebDavXml.normalizeBase("http://192.168.0.2:8080"))
        assertNull(WebDavXml.normalizeBase(""))
        assertNull(WebDavXml.normalizeBase("ftp://x.com"))
    }

    @Test
    fun pastaEArquivoCodificados() {
        val folder = WebDavXml.folderUrl("https://a.com/dav/")
        assertEquals("https://a.com/dav/Caderno%20Digital%20Backup/", folder)
        assertEquals("$folder" + "caderno-backup-1.zip", WebDavXml.fileUrl(folder, "caderno-backup-1.zip"))
    }

    @Test
    fun leMultistatusDoNextcloud() {
        val xml = """<?xml version="1.0"?>
<d:multistatus xmlns:d="DAV:" xmlns:s="http://sabredav.org/ns">
 <d:response>
  <d:href>/remote.php/dav/files/ana/Caderno%20Digital%20Backup/</d:href>
  <d:propstat><d:prop><d:resourcetype><d:collection/></d:resourcetype><d:getlastmodified>Tue, 17 Nov 2026 10:00:00 GMT</d:getlastmodified></d:prop><d:status>HTTP/1.1 200 OK</d:status></d:propstat>
 </d:response>
 <d:response>
  <d:href>/remote.php/dav/files/ana/Caderno%20Digital%20Backup/caderno-backup-2026-11-16_02-00-00.zip</d:href>
  <d:propstat><d:prop><d:resourcetype/><d:getcontentlength>1234</d:getcontentlength><d:getlastmodified>Mon, 16 Nov 2026 02:00:05 GMT</d:getlastmodified></d:prop><d:status>HTTP/1.1 200 OK</d:status></d:propstat>
 </d:response>
 <d:response>
  <d:href>/remote.php/dav/files/ana/Caderno%20Digital%20Backup/caderno-backup-2026-11-17_02-00-00.zip</d:href>
  <d:propstat><d:prop><d:resourcetype/><d:getcontentlength>999</d:getcontentlength></d:prop><d:status>HTTP/1.1 200 OK</d:status></d:propstat>
 </d:response>
 <d:response>
  <d:href>/remote.php/dav/files/ana/Caderno%20Digital%20Backup/outra%20coisa.txt</d:href>
  <d:propstat><d:prop><d:resourcetype/><d:getcontentlength>5</d:getcontentlength></d:prop><d:status>HTTP/1.1 200 OK</d:status></d:propstat>
 </d:response>
</d:multistatus>"""
        val items = WebDavXml.parseMultistatus(xml.byteInputStream())
        assertEquals(4, items.size)
        assertTrue(items[0].isDir)
        assertEquals("Caderno Digital Backup", items[0].name)
        assertFalse(items[1].isDir)
        assertEquals(1234L, items[1].size)
        assertTrue(items[1].modified > 0)
        assertEquals("outra coisa.txt", items[3].name)

        val backups = WebDavXml.backupsIn(items)
        assertEquals(2, backups.size)
        assertEquals("caderno-backup-2026-11-17_02-00-00.zip", backups[0].name) // o mais novo primeiro
    }

    @Test
    fun dataPeloNome() {
        assertTrue((WebDavXml.dateFromName("caderno-backup-2026-11-17_10-30-00.zip") ?: 0) > 0)
        assertNull(WebDavXml.dateFromName("qualquer.zip"))
    }
}
