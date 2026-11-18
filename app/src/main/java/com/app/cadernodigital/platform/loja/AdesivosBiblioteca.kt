package com.app.cadernodigital.platform.loja

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.app.cadernodigital.R
import com.app.cadernodigital.core.loja.AdesivoMeta
import com.app.cadernodigital.core.loja.AdesivosIndice
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/**
 * A biblioteca de adesivos com pacotes, favoritos e busca. Os arquivos continuam na pasta de
 * sempre (`filesDir/stamps`, a mesma do editor); os dados de cada um (nome, pacote, etiquetas,
 * favorito, com `uuid` e `lastModifiedAt`) ficam em `filesDir/config/adesivos.json`.
 */
object AdesivosBiblioteca {

    /** Muda a cada alteração, para as telas relerem a lista. */
    var versao by mutableIntStateOf(0)
        private set

    private val trava = Any()

    fun pasta(ctx: Context) = File(ctx.applicationContext.filesDir, "stamps").apply { mkdirs() }

    private fun arquivoDados(ctx: Context) = File(File(ctx.applicationContext.filesDir, "config"), "adesivos.json")

    private fun lerDados(ctx: Context): Map<String, AdesivoMeta> =
        AdesivosIndice.deJson(runCatching { arquivoDados(ctx).takeIf { it.exists() }?.readText(Charsets.UTF_8) }.getOrNull())

    private fun gravarDados(ctx: Context, lista: Collection<AdesivoMeta>) {
        runCatching {
            val f = arquivoDados(ctx)
            f.parentFile?.mkdirs()
            val tmp = File(f.parentFile, f.name + ".tmp")
            tmp.writeText(AdesivosIndice.paraJson(lista), Charsets.UTF_8)
            if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f) }
        }
    }

    /** Todos os adesivos, na ordem em que entraram, com os dados de cada um. IO. */
    fun listar(ctx: Context): List<Pair<File, AdesivoMeta>> = synchronized(trava) {
        val arquivos = pasta(ctx).listFiles()?.filter { it.isFile }?.sortedBy { it.name }.orEmpty()
        val guardados = lerDados(ctx)
        val meus = ctx.getString(R.string.loja_adesivos_meus)
        val lista = AdesivosIndice.juntar(arquivos.map { it.name }, guardados, meus, System.currentTimeMillis()) { UUID.randomUUID().toString() }
        // Grava só quando algo mudou (adesivo novo vindo do editor ou arquivo que sumiu).
        if (lista.size != guardados.size || lista.any { it.arquivo !in guardados }) gravarDados(ctx, lista)
        val porNome = arquivos.associateBy { it.name }
        lista.mapNotNull { m -> porNome[m.arquivo]?.let { it to m } }
    }

    fun alternarFavorito(ctx: Context, arquivo: String) = alterar(ctx, arquivo) { it.copy(favorito = !it.favorito) }

    fun renomear(ctx: Context, arquivo: String, nome: String) = alterar(ctx, arquivo) { it.copy(nome = nome.trim().take(80)) }

    private fun alterar(ctx: Context, arquivo: String, f: (AdesivoMeta) -> AdesivoMeta) {
        synchronized(trava) {
            val dados = lerDados(ctx).toMutableMap()
            val m = dados[arquivo] ?: return
            dados[arquivo] = f(m).copy(lastModifiedAt = System.currentTimeMillis())
            gravarDados(ctx, dados.values)
        }
        versao++
    }

    /** Apaga o adesivo (a tela pede confirmação antes). IO. */
    fun remover(ctx: Context, arquivo: String) {
        synchronized(trava) {
            File(pasta(ctx), arquivo).delete()
            gravarDados(ctx, lerDados(ctx).values.filter { it.arquivo != arquivo })
        }
        versao++
    }

    /**
     * Grava [bmp] como adesivo novo do pacote [pacote] ([pacoteNome]). Devolve false se não deu.
     * O nome do arquivo começa pela hora, como os do editor, para manter a ordem de entrada. IO.
     */
    fun adicionar(ctx: Context, bmp: Bitmap, nome: String, pacote: String, pacoteNome: String, tags: List<String>): Boolean {
        val f = runCatching {
            File.createTempFile("stamp-${System.currentTimeMillis()}-", ".png", pasta(ctx)).also { out ->
                FileOutputStream(out).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }.getOrNull() ?: return false
        registrar(ctx, f.name, nome, pacote, pacoteNome, tags)
        return true
    }

    /** Grava a imagem codificada [bytes] (PNG/WebP/JPEG) como adesivo do pacote; false se não for imagem. IO. */
    fun adicionarBytes(ctx: Context, bytes: ByteArray, nome: String, pacote: String, pacoteNome: String, tags: List<String>): Boolean {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
        if (o.outWidth <= 0 || o.outHeight <= 0) return false
        val f = runCatching {
            File.createTempFile("stamp-${System.currentTimeMillis()}-", null, pasta(ctx)).apply { writeBytes(bytes) }
        }.getOrNull() ?: return false
        registrar(ctx, f.name, nome, pacote, pacoteNome, tags)
        return true
    }

    private fun registrar(ctx: Context, arquivo: String, nome: String, pacote: String, pacoteNome: String, tags: List<String>) {
        synchronized(trava) {
            val dados = lerDados(ctx).toMutableMap()
            dados[arquivo] = AdesivoMeta(arquivo, UUID.randomUUID().toString(), nome, pacote, pacoteNome, tags, false, System.currentTimeMillis())
            gravarDados(ctx, dados.values)
        }
        versao++
    }

    /** Quantos adesivos do [pacote] já estão na biblioteca, pelo nome (para não duplicar ao reinstalar). IO. */
    fun nomesDoPacote(ctx: Context, pacote: String): Set<String> =
        synchronized(trava) { lerDados(ctx).values.filter { it.pacote == pacote }.map { it.nome }.toSet() }
}
