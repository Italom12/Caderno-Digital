package com.app.cadernodigital.platform

import android.content.Context
import android.graphics.Bitmap
import com.app.cadernodigital.core.ai.InkLine
import com.app.cadernodigital.core.ai.InkLines
import com.app.cadernodigital.core.ai.InkTrace
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.android.gms.common.moduleinstall.ModuleInstallStatusUpdate
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognition
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognitionModel
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognitionModelIdentifier
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognizerOptions
import com.google.mlkit.vision.digitalink.recognition.Ink
import com.google.mlkit.vision.digitalink.recognition.RecognitionContext
import com.google.mlkit.vision.digitalink.recognition.WritingArea
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Espera uma [Task] do Google Play services / ML Kit sem travar a tela. */
suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { cont.resume(it) }
    addOnFailureListener { cont.resumeWithException(it) }
    addOnCanceledListener { cont.cancel() }
}

/**
 * As ferramentas de IA que rodam no aparelho com o ML Kit (seção 10 da especificação): escrita à
 * mão → texto, leitura de texto em imagem (OCR), tradução e remoção de fundo. Nada sai do aparelho;
 * os modelos que não vêm no app são baixados uma vez, só quando o usuário pede.
 */
object OnDeviceAi {
    /** Tamanhos aproximados dos downloads, para o aviso antes de baixar (MB). */
    const val INK_MODEL_MB = 20
    const val TRANSLATE_MODEL_MB = 30
    const val SEGMENTATION_MODULE_MB = 10

    /** Idioma da escrita à mão. */
    const val INK_LANGUAGE = "pt-BR"

    // ---------------- escrita à mão ----------------

    private val inkModel: DigitalInkRecognitionModel? by lazy {
        runCatching { DigitalInkRecognitionModelIdentifier.fromLanguageTag(INK_LANGUAGE) }.getOrNull()
            ?.let { DigitalInkRecognitionModel.builder(it).build() }
    }

    suspend fun isInkModelDownloaded(): Boolean {
        val m = inkModel ?: return false
        return runCatching { RemoteModelManager.getInstance().isModelDownloaded(m).awaitResult() }.getOrDefault(false)
    }

    /** Baixa o modelo de escrita em português; lança se falhar (sem internet, pouco espaço). */
    suspend fun downloadInkModel() {
        val m = inkModel ?: error("modelo indisponível")
        RemoteModelManager.getInstance().download(m, DownloadConditions.Builder().build()).awaitResult()
    }

    /** Apaga o modelo baixado (libera espaço; pode ser baixado de novo). */
    suspend fun deleteInkModel() {
        val m = inkModel ?: return
        runCatching { RemoteModelManager.getInstance().deleteDownloadedModel(m).awaitResult() }
    }

    /**
     * Reconhece [traces] (de [InkLines]) como texto, uma linha por vez, e junta as linhas.
     * O modelo precisa estar baixado ([isInkModelDownloaded]).
     */
    suspend fun recognizeInk(traces: List<InkTrace>): String {
        val m = inkModel ?: error("modelo indisponível")
        if (traces.isEmpty()) return ""
        val recognizer = DigitalInkRecognition.getClient(DigitalInkRecognizerOptions.builder(m).build())
        try {
            val texts = ArrayList<String>()
            var before = ""
            for (line in InkLines.group(traces)) {
                val ink = toInk(line)
                val ctx = RecognitionContext.builder()
                    .setPreContext(before.takeLast(20))
                    .setWritingArea(WritingArea(line.width.coerceAtLeast(1f), line.height.coerceAtLeast(1f)))
                    .build()
                val text = recognizer.recognize(ink, ctx).awaitResult().candidates.firstOrNull()?.text.orEmpty()
                texts += text
                if (text.isNotBlank()) before = text
            }
            return InkLines.joinLines(texts)
        } finally {
            recognizer.close()
        }
    }

    private fun toInk(line: InkLine): Ink {
        val b = Ink.builder()
        for (tr in line.traces) {
            val s = Ink.Stroke.builder()
            for (p in tr.points) s.addPoint(Ink.Point.create(p.x, p.y, p.t))
            b.addStroke(s.build())
        }
        return b.build()
    }

    // ---------------- OCR ----------------

