package com.app.cadernodigital.core.export

import java.text.Normalizer
import java.util.Locale

/**
 * "Exportar site": o HTML de um site estático das notas escolhidas, para abrir em qualquer
 * navegador, sem internet e sem servidor. Um `index.html` com a lista das notas (e uma busca feita
 * no próprio navegador) e uma página por nota com as páginas como imagens e o texto de cada uma.
 * Lógica pura: as imagens e o .zip ficam com quem chama.
 */
object SiteEstatico {

    /** Uma página da nota: [imagem] relativa à pasta da nota e o texto dela (pode ser vazio). */
    data class Pagina(val imagem: String, val texto: String)

    /** Uma nota do site: [pasta] é o nome (único) da pasta dela dentro do site. */
    data class Nota(val titulo: String, val pasta: String, val paginas: List<Pagina>, val textoCorrido: String)

    /** Os textos do site, vindos das strings do app (nada fixo aqui). Os com %s/%d são formatos. */
    data class Rotulos(
        val tituloSite: String,
        /** "Gerado pelo Caderno Digital em %s". */
        val geradoEm: String,
        /** "Página %d". */
        val pagina: String,
        /** "%d página(s)": uma forma só, para não precisar de plural. */
        val paginas: String,
        val voltar: String,
        val textoCorrido: String,
        val buscar: String,
        val nadaEncontrado: String,
    )

    /** Escapa texto para dentro do HTML (conteúdo e atributos). */
    fun escapar(s: String): String {
        val sb = StringBuilder(s.length + 16)
        for (ch in s) when (ch) {
            '&' -> sb.append("&amp;")
            '<' -> sb.append("&lt;")
            '>' -> sb.append("&gt;")
            '"' -> sb.append("&quot;")
            '\'' -> sb.append("&#39;")
            else -> sb.append(ch)
        }
        return sb.toString()
    }

