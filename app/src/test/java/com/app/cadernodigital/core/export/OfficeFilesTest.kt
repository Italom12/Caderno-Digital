package com.app.cadernodigital.core.export

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

class OfficeFilesTest {

    private fun pages() = listOf(
        OfficeFiles.PageImage(byteArrayOf(1, 2, 3), 800, 1131, png = true, text = "Olá & <mundo>"),
        OfficeFiles.PageImage(byteArrayOf(4, 5), 1131, 800, png = false, text = ""),
    )

    private fun unzip(bytes: ByteArray): Map<String, ByteArray> {
        val out = LinkedHashMap<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { z ->
            while (true) {
                val e = z.nextEntry ?: break
                out[e.name] = z.readBytes()
            }
        }
        return out
    }

    /** Todo .xml e .rels do pacote tem de ser XML bem formado. */
    private fun assertWellFormed(files: Map<String, ByteArray>) {
        val f = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        for ((name, data) in files) if (name.endsWith(".xml") || name.endsWith(".rels")) {
            f.newDocumentBuilder().parse(ByteArrayInputStream(data))
        }
    }

    /** Todo alvo de relação aponta para uma parte que existe no zip. */
    private fun assertRelsResolve(files: Map<String, ByteArray>) {
        val f = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        for ((name, data) in files) if (name.endsWith(".rels")) {
            val base = name.substringBefore("_rels/")
            val doc = f.newDocumentBuilder().parse(ByteArrayInputStream(data))
            val rels = doc.getElementsByTagName("Relationship")
            for (i in 0 until rels.length) {
                val target = rels.item(i).attributes.getNamedItem("Target").nodeValue
                val path = java.io.File("/$base$target").normalize().path.replace('\\', '/').removePrefix("/")
                assertTrue("$name -> $path", files.containsKey(path))
            }
        }
    }

    @Test
    fun docxHasTheMinimalParts() {
        val o = ByteArrayOutputStream()
        OfficeFiles.writeDocx(o, "Minha nota", pages())
        val files = unzip(o.toByteArray())
        assertTrue(files.containsKey("[Content_Types].xml"))
        assertTrue(files.containsKey("_rels/.rels"))
        assertTrue(files.containsKey("word/document.xml"))
        assertTrue(files.containsKey("word/media/image1.png"))
        assertTrue(files.containsKey("word/media/image2.jpeg"))
        assertWellFormed(files)
        assertRelsResolve(files)
        val body = String(files.getValue("word/document.xml"), Charsets.UTF_8)
        assertTrue(body.contains("Olá &amp; &lt;mundo&gt;"))
        assertTrue(body.contains("r:embed=\"rIdImg2\""))
        val types = String(files.getValue("[Content_Types].xml"), Charsets.UTF_8)
        assertTrue(types.contains("Extension=\"png\"") && types.contains("Extension=\"jpeg\""))
    }

    @Test
    fun pptxHasOneSlidePerPage() {
        val o = ByteArrayOutputStream()
        OfficeFiles.writePptx(o, "Aula", pages())
        val files = unzip(o.toByteArray())
        listOf(
            "ppt/presentation.xml", "ppt/_rels/presentation.xml.rels", "ppt/slideMasters/slideMaster1.xml",
            "ppt/slideLayouts/slideLayout1.xml", "ppt/theme/theme1.xml", "ppt/slides/slide1.xml", "ppt/slides/slide2.xml",
        ).forEach { assertTrue(it, files.containsKey(it)) }
        assertEquals(2, files.keys.count { it.matches(Regex("ppt/slides/slide\\d+\\.xml")) })
        assertWellFormed(files)
        assertRelsResolve(files)
        val types = String(files.getValue("[Content_Types].xml"), Charsets.UTF_8)
        assertTrue(types.contains("/ppt/slides/slide2.xml"))
        val pres = String(files.getValue("ppt/presentation.xml"), Charsets.UTF_8)
        assertEquals(2, Regex("<p:sldId ").findAll(pres).count())
    }

    @Test
    fun fitKeepsTheAspect() {
        val (w, h) = OfficeFiles.fit(1000, 2000, 1000, 1000)
        assertEquals(500, w)
        assertEquals(1000, h)
    }

    @Test
    fun escapeDropsControlCharacters() {
        assertEquals("a b&quot;", OfficeFiles.esc("a\u0001 b\""))
    }
}
