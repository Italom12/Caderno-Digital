package com.app.cadernodigital.ui

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import com.app.cadernodigital.R

/** "Remover" de uma fonte importada, que pergunta antes (o arquivo da fonte sai do app). */
@Composable
internal fun FontRemoveButton(label: String, onRemove: () -> Unit) {
    var asking by remember { mutableStateOf(false) }
    TextButton(onClick = { asking = true }) { Text(stringResource(R.string.remove), fontSize = 12.sp) }
    if (asking) {
        AlertDialog(
            onDismissRequest = { asking = false },
            title = { Text(stringResource(R.string.font_remove_title, label)) },
            text = { Text(stringResource(R.string.font_remove_text)) },
            confirmButton = { TextButton(onClick = { asking = false; onRemove() }) { Text(stringResource(R.string.remove)) } },
            dismissButton = { TextButton(onClick = { asking = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}
