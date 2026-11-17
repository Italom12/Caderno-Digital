package com.app.cadernodigital.platform.voz

import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.app.cadernodigital.R
import com.app.cadernodigital.core.voz.Leitura
import java.util.Locale

/**
 * Ler em voz alta com o TextToSpeech do Android, em português do Brasil: o texto vira frases, que
 * vão para a fila uma depois da outra; a frase que está sendo lida fica em [atual] para o player
 * destacar. Pausar para a fala e guarda a frase; continuar recomeça dela. Só uma leitura por vez.
 */
object LeitorVoz {

    enum class Estado { PARADO, PREPARANDO, FALANDO, PAUSADO }

    var estado by mutableStateOf(Estado.PARADO)
        private set
    var frases by mutableStateOf<List<String>>(emptyList())
        private set
    var atual by mutableIntStateOf(0)
        private set
    var velocidade by mutableFloatStateOf(1f)
        private set

    /** Um problema para o player mostrar (sem voz em português, TTS ausente...). */
    var aviso by mutableStateOf<String?>(null)

    private var tts: TextToSpeech? = null
    private var pronto = false
    private var app: Context? = null
    private val main = Handler(Looper.getMainLooper())

    /** Quantas vezes [falarDe] foi chamado: respostas de uma fila antiga são ignoradas. */
    private var rodada = 0

    /** Lê [texto] do começo. */
    fun ler(context: Context, texto: String) {
        val lista = Leitura.frases(texto)
        app = context.applicationContext
        aviso = null
        if (lista.isEmpty()) {
            parar()
            aviso = context.getString(R.string.voz_nada_para_ler)
            return
        }
        frases = lista
        atual = 0
        val t = tts
        if (t != null && pronto) {
            falarDe(0)
            return
        }
        estado = Estado.PREPARANDO
        if (t == null) iniciar(context.applicationContext)
    }

    private fun iniciar(ctx: Context) {
        tts = TextToSpeech(ctx) { status ->
            main.post {
                val t = tts ?: return@post
                if (status != TextToSpeech.SUCCESS) {
                    aviso = ctx.getString(R.string.voz_tts_indisponivel)
                    desligar()
                    return@post
                }
                val r = t.setLanguage(Locale.forLanguageTag("pt-BR"))
                if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
                    // Sem voz em português: lê com a voz padrão do aparelho e avisa.
                    aviso = ctx.getString(R.string.voz_sem_portugues)
                }
                t.setOnUtteranceProgressListener(ouvinte)
                pronto = true
                if (estado == Estado.PREPARANDO) falarDe(atual)
            }
        }
    }

    private val ouvinte = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) {
            val (r, i) = idDe(utteranceId) ?: return
            main.post { if (r == rodada && estado == Estado.FALANDO) atual = i }
        }

        override fun onDone(utteranceId: String?) {
            val (r, i) = idDe(utteranceId) ?: return
            main.post { if (r == rodada && i >= frases.lastIndex && estado == Estado.FALANDO) estado = Estado.PARADO }
        }

        @Deprecated("Deprecated in Java")
        override fun onError(utteranceId: String?) {
            main.post { if (estado == Estado.FALANDO) estado = Estado.PARADO }
        }
    }

    private fun idDe(id: String?): Pair<Int, Int>? {
        val p = id?.split(':') ?: return null
        if (p.size != 2) return null
        return (p[0].toIntOrNull() ?: return null) to (p[1].toIntOrNull() ?: return null)
    }

    /** Põe na fila as frases a partir de [inicio], trocando o que estava sendo lido. */
    private fun falarDe(inicio: Int) {
        val t = tts ?: return
        val r = ++rodada
        t.setSpeechRate(velocidade)
        atual = inicio.coerceIn(0, (frases.size - 1).coerceAtLeast(0))
        estado = Estado.FALANDO
        val params = Bundle()
        for (i in atual until frases.size) {
            t.speak(frases[i], if (i == atual) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, params, "$r:$i")
        }
    }

    fun pausar() {
        if (estado != Estado.FALANDO) return
        rodada++
        tts?.stop()
        estado = Estado.PAUSADO
    }

    fun continuar() {
        if (estado == Estado.PAUSADO || estado == Estado.PARADO && frases.isNotEmpty()) {
            falarDe(if (estado == Estado.PARADO && atual >= frases.lastIndex) 0 else atual)
        }
    }

    /** Pula para a frase [i] (tocar numa frase no player). */
    fun irPara(i: Int) {
        if (i !in frases.indices) return
        if (estado == Estado.PAUSADO || estado == Estado.PARADO) {
            atual = i
            falarDe(i)
        } else falarDe(i)
    }

    fun anterior() = irPara((atual - 1).coerceAtLeast(0))

    fun proxima() = irPara((atual + 1).coerceAtMost(frases.lastIndex))

    /** De 0,5x a 3x; vale já para a frase atual. */
    fun mudarVelocidade(v: Float) {
        velocidade = v.coerceIn(0.5f, 3f)
        if (estado == Estado.FALANDO) falarDe(atual)
    }

    fun parar() {
        rodada++
        tts?.stop()
        estado = Estado.PARADO
    }

    /** Fecha o player: para e solta o motor de voz. */
    fun fechar() {
        parar()
        frases = emptyList()
        atual = 0
        desligar()
    }

    private fun desligar() {
        runCatching { tts?.shutdown() }
        tts = null
        pronto = false
        if (estado == Estado.PREPARANDO) estado = Estado.PARADO
    }
}
