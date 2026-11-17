package com.app.cadernodigital.core.importer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ImportersTest {
    @Test
    fun notaDoKeepComListaECor() {
        val json = """{"color":"BLUE","isTrashed":false,"isPinned":true,"isArchived":false,
            "listContent":[{"text":"Leite","isChecked":false},{"text":"Pão","isChecked":true}],
            "title":"Compras","userEditedTimestampUsec":1700000000000000,"createdTimestampUsec":1690000000000000,
            "labels":[{"name":"Casa"}]}"""
        val (n, labels) = Importers.keepNote(json, now = 5)!!
        assertEquals("Compras", n.title)
        assertTrue(n.isList)
        assertEquals(listOf("Leite", "Pão"), n.items.map { it.text })
        assertTrue(n.items[1].checked)
        assertEquals("ceu", n.color)
        assertTrue(n.pinned)
        assertEquals(1700000000000L, n.lastModifiedAt)
        assertEquals(listOf("Casa"), labels)
    }

    @Test
    fun jsonQueNaoEhDoKeepEhIgnorado() {
        assertNull(Importers.keepNote("""{"foo":1}"""))
        assertNull(Importers.keepNote("isso não é json"))
    }

    @Test
    fun evernoteViraMarkdownComTarefas() {
        val enex = """<?xml version="1.0"?><en-export><note><title>Viagem &amp; férias</title>
            <content><![CDATA[<?xml version="1.0"?><en-note><h1>Malas</h1><div><en-todo checked="true"/>Passaporte</div><div><en-todo/>Protetor</div><div>Texto <b>forte</b></div></en-note>]]></content>
            <created>20230105T143000Z</created></note></en-export>"""
        val notes = Importers.enex(enex)
        assertEquals(1, notes.size)
        assertEquals("Viagem & férias", notes[0].title)
        val md = notes[0].markdown
        assertTrue(md, md.contains("# Malas"))
        assertTrue(md, md.contains("- [x] Passaporte"))
        assertTrue(md, md.contains("- [ ] Protetor"))
        assertTrue(md, md.contains("**forte**"))
        assertEquals(1672929000000L, notes[0].created)
    }

    @Test
    fun itemDoJoplin() {
        val note = "Minha nota\n\nCorpo da nota\nlinha 2\n\nid: abc\ncreated_time: 2024-01-02T03:04:05.000Z\ntype_: 1"
        val n = Importers.joplinItem(note)!!
        assertEquals("Minha nota", n.title)
        assertEquals("Corpo da nota\nlinha 2", n.markdown)
        assertNull(Importers.joplinItem("Pasta\n\nid: x\ntype_: 2"))
    }

    @Test
    fun tarSimples() {
        fun header(name: String, size: Int): ByteArray {
            val h = ByteArray(512)
            name.toByteArray().copyInto(h, 0)
            String.format("%011o", size).toByteArray().copyInto(h, 124)
            h[156] = '0'.code.toByte()
            return h
        }
        val body = "olá".toByteArray()
        val tar = header("a.md", body.size) + body + ByteArray(512 - body.size) + ByteArray(1024)
        val files = Importers.untar(tar)
        assertEquals(1, files.size)
        assertEquals("a.md", files[0].first)
        assertEquals("olá", String(files[0].second))
    }

    @Test
    fun textoDoWordEDoSlide() {
        val doc = """<w:body><w:p><w:pPr><w:pStyle w:val="Heading1"/></w:pPr><w:r><w:t>Título</w:t></w:r></w:p>
            <w:p><w:r><w:t xml:space="preserve">Olá </w:t></w:r><w:r><w:t>mundo &amp; mais</w:t></w:r></w:p>
            <w:p><w:pPr><w:numPr><w:ilvl w:val="0"/></w:numPr></w:pPr><w:r><w:t>Item</w:t></w:r></w:p></w:body>"""
        assertEquals("# Título\nOlá mundo & mais\n- Item", Importers.docxText(doc))
        assertEquals("Um\nDois", Importers.slideText("<p:sp><a:p><a:r><a:t>Um</a:t></a:r></a:p><a:p><a:r><a:t>Dois</a:t></a:r></a:p></p:sp>"))
    }

    @Test
    fun nomesDoNotionEYaml() {
        assertEquals("Ideias", Importers.cleanName("Trabalho 0123456789abcdef0123456789abcdef/Ideias 0123456789abcdef0123456789abcdef.md"))
        assertEquals("Trabalho/Sub", Importers.cleanFolder("Trabalho 0123456789abcdef0123456789abcdef/Sub/x.md"))
        assertEquals("Corpo", Importers.markdownBody("---\ntags: [a]\n---\nCorpo"))
        assertNotNull(Importers.htmlToMarkdown("<p>a</p>"))
    }
}
