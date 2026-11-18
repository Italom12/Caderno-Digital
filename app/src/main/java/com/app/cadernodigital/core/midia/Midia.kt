package com.app.cadernodigital.core.midia

import com.app.cadernodigital.core.geometry.Rect
import com.app.cadernodigital.core.infinite.Waypoint
import java.util.Locale

/**
 * Regras puras (sem Android) das funções de mídia: recortes da web recebidos pelo compartilhamento,
 * imagens soltas importadas, cartões de vídeo e a apresentação de telas infinitas. Quem lê arquivos,
 * desenha e mostra é a parte de plataforma (platform/midia e ui/midia).
 */
object Recortes {

    /** O que outro app compartilhou como texto: um [titulo], o endereço [url] (se havia um) e o [texto] todo. */
    data class Recorte(val titulo: String, val url: String?, val texto: String)

    private val URL = Regex("""https?://[^\s<>"]+""", RegexOption.IGNORE_CASE)

    /** O primeiro endereço http(s) de [s], sem a pontuação que costuma colar no fim de uma frase. */
    fun primeiraUrl(s: String): String? = URL.find(s)?.value?.trimEnd('.', ',', ';', ':', '!', '?', ')', ']', '}', '\'', '"')

    /**
     * Monta o recorte com o que veio no compartilhamento: [assunto] (EXTRA_SUBJECT, que os navegadores
     * enchem com o título da página) e [texto] (EXTRA_TEXT, o link e às vezes um trecho). Nada é
     * baixado: o título é o que veio, ou o texto sem o link, ou o nome do site. Null se não veio nada.
     */
    fun de(assunto: String?, texto: String?): Recorte? {
        val t = texto.orEmpty().trim()
        val a = assunto.orEmpty().trim()
        if (t.isEmpty() && a.isEmpty()) return null
        val url = primeiraUrl(t) ?: primeiraUrl(a)
        val semUrl = (if (url != null) t.replace(url, "") else t).trim { it.isWhitespace() || it in "-–|:.,;" }
        val titulo = when {
            a.isNotEmpty() && a != url -> a
            semUrl.isNotEmpty() && semUrl.length <= 120 && '\n' !in semUrl -> semUrl
            url != null -> site(url)
            else -> t.lineSequence().first().take(80)
        }.take(160)
        return Recorte(titulo, url, t.ifEmpty { a })
    }

    /** "https://www.exemplo.com.br/a/b" → "exemplo.com.br". */
    fun site(url: String): String =
        url.substringAfter("://").substringBefore('/').substringBefore('?').substringBefore('#').removePrefix("www.").ifEmpty { url }

    /** O texto da nota rápida: o texto recebido, com o link garantido no fim se ele não estava lá. */
    fun textoDaNotaRapida(r: Recorte): String {
        val base = if (r.texto == r.titulo) "" else r.texto
        return when {
            r.url == null -> base
            base.contains(r.url) -> base
            base.isEmpty() -> r.url
            else -> base + "\n" + r.url
        }
    }

    /** O texto da caixa na página: o título e, embaixo, o link (a caixa inteira leva ao link). */
    fun textoDaCaixa(r: Recorte): String = when {
        r.url == null -> r.texto
        r.titulo == r.url -> r.url
        else -> r.titulo + "\n" + r.url
    }
}

/** Imagens soltas (de um arquivo ou de dentro de um zip) que viram notas. */
object ImagensSoltas {
    private val EXTENSOES = setOf("png", "jpg", "jpeg", "webp")

    fun ehImagem(nome: String): Boolean = nome.substringAfterLast('.', "").lowercase() in EXTENSOES

    /**
     * As imagens de um zip agrupadas pela pasta em que estão (uma nota por pasta, uma imagem por página),
     * em ordem natural de nome ("2.png" antes de "10.png"). A chave é o caminho da pasta ("" = raiz).
     */
    fun porPasta(caminhos: List<String>): Map<String, List<String>> =
        caminhos.filter { ehImagem(it) && !it.substringAfterLast('/').startsWith(".") && !it.startsWith("__MACOSX/") }
            .groupBy { it.substringBeforeLast('/', "") }
            .toSortedMap()
            .mapValues { (_, l) -> l.sortedWith(ordemNatural) }

    /** Compara nomes com os números pelo valor: "pag 2" < "pag 10". */
    val ordemNatural: Comparator<String> = Comparator { a, b ->
        val ra = Regex("\\d+|\\D+").findAll(a.lowercase()).map { it.value }.toList()
        val rb = Regex("\\d+|\\D+").findAll(b.lowercase()).map { it.value }.toList()
        for (i in 0 until minOf(ra.size, rb.size)) {
            val x = ra[i]
            val y = rb[i]
            val c = if (x[0].isDigit() && y[0].isDigit()) {
                x.trimStart('0').length.compareTo(y.trimStart('0').length).takeIf { it != 0 } ?: x.trimStart('0').compareTo(y.trimStart('0'))
            } else x.compareTo(y)
            if (c != 0) return@Comparator c
        }
        ra.size.compareTo(rb.size)
    }

