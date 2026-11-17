package com.app.cadernodigital.ui.notebooklm

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.cadernodigital.R
import com.app.cadernodigital.platform.ExportFormat
import com.app.cadernodigital.platform.NoteExport
import com.app.cadernodigital.platform.NotebookLm
import com.app.cadernodigital.ui.AlertDialog
import com.app.cadernodigital.ui.Editor
import com.app.cadernodigital.ui.theme.LocalPalette
import com.app.cadernodigital.ui.theme.toComposeColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Uma nota guardada esperando a escolha de como ir para o NotebookLM. */
class PedidoNotebookLm(val uri: String, val titulo: String)

/** O pedido aberto; o menu de compartilhar da nota o preenche. */
object EnvioNotebookLm {
    var pedido by mutableStateOf<PedidoNotebookLm?>(null)

    fun pedir(uri: String, titulo: String) { pedido = PedidoNotebookLm(uri, titulo) }

    /** Vive mais que o diálogo, que fecha antes de o texto ficar pronto. */
    private val escopo = MainScope()

    /** Exporta a nota como texto (digitado + escrita reconhecida) e abre o envio. */
    fun enviarTexto(editor: Editor, p: PedidoNotebookLm) {
        val ctx = editor.appCtx
        escopo.launch {
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    NoteExport.exportOne(ctx, p.uri, p.titulo, ExportFormat.TXT, false, NotebookLm.pastaLimpa(ctx), { _, _ -> }, { false })
                }.getOrNull()
            }
            if (r == null) { editor.say(ctx.getString(R.string.nlm_falhou)); return@launch }
            runCatching { NotebookLm.enviar(ctx, r.file, p.titulo, "text/plain") }
                .onFailure { editor.say(ctx.getString(R.string.nlm_falhou)) }
        }
    }
}

/**
 * O diálogo "Enviar para o NotebookLM": explica que é o compartilhamento do Android (sem conta nem
 * integração escondida) e deixa escolher PDF ou texto. [onPdf] usa a exportação em PDF da tela.
 */
@Composable
fun NotebookLmHost(editor: Editor, onPdf: (uri: String, titulo: String) -> Unit) {
    val p = EnvioNotebookLm.pedido ?: return
    val ctx = LocalContext.current
    val palette = LocalPalette.current
    val instalado = remember(p) { NotebookLm.instalado(ctx) }
    val fechar = { EnvioNotebookLm.pedido = null }
    AlertDialog(
        onDismissRequest = fechar,
        title = { Text(stringResource(R.string.nlm_titulo)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.nlm_explicacao), color = palette.text.toComposeColor(), fontSize = 14.sp)
                Text(
                    stringResource(if (instalado) R.string.nlm_instalado else R.string.nlm_nao_instalado),
                    color = palette.textDim.toComposeColor(), fontSize = 13.sp,
                )
                Opcao(stringResource(R.string.nlm_pdf), stringResource(R.string.nlm_pdf_sub)) { fechar(); onPdf(p.uri, p.titulo) }
                Opcao(stringResource(R.string.nlm_texto), stringResource(R.string.nlm_texto_sub)) { fechar(); EnvioNotebookLm.enviarTexto(editor, p) }
            }
        },
        confirmButton = { TextButton(onClick = fechar) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun Opcao(titulo: String, sub: String, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, palette.border.toComposeColor(), RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Text(titulo, color = palette.text.toComposeColor(), fontSize = 15.sp, fontWeight = FontWeight.Medium)
        Text(sub, color = palette.textDim.toComposeColor(), fontSize = 12.sp)
    }
}
