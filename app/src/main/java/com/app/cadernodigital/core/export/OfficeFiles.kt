package com.app.cadernodigital.core.export

import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Arquivos do Office gerados à mão: um .docx (Word) e um .pptx (PowerPoint) com o mínimo do formato
 * OOXML que o Word, o PowerPoint, o LibreOffice e o Google Docs abrem. Cada página da nota entra como
 * uma imagem; no Word o texto da página vem logo abaixo dela. Nada aqui depende do Android, para os
 * testes poderem abrir o zip e conferir a estrutura.
 */
object OfficeFiles {

    /** Uma página já desenhada: os bytes da imagem ([png] ou JPEG), o tamanho em px e o texto dela. */
    class PageImage(val bytes: ByteArray, val widthPx: Int, val heightPx: Int, val png: Boolean, val text: String = "") {
        val ext: String get() = if (png) "png" else "jpeg"
    }

    /** EMUs (a unidade do OOXML) por polegada. */
    private const val EMU_IN = 914_400L

    // --- Word ---------------------------------------------------------------------------------

    /** Escreve um .docx com [title] no topo e, para cada página, a imagem dela e o seu texto. */
    fun writeDocx(out: OutputStream, title: String, pages: List<PageImage>) {
        ZipOutputStream(out).use { zip ->
            zip.text("[Content_Types].xml", contentTypes(pages, word = true, slides = 0))
            zip.text("_rels/.rels", rels(listOf(Rel("rId1", REL_DOC, "word/document.xml"))))
            zip.text("word/document.xml", docxBody(title, pages))
            zip.text("word/_rels/document.xml.rels", rels(pages.mapIndexed { i, p -> Rel("rIdImg${i + 1}", REL_IMAGE, "media/image${i + 1}.${p.ext}") }))
            pages.forEachIndexed { i, p -> zip.bytes("word/media/image${i + 1}.${p.ext}", p.bytes) }
        }
    }

    private fun docxBody(title: String, pages: List<PageImage>): String = buildString {
        append(XML_HEAD)
        append("<w:document xmlns:w=\"$NS_W\" xmlns:r=\"$NS_R\" xmlns:wp=\"$NS_WP\" xmlns:a=\"$NS_A\" xmlns:pic=\"$NS_PIC\"><w:body>")
        if (title.isNotBlank()) {
            append("<w:p><w:pPr><w:jc w:val=\"center\"/></w:pPr><w:r><w:rPr><w:b/><w:sz w:val=\"36\"/></w:rPr>")
            append("<w:t xml:space=\"preserve\">").append(esc(title)).append("</w:t></w:r></w:p>")
        }
        // A área útil de uma folha A4 com margens de 2 cm: cerca de 6,7 x 9,8 polegadas.
        val maxW = (6.7 * EMU_IN).toLong()
        val maxH = (9.4 * EMU_IN).toLong()
        pages.forEachIndexed { i, p ->
            val (cx, cy) = fit(p.widthPx, p.heightPx, maxW, maxH)
            val n = i + 1
            if (i > 0) append("<w:p><w:r><w:br w:type=\"page\"/></w:r></w:p>")
            append("<w:p><w:pPr><w:jc w:val=\"center\"/></w:pPr><w:r><w:drawing>")
            append("<wp:inline distT=\"0\" distB=\"0\" distL=\"0\" distR=\"0\"><wp:extent cx=\"$cx\" cy=\"$cy\"/>")
            append("<wp:docPr id=\"$n\" name=\"Página $n\"/>")
            append("<a:graphic><a:graphicData uri=\"$NS_PIC\"><pic:pic>")
            append("<pic:nvPicPr><pic:cNvPr id=\"$n\" name=\"pagina$n.${p.ext}\"/><pic:cNvPicPr/></pic:nvPicPr>")
            append("<pic:blipFill><a:blip r:embed=\"rIdImg$n\"/><a:stretch><a:fillRect/></a:stretch></pic:blipFill>")
            append("<pic:spPr><a:xfrm><a:off x=\"0\" y=\"0\"/><a:ext cx=\"$cx\" cy=\"$cy\"/></a:xfrm><a:prstGeom prst=\"rect\"><a:avLst/></a:prstGeom></pic:spPr>")
            append("</pic:pic></a:graphicData></a:graphic></wp:inline></w:drawing></w:r></w:p>")
            for (line in p.text.lines()) {
                append("<w:p><w:r><w:t xml:space=\"preserve\">").append(esc(line)).append("</w:t></w:r></w:p>")
            }
        }
        // Folha A4 em twips (1/1440 pol.) com margens de 2 cm.
        append("<w:sectPr><w:pgSz w:w=\"11906\" w:h=\"16838\"/><w:pgMar w:top=\"1134\" w:right=\"1134\" w:bottom=\"1134\" w:left=\"1134\" w:header=\"708\" w:footer=\"708\" w:gutter=\"0\"/></w:sectPr>")
        append("</w:body></w:document>")
    }

