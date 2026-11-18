package com.app.cadernodigital.ui.home

import android.app.Activity
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddToDrive
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.cadernodigital.R
import com.app.cadernodigital.core.cloud.DriveApi
import com.app.cadernodigital.core.webdav.WebDavXml
import com.app.cadernodigital.platform.cloud.DriveAuth
import com.app.cadernodigital.platform.cloud.DriveBackup
import com.app.cadernodigital.platform.cloud.DriveClient
import com.app.cadernodigital.platform.cloud.DriveSettings
import com.app.cadernodigital.ui.AlertDialog
import com.app.cadernodigital.ui.Editor
import com.app.cadernodigital.ui.theme.LocalPalette
import com.app.cadernodigital.ui.theme.toComposeColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * O cartão do Google Drive na Cópia de segurança: vincular a conta (Google Identity, escopo
 * `drive.file`), "Fazer agora", restaurar juntando (com data, tamanho e aparelho), incluir no
 * backup automático e escolher só Wi-Fi. A permissão é pedida ANTES de montar o zip.
 */
@Composable
fun DriveCard(editor: Editor, onChanged: () -> Unit) {
    val palette = LocalPalette.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var linked by remember { mutableStateOf(DriveSettings.linked(ctx)) }
    var auto by remember { mutableStateOf(DriveSettings.withAuto(ctx)) }
    var wifi by remember { mutableStateOf(DriveSettings.wifiOnly(ctx)) }
    var last by remember { mutableStateOf(DriveSettings.lastUpload(ctx)) }
    var busy by remember { mutableStateOf<Int?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    var listToken by remember { mutableStateOf<String?>(null) }
    var unlinking by remember { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }
    // O último backup no Drive: null = ainda procurando; Pair(false, _) = não achou/sem permissão.
    var latest by remember { mutableStateOf<Pair<Boolean, DriveApi.Item?>?>(null) }
    // A ação que espera a tela do Google terminar (recebe o token e devolve a mensagem final).
    var pending by remember { mutableStateOf<(suspend (String) -> String)?>(null) }
    val mergedFmt = stringResource(R.string.backup_merged)

    fun finish(msg: String?) {
        busy = null
        status = msg
        if (!msg.isNullOrEmpty()) editor.message = msg
    }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { res ->
        val action = pending
        pending = null
        if (action == null) { busy = null; return@rememberLauncherForActivityResult }
        if (res.resultCode != Activity.RESULT_OK) { finish(ctx.getString(R.string.drive_err_denied)); return@rememberLauncherForActivityResult }
        scope.launch {
            val msg = runCatching {
                val token = withContext(Dispatchers.IO) { DriveAuth.fromIntent(ctx, res.data) }
                action(token)
            }.getOrElse { driveError(ctx, it) }
            finish(msg)
        }
    }

    /** Pede o token (mostrando a tela do Google se precisar) e roda [action] com ele. */
    fun withDrive(label: Int, action: suspend (String) -> String) {
        if (busy != null) return
        busy = label
        status = null
        scope.launch {
            val msg = runCatching {
                when (val o = withContext(Dispatchers.IO) { DriveAuth.authorize(ctx) }) {
                    is DriveAuth.Outcome.Token -> action(o.token)
                    is DriveAuth.Outcome.NeedsUser -> {
                        pending = action
                        launcher.launch(IntentSenderRequest.Builder(o.pendingIntent.intentSender).build())
                        return@launch // a mensagem vem depois, no retorno da tela do Google
                    }
                }
            }.getOrElse { driveError(ctx, it) }
            finish(msg)
        }
    }

    // Com a conta vinculada, mostra o último backup do Drive (data, tamanho e aparelho) sem abrir tela.
    LaunchedEffect(linked, reload) {
        if (!linked) return@LaunchedEffect
        latest = null
        latest = withContext(Dispatchers.IO) {
            runCatching {
                val token = DriveAuth.silentToken(ctx) ?: return@runCatching false to null
                true to DriveBackup.list(ctx, token).firstOrNull()
            }.getOrDefault(false to null)
        }
    }

    DriveFrame {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(palette.surface.toComposeColor()), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.AddToDrive, null, tint = palette.text.toComposeColor(), modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.drive_title), color = palette.text.toComposeColor(), fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    if (linked) stringResource(R.string.drive_sub_on) else stringResource(R.string.drive_sub_off, WebDavXml.FOLDER),
                    color = palette.textDim.toComposeColor(), fontSize = 13.sp,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        if (!linked) {
            PillButton(stringResource(if (busy == R.string.drive_linking) R.string.drive_linking else R.string.drive_link), Icons.Rounded.Link, primary = true) {
                withDrive(R.string.drive_linking) {
                    DriveSettings.setLinked(ctx, true)
                    linked = true
                    ctx.getString(R.string.drive_linked_ok)
                }
            }
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton(stringResource(if (busy == R.string.drive_uploading) R.string.drive_uploading else R.string.drive_upload_now), Icons.Rounded.CloudUpload, primary = true) {
                    val root = editor.browseRoot
                    if (root == null) editor.message = ctx.getString(R.string.drive_no_folder)
                    else withDrive(R.string.drive_uploading) { token ->
                        withContext(Dispatchers.IO) { DriveBackup.backupAndUpload(ctx, root, token) }
                        last = DriveSettings.lastUpload(ctx)
                        reload++
                        onChanged()
                        ctx.getString(R.string.drive_uploaded)
                    }
                }
                PillButton(stringResource(R.string.drive_restore), Icons.Rounded.CloudDownload, primary = false) {
                    if (editor.browseRoot == null) editor.message = ctx.getString(R.string.drive_no_folder)
                    else withDrive(R.string.drive_list_loading) { token -> listToken = token; "" }
                }
            }
            Spacer(Modifier.height(10.dp))
            val l = latest
            Text(
                when {
                    l == null -> stringResource(R.string.drive_latest_loading)
                    l.second == null -> stringResource(R.string.drive_latest_none)
                    else -> {
                        val item = l.second!!
                        stringResource(
                            R.string.drive_latest,
                            dateText(WebDavXml.dateFromName(item.name) ?: item.modified),
                            formatBytes(item.size),
                            item.device.ifBlank { stringResource(R.string.drive_device_unknown) },
                        )
                    }
                },
                color = palette.textDim.toComposeColor(), fontSize = 12.sp,
            )
            Spacer(Modifier.height(6.dp))
            ToggleRow(stringResource(R.string.drive_auto), stringResource(R.string.drive_auto_sub), auto) { auto = it; DriveSettings.setWithAuto(ctx, it) }
            if (auto) ToggleRow(stringResource(R.string.drive_wifi), stringResource(R.string.drive_wifi_sub), wifi) { wifi = it; DriveSettings.setWifiOnly(ctx, it) }
            if (last > 0) Text(stringResource(R.string.drive_last_upload, agoText(last, System.currentTimeMillis())), color = palette.textDim.toComposeColor(), fontSize = 12.sp)
            TextButton(onClick = { unlinking = true }) {
                Icon(Icons.Rounded.LinkOff, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.drive_unlink), fontSize = 13.sp)
            }
        }
        busy?.let {
            Spacer(Modifier.height(6.dp))
            Text(stringResource(it), color = palette.textDim.toComposeColor(), fontSize = 12.sp)
        }
        status?.takeIf { busy == null && it.isNotEmpty() }?.let {
            Spacer(Modifier.height(6.dp))
            Text(it, color = palette.text.toComposeColor(), fontSize = 12.sp)
        }
    }

    listToken?.let { token ->
        DriveRestoreDialog(token, onDismiss = { listToken = null }) { item ->
            listToken = null
            val root = editor.browseRoot ?: return@DriveRestoreDialog
            withDrive(R.string.drive_restoring) { fresh ->
                val r = withContext(Dispatchers.IO) { DriveBackup.restore(ctx, root, fresh, item) }
                editor.refreshThumbnails()
                onChanged()
                String.format(mergedFmt, r.added, r.updated, r.kept)
            }
        }
    }
    if (unlinking) {
        AlertDialog(
            onDismissRequest = { unlinking = false },
            title = { Text(stringResource(R.string.drive_unlink_title)) },
            text = { Text(stringResource(R.string.drive_unlink_text)) },
            confirmButton = {
                TextButton(onClick = {
                    unlinking = false
                    DriveSettings.unlink(ctx)
                    linked = false; auto = false; last = 0; latest = null; status = null
                }) { Text(stringResource(R.string.drive_unlink)) }
            },
            dismissButton = { TextButton(onClick = { unlinking = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun ToggleRow(title: String, sub: String, on: Boolean, onChange: (Boolean) -> Unit) {
    val palette = LocalPalette.current
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { onChange(!on) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = palette.text.toComposeColor(), fontSize = 14.sp)
            Text(sub, color = palette.textDim.toComposeColor(), fontSize = 12.sp)
        }
        Spacer(Modifier.width(12.dp))
        Switch(on, onChange)
    }
}

/** A lista dos backups no Drive (data, tamanho e aparelho); tocar num pede a confirmação de juntar. */
@Composable
private fun DriveRestoreDialog(token: String, onDismiss: () -> Unit, onPick: (DriveApi.Item) -> Unit) {
    val palette = LocalPalette.current
    val ctx = LocalContext.current
    var items by remember { mutableStateOf<List<DriveApi.Item>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirm by remember { mutableStateOf<DriveApi.Item?>(null) }
    LaunchedEffect(token) {
        runCatching { withContext(Dispatchers.IO) { DriveBackup.list(ctx, token) } }
            .onSuccess { items = it }.onFailure { error = driveError(ctx, it) }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.drive_list_title)) },
        text = {
            Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState())) {
                val list = items
                when {
                    error != null -> Text(error!!, color = palette.text.toComposeColor(), fontSize = 13.sp)
                    list == null -> Text(stringResource(R.string.drive_list_loading), color = palette.textDim.toComposeColor(), fontSize = 13.sp)
                    list.isEmpty() -> Text(stringResource(R.string.drive_list_empty), color = palette.textDim.toComposeColor(), fontSize = 13.sp)
                    else -> list.forEach { e ->
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { confirm = e }.padding(vertical = 8.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.FolderZip, null, tint = palette.textDim.toComposeColor(), modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(dateText(WebDavXml.dateFromName(e.name) ?: e.modified), color = palette.text.toComposeColor(), fontSize = 14.sp)
                                Text(
                                    formatBytes(e.size) + " · " + e.device.ifBlank { stringResource(R.string.drive_device_unknown) },
                                    color = palette.textDim.toComposeColor(), fontSize = 12.sp,
                                )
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
private fun DriveFrame(content: @Composable () -> Unit) {
    val palette = LocalPalette.current
    val shape = RoundedCornerShape(24.dp)
    Column(
        Modifier.fillMaxWidth().shadow(if (palette.isDark) 0.dp else 10.dp, shape, ambientColor = Color(0x1A000000), spotColor = Color(0x1A000000))
            .clip(shape).background(if (palette.isDark) Color(0xFF141416) else Color.White).border(1.dp, palette.border.toComposeColor(), shape).padding(18.dp),
    ) { content() }
}

private fun dateText(at: Long): String =
    java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT, java.util.Locale("pt", "BR")).format(java.util.Date(at))

/** A mensagem em português para o que deu errado com o Google Drive. */
internal fun driveError(ctx: Context, t: Throwable): String = when (t) {
    is DriveAuth.NotRegistered -> ctx.getString(R.string.drive_err_not_registered)
    is DriveAuth.NotGranted -> ctx.getString(R.string.drive_err_denied)
    is DriveClient.HttpError -> when (t.problem) {
        DriveApi.Problem.NOT_REGISTERED -> ctx.getString(R.string.drive_err_not_registered)
        DriveApi.Problem.API_DISABLED -> ctx.getString(R.string.drive_err_api_disabled)
        DriveApi.Problem.NO_SPACE -> ctx.getString(R.string.drive_err_no_space)
        DriveApi.Problem.AUTH -> ctx.getString(R.string.drive_err_auth)
        DriveApi.Problem.NOT_FOUND -> ctx.getString(R.string.drive_err_not_found)
        DriveApi.Problem.OTHER -> ctx.getString(R.string.drive_err_http, t.code)
    }
    is com.google.android.gms.common.api.ApiException ->
        if (t.statusCode == com.google.android.gms.common.api.CommonStatusCodes.NETWORK_ERROR) ctx.getString(R.string.drive_err_net)
        else ctx.getString(R.string.drive_err_generic)
    is java.net.UnknownHostException, is java.net.ConnectException, is java.net.SocketTimeoutException -> ctx.getString(R.string.drive_err_net)
    else -> ctx.getString(R.string.drive_err_generic)
}
