package com.app.cadernodigital.platform.loja

import android.content.Context
import com.app.cadernodigital.BuildConfig
import com.app.cadernodigital.core.loja.Catalogo
import com.app.cadernodigital.core.loja.Desenho
import com.app.cadernodigital.platform.TemplateLibrary
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

/**
 * A loja: o catálogo embutido (pacotes próprios do projeto, em `assets/loja/catalogo.json`), o
 * catálogo remoto opcional (endereço em `LOJA_CATALOGO_URL`, de `chaves.properties`) e a
 * instalação. Instalar um pacote de modelos ou capas adiciona os modelos à biblioteca de modelos;
 * um de adesivos, os adesivos à biblioteca de adesivos. O registro do que foi instalado guarda
 * `uuid`, versão e `lastModifiedAt` de cada pacote.
 */
object Loja {
    private const val PREFS = "caderno_loja_instalados"
    private const val MAX_CATALOGO = 1L shl 20
    private const val MAX_MODELO = 16L shl 20
    private const val MAX_ADESIVO = 8L shl 20

    /** Um pacote instalado: a versão que entrou e quando. */
    class Instalado(val uuid: String, val versao: Int, val lastModifiedAt: Long)

    /** O endereço do catálogo remoto, ou null se não foi configurado. */
    val urlCatalogoRemoto: String? get() = BuildConfig.LOJA_CATALOGO_URL.trim().takeIf { it.startsWith("https://") }

    /** Os pacotes que vêm com o app. IO. */
    fun catalogoEmbutido(ctx: Context): List<Catalogo.Pacote> = runCatching {
        val texto = ctx.assets.open("loja/catalogo.json").use { String(it.readBytes(), Charsets.UTF_8) }
        Catalogo.ler(texto, null)
    }.getOrDefault(emptyList())

    /** Baixa e lê o catálogo remoto. IO; lança erro se não deu (sem internet, formato errado). */
    fun catalogoRemoto(url: String): List<Catalogo.Pacote> {
        val bytes = baixar(url, MAX_CATALOGO)
        return Catalogo.ler(String(bytes, Charsets.UTF_8), url)
    }

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun instalados(ctx: Context): Map<String, Instalado> = prefs(ctx).all.mapNotNull { (k, v) ->
        runCatching {
            val o = JSONObject(v as String)
            k to Instalado(o.getString("uuid"), o.getInt("versao"), o.getLong("lastModifiedAt"))
        }.getOrNull()
    }.toMap()

    private fun marcar(ctx: Context, p: Catalogo.Pacote) {
        val antes = instalados(ctx)[p.id]
        val o = JSONObject().put("uuid", antes?.uuid ?: UUID.randomUUID().toString())
            .put("versao", p.versao).put("lastModifiedAt", System.currentTimeMillis()).put("nome", p.nome)
        prefs(ctx).edit().putString(p.id, o.toString()).apply()
    }

    /** O resultado de uma instalação: quantos itens entraram e quantos falharam. */
    class Resultado(val adicionados: Int, val falhas: Int)

    /**
     * Instala [p]: cada modelo vai para a biblioteca de modelos (sem duplicar: um modelo igual já
     * presente é só reaproveitado) e cada adesivo para a biblioteca de adesivos (pulando os que o
     * pacote já pôs lá). IO.
     */
    fun instalar(ctx: Context, p: Catalogo.Pacote): Resultado {
        var ok = 0
        var falhas = 0
        val cache = File(ctx.cacheDir, "loja").apply { mkdirs() }
        when (p.tipo) {
            Catalogo.Tipo.MODELOS, Catalogo.Tipo.CAPAS -> for (item in p.itens) {
                val tmp = File.createTempFile("item", ".xtemplate", cache)
                try {
                    abrir(ctx, item.arquivo, p.embutido, MAX_MODELO)!!.use { input -> FileOutputStream(tmp).use { input.copyTo(it) } }
                    TemplateLibrary.import(tmp, item.nome)
                    ok++
                } catch (e: Exception) {
                    falhas++
                } finally {
                    tmp.delete()
                }
            }
            Catalogo.Tipo.ADESIVOS -> {
                val ja = AdesivosBiblioteca.nomesDoPacote(ctx, p.id)
                for (item in p.itens) {
                    if (item.nome in ja) { ok++; continue }
                    val certo = runCatching {
                        val desenho = Desenho.ler(item.arquivo)
                        if (desenho != null && p.embutido) {
                            val bmp = AdesivosDesenhados.desenhar(desenho) ?: return@runCatching false
                            try { AdesivosBiblioteca.adicionar(ctx, bmp, item.nome, p.id, p.nome, item.tags) } finally { bmp.recycle() }
                        } else {
                            val bytes = abrir(ctx, item.arquivo, p.embutido, MAX_ADESIVO)!!.use { it.readBytes() }
                            AdesivosBiblioteca.adicionarBytes(ctx, bytes, item.nome, p.id, p.nome, item.tags)
                        }
                    }.getOrDefault(false)
                    if (certo) ok++ else falhas++
                }
            }
        }
        if (ok > 0) marcar(ctx, p)
        return Resultado(ok, falhas)
    }

    /** O conteúdo de [arquivo]: do APK (`asset:`, só no catálogo embutido) ou baixado (`https:`). */
    private fun abrir(ctx: Context, arquivo: String, embutido: Boolean, limite: Long): InputStream? = when {
        arquivo.startsWith("asset:") && embutido -> ctx.assets.open(arquivo.removePrefix("asset:"))
        arquivo.startsWith("https://") -> baixar(arquivo, limite).inputStream()
        else -> null
    }

    /** Baixa [url] (só https) até [limite] bytes. */
    private fun baixar(url: String, limite: Long): ByteArray {
        require(url.startsWith("https://")) { "endereço não é https" }
        val con = URL(url).openConnection() as HttpURLConnection
        try {
            con.connectTimeout = 15_000
            con.readTimeout = 30_000
            con.instanceFollowRedirects = true
            con.setRequestProperty("Accept", "*/*")
            if (con.responseCode !in 200..299) error("HTTP ${con.responseCode}")
            if (con.url.protocol != "https") error("redirecionado para fora do https")
            con.inputStream.use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buf = ByteArray(32 * 1024)
                var total = 0L
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    total += n
                    if (total > limite) error("arquivo grande demais")
                    out.write(buf, 0, n)
                }
                return out.toByteArray()
            }
        } finally {
            con.disconnect()
        }
    }
}
