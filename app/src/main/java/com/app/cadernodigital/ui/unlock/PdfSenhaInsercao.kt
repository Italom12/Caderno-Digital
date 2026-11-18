package com.app.cadernodigital.ui.unlock

import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.cadernodigital.R
import com.app.cadernodigital.core.pdf.UnlockResult
import com.app.cadernodigital.platform.PdfUnlocker
import com.app.cadernodigital.ui.AlertDialog
import com.app.cadernodigital.ui.Editor
import com.app.cadernodigital.ui.theme.LocalPalette
import com.app.cadernodigital.ui.theme.toComposeColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/** Um PDF com senha que o usuário quis inserir depois da página [after] da nota aberta em [editor]. */
class PedidoInsercao(val editor: Editor, val after: Int, val uri: String)

/**
 * Inserir páginas de um PDF com senha numa nota aberta (seção 6): como na importação ([PdfSenha]),
 * pede a senha, faz uma cópia temporária sem senha (o original não muda, a senha não é guardada),
 * insere as páginas dela e apaga a cópia.
 */
object PdfSenhaInsercao {
    var pedido by mutableStateOf<PedidoInsercao?>(null)

    fun pedir(editor: Editor, after: Int, uri: String) {
        pedido = PedidoInsercao(editor, after, uri)
    }
}

/** O diálogo da senha para inserir páginas, sobre a nota de [editor]. */
@Composable
fun PdfSenhaInsercaoHost(editor: Editor) {
    val p = PdfSenhaInsercao.pedido?.takeIf { it.editor === editor } ?: return
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val palette = LocalPalette.current
    var senha by remember(p) { mutableStateOf("") }
    var erro by remember(p) { mutableStateOf<String?>(null) }
    var ocupado by remember(p) { mutableStateOf(false) }
    val nome = remember(p) { nomeDe(ctx, p.uri) }
    val fechar = { if (!ocupado) PdfSenhaInsercao.pedido = null }

    fun inserir() {
        if (senha.isEmpty() || ocupado) return
        ocupado = true
        erro = null
        scope.launch {
            val temp = File(File(ctx.cacheDir, "pdf_senha").apply { mkdirs() }, "${UUID.randomUUID()}.pdf")
            val res = withContext(Dispatchers.IO) { PdfUnlocker.unlockToFile(ctx, Uri.parse(p.uri), senha, temp) }
            if (res == UnlockResult.WRONG_PASSWORD || res == UnlockResult.FAILED) {
                withContext(Dispatchers.IO) { temp.delete() }
                ocupado = false
                erro = ctx.getString(if (res == UnlockResult.WRONG_PASSWORD) R.string.pdfs_errada else R.string.pdfs_falhou)
                return@launch
            }
            PdfSenhaInsercao.pedido = null
            try {
                // A inserção copia o arquivo para dentro da nota; a cópia sem senha pode sair logo depois.
                p.editor.insertPdfAfter(p.after, Uri.fromFile(temp).toString())
            } finally {
                withContext(Dispatchers.IO) { temp.delete() }
            }
        }
    }

    AlertDialog(
        onDismissRequest = fechar,
        title = { Text(stringResource(R.string.pdfs_titulo)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.acab_pdf_insert_password, nome), color = palette.text.toComposeColor(), fontSize = 14.sp)
                OutlinedTextField(
                    value = senha,
                    onValueChange = { senha = it; erro = null },
                    label = { Text(stringResource(R.string.pdfs_campo)) },
                    singleLine = true,
                    enabled = !ocupado,
                    isError = erro != null,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                erro?.let { Text(it, color = palette.textDim.toComposeColor(), fontSize = 13.sp) }
            }
        },
        confirmButton = {
            TextButton(enabled = senha.isNotEmpty() && !ocupado, onClick = { inserir() }) {
                Text(stringResource(if (ocupado) R.string.pdfs_abrindo else R.string.acab_pdf_insert))
            }
        },
        dismissButton = { TextButton(enabled = !ocupado, onClick = fechar) { Text(stringResource(R.string.cancel)) } },
    )
}

/** O nome do arquivo em [uri], para o texto do diálogo. */
private fun nomeDe(ctx: android.content.Context, uri: String): String = runCatching {
    ctx.contentResolver.query(Uri.parse(uri), arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) c.getString(0) else null
    }
}.getOrNull()?.removeSuffix(".pdf")?.removeSuffix(".PDF") ?: "PDF"
