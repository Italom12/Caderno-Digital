package com.app.cadernodigital.core.gallery

import com.app.cadernodigital.core.util.StickerZip
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class GalleryModelTest {
    private val items = listOf(
        GalleryItem(GalleryKind.IMAGE, "u1", "Biologia", 2, thumb = "/x.jpg"),
        GalleryItem(GalleryKind.AUDIO, "u1", "Biologia", 0, "Aula 3", durationMs = 61000),
        GalleryItem(GalleryKind.LINK, "u2", "Viagem", 4, "https://exemplo.com.br"),
        GalleryItem(GalleryKind.PDF, "u3", "Contrato", 0, "Contrato"),
    )

    @Test
    fun filtraPorTipoEBusca() {
        assertEquals(4, GalleryModel.filter(items, emptySet(), "").size)
        assertEquals(1, GalleryModel.filter(items, setOf(GalleryKind.LINK), "").size)
        assertEquals(2, GalleryModel.filter(items, emptySet(), "bio").size)
        assertEquals(1, GalleryModel.filter(items, emptySet(), "EXEMPLO").size)
        assertEquals(0, GalleryModel.filter(items, setOf(GalleryKind.PDF), "bio").size)
    }

    @Test
    fun cacheVaiEVolta() {
        val notes = listOf(GalleryNote("id-1", "u1", 123L, items.take(2)), GalleryNote("id-2", "u2", 456L, items.drop(2).map { it.copy(uri = "u2") }))
        val back = GalleryModel.decode(GalleryModel.encode(notes))
        assertEquals(notes, back)
        assertTrue(GalleryModel.decode("lixo").isEmpty())
    }

    @Test
    fun achaLinksNoTexto() {
        assertEquals(listOf("https://a.org/x"), GalleryModel.linksIn("veja https://a.org/x. e https://a.org/x"))
        assertTrue(GalleryModel.linksIn("sem links aqui").isEmpty())
    }

    @Test
    fun adesivosDeUmZip() {
        val bos = ByteArrayOutputStream()
        ZipOutputStream(bos).use { z ->
            for (n in listOf("pacote/a.png", "b.webp", "__MACOSX/._a.png", "leia.txt", ".oculto.png")) {
                z.putNextEntry(ZipEntry(n)); z.write(byteArrayOf(1, 2, 3)); z.closeEntry()
            }
        }
        val bytes = bos.toByteArray()
        assertTrue(StickerZip.isZip(bytes))
        assertFalse(StickerZip.isZip(byteArrayOf(1, 2, 3, 4)))
        val got = ArrayList<ByteArray>()
        assertEquals(2, StickerZip.extract(bytes) { got += it })
        assertEquals(3, got[0].size)
    }
}