    // --- PowerPoint ---------------------------------------------------------------------------

    /** Escreve um .pptx com um slide por página; o slide tem o formato da primeira página e a imagem centralizada. */
    fun writePptx(out: OutputStream, title: String, pages: List<PageImage>) {
        val first = pages.firstOrNull()
        // Altura fixa de 7,5 pol.; a largura acompanha a primeira página (dentro dos limites do formato).
        val cy = (7.5 * EMU_IN).toLong()
        val ratio = if (first != null && first.heightPx > 0) first.widthPx.toDouble() / first.heightPx else 16.0 / 9.0
        val cx = (cy * ratio).toLong().coerceIn(EMU_IN, 56 * EMU_IN)
        ZipOutputStream(out).use { zip ->
            zip.text("[Content_Types].xml", contentTypes(pages, word = false, slides = pages.size))
            zip.text("_rels/.rels", rels(listOf(Rel("rId1", REL_DOC, "ppt/presentation.xml"))))
            zip.text("ppt/presentation.xml", presentation(pages.size, cx, cy))
            zip.text("ppt/_rels/presentation.xml.rels", rels(
                listOf(Rel("rId1", REL_MASTER, "slideMasters/slideMaster1.xml"), Rel("rId2", REL_THEME, "theme/theme1.xml")) +
                    pages.indices.map { Rel("rId${it + 10}", REL_SLIDE, "slides/slide${it + 1}.xml") },
            ))
            zip.text("ppt/slideMasters/slideMaster1.xml", SLIDE_MASTER)
            zip.text("ppt/slideMasters/_rels/slideMaster1.xml.rels", rels(listOf(
                Rel("rId1", REL_LAYOUT, "../slideLayouts/slideLayout1.xml"), Rel("rId2", REL_THEME, "../theme/theme1.xml"),
            )))
            zip.text("ppt/slideLayouts/slideLayout1.xml", SLIDE_LAYOUT)
            zip.text("ppt/slideLayouts/_rels/slideLayout1.xml.rels", rels(listOf(Rel("rId1", REL_MASTER, "../slideMasters/slideMaster1.xml"))))
            zip.text("ppt/theme/theme1.xml", THEME)
            pages.forEachIndexed { i, p ->
                val n = i + 1
                zip.text("ppt/slides/slide$n.xml", slide(n, p, cx, cy, if (i == 0) title else ""))
                zip.text("ppt/slides/_rels/slide$n.xml.rels", rels(listOf(
                    Rel("rId1", REL_LAYOUT, "../slideLayouts/slideLayout1.xml"), Rel("rId2", REL_IMAGE, "../media/image$n.${p.ext}"),
                )))
                zip.bytes("ppt/media/image$n.${p.ext}", p.bytes)
            }
        }
    }

