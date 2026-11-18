package com.app.cadernodigital.platform.loja

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import com.app.cadernodigital.core.export.SiteEstatico
import com.app.cadernodigital.homescreen.NoteChoice
import com.app.cadernodigital.platform.StoredNotes
import com.app.cadernodigital.security.AppLock
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Gera o .zip do "Exportar site" (ver [SiteEstatico]): cada nota vira uma pasta com as páginas
 * em JPEG e um `index.html`; na raiz, o `index.html` com a lista e o `estilo.css`. Notas
 * bloqueadas nunca entram. Tudo no aparelho, sem servidor.
 */
object ExportarSite {
    /** Altura das imagens das páginas, em px: nítido na tela sem pesar demais. */
    private const val ALTURA = 1600

    class Resultado(val notas: Int, val puladas: Int)

    /**
     * Escreve o site das [notas] em [saida]. [progresso] recebe (feitas, total). IO e demorado:
     * chame fora da thread principal.
     */
    fun exportar(
        ctx: Context,
        notas: List<NoteChoice>,
        saida: OutputStream,
        rotulos: SiteEstatico.Rotulos,
        data: String,
        progresso: (Int, Int) -> Unit,
    ): Resultado {
        val usados = HashSet<String>()
        val feitas = ArrayList<SiteEstatico.Nota>()
        var puladas = 0
        ZipOutputStream(saida).use { zip ->
            notas.forEachIndexed { i, escolha ->
                progresso(i, notas.size)
                // Nota bloqueada nunca sai do app sem desbloquear.
                if (escolha.locked || AppLock.isMarked(ctx, escolha.uri)) { puladas++; return@forEachIndexed }
                val lida = StoredNotes.read(ctx, escolha.uri)
                if (lida == null) { puladas++; return@forEachIndexed }
                lida.use { nota ->
                    val pasta = SiteEstatico.pasta(escolha.name, usados)
                    val textos = runCatching { StoredNotes.pageTexts(nota) }.getOrDefault(emptyList())
                    val paginas = ArrayList<SiteEstatico.Pagina>()
                    for (p in 0 until nota.pageCount) {
                        val bmp = StoredNotes.renderPage(nota, p, ALTURA) ?: continue
                        val img = SiteEstatico.imagemDaPagina(p)
                        zip.putNextEntry(ZipEntry("$pasta/$img"))
                        jpeg(bmp, zip)
                        zip.closeEntry()
                        bmp.recycle()
                        val t = textos.getOrNull(p)
                        val texto = listOfNotNull(t?.typed?.joinToString("\n\n"), t?.recognized).filter { it.isNotBlank() }.joinToString("\n\n")
                        paginas += SiteEstatico.Pagina(img, texto)
                    }
                    val corrido = runCatching { StoredNotes.flowParagraphs(nota) }.getOrDefault(emptyList()).joinToString("\n\n")
                    val n = SiteEstatico.Nota(escolha.name, pasta, paginas, corrido)
                    escrever(zip, "$pasta/index.html", SiteEstatico.paginaDaNota(n, rotulos))
                    feitas += n
                }
            }
            escrever(zip, "estilo.css", SiteEstatico.CSS)
            escrever(zip, "index.html", SiteEstatico.indice(feitas, rotulos, data))
            progresso(notas.size, notas.size)
        }
        return Resultado(feitas.size, puladas)
    }

    private fun escrever(zip: ZipOutputStream, nome: String, texto: String) {
        zip.putNextEntry(ZipEntry(nome))
        zip.write(texto.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    /** JPEG não tem transparência: o que for transparente sai branco. */
    private fun jpeg(bmp: Bitmap, out: OutputStream) {
        if (!bmp.hasAlpha()) { bmp.compress(Bitmap.CompressFormat.JPEG, 85, out); return }
        val opaco = Bitmap.createBitmap(bmp.width, bmp.height, Bitmap.Config.ARGB_8888)
        Canvas(opaco).apply { drawColor(Color.WHITE); drawBitmap(bmp, 0f, 0f, null) }
        opaco.compress(Bitmap.CompressFormat.JPEG, 85, out)
        opaco.recycle()
    }
}
