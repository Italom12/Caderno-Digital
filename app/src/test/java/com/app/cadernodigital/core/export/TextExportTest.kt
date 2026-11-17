package com.app.cadernodigital.core.export

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TextExportTest {
    private val labels = TextExport.Labels("Página %d", "Texto reconhecido")

    @Test
    fun markdownHasHeadingsAndSkipsEmptyPages() {
        val md = TextExport.build(
            "Aula 1", listOf("", "Introdução", ""),
            listOf(TextExport.PageText(emptyList()), TextExport.PageText(listOf("caixa"), "texto do pdf")),
            labels, markdown = true,
        )
        assertTrue(md.startsWith("# Aula 1\n\nIntrodução\n"))
        assertFalse(md.contains("Página 1"))
        assertTrue(md.contains("## Página 2\n\ncaixa"))
        assertTrue(md.contains("### Texto reconhecido\n\ntexto do pdf"))
    }

    @Test
    fun plainTextUnderlinesTheTitle() {
        val txt = TextExport.build("Nota", emptyList(), emptyList(), labels, markdown = false)
        assertEquals("Nota\n====\n", txt)
    }

    @Test
    fun pageLinesJoinTypedAndRecognized() {
        assertEquals("a\nb", TextExport.pageLines(TextExport.PageText(listOf(" a ", ""), "b")))
    }
}
