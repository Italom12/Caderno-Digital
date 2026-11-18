package com.app.cadernodigital.platform.loja

import android.content.Context
import com.app.cadernodigital.format.TemplatePackage
import com.app.cadernodigital.platform.TemplateLibrary
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/**
 * Salva um modelo editado (ver [com.app.cadernodigital.core.template.EdicaoModelo]) como modelo
 * NOVO na biblioteca; o original nunca é alterado. Um modelo com imagens (pacote) ganha um pacote
 * novo com as mesmas imagens e o `template.json` trocado.
 */
object ModeloEditado {

    /** Grava [texto] como modelo novo, a partir de [original]. IO; lança erro se não deu. */
    fun salvar(ctx: Context, original: TemplateLibrary.Entry, texto: String, nome: String): TemplateLibrary.Entry {
        val pkg = original.file
        if (pkg == null) {
            val tmp = File.createTempFile("editado", ".xtemplate", ctx.cacheDir)
            try {
                tmp.writeText(texto, Charsets.UTF_8)
                return TemplateLibrary.import(tmp, nome)
            } finally {
                tmp.delete()
            }
        }
        val out = File.createTempFile("editado", ".xtemplate", ctx.cacheDir)
        try {
            reempacotar(pkg, texto, out)
            return TemplateLibrary.import(out, nome)
        } finally {
            out.delete()
        }
    }

    /** Copia o pacote [de] para [para] com outro `template.json`; as imagens vão como estavam. */
    fun reempacotar(de: File, json: String, para: File) {
        ZipFile(de).use { zip ->
            ZipOutputStream(FileOutputStream(para)).use { zos ->
                zos.putNextEntry(ZipEntry(TemplatePackage.JSON_ENTRY))
                zos.write(json.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
                for (e in zip.entries()) {
                    if (e.isDirectory || e.name == TemplatePackage.JSON_ENTRY || !TemplatePackage.validSrc(e.name)) continue
                    zos.putNextEntry(ZipEntry(e.name))
                    zip.getInputStream(e).use { it.copyTo(zos) }
                    zos.closeEntry()
                }
            }
        }
    }
}
