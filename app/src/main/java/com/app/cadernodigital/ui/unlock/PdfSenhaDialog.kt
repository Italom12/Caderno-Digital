package com.app.cadernodigital.ui.unlock

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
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

/** Um PDF com senha que o usuário quis importar como nota [nome] na pasta [parentDocId] de [treeUri]. */
class PedidoSenha(val uri: String, val nome: String, val treeUri: String, val parentDocId: String, val onDone: () -> Unit)

/**
 * Abrir um PDF com senha na hora (seção 6): em vez de recusar, pede a senha, cria a nota com uma
 * cópia sem senha (o original não muda, a senha não é guardada) e, se pedido, salva também essa
 * cópia onde o usuário escolher. Usa o mesmo desbloqueio do "Desbloquear PDFs" em lote.
 */
object PdfSenha {
    var pedido by mutableStateOf<PedidoSenha?>(null)

    fun pedir(uri: String, nome: String, treeUri: String, parentDocId: String, onDone: () -> Unit) {
        pedido = PedidoSenha(uri, nome, treeUri, parentDocId, onDone)
    }
}

@Composable
fun PdfSenhaHost(editor: Editor) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    // A cópia sem senha esperando o destino escolhido pelo usuário.
    var copia by remember { mutableStateOf<File?>(null) }
    val salvar = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { dest: Uri? ->
        val f = copia ?: return@rememberLauncherForActivityResult
        copia = null
        scope.launch {
            val ok = dest != null && withContext(Dispatchers.IO) {
                runCatching { ctx.contentResolver.openOutputStream(dest, "wt")!!.use { o -> f.inputStream().use { it.copyTo(o) } } }.isSuccess
            }
            withContext(Dispatchers.IO) { f.delete() }
            if (ok) editor.say(ctx.getString(R.string.pdfs_copia_salva))
        }
    }
    val p = PdfSenha.pedido ?: return
    val palette = LocalPalette.current
    var senha by remember(p) { mutableStateOf("") }
    var salvarCopia by remember(p) { mutableStateOf(false) }
    var erro by remember(p) { mutableStateOf<String?>(null) }
    var ocupado by remember(p) { mutableStateOf(false) }
    val fechar = { if (!ocupado) PdfSenha.pedido = null }

    fun abrir() {
        if (senha.isEmpty() || ocupado) return
        ocupado = true
        erro = null
        scope.launch {
            val temp = File(File(ctx.cacheDir, "pdf_senha").apply { mkdirs() }, "${UUID.randomUUID()}.pdf")
            val res = withContext(Dispatchers.IO) { PdfUnlocker.unlockToFile(ctx, Uri.parse(p.uri), senha, temp) }
            if (res == UnlockResult.WRONG_PASSWORD || res == UnlockResult.FAILED) {
                temp.delete()
                ocupado = false
                erro = ctx.getString(if (res == UnlockResult.WRONG_PASSWORD) R.string.pdfs_errada else R.string.pdfs_falhou)
                return@launch
            }
            val nota = withContext(Dispatchers.IO) { runCatching { editor.createPdfNoteFile(p.treeUri, p.parentDocId, p.nome, temp) }.getOrNull() }
            ocupado = false
            if (nota == null) {
                temp.delete()
                erro = ctx.getString(R.string.pdfs_falhou)
                return@launch
            }
            PdfSenha.pedido = null
            p.onDone()
            if (salvarCopia) {
                copia = temp
                salvar.launch(ctx.getString(R.string.pdfs_copia_nome, p.nome))
            } else {
                withContext(Dispatchers.IO) { temp.delete() }
            }
        }
    }

    AlertDialog(
        onDismissRequest = fechar,
        title = { Text(stringResource(R.string.pdfs_titulo)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.pdfs_explicacao, p.nome), color = palette.text.toComposeColor(), fontSize = 14.sp)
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
                Row(Modifier.fillMaxWidth().clickable(enabled = !ocupado) { salvarCopia = !salvarCopia }, verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = salvarCopia, onCheckedChange = { salvarCopia = it }, enabled = !ocupado)
                    Text(stringResource(R.string.pdfs_salvar_copia), color = palette.text.toComposeColor(), fontSize = 14.sp)
                }
            }
        },
        confirmButton = {
            TextButton(enabled = senha.isNotEmpty() && !ocupado, onClick = { abrir() }) {
                Text(stringResource(if (ocupado) R.string.pdfs_abrindo else R.string.pdfs_abrir))
            }
        },
        dismissButton = { TextButton(enabled = !ocupado, onClick = fechar) { Text(stringResource(R.string.cancel)) } },
    )
}
