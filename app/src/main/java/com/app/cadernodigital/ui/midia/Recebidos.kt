package com.app.cadernodigital.ui.midia

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.PostAdd
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.IntentCompat
import com.app.cadernodigital.R
import com.app.cadernodigital.core.geometry.Rect
import com.app.cadernodigital.core.history.EditLinks
import com.app.cadernodigital.core.midia.Recortes
import com.app.cadernodigital.core.model.LinkTarget
import com.app.cadernodigital.core.model.NoteLinks
import com.app.cadernodigital.core.model.PageLink
import com.app.cadernodigital.core.model.TextItem
import com.app.cadernodigital.core.pal.FontFace
import com.app.cadernodigital.core.quick.QuickLogic
import com.app.cadernodigital.core.quick.QuickNote
import com.app.cadernodigital.platform.QuickNotesStore
import com.app.cadernodigital.ui.AlertDialog
import com.app.cadernodigital.ui.Editor
import com.app.cadernodigital.ui.theme.LocalPalette
import com.app.cadernodigital.ui.theme.toComposeColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** O que outro app compartilhou com o Caderno (que não seja PDF/Markdown, que viram nota direto). */
sealed interface Recebido {
    /** Um link ou um texto (de um navegador, por exemplo). */
    data class Texto(val recorte: Recortes.Recorte) : Recebido

    /** Uma ou mais imagens. */
    data class Imagens(val uris: List<Uri>) : Recebido
}

/**
 * Recortes da web e imagens compartilhadas: quem chega por ACTION_SEND/SEND_MULTIPLE vira uma
 * pergunta (nota rápida, nova nota ou a nota aberta). Nada é baixado da internet: só o título e o
 * endereço que vieram no compartilhamento.
 */
object Recebidos {
    private const val MAX_TEXTO = 256 * 1024

    /** O que [intent] traz, ou null se não for um compartilhamento que esta tela trata. */
    fun de(ctx: Context, intent: Intent?): Recebido? {
        val i = intent ?: return null
        val type = i.type.orEmpty().lowercase()
        return when (i.action) {
            Intent.ACTION_SEND -> when {
                type.startsWith("image/") ->
                    IntentCompat.getParcelableExtra(i, Intent.EXTRA_STREAM, Uri::class.java)?.let { Recebido.Imagens(listOf(it)) }
                type.startsWith("text/") -> {
                    var texto = i.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
                    // Um arquivo de texto compartilhado chega como anexo, sem o texto no próprio pedido.
                    if (texto.isNullOrBlank()) texto = IntentCompat.getParcelableExtra(i, Intent.EXTRA_STREAM, Uri::class.java)?.let { lerTexto(ctx, it) }
                    Recortes.de(i.getStringExtra(Intent.EXTRA_SUBJECT) ?: i.getStringExtra(Intent.EXTRA_TITLE), texto)?.let { Recebido.Texto(it) }
                }
                else -> null
            }
            Intent.ACTION_SEND_MULTIPLE -> if (type.startsWith("image/")) {
                IntentCompat.getParcelableArrayListExtra(i, Intent.EXTRA_STREAM, Uri::class.java)?.takeIf { it.isNotEmpty() }?.let { Recebido.Imagens(it.toList()) }
            } else null
            else -> null
        }
    }

    private fun lerTexto(ctx: Context, uri: Uri): String? = runCatching {
        ctx.contentResolver.openInputStream(uri)?.use { s ->
            val b = s.readNBytesCompat(MAX_TEXTO)
            String(b, Charsets.UTF_8)
        }
    }.getOrNull()

