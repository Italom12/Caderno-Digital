package com.app.cadernodigital.ui.organizacao

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import com.app.cadernodigital.R
import com.app.cadernodigital.core.template.TemplateKind
import com.app.cadernodigital.platform.CoverBatch
import com.app.cadernodigital.ui.CoverEdit
import com.app.cadernodigital.ui.Editor
import com.app.cadernodigital.ui.NewNoteScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * "Mudar capa" de várias notas: o mesmo seletor de capas de uma nota (com a galeria, as capas
 * importadas e "Criar capa"); a escolhida vai para todas as [uris]. A nota aberta no editor recebe a
 * capa pelo próprio editor, para não ser regravada por baixo dele.
 */
@Composable
fun CoverBatchPicker(
    editor: Editor,
    uris: List<String>,
    onImportTemplate: () -> Unit,
    onTemplateFromImage: (TemplateKind) -> Unit,
    onClose: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    NewNoteScreen(
        editor = editor,
        folderName = "",
        initialName = "",
        error = null,
        busy = false,
        onImportTemplate = onImportTemplate,
        onTemplateFromImage = onTemplateFromImage,
        onCreate = { _, _ -> },
        onClose = onClose,
        coverEdit = CoverEdit(210.0 to 297.0, null) { style ->
            onClose()
            val open = editor.currentUri
            scope.launch {
                if (open != null && open in uris) editor.setCover(style)
                val r = withContext(Dispatchers.IO) { CoverBatch.apply(ctx, uris.filter { it != open }, style) }
                val done = r.done + if (open != null && open in uris) 1 else 0
                editor.message = if (r.failed == 0) ctx.resources.getQuantityString(R.plurals.org_cover_applied, done, done)
                else ctx.getString(R.string.org_cover_applied_some, done, r.failed)
                editor.refreshThumbnails()
            }
        },
    )
}
