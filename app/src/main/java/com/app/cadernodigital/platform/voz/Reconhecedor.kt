package com.app.cadernodigital.platform.voz

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

/**
 * Fala → texto com o SpeechRecognizer do Android, em português do Brasil, pedindo o reconhecimento
 * no aparelho ([RecognizerIntent.EXTRA_PREFER_OFFLINE]). O reconhecedor do sistema ouve uma frase
 * por vez; em modo [continuo] ele é reiniciado a cada resultado (e a cada silêncio), para ditado
 * longo e transcrição de aula. Tudo na thread principal.
 */
class Reconhecedor(
    context: Context,
    private val continuo: Boolean,
    /** O que está sendo ouvido agora, ainda sem certeza. */
    private val aoParcial: (String) -> Unit,
    /** Uma frase terminada. */
    private val aoFinal: (String) -> Unit,
    /** Um erro que encerra (sem permissão, sem reconhecedor...): o código de [SpeechRecognizer]. */
    private val aoErro: (Int) -> Unit,
    /** O nível do microfone, 0 a 1, para animar o botão. */
    private val aoNivel: (Float) -> Unit = {},
) {
    private val ctx = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private var sr: SpeechRecognizer? = null

    var ouvindo = false
        private set

    fun iniciar() {
        if (ouvindo) return
        ouvindo = true
        ouvir()
    }

    fun parar() {
        ouvindo = false
        main.removeCallbacksAndMessages(null)
        runCatching { sr?.cancel() }
        runCatching { sr?.destroy() }
        sr = null
    }

    private fun ouvir() {
        if (!ouvindo) return
        val r = sr ?: SpeechRecognizer.createSpeechRecognizer(ctx).also {
            it.setRecognitionListener(ouvinte)
            sr = it
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, ctx.packageName)
            // Pausas de fala mais longas antes de fechar a frase (nem todo reconhecedor respeita).
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2500L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L)
        }
        runCatching { r.startListening(intent) }.onFailure {
            ouvindo = false
            aoErro(SpeechRecognizer.ERROR_CLIENT)
        }
    }

    /** Ouve de novo daqui a pouco (o reconhecedor precisa de um respiro entre uma sessão e outra). */
    private fun reiniciar(atraso: Long = 150L) {
        if (!ouvindo) return
        main.postDelayed({ ouvir() }, atraso)
    }

    private val ouvinte = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) = Unit
        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) = aoNivel(((rmsdB + 2f) / 12f).coerceIn(0f, 1f))
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() = Unit
        override fun onEvent(eventType: Int, params: Bundle?) = Unit

        override fun onPartialResults(partialResults: Bundle?) {
            val t = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
            if (t.isNotBlank()) aoParcial(t)
        }

        override fun onResults(results: Bundle?) {
            val t = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
            aoParcial("")
            if (t.isNotBlank()) aoFinal(t)
            if (continuo) reiniciar() else parar()
        }

        override fun onError(error: Int) {
            aoParcial("")
            when (error) {
                // Silêncio ou nada entendido: em modo contínuo só recomeça.
                SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                    if (continuo) reiniciar() else { parar(); aoErro(error) }
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> if (continuo) {
                    runCatching { sr?.cancel() }
                    reiniciar(600L)
                } else { parar(); aoErro(error) }
                else -> {
                    parar()
                    aoErro(error)
                }
            }
        }
    }

    companion object {
        fun disponivel(context: Context): Boolean = SpeechRecognizer.isRecognitionAvailable(context)
    }
}