    /** O texto (alfabeto latino) que aparece em [bitmap]. O modelo vem dentro do app. */
    suspend fun readText(bitmap: Bitmap): String {
        val client = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            return client.process(InputImage.fromBitmap(bitmap, 0)).awaitResult().text.trim()
        } finally {
            client.close()
        }
    }

    // ---------------- tradução ----------------

    /** Os idiomas que já têm modelo de tradução no aparelho (códigos como "pt", "en"). */
    suspend fun downloadedLanguages(): Set<String> = runCatching {
        RemoteModelManager.getInstance().getDownloadedModels(TranslateRemoteModel::class.java).awaitResult().map { it.language }.toSet()
    }.getOrDefault(emptySet())

    /** Traduz [text] de [from] para [to], baixando os modelos que faltarem. */
    suspend fun translate(text: String, from: String, to: String): String {
        if (from == to) return text
        val tr = Translation.getClient(TranslatorOptions.Builder().setSourceLanguage(from).setTargetLanguage(to).build())
        try {
            tr.downloadModelIfNeeded(DownloadConditions.Builder().build()).awaitResult()
            // Traduz parágrafo a parágrafo: o tradutor perde as quebras de linha de um texto longo.
            val out = ArrayList<String>()
            for (p in text.split("\n")) out += if (p.isBlank()) p else tr.translate(p).awaitResult()
            return out.joinToString("\n")
        } finally {
            tr.close()
        }
    }

    // ---------------- remover fundo ----------------

    private fun segmenter() = SubjectSegmentation.getClient(SubjectSegmenterOptions.Builder().enableForegroundBitmap().build())

    /** Se o módulo de remover fundo (do Google Play services) já está no aparelho. */
    suspend fun isSegmentationReady(ctx: Context): Boolean = runCatching {
        val seg = segmenter()
        try {
            ModuleInstall.getClient(ctx).areModulesAvailable(seg).awaitResult().areModulesAvailable()
        } finally {
            seg.close()
        }
    }.getOrDefault(false)

    /** Instala o módulo de remover fundo, avisando o progresso (0..1, ou null enquanto não se sabe). */
    suspend fun installSegmentation(ctx: Context, onProgress: (Float?) -> Unit) {
        val seg = segmenter()
        try {
            val client = ModuleInstall.getClient(ctx)
            if (client.areModulesAvailable(seg).awaitResult().areModulesAvailable()) return
            suspendCancellableCoroutine { cont ->
                val listener = object : com.google.android.gms.common.moduleinstall.InstallStatusListener {
                    override fun onInstallStatusUpdated(update: ModuleInstallStatusUpdate) {
                        val info = update.progressInfo
                        onProgress(info?.let { if (it.totalBytesToDownload > 0) it.bytesDownloaded.toFloat() / it.totalBytesToDownload else null })
                        when (update.installState) {
                            ModuleInstallStatusUpdate.InstallState.STATE_COMPLETED -> {
                                client.unregisterListener(this)
                                if (cont.isActive) cont.resume(Unit)
                            }
                            ModuleInstallStatusUpdate.InstallState.STATE_FAILED,
                            ModuleInstallStatusUpdate.InstallState.STATE_CANCELED -> {
                                client.unregisterListener(this)
                                if (cont.isActive) cont.resumeWithException(IllegalStateException("instalação falhou"))
                            }
                            else -> Unit
                        }
                    }
                }
                val req = ModuleInstallRequest.newBuilder().addApi(seg).setListener(listener).build()
                client.installModules(req)
                    .addOnSuccessListener { if (it.areModulesAlreadyInstalled() && cont.isActive) cont.resume(Unit) }
                    .addOnFailureListener { if (cont.isActive) cont.resumeWithException(it) }
            }
        } finally {
            seg.close()
        }
    }

    /** [bitmap] só com o assunto principal, o fundo transparente; null se nada foi encontrado. */
    suspend fun removeBackground(bitmap: Bitmap): Bitmap? {
        val seg = segmenter()
        try {
            val input = withContext(Dispatchers.Default) { scaledForAi(bitmap, 2048) }
            return seg.process(InputImage.fromBitmap(input, 0)).awaitResult().foregroundBitmap
        } finally {
            seg.close()
        }
    }

    /** [bitmap] reduzido (sem distorcer) para que o lado maior tenha no máximo [max] px. */
    fun scaledForAi(bitmap: Bitmap, max: Int): Bitmap {
        val big = maxOf(bitmap.width, bitmap.height)
        if (big <= max) return bitmap
        val f = max.toFloat() / big
        return Bitmap.createScaledBitmap(bitmap, (bitmap.width * f).toInt().coerceAtLeast(1), (bitmap.height * f).toInt().coerceAtLeast(1), true)
    }
}
