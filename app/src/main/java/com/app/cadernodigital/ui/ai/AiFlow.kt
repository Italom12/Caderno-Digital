package com.app.cadernodigital.ui.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.app.cadernodigital.R
import com.app.cadernodigital.core.ai.InkTrace
import com.app.cadernodigital.platform.OnDeviceAi
import com.google.mlkit.nl.translate.TranslateLanguage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

/** Em que passo está uma ferramenta de IA: o diálogo que a tela mostra. */
sealed interface AiPhase {
    /** Pergunta antes de baixar um modelo; [go] baixa e continua. */
    class Ask(val message: String, val go: () -> Unit) : AiPhase
    class Working(val label: String, val progress: Float? = null) : AiPhase
    /** Texto pronto (reconhecido, lido ou traduzido), com Copiar / Inserir / Traduzir. */
    class Result(val title: String, val text: String) : AiPhase
    /** O tradutor aberto sobre [text]; [output] é a tradução feita, se já houver. */
    class Translate(val text: String, val output: String? = null, val from: Int = 0, val to: Int = 1) : AiPhase
    /** A imagem com o fundo removido, para salvar ou inserir. */
    class Cutout(val bitmap: Bitmap) : AiPhase
    class Info(val text: String) : AiPhase
}

/** Os idiomas do tradutor, na ordem de `ia_language_names`. */
val AI_LANGUAGES = listOf(
    TranslateLanguage.PORTUGUESE, TranslateLanguage.ENGLISH, TranslateLanguage.SPANISH,
    TranslateLanguage.FRENCH, TranslateLanguage.GERMAN, TranslateLanguage.ITALIAN,
)

/**
 * O andamento das ferramentas de IA (escrita → texto, OCR, tradução, remover fundo), igual na aba IA
 * e dentro da nota: confere o modelo, pergunta antes de baixar, mostra o progresso e o resultado.
 * [AiFlowHost] desenha o diálogo de cada [phase].
 */
class AiFlow(private val ctx: Context, private val scope: CoroutineScope) {
    var phase by mutableStateOf<AiPhase?>(null)

    /** Sobe quando um modelo termina de baixar, para os cartões relerem o estado. */
    var modelsVersion by mutableStateOf(0)
        private set

    private fun str(id: Int, vararg args: Any) = ctx.getString(id, *args)

    fun dismiss() { phase = null }

    private fun fail(e: Throwable) {
        phase = AiPhase.Info(str(R.string.ia_failed, e.localizedMessage ?: e.javaClass.simpleName))
    }

    // ---------------- escrita à mão ----------------

    /** Reconhece [traces]; o texto vai para o diálogo de resultado e para [then] (o índice da busca). */
    fun recognizeInk(traces: List<InkTrace>, then: (String) -> Unit = {}) {
        if (traces.isEmpty()) { phase = AiPhase.Info(str(R.string.ia_no_ink)); return }
        withInkModel {
            phase = AiPhase.Working(str(R.string.ia_working_ink))
            val text = OnDeviceAi.recognizeInk(traces)
            then(text)
            phase = if (text.isBlank()) AiPhase.Info(str(R.string.ia_nothing_found)) else AiPhase.Result(str(R.string.ia_result_title), text)
        }
    }

    /** Roda [work] com o modelo de escrita no aparelho, perguntando antes de baixá-lo. */
    fun withInkModel(work: suspend () -> Unit) {
        scope.launch {
            phase = AiPhase.Working(str(R.string.ia_state_checking))
            val go: suspend () -> Unit = { runCatching { work() }.onFailure { fail(it) } }
            if (OnDeviceAi.isInkModelDownloaded()) {
                go()
            } else {
                phase = AiPhase.Ask(str(R.string.ia_download_ink, OnDeviceAi.INK_MODEL_MB)) {
                    scope.launch {
                        phase = AiPhase.Working(str(R.string.ia_downloading))
                        val ok = runCatching { OnDeviceAi.downloadInkModel() }.isSuccess
                        modelsVersion++
                        if (ok) go() else phase = AiPhase.Info(str(R.string.ia_download_failed))
                    }
                }
            }
        }
    }

    fun deleteInkModel() {
        scope.launch { OnDeviceAi.deleteInkModel(); modelsVersion++ }
    }

    // ---------------- OCR ----------------

