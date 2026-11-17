package com.app.cadernodigital.platform

import android.content.Context
import android.graphics.Bitmap
import com.app.cadernodigital.core.template.TemplateKind
import java.io.File
import java.io.FileOutputStream

/**
 * "Salvar página como modelo": a página desenhada (fundo, tinta, imagens, texto) vira um modelo de
 * página com uma imagem só, guardado em "Meus modelos" da biblioteca. O que estava escrito passa a ser
 * fundo, então a borracha não apaga nas páginas novas feitas com ele.
 */
object PageAsTemplate {
    /** Grava [page] num pacote .xtemplate e o adiciona à biblioteca com o nome [name]. IO. */
    fun save(ctx: Context, page: Bitmap, name: String): TemplateLibrary.Entry {
        val dir = ctx.cacheDir
        val png = File.createTempFile("pagina", ".png", dir)
        try {
            FileOutputStream(png).use { page.compress(Bitmap.CompressFormat.PNG, 100, it) }
            val pkg = TemplateLibrary.packageFromImage(png, TemplateKind.PAGE, name)
            try {
                return TemplateLibrary.import(pkg, name)
            } finally {
                pkg.delete()
            }
        } finally {
            png.delete()
        }
    }
}
