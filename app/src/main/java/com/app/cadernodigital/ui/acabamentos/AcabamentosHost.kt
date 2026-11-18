package com.app.cadernodigital.ui.acabamentos

import androidx.compose.runtime.Composable
import com.app.cadernodigital.ui.Editor

/**
 * Os diálogos dos acabamentos sobre a área da nota de [editor]: a senha ao inserir páginas de um PDF,
 * as notas adesivas soltas e a reedição de fórmulas. Um gancho só no editor para todos eles.
 */
@Composable
fun AcabamentosHost(editor: Editor) {
    com.app.cadernodigital.ui.unlock.PdfSenhaInsercaoHost(editor)
    StickyNoteDialog(editor)
}
