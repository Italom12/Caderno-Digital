package com.app.cadernodigital.platform.ia

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import com.google.mediapipe.tasks.genai.llminference.ProgressListener
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * O modelo de linguagem do aparelho (Gemma, pelo MediaPipe LLM Inference). O app não traz modelo:
 * o usuário importa um arquivo .task/.litertlm/.bin, que é copiado para o armazenamento interno.
 * Um modelo por vez; a inferência roda fora da thread principal, com o texto chegando aos poucos.
 */
object ModeloLocal {

    class Modelo(val arquivo: File) {
        val nome: String get() = arquivo.name
        val bytes: Long get() = arquivo.length()
    }

    val EXTENSOES = listOf(".task", ".litertlm", ".bin")

    /** Quantos tokens o motor aceita (pedido + resposta). */
    private const val MAX_TOKENS = 3072

    private fun dir(ctx: Context) = File(ctx.filesDir, "modelos_ia").apply { mkdirs() }

    /** O modelo importado, ou null. */
    fun atual(ctx: Context): Modelo? =
        dir(ctx).listFiles()?.filter { f -> EXTENSOES.any { f.name.endsWith(it, ignoreCase = true) } }
            ?.maxByOrNull { it.lastModified() }?.let(::Modelo)

    /** O nome que o arquivo tem onde o usuário o escolheu. */
    fun nomeDe(ctx: Context, uri: Uri): String? = runCatching {
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    private fun tamanhoDe(ctx: Context, uri: Uri): Long = runCatching {
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else -1L
        }
    }.getOrNull() ?: -1L

    /**
     * Copia o modelo em [uri] para dentro do app, avisando o progresso (copiado, total; total -1
     * quando desconhecido). Só depois de copiado inteiro ele substitui o anterior. IO.
     */
    fun importar(ctx: Context, uri: Uri, progresso: (Long, Long) -> Unit): Modelo {
        val nome = (nomeDe(ctx, uri) ?: "modelo.task").replace(Regex("[\\\\/:*?\"<>|]"), "_")
        require(EXTENSOES.any { nome.endsWith(it, ignoreCase = true) }) { "extensao" }
        val total = tamanhoDe(ctx, uri)
        val d = dir(ctx)
        val tmp = File(d, "$nome.parcial")
        ctx.contentResolver.openInputStream(uri)!!.use { input ->
            tmp.outputStream().use { out ->
                val buf = ByteArray(1 shl 20)
                var copiado = 0L
                var ultimo = 0L
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    copiado += n
                    if (copiado - ultimo > (8L shl 20)) {
                        ultimo = copiado
                        progresso(copiado, total)
                    }
                }
            }
        }
        fechar()
        // O novo entra no lugar do antigo: só um modelo ocupa espaço.
        d.listFiles()?.forEach { if (it != tmp) it.delete() }
        val final = File(d, nome)
        if (!tmp.renameTo(final)) {
            tmp.copyTo(final, overwrite = true)
            tmp.delete()
        }
        return Modelo(final)
    }

    /** Apaga o modelo importado (o app pede confirmação antes). */
    fun remover(ctx: Context) {
        fechar()
        dir(ctx).listFiles()?.forEach { it.delete() }
    }

    private val trava = Mutex()
    private var motor: LlmInference? = null
    private var motorDe: String? = null

    /** Solta o motor (e a memória dele). */
    @Synchronized
    fun fechar() {
        runCatching { motor?.close() }
        motor = null
        motorDe = null
    }

    @Synchronized
    private fun motorPara(ctx: Context, m: Modelo): LlmInference {
        motor?.takeIf { motorDe == m.arquivo.path }?.let { return it }
        fechar()
        val opcoes = LlmInference.LlmInferenceOptions.builder()
            .setModelPath(m.arquivo.path)
            .setMaxTokens(MAX_TOKENS)
            .build()
        return LlmInference.createFromOptions(ctx.applicationContext, opcoes).also {
            motor = it
            motorDe = m.arquivo.path
        }
    }

    /**
     * Gera a resposta para [pedido], chamando [aoTexto] (na thread do motor) com o texto inteiro até
     * aqui a cada pedaço novo. Um pedido por vez; os outros esperam.
     */
    suspend fun gerar(ctx: Context, pedido: String, aoTexto: (String) -> Unit): String = trava.withLock {
        val m = atual(ctx) ?: throw IllegalStateException("sem modelo")
        val llm = withContext(Dispatchers.IO) { motorPara(ctx, m) }
        withContext(Dispatchers.IO) {
            suspendCancellableCoroutine { cont ->
                val sb = StringBuilder()
                var terminou = false
                val ouvinte = ProgressListener<String> { parcial, fim ->
                    if (terminou) return@ProgressListener
                    if (parcial != null) sb.append(parcial)
                    aoTexto(sb.toString())
                    if (fim) {
                        terminou = true
                        if (cont.isActive) cont.resume(sb.toString())
                    }
                }
                runCatching {
                    val futuro = llm.generateResponseAsync(pedido, ouvinte)
                    // Um erro no meio da geração só aparece no futuro, não no ouvinte.
                    futuro.addListener({
                        val r = runCatching { futuro.get() }
                        if (terminou) return@addListener
                        terminou = true
                        r.onSuccess { if (cont.isActive) cont.resume(it ?: sb.toString()) }
                            .onFailure { if (cont.isActive) cont.resumeWithException(it) }
                    }, { it.run() })
                }.onFailure { e ->
                    terminou = true
                    if (cont.isActive) cont.resumeWithException(e)
                }
            }
        }
    }
}