    /**
     * Onde uma imagem de [iw]×[ih] fica numa página de [pw]×[ph]: centralizada, inteira, com uma
     * margem de [margem] (fração do lado menor da página) e nunca maior que o próprio tamanho.
     */
    fun encaixe(iw: Double, ih: Double, pw: Double, ph: Double, margem: Double = 0.06): Rect {
        if (iw <= 0 || ih <= 0) return Rect(0.0, 0.0, 0.0, 0.0)
        val m = minOf(pw, ph) * margem
        val s = minOf(1.0, (pw - 2 * m) / iw, (ph - 2 * m) / ih).coerceAtLeast(0.0001)
        val w = iw * s
        val h = ih * s
        return Rect((pw - w) / 2.0, (ph - h) / 2.0, w, h)
    }
}

/** Os cartões de vídeo na página. */
object Videos {
    /** O maior vídeo aceito: ele vai inteiro para dentro do arquivo da nota. */
    const val MAX_BYTES = 300L * 1024 * 1024

    /** Acima disso o app avisa que a nota vai ficar pesada (mas aceita). */
    const val AVISO_BYTES = 100L * 1024 * 1024

    enum class Tamanho { OK, GRANDE, DEMAIS }

    fun tamanho(bytes: Long): Tamanho = when {
        bytes > MAX_BYTES -> Tamanho.DEMAIS
        bytes > AVISO_BYTES -> Tamanho.GRANDE
        else -> Tamanho.OK
    }

    /** 61500 → "1:01"; 3723000 → "1:02:03". */
    fun duracao(ms: Long): String {
        val s = (ms.coerceAtLeast(0) + 500) / 1000
        val h = s / 3600
        val m = (s % 3600) / 60
        val ss = s % 60
        return if (h > 0) String.format(Locale.ROOT, "%d:%02d:%02d", h, m, ss) else String.format(Locale.ROOT, "%d:%02d", m, ss)
    }

    /** A extensão do vídeo pelo nome do arquivo ou pelo tipo MIME ("video/mp4" → "mp4"). */
    fun extensao(nome: String?, mime: String?): String {
        val porNome = nome?.substringAfterLast('.', "")?.lowercase().orEmpty()
        if (Regex("[a-z0-9]{2,5}").matches(porNome)) return porNome
        return when (mime?.lowercase()) {
            "video/webm" -> "webm"
            "video/3gpp" -> "3gp"
            "video/x-matroska" -> "mkv"
            "video/quicktime" -> "mov"
            else -> "mp4"
        }
    }

    /** O tamanho do cartão na página: a proporção do vídeo, com [larguraMax] de largura no máximo. */
    fun cartao(vw: Int, vh: Int, larguraMax: Double, alturaMax: Double): Pair<Double, Double> {
        val w0 = if (vw > 0) vw.toDouble() else 16.0
        val h0 = if (vh > 0) vh.toDouble() else 9.0
        val s = minOf(larguraMax / w0, alturaMax / h0)
        return w0 * s to h0 * s
    }
}

/**
 * A apresentação de uma tela infinita: primeiro a visão geral (todo o conteúdo ajustado à tela) e
 * depois um quadro por ponto de navegação ([Waypoint]), na ordem em que foram salvos.
 */
object ApresentacaoCanvas {

    /** Um quadro: o retângulo do canvas mostrado e o nome (null = visão geral). */
    data class Quadro(val area: Rect, val nome: String?)

    /**
     * Os quadros para uma tela de [telaW]×[telaH] px. [conteudo] é o retângulo com todo o conteúdo
     * (null num canvas vazio). Cada ponto de navegação mostra o que se via nele: [Waypoint.zoom] px de
     * tela por unidade do canvas, centrado em (cx, cy). Todos têm a proporção da tela.
     */
    fun quadros(conteudo: Rect?, pontos: List<Waypoint>, telaW: Double, telaH: Double): List<Quadro> {
        val aspecto = if (telaW > 0 && telaH > 0) telaW / telaH else 16.0 / 9.0
        val out = ArrayList<Quadro>()
        val geral = conteudo?.takeIf { it.w > 0 && it.h > 0 }
        if (geral != null) out += Quadro(naProporcao(geral.outset(maxOf(geral.w, geral.h) * 0.04), aspecto), null)
        for (p in pontos) {
            val z = p.zoom.takeIf { it > 0 && it.isFinite() } ?: continue
            val w = telaW.coerceAtLeast(1.0) / z
            val h = w / aspecto
            out += Quadro(Rect(p.cx - w / 2, p.cy - h / 2, w, h), p.name)
        }
        if (out.isEmpty()) out += Quadro(Rect(-telaW / 2, -telaH / 2, telaW.coerceAtLeast(1.0), telaH.coerceAtLeast(1.0)), null)
        return out
    }

    /** [r] aumentado no lado que falta para ter a proporção [aspecto] (largura/altura), com o mesmo centro. */
    fun naProporcao(r: Rect, aspecto: Double): Rect {
        val w: Double
        val h: Double
        if (r.w / r.h > aspecto) { w = r.w; h = r.w / aspecto } else { h = r.h; w = r.h * aspecto }
        return Rect(r.centerX - w / 2, r.centerY - h / 2, w, h)
    }
}