    /** Um nome de pasta seguro e único para [titulo] (sem acentos, minúsculo, com hífens). */
    fun pasta(titulo: String, usados: MutableSet<String>): String {
        val base = Normalizer.normalize(titulo.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .take(48)
            .ifEmpty { "nota" }
        var nome = base
        var n = 2
        while (!usados.add(nome)) nome = "$base-${n++}"
        return nome
    }

    /** Nome do arquivo da imagem da página [indice] (0 = primeira). */
    fun imagemDaPagina(indice: Int): String = String.format(Locale.ROOT, "pagina-%03d.jpg", indice + 1)

    /** Texto com parágrafos (linhas em branco) e quebras de linha preservados. */
    private fun paragrafos(texto: String): String =
        texto.trim().split(Regex("\\n\\s*\\n")).filter { it.isNotBlank() }
            .joinToString("\n") { "<p>" + escapar(it.trim()).replace("\n", "<br>") + "</p>" }

    private fun cabeca(titulo: String, css: String) = """
        |<!doctype html>
        |<html lang="pt-BR">
        |<head>
        |<meta charset="utf-8">
        |<meta name="viewport" content="width=device-width, initial-scale=1">
        |<title>${escapar(titulo)}</title>
        |<link rel="stylesheet" href="$css">
        |</head>
    """.trimMargin()

    /** A página inicial, com a lista das notas e a busca. [data] já vem formatada. */
    fun indice(notas: List<Nota>, r: Rotulos, data: String): String {
        val itens = notas.joinToString("\n") { n ->
            val busca = escapar((n.titulo + " " + n.textoCorrido + " " + n.paginas.joinToString(" ") { it.texto }).lowercase(Locale.ROOT).take(20_000))
            val capa = n.paginas.firstOrNull()?.let { """<img src="${escapar(n.pasta)}/${escapar(it.imagem)}" alt="" loading="lazy">""" }.orEmpty()
            """<li data-busca="$busca"><a href="${escapar(n.pasta)}/index.html">$capa<span class="t">${escapar(n.titulo)}</span><span class="n">${escapar(r.paginas.format(n.paginas.size))}</span></a></li>"""
        }
        return cabeca(r.tituloSite, "estilo.css") + """
            |
            |<body>
            |<header><h1>${escapar(r.tituloSite)}</h1><p class="sub">${escapar(r.geradoEm.format(data))}</p>
            |<input id="busca" type="search" placeholder="${escapar(r.buscar)}" autocomplete="off"></header>
            |<main><ul class="notas">
            |$itens
            |</ul><p id="nada" hidden>${escapar(r.nadaEncontrado)}</p></main>
            |<script>
            |(function(){var c=document.getElementById('busca'),l=document.querySelectorAll('.notas li'),v=document.getElementById('nada');
            |function s(x){return x.normalize('NFD').replace(/[̀-ͯ]/g,'').toLowerCase();}
            |c.addEventListener('input',function(){var q=s(c.value).split(/\s+/).filter(Boolean),k=0;
            |l.forEach(function(e){var t=s(e.getAttribute('data-busca')||''),ok=q.every(function(w){return t.indexOf(w)>=0;});e.hidden=!ok;if(ok)k++;});
            |v.hidden=k>0;});})();
            |</script>
            |</body>
            |</html>
            |""".trimMargin()
    }

    /** A página de uma nota: as páginas como imagens, cada uma com o seu texto, e o texto corrido. */
    fun paginaDaNota(n: Nota, r: Rotulos): String {
        val paginas = n.paginas.mapIndexed { i, p ->
            val texto = if (p.texto.isBlank()) "" else """<div class="texto">${paragrafos(p.texto)}</div>"""
            """<section id="p${i + 1}"><h2>${escapar(r.pagina.format(i + 1))}</h2><img src="${escapar(p.imagem)}" alt="${escapar(r.pagina.format(i + 1))}" loading="lazy">$texto</section>"""
        }.joinToString("\n")
        val corrido = if (n.textoCorrido.isBlank()) "" else """<section class="corrido"><h2>${escapar(r.textoCorrido)}</h2>${paragrafos(n.textoCorrido)}</section>"""
        return cabeca(n.titulo, "../estilo.css") + """
            |
            |<body>
            |<header><a class="voltar" href="../index.html">&larr; ${escapar(r.voltar)}</a><h1>${escapar(n.titulo)}</h1></header>
            |<main class="nota">
            |$paginas
            |$corrido
            |</main>
            |</body>
            |</html>
            |""".trimMargin()
    }

    /** O estilo do site: claro, neutro, e escuro quando o aparelho estiver no escuro. */
    const val CSS = """:root{--bg:#fff;--tx:#18181b;--dim:#71717a;--bd:#e4e4e7;--sf:#f4f4f5}
@media (prefers-color-scheme:dark){:root{--bg:#000;--tx:#f4f4f5;--dim:#a1a1aa;--bd:#27272a;--sf:#111113}}
*{box-sizing:border-box}body{margin:0;background:var(--bg);color:var(--tx);font:16px/1.55 system-ui,-apple-system,"Segoe UI",Roboto,sans-serif}
header{max-width:1100px;margin:0 auto;padding:28px 20px 8px}h1{margin:0 0 4px;font-size:28px}.sub{margin:0 0 16px;color:var(--dim);font-size:14px}
#busca{width:100%;max-width:420px;padding:10px 16px;border:1px solid var(--bd);border-radius:999px;background:var(--sf);color:var(--tx);font-size:15px}
main{max-width:1100px;margin:0 auto;padding:12px 20px 48px}
.notas{list-style:none;padding:0;margin:0;display:grid;grid-template-columns:repeat(auto-fill,minmax(180px,1fr));gap:18px}
.notas a{display:flex;flex-direction:column;gap:6px;padding:10px;border:1px solid var(--bd);border-radius:18px;color:inherit;text-decoration:none;background:var(--sf)}
.notas a:hover{border-color:var(--dim)}.notas img{width:100%;aspect-ratio:3/4;object-fit:cover;border-radius:10px;background:#fff}
.t{font-weight:600}.n{color:var(--dim);font-size:13px}
.voltar{color:var(--dim);text-decoration:none;font-size:14px}
.nota section{margin:0 0 36px}.nota h2{font-size:14px;color:var(--dim);font-weight:500;margin:0 0 8px}
.nota img{display:block;max-width:100%;height:auto;border:1px solid var(--bd);border-radius:12px;background:#fff}
.texto,.corrido{max-width:760px}.texto{margin-top:10px;padding:12px 16px;border-left:3px solid var(--bd)}
@media print{header input,.voltar{display:none}.nota section{break-inside:avoid}}
"""
}
