package com.app.cadernodigital.platform

import com.app.cadernodigital.core.model.Document
import com.app.cadernodigital.core.model.Page
import com.app.cadernodigital.format.DocumentCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class NotebookBackupTest {

    @Test fun leOUuidDeDentroDaNota() {
        val doc = Document(dpi = 150, uuid = "abc-123")
        doc.pages.add(Page(100.0, 200.0))
        val bytes = ByteArrayOutputStream().also { DocumentCodec(com.app.cadernodigital.core.FakeImageCodec(), com.app.cadernodigital.core.FakeTextMeasurer()).write(doc, it) }.toByteArray()
        assertEquals("abc-123", NotebookBackup.uuidOf(ByteArrayInputStream(bytes)))
    }

    @Test fun arquivoQueNaoENotaNaoTemUuid() {
        assertNull(NotebookBackup.uuidOf(ByteArrayInputStream("não é um zip".toByteArray())))
    }

    @Test fun nomeDaCopiaRestaurada() {
        assertEquals("Aula (restaurada).xnote", NotebookBackup.restoredName("Aula.xnote"))
        assertEquals("Sem extensão (restaurada)", NotebookBackup.restoredName("Sem extensão"))
    }
}
