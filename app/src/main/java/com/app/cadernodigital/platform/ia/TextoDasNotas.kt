package com.app.cadernodigital.platform.ia

import android.content.Context
import android.net.Uri
import android.util.JsonReader
import android.util.JsonToken
import com.app.cadernodigital.format.FlowXml
import java.io.InputStreamReader
import java.util.zip.ZipInputStream

/**
 * O texto digitado de uma nota fechada, para "Pergunte às suas notas": lê o arquivo da nota (zip)
 * sem abri-la no editor, pegando o texto corrido (flow.xml, sem as marcações) e os textos das
 * caixas e rótulos do manifest.json. Não lê escrita à mão nem o texto do PDF. IO.
 */
object TextoDasNotas {

    /** Limite por nota, para uma nota enorme não tomar a memória. */
    private const val MAX_CHARS = 200_000

    fun ler(ctx: Context, uri: String): String = runCatching {
        val sb = StringBuilder()
        ctx.contentResolver.openInputStream(Uri.parse(uri))?.use { raw ->
            ZipInputStream(raw.buffered()).use { zip ->
                while (true) {
                    val e = zip.nextEntry ?: break
                    when (e.name) {
                        FlowXml.ENTRY_NAME -> sb.append(textoDoXml(String(zip.readBytes(), Charsets.UTF_8))).append('\n')
                        "manifest.json" -> textosDoJson(zip, sb)
                    }
                    if (sb.length > MAX_CHARS) break
                }
            }
        }
        sb.toString().take(MAX_CHARS).trim()
    }.getOrDefault("")

    /** Cada parágrafo do XML numa linha, sem tags. */
    internal fun textoDoXml(xml: String): String =
        xml.replace(Regex("</text:(p|h)>|<text:line-break/>|</p>|<br/>"), "\n")
            .replace(Regex("<text:(s|tab)\\b[^>]*/>"), " ")
            .replace(Regex("<[^>]+>"), "")
            .replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'").replace("&amp;", "&")
            .lines().map { it.trim() }.filter { it.isNotEmpty() }.joinToString("\n")

    /** Os valores de todo campo "text" do manifesto, lidos aos poucos (sem montar o JSON inteiro). */
    private fun textosDoJson(zip: ZipInputStream, sb: StringBuilder) {
        // O JsonReader fecharia o zip ao terminar; o leitor embrulha sem repassar o close.
        val semFechar = object : java.io.FilterInputStream(zip) { override fun close() = Unit }
        val r = JsonReader(InputStreamReader(semFechar, Charsets.UTF_8))
        r.isLenient = true
        var nome: String? = null
        while (true) {
            when (r.peek()) {
                JsonToken.BEGIN_OBJECT -> r.beginObject()
                JsonToken.END_OBJECT -> r.endObject()
                JsonToken.BEGIN_ARRAY -> r.beginArray()
                JsonToken.END_ARRAY -> r.endArray()
                JsonToken.NAME -> { nome = r.nextName(); continue }
                JsonToken.STRING -> {
                    val v = r.nextString()
                    if (nome == "text" && v.isNotBlank()) sb.append(v.trim()).append('\n')
                }
                JsonToken.END_DOCUMENT -> return
                else -> r.skipValue()
            }
            nome = null
            if (sb.length > MAX_CHARS) return
        }
    }
}
