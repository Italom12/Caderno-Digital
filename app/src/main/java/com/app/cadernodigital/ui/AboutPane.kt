package com.app.cadernodigital.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.cadernodigital.R
import com.app.cadernodigital.platform.AppIcons
import com.app.cadernodigital.ui.icons.XnotesIcons
import com.app.cadernodigital.ui.theme.LocalPalette
import com.app.cadernodigital.ui.theme.toComposeColor
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val REPO_URL = "https://github.com/shardulvs/xnotes-android"
private const val LICENSE_URL = "https://github.com/shardulvs/xnotes-android/blob/master/LICENSE"

/**
 * A tela Sobre: nome e versão do app e os créditos de código aberto (a base xnotes, MIT, e as
 * bibliotecas usadas). Voltar daqui leva ao Início.
 */
@Composable
fun AboutPane() {
    val palette = LocalPalette.current
    val ctx = LocalContext.current

    var icon by remember { mutableStateOf(AppIcons.current(ctx)) }
    var picking by remember { mutableStateOf(false) }
    val openPicker = remember { { picking = true } }
    val version = remember {
        runCatching {
            val pi = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
            val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) pi.longVersionCode else pi.versionCode.toLong()
            "${pi.versionName} ($code)"
        }.getOrDefault("")
    }

    fun open(url: String) {
        runCatching {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.widthIn(max = 420.dp).fillMaxWidth().padding(top = 16.dp, bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AppIconImage(icon, 72.dp, stringResource(R.string.app_name), Modifier.holdForIconPicker(openPicker))
            Spacer(Modifier.height(16.dp))
            Text(stringResource(R.string.app_name), color = palette.text.toComposeColor(), fontWeight = FontWeight.Bold, fontSize = 24.sp)
            Spacer(Modifier.height(5.dp))
            Text(
                stringResource(R.string.app_tagline),
                color = palette.textDim.toComposeColor(), fontSize = 13.sp, textAlign = TextAlign.Center,
            )
            if (version.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                // Tap to copy, so a version string is easy to paste into a report.
                Tooltip(stringResource(R.string.copy_version)) {
                    Row(
                        Modifier.clickable { copyVersion(ctx, version) }.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(stringResource(R.string.version_n, version), color = palette.textDim.toComposeColor(), fontSize = 12.sp)
                        Spacer(Modifier.width(6.dp))
                        Icon(XnotesIcons.copy, stringResource(R.string.copy_version), tint = palette.textDim.toComposeColor(), modifier = Modifier.size(12.dp))
                    }
                }
            }

            Spacer(Modifier.height(28.dp))
            // Crédito obrigatório da licença MIT da base do app.
            Column(
                Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large)
                    .border(1.dp, palette.border.toComposeColor(), MaterialTheme.shapes.large)
                    .padding(18.dp),
            ) {
                Text(stringResource(R.string.about_credits), color = palette.text.toComposeColor(), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.about_based_on), color = palette.textDim.toComposeColor(), fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(10.dp))
                Row {
                    Text(
                        stringResource(R.string.about_xnotes_license),
                        color = palette.accent.toComposeColor(), fontSize = 13.sp, fontWeight = FontWeight.Medium,
                        modifier = Modifier.clickable { open(LICENSE_URL) },
                    )
                    Text("   ·   ", color = palette.textDim.toComposeColor(), fontSize = 13.sp)
                    Text(
                        stringResource(R.string.about_xnotes_source),
                        color = palette.accent.toComposeColor(), fontSize = 13.sp, fontWeight = FontWeight.Medium,
                        modifier = Modifier.clickable { open(REPO_URL) },
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(stringResource(R.string.about_libraries), color = palette.textDim.toComposeColor(), fontSize = 12.sp, lineHeight = 16.sp)
                Text(stringResource(R.string.ia_creditos), color = palette.textDim.toComposeColor(), fontSize = 12.sp, lineHeight = 16.sp)
            }
        }
    }
    if (picking) IconPicker(icon, onPick = { AppIcons.apply(ctx, it); icon = it }, onDismiss = { picking = false })
}

private fun copyVersion(ctx: Context, version: String) {
    runCatching {
        val clip = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clip.setPrimaryClip(ClipData.newPlainText(ctx.getString(R.string.app_name), ctx.getString(R.string.app_name) + " " + version))
        Toast.makeText(ctx, ctx.getString(R.string.version_copied), Toast.LENGTH_SHORT).show()
    }
}
