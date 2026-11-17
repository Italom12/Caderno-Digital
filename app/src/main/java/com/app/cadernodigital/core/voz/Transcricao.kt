package com.app.cadernodigital.core.voz

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Uma frase transcrita: quando foi dita ([ms] desde o começo da aula) e o texto. */
class Segmento(
    val uuid: String = UUID.randomUUID().toString(),
    val ms: Long,
    var texto: String,
    /** A gravação de áudio da nota que corria junto, quando havia; [ms] é então o tempo dela. */
    val gravacao: Int? = null,
)

/** Uma aula gravada: as frases, na ordem em que foram ditas. */
class Aula(
    val uuid: String = UUID.randomUUID().toString(),
    var lastModifiedAt: Long = System.currentTimeMillis(),
    val inicio: Long = System.currentTimeMillis(),
    var titulo: String = "",
    val segmentos: MutableList<Segmento> = ArrayList(),
) {
    /** Todo o texto, uma frase por linha. */
    fun texto(): String = segmentos.joinToString("\n") { it.texto }

    /** O texto com as marcas de tempo, como é copiado. */
    fun textoComTempo(): String = segmentos.joinToString("\n") { "[${Tempo.formatar(it.ms)}] ${it.texto}" }
}

/** As transcrições de uma nota: o que vai para o JSON dela. */
class Transcricoes(
    val uuid: String = UUID.randomUUID().toString(),
    var lastModifiedAt: Long = System.currentTimeMillis(),
    /** A chave da nota a que pertencem (a mesma das gravações). */
    val nota: String,
    var tituloNota: String = "",
    val aulas: MutableList<Aula> = ArrayList(),
) {
    fun paraJson(): JSONObject = JSONObject().apply {
        put("versao", 1)
        put("uuid", uuid)
        put("lastModifiedAt", lastModifiedAt)
        put("nota", nota)
        put("tituloNota", tituloNota)
        put("aulas", JSONArray().apply {
            for (a in aulas) put(JSONObject().apply {
                put("uuid", a.uuid)
                put("lastModifiedAt", a.lastModifiedAt)
                put("inicio", a.inicio)
                put("titulo", a.titulo)
                put("segmentos", JSONArray().apply {
                    for (s in a.segmentos) put(JSONObject().apply {
                        put("uuid", s.uuid)
                        put("ms", s.ms)
                        put("texto", s.texto)
                        s.gravacao?.let { put("gravacao", it) }
                    })
                })
            })
        })
    }

    companion object {
        fun deJson(o: JSONObject): Transcricoes {
            val t = Transcricoes(
                uuid = o.optString("uuid").ifEmpty { UUID.randomUUID().toString() },
                lastModifiedAt = o.optLong("lastModifiedAt", 0L),
                nota = o.optString("nota"),
                tituloNota = o.optString("tituloNota"),
            )
            val aulas = o.optJSONArray("aulas") ?: JSONArray()
            for (i in 0 until aulas.length()) {
                val a = aulas.optJSONObject(i) ?: continue
                val aula = Aula(
                    uuid = a.optString("uuid").ifEmpty { UUID.randomUUID().toString() },
                    lastModifiedAt = a.optLong("lastModifiedAt", 0L),
                    inicio = a.optLong("inicio", 0L),
                    titulo = a.optString("titulo"),
                )
                val segs = a.optJSONArray("segmentos") ?: JSONArray()
                for (k in 0 until segs.length()) {
                    val s = segs.optJSONObject(k) ?: continue
                    aula.segmentos += Segmento(
                        uuid = s.optString("uuid").ifEmpty { UUID.randomUUID().toString() },
                        ms = s.optLong("ms", 0L),
                        texto = s.optString("texto"),
                        gravacao = if (s.has("gravacao")) s.optInt("gravacao") else null,
                    )
                }
                t.aulas += aula
            }
            return t
        }
    }
}

object Tempo {
    /** "m:ss", ou "h:mm:ss" a partir de uma hora. */
    fun formatar(ms: Long): String {
        val s = (ms / 1000).coerceAtLeast(0)
        val h = s / 3600
        val m = (s % 3600) / 60
        val ss = s % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, ss) else "%d:%02d".format(m, ss)
    }
}
