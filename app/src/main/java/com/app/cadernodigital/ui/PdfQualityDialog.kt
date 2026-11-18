package com.app.cadernodigital.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.cadernodigital.R
import com.app.cadernodigital.ui.theme.LocalPalette
import com.app.cadernodigital.ui.theme.toComposeColor

/**
 * Pergunta a qualidade antes de exportar um PDF. "Qualidade máxima" vem escolhida: texto e traços
 * em vetor e imagens sem perda. "Arquivo menor" comprime só as fotos. [onConfirm] recebe se é compacto.
 */
@Composable
fun PdfQualityDialog(onConfirm: (compact: Boolean) -> Unit, onDismiss: () -> Unit, askExtra: Boolean = false, askHidden: Boolean = false) {
    val palette = LocalPalette.current
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var compact by remember { mutableStateOf(false) }
    val remembered = remember { com.app.cadernodigital.platform.PdfQuality.rememberedExtra(ctx) }
    var extra by remember { mutableStateOf(remembered ?: true) }
    var keep by remember { mutableStateOf(remembered != null) }
    // Camadas ocultas: por padrão o PDF sai só com o que se vê.
    var hidden by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.pdf_quality_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Option(Icons.Rounded.HighQuality, stringResource(R.string.pdf_quality_best), stringResource(R.string.pdf_quality_best_sub), !compact) { compact = false }
                Option(Icons.Rounded.Compress, stringResource(R.string.pdf_quality_small), stringResource(R.string.pdf_quality_small_sub), compact) { compact = true }
                if (askExtra) {
                    // Páginas estendidas: a área extra entra ou não no PDF (e a escolha pode ficar lembrada).
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.pdf_extra_title), color = palette.text.toComposeColor(), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Text(stringResource(R.string.pdf_extra_sub), color = palette.textDim.toComposeColor(), fontSize = 12.sp)
                        }
                        androidx.compose.material3.Switch(extra, { extra = it }, colors = appSwitchColors())
                    }
                    Row(Modifier.clickable { keep = !keep }, verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.Checkbox(keep, { keep = it })
                        Text(stringResource(R.string.pdf_extra_remember), color = palette.textDim.toComposeColor(), fontSize = 13.sp)
                    }
                }
                if (askHidden) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.camadas_pdf_ocultas), color = palette.text.toComposeColor(), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Text(stringResource(R.string.camadas_pdf_ocultas_sub), color = palette.textDim.toComposeColor(), fontSize = 12.sp)
                        }
                        androidx.compose.material3.Switch(hidden, { hidden = it }, colors = appSwitchColors())
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                com.app.cadernodigital.platform.PdfQuality.includeExtra = extra
                com.app.cadernodigital.platform.PdfQuality.includeHidden = askHidden && hidden
                if (askExtra) com.app.cadernodigital.platform.PdfQuality.rememberExtra(ctx, if (keep) extra else null)
                onConfirm(compact)
            }) { Text(stringResource(R.string.pdf_quality_export)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
        containerColor = palette.menuBg.toComposeColor(),
    )
}

@Composable
private fun Option(icon: ImageVector, title: String, sub: String, selected: Boolean, onClick: () -> Unit) {
    val palette = LocalPalette.current
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape)
            .background(if (selected) palette.surface.toComposeColor() else palette.menuBg.toComposeColor())
            .border(if (selected) 2.dp else 1.dp, if (selected) palette.text.toComposeColor() else palette.border.toComposeColor(), shape)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(palette.bg.toComposeColor()), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = palette.text.toComposeColor(), modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = palette.text.toComposeColor(), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(sub, color = palette.textDim.toComposeColor(), fontSize = 12.sp)
        }
        Box(
            Modifier.size(20.dp).clip(CircleShape).border(2.dp, if (selected) palette.text.toComposeColor() else palette.border.toComposeColor(), CircleShape),
            contentAlignment = Alignment.Center,
        ) { if (selected) Box(Modifier.size(10.dp).clip(CircleShape).background(palette.text.toComposeColor())) }
    }
}