    fun readText(bitmap: Bitmap?) {
        if (bitmap == null) { phase = AiPhase.Info(str(R.string.ia_nothing_found)); return }
        scope.launch {
            phase = AiPhase.Working(str(R.string.ia_working_ocr))
            runCatching { OnDeviceAi.readText(bitmap) }
                .onSuccess { phase = if (it.isBlank()) AiPhase.Info(str(R.string.ia_nothing_found)) else AiPhase.Result(str(R.string.ia_result_title), it) }
                .onFailure { fail(it) }
        }
    }

    fun readText(uri: Uri) {
        scope.launch {
            phase = AiPhase.Working(str(R.string.ia_working_ocr))
            readText(withContext(Dispatchers.IO) { decode(ctx, uri, 3000) })
        }
    }

    // ---------------- tradução ----------------

    fun openTranslate(text: String) { phase = AiPhase.Translate(text) }

    fun translate(text: String, from: Int, to: Int) {
        if (text.isBlank()) return
        val src = AI_LANGUAGES[from]
        val dst = AI_LANGUAGES[to]
        val run: suspend () -> Unit = {
            phase = AiPhase.Working(str(R.string.ia_working_translate))
            runCatching { OnDeviceAi.translate(text, src, dst) }
                .onSuccess { phase = AiPhase.Translate(text, it, from, to) }
                .onFailure { fail(it) }
            modelsVersion++
        }
        scope.launch {
            val have = OnDeviceAi.downloadedLanguages()
            if (src in have && dst in have) run()
            else phase = AiPhase.Ask(str(R.string.ia_download_translate, OnDeviceAi.TRANSLATE_MODEL_MB)) {
                scope.launch { phase = AiPhase.Working(str(R.string.ia_downloading)); run() }
            }
        }
    }

    // ---------------- remover fundo ----------------

    fun removeBackground(bitmap: Bitmap?) {
        if (bitmap == null) { phase = AiPhase.Info(str(R.string.ia_removebg_none)); return }
        scope.launch {
            val run: suspend () -> Unit = {
                phase = AiPhase.Working(str(R.string.ia_working_removebg))
                runCatching { OnDeviceAi.removeBackground(bitmap) }
                    .onSuccess { phase = if (it == null) AiPhase.Info(str(R.string.ia_removebg_none)) else AiPhase.Cutout(it) }
                    .onFailure { fail(it) }
            }
            phase = AiPhase.Working(str(R.string.ia_state_checking))
            if (OnDeviceAi.isSegmentationReady(ctx)) {
                run()
            } else {
                phase = AiPhase.Ask(str(R.string.ia_download_seg, OnDeviceAi.SEGMENTATION_MODULE_MB)) {
                    scope.launch {
                        phase = AiPhase.Working(str(R.string.ia_downloading))
                        val ok = runCatching {
                            OnDeviceAi.installSegmentation(ctx) { p ->
                                phase = AiPhase.Working(
                                    if (p == null) str(R.string.ia_downloading) else str(R.string.ia_downloading_pct, (p * 100).toInt()), p,
                                )
                            }
                        }.isSuccess
                        modelsVersion++
                        if (ok) run() else phase = AiPhase.Info(str(R.string.ia_download_failed))
                    }
                }
            }
        }
    }

    fun removeBackground(uri: Uri) {
        scope.launch {
            phase = AiPhase.Working(str(R.string.ia_working_removebg))
            removeBackground(withContext(Dispatchers.IO) { decode(ctx, uri, 2048) })
        }
    }

    companion object {
        /** A imagem em [uri], reduzida na leitura para o lado maior ficar perto de [max] px. */
        fun decode(ctx: Context, uri: Uri, max: Int): Bitmap? = runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            val opts = BitmapFactory.Options().apply { inSampleSize = sampleFor(bounds.outWidth, bounds.outHeight, max) }
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        }.getOrNull()

        fun decode(file: File, max: Int): Bitmap? = runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.path, bounds)
            BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sampleFor(bounds.outWidth, bounds.outHeight, max) })
        }.getOrNull()

        private fun sampleFor(w: Int, h: Int, max: Int): Int {
            var s = 1
            while (w / (s * 2) >= max || h / (s * 2) >= max) s *= 2
            return s
        }

        fun pngBytes(bitmap: Bitmap): ByteArray = ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
    }
}