    private fun presentation(slides: Int, cx: Long, cy: Long): String = buildString {
        append(XML_HEAD)
        append("<p:presentation xmlns:a=\"$NS_A\" xmlns:r=\"$NS_R\" xmlns:p=\"$NS_P\" saveSubsetFonts=\"1\">")
        append("<p:sldMasterIdLst><p:sldMasterId id=\"2147483648\" r:id=\"rId1\"/></p:sldMasterIdLst>")
        if (slides > 0) {
            append("<p:sldIdLst>")
            for (i in 0 until slides) append("<p:sldId id=\"${256 + i}\" r:id=\"rId${i + 10}\"/>")
            append("</p:sldIdLst>")
        }
        append("<p:sldSz cx=\"$cx\" cy=\"$cy\"/><p:notesSz cx=\"6858000\" cy=\"9144000\"/>")
        append("<p:defaultTextStyle><a:defPPr><a:defRPr lang=\"pt-BR\"/></a:defPPr></p:defaultTextStyle>")
        append("</p:presentation>")
    }

    private fun slide(n: Int, p: PageImage, slideW: Long, slideH: Long, title: String): String = buildString {
        val (w, h) = fit(p.widthPx, p.heightPx, slideW, slideH)
        val x = (slideW - w) / 2
        val y = (slideH - h) / 2
        append(XML_HEAD)
        append("<p:sld xmlns:a=\"$NS_A\" xmlns:r=\"$NS_R\" xmlns:p=\"$NS_P\"><p:cSld><p:spTree>")
        append(GROUP_HEAD)
        append("<p:pic><p:nvPicPr><p:cNvPr id=\"2\" name=\"Página $n\"")
        if (title.isNotBlank()) append(" descr=\"").append(esc(title)).append("\"")
        append("/><p:cNvPicPr><a:picLocks noChangeAspect=\"1\"/></p:cNvPicPr><p:nvPr/></p:nvPicPr>")
        append("<p:blipFill><a:blip r:embed=\"rId2\"/><a:stretch><a:fillRect/></a:stretch></p:blipFill>")
        append("<p:spPr><a:xfrm><a:off x=\"$x\" y=\"$y\"/><a:ext cx=\"$w\" cy=\"$h\"/></a:xfrm><a:prstGeom prst=\"rect\"><a:avLst/></a:prstGeom></p:spPr></p:pic>")
        append("</p:spTree></p:cSld><p:clrMapOvr><a:masterClrMapping/></p:clrMapOvr></p:sld>")
    }

    // --- partes comuns ------------------------------------------------------------------------

    private class Rel(val id: String, val type: String, val target: String)