    private fun java.io.InputStream.readNBytesCompat(max: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(8192)
        while (out.size() < max) {
            val n = read(buf, 0, minOf(buf.size, max - out.size()))
            if (n < 0) break
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    /** Cria uma nota rápida com o recorte. */
    fun notaRapida(ctx: Context, r: Recortes.Recorte) {
        val now = System.currentTimeMillis()
        val nota = QuickNote(uuid = QuickLogic.newId(), title = r.titulo, text = Recortes.textoDaNotaRapida(r), createdAt = now, lastModifiedAt = now)
        QuickNotesStore.update(ctx) { d -> d.copy(notes = d.notes + nota) }
    }

    /**
     * Põe o recorte na página em vista de [pane] como uma caixa de texto (título e link) e, se houver
     * link, um ponto de ligação para o site sobre a caixa: tocar nela abre o endereço no navegador.
     */
    fun naNota(pane: Editor, r: Recortes.Recorte): Boolean {
        val placed = pane.placeInView { page, centre ->
            val w = minOf(page.width * 0.6, 520.0)
            val x = (centre.x - w / 2).coerceIn(0.0, (page.width - w).coerceAtLeast(0.0))
            TextItem(
                com.app.cadernodigital.core.geometry.Pt(x, centre.y), w, 0.0, Recortes.textoDaCaixa(r),
                NoteLinks.DEFAULT_COLOR, TextItem.DEFAULT_POINT_SIZE, FontFace.SANS, pane.itemMeasurer,
            )
        } ?: return false
        val url = r.url ?: return true
        val (page, item) = placed
        val b = item.bounds()
        val link = PageLink(PageLink.newId(), Rect(b.x, b.y, b.w, b.h), LinkTarget.Site(url), r.titulo, null, false, null, System.currentTimeMillis())
        pane.applyMarkupEdit(EditLinks.of(mapOf(page to page.links + link)))
        return true
    }
}

/** A pergunta do que fazer com o que outro app compartilhou. [onDone] fecha. */
@Composable
fun RecebidoDialog(editor: Editor, recebido: Recebido, onDone: () -> Unit) {
    val ctx = LocalContext.current
    val palette = LocalPalette.current
    val scope = rememberCoroutineScope()
    var ocupado by remember(recebido) { mutableStateOf(false) }
    val pane = editor.active
    val notaAberta = pane.noteOpen

    AlertDialog(
        onDismissRequest = { if (!ocupado) onDone() },
        title = { Text(stringResource(if (recebido is Recebido.Texto) R.string.midia_recebido_titulo_texto else R.string.midia_recebido_titulo_imagem)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when (recebido) {
                    is Recebido.Texto -> {
                        Text(recebido.recorte.titulo, color = palette.text.toComposeColor(), fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        recebido.recorte.url?.let { Text(it, color = palette.textDim.toComposeColor(), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        Opcao(Icons.Rounded.StickyNote2, stringResource(R.string.midia_recebido_rapida), stringResource(R.string.midia_recebido_rapida_sub), !ocupado) {
                            Recebidos.notaRapida(ctx, recebido.recorte)
                            editor.say(ctx.getString(R.string.midia_recebido_rapida_feita))
                            onDone()
                        }
                        Opcao(
                            Icons.Rounded.PostAdd, stringResource(R.string.midia_recebido_na_nota),
                            stringResource(if (notaAberta && !pane.canvasOpen) R.string.midia_recebido_na_nota_sub else R.string.midia_recebido_sem_nota),
                            !ocupado && notaAberta && !pane.canvasOpen,
                        ) {
                            val ok = Recebidos.naNota(pane, recebido.recorte)
                            editor.say(ctx.getString(if (ok) R.string.midia_recebido_na_nota_feito else R.string.midia_recebido_falhou))
                            onDone()
                        }
                    }
                    is Recebido.Imagens -> {
                        Text(
                            ctx.resources.getQuantityString(R.plurals.midia_recebido_imagens, recebido.uris.size, recebido.uris.size),
                            color = palette.textDim.toComposeColor(), fontSize = 14.sp,
                        )
                        Opcao(Icons.Rounded.NoteAdd, stringResource(R.string.midia_recebido_nova_nota), stringResource(R.string.midia_recebido_nova_nota_sub), !ocupado) {
                            ocupado = true
                            // Sem pasta escolhida ainda, a nota vai para o armazenamento do app (como ao abrir um PDF de fora).
                            if (editor.browseRoot == null) editor.useInternalStorage()
                            scope.launch {
                                val uri = withContext(Dispatchers.IO) { runCatching { novaNotaComImagens(ctx, editor, recebido.uris) }.getOrNull() }
                                ocupado = false
                                if (uri == null) editor.say(ctx.getString(R.string.midia_recebido_falhou))
                                else com.app.cadernodigital.homescreen.OpenNoteRequest.pending = uri to 0
                                onDone()
                            }
                        }
                        Opcao(
                            Icons.Rounded.AddPhotoAlternate, stringResource(R.string.midia_recebido_inserir),
                            stringResource(if (notaAberta) R.string.midia_recebido_inserir_sub else R.string.midia_recebido_sem_nota),
                            !ocupado && notaAberta,
                        ) {
                            ocupado = true
                            scope.launch {
                                val bytes = withContext(Dispatchers.IO) {
                                    recebido.uris.mapNotNull { u -> runCatching { ctx.contentResolver.openInputStream(u)?.use { it.readBytes() } }.getOrNull() }
                                }
                                var ok = 0
                                for (b in bytes) {
                                    val entrou = if (pane.canvasOpen) pane.infinite.insertImage(b) else { pane.insertImage(b); true }
                                    if (entrou) ok++
                                }
                                ocupado = false
                                if (ok == 0) editor.say(ctx.getString(R.string.midia_recebido_falhou))
                                onDone()
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(enabled = !ocupado, onClick = onDone) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Cria na pasta raiz do caderno uma nota com as imagens (uma por página). Devolve o uri. IO. */
private fun novaNotaComImagens(ctx: Context, editor: Editor, uris: List<Uri>): String? {
    val tree = editor.browseRoot ?: return null
    val rootId = android.provider.DocumentsContract.getTreeDocumentId(Uri.parse(tree))
    val dir = File(ctx.cacheDir, "recebidas/${java.util.UUID.randomUUID()}").apply { mkdirs() }
    try {
        val files = uris.mapIndexedNotNull { i, u ->
            runCatching {
                File(dir, "img$i").also { f -> ctx.contentResolver.openInputStream(u)!!.use { input -> f.outputStream().use { input.copyTo(it) } } }
            }.getOrNull()
        }
        if (files.isEmpty()) return null
        val nome = MidiaArquivosNome.daImagem(ctx, uris.first())
        return editor.createImagesNoteFile(tree, rootId, nome, files)
    } finally {
        dir.deleteRecursively()
    }
}

/** O nome da nota feita de uma imagem: o nome do arquivo sem extensão, ou "Imagem". */
private object MidiaArquivosNome {
    fun daImagem(ctx: Context, uri: Uri): String =
        com.app.cadernodigital.platform.midia.MidiaArquivos.nome(ctx, uri)?.substringBeforeLast('.')?.takeIf { it.isNotBlank() }
            ?: ctx.getString(R.string.midia_nota_imagem)
}

@Composable
private fun Opcao(icon: ImageVector, titulo: String, sub: String, enabled: Boolean, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.surface.toComposeColor(),
        border = BorderStroke(1.dp, palette.border.toComposeColor()),
        modifier = Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onClick),
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = palette.text.toComposeColor().copy(alpha = if (enabled) 1f else 0.4f), modifier = Modifier.size(22.dp))
            Column(Modifier.padding(start = 12.dp)) {
                Text(titulo, color = palette.text.toComposeColor().copy(alpha = if (enabled) 1f else 0.4f), fontSize = 15.sp)
                Text(sub, color = palette.textDim.toComposeColor(), fontSize = 12.sp)
            }
        }
    }
}
