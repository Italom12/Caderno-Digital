package com.app.cadernodigital.ui.home

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.cadernodigital.R
import com.app.cadernodigital.core.webdav.WebDavXml
import com.app.cadernodigital.platform.webdav.WebDavBackup
import com.app.cadernodigital.platform.webdav.WebDavClient
import com.app.cadernodigital.platform.webdav.WebDavSettings
import com.app.cadernodigital.ui.AlertDialog
import com.app.cadernodigital.ui.Editor
import com.app.cadernodigital.ui.theme.LocalPalette
import com.app.cadernodigital.ui.theme.toComposeColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * O cartão do WebDAV na Cópia de segurança: endereço, usuário e senha (cifrada), testar,
 * enviar agora, restaurar juntando e ligar ao backup automático.
 */
@Composable
fun WebDavCard(editor: Editor, onChanged: () -> Unit) {
    val palette = LocalPalette.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var url by remember { mutableStateOf(WebDavSettings.url(ctx)) }
    var user by remember { mutableStateOf(WebDavSettings.user(ctx)) }
    var password by remember { mutableStateOf("") }
    var configured by remember { mutableStateOf(WebDavSettings.configured(ctx)) }
    var editing by remember { mutableStateOf(!configured) }
    var auto by remember { mutableStateOf(WebDavSettings.withAuto(ctx)) }
    var last by remember { mutableStateOf(WebDavSettings.lastUpload(ctx)) }
    var busy by remember { mutableStateOf<Int?>(null) } // o texto do que está rodando
    var status by remember { mutableStateOf<String?>(null) }
    var listing by remember { mutableStateOf(false) }
    var forgetting by remember { mutableStateOf(false) }
    val mergedFmt = stringResource(R.string.backup_merged)

    fun run(label: Int, work: suspend () -> String) {
        if (busy != null) return
        busy = label
        status = null
        scope.launch {
            val msg = runCatching { work() }.getOrElse { webDavError(ctx, it) }
            busy = null
            status = msg
            editor.message = msg
        }
    }

    /** Salva os campos; devolve uma mensagem de erro ou null. */
    fun saveFields(): String? {
        if (WebDavXml.normalizeBase(url) == null) return ctx.getString(R.string.webdav_err_url)
        if (user.isBlank() || (password.isEmpty() && !WebDavSettings.hasPassword(ctx))) return ctx.getString(R.string.webdav_err_fields)
        WebDavSettings.save(ctx, WebDavXml.normalizeBase(url)!!, user, password.ifEmpty { null })
        password = ""
        configured = WebDavSettings.configured(ctx)
        url = WebDavSettings.url(ctx)
        return null
    }

    WebDavFrame {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(palette.surface.toComposeColor()), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Cloud, null, tint = palette.text.toComposeColor(), modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.webdav_title), color = palette.text.toComposeColor(), fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    if (configured && !editing) stringResource(R.string.webdav_sub_on, hostOf(url)) else stringResource(R.string.webdav_sub),
                    color = palette.textDim.toComposeColor(), fontSize = 13.sp,
                )
            }
            if (configured && !editing) {
                TextButton(onClick = { editing = true }) { Text(stringResource(R.string.webdav_edit), fontSize = 13.sp) }
            }
        }
        Spacer(Modifier.height(12.dp))
        if (editing) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    url, { url = it }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text(stringResource(R.string.webdav_url)) },
                    placeholder = { Text(stringResource(R.string.webdav_url_hint), fontSize = 12.sp) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                )
                OutlinedTextField(user, { user = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(stringResource(R.string.webdav_user)) })
                OutlinedTextField(
                    password, { password = it }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text(stringResource(R.string.webdav_password)) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    supportingText = { Text(stringResource(if (WebDavSettings.hasPassword(ctx)) R.string.webdav_password_kept else R.string.webdav_password_note), fontSize = 11.sp) },
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton(stringResource(R.string.webdav_save), Icons.Rounded.Save, primary = true) {
                        val err = saveFields()
                        if (err != null) { status = err; editor.message = err } else editing = false
                    }
                    PillButton(stringResource(if (busy == R.string.webdav_testing) R.string.webdav_testing else R.string.webdav_test), Icons.Rounded.NetworkCheck, primary = false) {
                        val err = saveFields()
                        if (err != null) { status = err; editor.message = err } else run(R.string.webdav_testing) {
                            val cfg = WebDavSettings.load(ctx) ?: error("config")
                            withContext(Dispatchers.IO) { WebDavClient(cfg).test() }
                            ctx.getString(R.string.webdav_test_ok)
                        }
                    }
                }
            }
        } else if (configured) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton(stringResource(if (busy == R.string.webdav_uploading) R.string.webdav_uploading else R.string.webdav_upload_now), Icons.Rounded.CloudUpload, primary = true) {
                    val root = editor.browseRoot
                    if (root == null) editor.message = ctx.getString(R.string.webdav_no_folder)
                    else run(R.string.webdav_uploading) {
                        withContext(Dispatchers.IO) { WebDavBackup.backupAndUpload(ctx, root) }
                        last = WebDavSettings.lastUpload(ctx)
                        onChanged()
                        ctx.getString(R.string.webdav_uploaded)
                    }
                }
                PillButton(stringResource(R.string.webdav_restore), Icons.Rounded.CloudDownload, primary = false) {
                    if (editor.browseRoot == null) editor.message = ctx.getString(R.string.webdav_no_folder)
                    else if (busy == null) listing = true
                }
                PillButton(stringResource(R.string.webdav_test), Icons.Rounded.NetworkCheck, primary = false) {
                    run(R.string.webdav_testing) {
                        val cfg = WebDavSettings.load(ctx) ?: error("config")
                        withContext(Dispatchers.IO) { WebDavClient(cfg).test() }
                        ctx.getString(R.string.webdav_test_ok)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { auto = !auto; WebDavSettings.setWithAuto(ctx, auto) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.webdav_auto), color = palette.text.toComposeColor(), fontSize = 14.sp)
                    Text(stringResource(R.string.webdav_auto_sub), color = palette.textDim.toComposeColor(), fontSize = 12.sp)
                }
                Spacer(Modifier.width(12.dp))
                Switch(auto, { auto = it; WebDavSettings.setWithAuto(ctx, it) })
            }
            if (last > 0) Text(stringResource(R.string.webdav_last_upload, agoText(last, System.currentTimeMillis())), color = palette.textDim.toComposeColor(), fontSize = 12.sp)
            Text(stringResource(R.string.webdav_folder_note, WebDavXml.FOLDER), color = palette.textDim.toComposeColor(), fontSize = 12.sp)
            TextButton(onClick = { forgetting = true }) {
                Icon(Icons.Rounded.LinkOff, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.webdav_forget), fontSize = 13.sp)
            }
        }
        busy?.let {
            Spacer(Modifier.height(6.dp))
            Text(stringResource(it), color = palette.textDim.toComposeColor(), fontSize = 12.sp)
        }
        status?.takeIf { busy == null }?.let {
            Spacer(Modifier.height(6.dp))
            Text(it, color = palette.text.toComposeColor(), fontSize = 12.sp)
        }
    }

    if (listing) {
        WebDavRestoreDialog(onDismiss = { listing = false }) { item ->
            listing = false
            val root = editor.browseRoot ?: return@WebDavRestoreDialog
            run(R.string.webdav_restoring) {
                val r = withContext(Dispatchers.IO) { WebDavBackup.restore(ctx, root, item.name) }
                editor.refreshThumbnails()
                onChanged()
                String.format(mergedFmt, r.added, r.updated, r.kept)
            }
        }
    }
    if (forgetting) {
        AlertDialog(
            onDismissRequest = { forgetting = false },
            title = { Text(stringResource(R.string.webdav_forget_title)) },
            text = { Text(stringResource(R.string.webdav_forget_text)) },
            confirmButton = {
                TextButton(onClick = {
                    forgetting = false
                    WebDavSettings.clear(ctx)
                    configured = false; editing = true; url = ""; user = ""; password = ""; auto = false; last = 0
                }) { Text(stringResource(R.string.webdav_forget)) }
            },
            dismissButton = { TextButton(onClick = { forgetting = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/** A lista dos backups no servidor; tocar num pede a confirmação de juntar. */
@Composable
private fun WebDavRestoreDialog(onDismiss: () -> Unit, onPick: (WebDavXml.Item) -> Unit) {
    val palette = LocalPalette.current
    val ctx = LocalContext.current
    var items by remember { mutableStateOf<List<WebDavXml.Item>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirm by remember { mutableStateOf<WebDavXml.Item?>(null) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        runCatching { withContext(Dispatchers.IO) { WebDavBackup.list(ctx) } }
            .onSuccess { items = it }.onFailure { error = webDavError(ctx, it) }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.webdav_restore_list_title)) },
        text = {
            Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState())) {
                val list = items
                when {
                    error != null -> Text(error!!, color = palette.text.toComposeColor(), fontSize = 13.sp)
                    list == null -> Text(stringResource(R.string.webdav_restore_loading), color = palette.textDim.toComposeColor(), fontSize = 13.sp)
                    list.isEmpty() -> Text(stringResource(R.string.webdav_restore_empty), color = palette.textDim.toComposeColor(), fontSize = 13.sp)
                    else -> list.forEach { e ->
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { confirm = e }.padding(vertical = 8.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.FolderZip, null, tint = palette.textDim.toComposeColor(), modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                val date = WebDavXml.dateFromName(e.name) ?: e.modified
                                Text(
                                    java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT, java.util.Locale("pt", "BR")).format(java.util.Date(date)),
                                    color = palette.text.toComposeColor(), fontSize = 14.sp,
                                )
                                Text(formatBytes(e.size), color = palette.textDim.toComposeColor(), fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
    confirm?.let { e ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(stringResource(R.string.backup_restore_title)) },
            text = { Text(stringResource(R.string.backup_restore_text)) },
            confirmButton = { TextButton(onClick = { confirm = null; onPick(e) }) { Text(stringResource(R.string.backup_restore)) } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun WebDavFrame(content: @Composable () -> Unit) {
    val palette = LocalPalette.current
    val shape = RoundedCornerShape(24.dp)
    Column(
        Modifier.fillMaxWidth().shadow(if (palette.isDark) 0.dp else 10.dp, shape, ambientColor = Color(0x1A000000), spotColor = Color(0x1A000000))
            .clip(shape).background(if (palette.isDark) Color(0xFF141416) else Color.White).border(1.dp, palette.border.toComposeColor(), shape).padding(18.dp),
    ) { content() }
}

private fun hostOf(url: String): String = runCatching { java.net.URI(url).host }.getOrNull() ?: url

/** A mensagem em português para o que deu errado (nunca mostra a senha). */
internal fun webDavError(ctx: Context, t: Throwable): String = when (t) {
    is WebDavClient.HttpError -> when (t.code) {
        401, 403 -> ctx.getString(R.string.webdav_err_auth)
        404 -> ctx.getString(R.string.webdav_err_not_found)
        else -> ctx.getString(R.string.webdav_err_http, t.code)
    }
    is java.net.UnknownHostException, is java.net.ConnectException -> ctx.getString(R.string.webdav_err_host)
    is javax.net.ssl.SSLException -> ctx.getString(R.string.webdav_err_ssl)
    is java.net.SocketTimeoutException -> ctx.getString(R.string.webdav_err_timeout)
    is java.net.UnknownServiceException -> ctx.getString(R.string.webdav_err_cleartext)
    is IllegalArgumentException -> ctx.getString(R.string.webdav_err_url)
    else -> ctx.getString(R.string.webdav_err_generic)
}