    private fun rels(list: List<Rel>): String = buildString {
        append(XML_HEAD)
        append("<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">")
        for (r in list) append("<Relationship Id=\"${r.id}\" Type=\"${r.type}\" Target=\"${esc(r.target)}\"/>")
        append("</Relationships>")
    }

    private fun contentTypes(pages: List<PageImage>, word: Boolean, slides: Int): String = buildString {
        append(XML_HEAD)
        append("<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">")
        append("<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>")
        append("<Default Extension=\"xml\" ContentType=\"application/xml\"/>")
        if (pages.any { it.png }) append("<Default Extension=\"png\" ContentType=\"image/png\"/>")
        if (pages.any { !it.png }) append("<Default Extension=\"jpeg\" ContentType=\"image/jpeg\"/>")
        if (word) {
            append("<Override PartName=\"/word/document.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml\"/>")
        } else {
            append("<Override PartName=\"/ppt/presentation.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.presentationml.presentation.main+xml\"/>")
            append("<Override PartName=\"/ppt/slideMasters/slideMaster1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.presentationml.slideMaster+xml\"/>")
            append("<Override PartName=\"/ppt/slideLayouts/slideLayout1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.presentationml.slideLayout+xml\"/>")
            append("<Override PartName=\"/ppt/theme/theme1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.theme+xml\"/>")
            for (i in 1..slides) append("<Override PartName=\"/ppt/slides/slide$i.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.presentationml.slide+xml\"/>")
        }
        append("</Types>")
    }

    /** [w]x[h] px encaixado em [maxW]x[maxH] EMU, sem distorcer. */
    internal fun fit(w: Int, h: Int, maxW: Long, maxH: Long): Pair<Long, Long> {
        if (w <= 0 || h <= 0) return maxW to maxH
        val s = minOf(maxW.toDouble() / w, maxH.toDouble() / h)
        return (w * s).toLong().coerceAtLeast(1) to (h * s).toLong().coerceAtLeast(1)
    }

    /** [s] pronto para ir dentro de XML (texto ou atributo); tira os caracteres de controle que o XML 1.0 não aceita. */
    internal fun esc(s: String): String = buildString(s.length) {
        for (c in s) when {
            c == '&' -> append("&amp;")
            c == '<' -> append("&lt;")
            c == '>' -> append("&gt;")
            c == '"' -> append("&quot;")
            c == '\'' -> append("&apos;")
            c == '\t' || c == '\n' || c == '\r' -> append(' ')
            c < ' ' || c == '￾' || c == '￿' -> Unit
            else -> append(c)
        }
    }

    private fun ZipOutputStream.text(name: String, xml: String) = bytes(name, xml.toByteArray(Charsets.UTF_8))

    private fun ZipOutputStream.bytes(name: String, data: ByteArray) {
        putNextEntry(ZipEntry(name))
        write(data)
        closeEntry()
    }

    private const val XML_HEAD = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
    private const val NS_W = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"
    private const val NS_R = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
    private const val NS_WP = "http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing"
    private const val NS_A = "http://schemas.openxmlformats.org/drawingml/2006/main"
    private const val NS_PIC = "http://schemas.openxmlformats.org/drawingml/2006/picture"
    private const val NS_P = "http://schemas.openxmlformats.org/presentationml/2006/main"
    private const val REL_BASE = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
    private const val REL_DOC = "$REL_BASE/officeDocument"
    private const val REL_IMAGE = "$REL_BASE/image"
    private const val REL_SLIDE = "$REL_BASE/slide"
    private const val REL_MASTER = "$REL_BASE/slideMaster"
    private const val REL_LAYOUT = "$REL_BASE/slideLayout"
    private const val REL_THEME = "$REL_BASE/theme"

    private const val GROUP_HEAD = "<p:nvGrpSpPr><p:cNvPr id=\"1\" name=\"\"/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr>" +
        "<p:grpSpPr><a:xfrm><a:off x=\"0\" y=\"0\"/><a:ext cx=\"0\" cy=\"0\"/><a:chOff x=\"0\" y=\"0\"/><a:chExt cx=\"0\" cy=\"0\"/></a:xfrm></p:grpSpPr>"

    private const val SLIDE_MASTER = XML_HEAD +
        "<p:sldMaster xmlns:a=\"$NS_A\" xmlns:r=\"$NS_R\" xmlns:p=\"$NS_P\">" +
        "<p:cSld><p:bg><p:bgRef idx=\"1001\"><a:schemeClr val=\"bg1\"/></p:bgRef></p:bg><p:spTree>$GROUP_HEAD</p:spTree></p:cSld>" +
        "<p:clrMap bg1=\"lt1\" tx1=\"dk1\" bg2=\"lt2\" tx2=\"dk2\" accent1=\"accent1\" accent2=\"accent2\" accent3=\"accent3\" " +
        "accent4=\"accent4\" accent5=\"accent5\" accent6=\"accent6\" hlink=\"hlink\" folHlink=\"folHlink\"/>" +
        "<p:sldLayoutIdLst><p:sldLayoutId id=\"2147483649\" r:id=\"rId1\"/></p:sldLayoutIdLst>" +
        "<p:txStyles><p:titleStyle><a:lvl1pPr><a:defRPr sz=\"4400\"/></a:lvl1pPr></p:titleStyle>" +
        "<p:bodyStyle><a:lvl1pPr><a:defRPr sz=\"2800\"/></a:lvl1pPr></p:bodyStyle>" +
        "<p:otherStyle><a:lvl1pPr><a:defRPr sz=\"1800\"/></a:lvl1pPr></p:otherStyle></p:txStyles>" +
        "</p:sldMaster>"

    private const val SLIDE_LAYOUT = XML_HEAD +
        "<p:sldLayout xmlns:a=\"$NS_A\" xmlns:r=\"$NS_R\" xmlns:p=\"$NS_P\" type=\"blank\" preserve=\"1\">" +
        "<p:cSld name=\"Em branco\"><p:spTree>$GROUP_HEAD</p:spTree></p:cSld>" +
        "<p:clrMapOvr><a:masterClrMapping/></p:clrMapOvr></p:sldLayout>"

    private const val THEME = XML_HEAD +
        "<a:theme xmlns:a=\"$NS_A\" name=\"Caderno\"><a:themeElements>" +
        "<a:clrScheme name=\"Caderno\">" +
        "<a:dk1><a:srgbClr val=\"000000\"/></a:dk1><a:lt1><a:srgbClr val=\"FFFFFF\"/></a:lt1>" +
        "<a:dk2><a:srgbClr val=\"1F1F1F\"/></a:dk2><a:lt2><a:srgbClr val=\"EEEEEE\"/></a:lt2>" +
        "<a:accent1><a:srgbClr val=\"4472C4\"/></a:accent1><a:accent2><a:srgbClr val=\"ED7D31\"/></a:accent2>" +
        "<a:accent3><a:srgbClr val=\"A5A5A5\"/></a:accent3><a:accent4><a:srgbClr val=\"FFC000\"/></a:accent4>" +
        "<a:accent5><a:srgbClr val=\"5B9BD5\"/></a:accent5><a:accent6><a:srgbClr val=\"70AD47\"/></a:accent6>" +
        "<a:hlink><a:srgbClr val=\"0563C1\"/></a:hlink><a:folHlink><a:srgbClr val=\"954F72\"/></a:folHlink>" +
        "</a:clrScheme>" +
        "<a:fontScheme name=\"Caderno\"><a:majorFont><a:latin typeface=\"Calibri\"/><a:ea typeface=\"\"/><a:cs typeface=\"\"/></a:majorFont>" +
        "<a:minorFont><a:latin typeface=\"Calibri\"/><a:ea typeface=\"\"/><a:cs typeface=\"\"/></a:minorFont></a:fontScheme>" +
        "<a:fmtScheme name=\"Caderno\">" +
        "<a:fillStyleLst><a:solidFill><a:schemeClr val=\"phClr\"/></a:solidFill><a:solidFill><a:schemeClr val=\"phClr\"/></a:solidFill><a:solidFill><a:schemeClr val=\"phClr\"/></a:solidFill></a:fillStyleLst>" +
        "<a:lnStyleLst><a:ln w=\"6350\"><a:solidFill><a:schemeClr val=\"phClr\"/></a:solidFill></a:ln><a:ln w=\"12700\"><a:solidFill><a:schemeClr val=\"phClr\"/></a:solidFill></a:ln><a:ln w=\"19050\"><a:solidFill><a:schemeClr val=\"phClr\"/></a:solidFill></a:ln></a:lnStyleLst>" +
        "<a:effectStyleLst><a:effectStyle><a:effectLst/></a:effectStyle><a:effectStyle><a:effectLst/></a:effectStyle><a:effectStyle><a:effectLst/></a:effectStyle></a:effectStyleLst>" +
        "<a:bgFillStyleLst><a:solidFill><a:schemeClr val=\"phClr\"/></a:solidFill><a:solidFill><a:schemeClr val=\"phClr\"/></a:solidFill><a:solidFill><a:schemeClr val=\"phClr\"/></a:solidFill></a:bgFillStyleLst>" +
        "</a:fmtScheme></a:themeElements><a:objectDefaults/><a:extraClrSchemeLst/></a:theme>"
}
