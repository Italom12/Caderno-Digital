package com.app.cadernodigital.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AttachMoney
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FlightTakeoff
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.app.cadernodigital.R
import com.app.cadernodigital.ui.theme.LocalPalette
import com.app.cadernodigital.ui.theme.toComposeColor

/** O desenho de cada ícone de pasta. */
fun folderIconVector(name: String): ImageVector? = when (name) {
    "livro" -> Icons.Rounded.MenuBook
    "estrela" -> Icons.Rounded.Star
    "coracao" -> Icons.Rounded.Favorite
    "trabalho" -> Icons.Rounded.Work
    "escola" -> Icons.Rounded.School
    "ideia" -> Icons.Rounded.Lightbulb
    "musica" -> Icons.Rounded.MusicNote
    "casa" -> Icons.Rounded.Home
    "viagem" -> Icons.Rounded.FlightTakeoff
    "dinheiro" -> Icons.Rounded.AttachMoney
    "saude" -> Icons.Rounded.LocalHospital
    "foto" -> Icons.Rounded.PhotoCamera
    else -> null
}

/** Escolher o ícone de uma pasta (ou nenhum). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FolderIconDialog(current: String?, onPick: (String?) -> Unit, onDismiss: () -> Unit) {
    val palette = LocalPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.folder_icon_title)) },
        text = {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                com.app.cadernodigital.platform.FolderIcons.ALL.forEach { name ->
                    val on = name == current
                    Box(
                        Modifier.size(52.dp).clip(RoundedCornerShape(16.dp))
                            .background(if (on) palette.text.toComposeColor() else palette.surface.toComposeColor())
                            .border(1.dp, palette.border.toComposeColor(), RoundedCornerShape(16.dp))
                            .clickable { onPick(name) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(folderIconVector(name)!!, null, tint = if (on) palette.bg.toComposeColor() else palette.text.toComposeColor())
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
        dismissButton = { TextButton(onClick = { onPick(null) }) { Text(stringResource(R.string.folder_icon_none)) } },
    )
}

/** O ícone da pasta, num círculo de vidro no canto do cartão. */
@Composable
fun FolderIconBadge(name: String, modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    val v = folderIconVector(name) ?: return
    Box(
        modifier.size(34.dp).clip(CircleShape).background(palette.bg.toComposeColor().copy(alpha = 0.55f))
            .border(1.dp, palette.border.toComposeColor(), CircleShape),
        contentAlignment = Alignment.Center,
    ) { Icon(v, null, tint = palette.text.toComposeColor(), modifier = Modifier.size(18.dp)) }
}
