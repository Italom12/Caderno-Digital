package com.app.cadernodigital.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.app.cadernodigital.R
import com.app.cadernodigital.core.util.DocumentKind
import com.app.cadernodigital.security.AppLock
import com.app.cadernodigital.ui.apresentacao.PresentationActivity
import com.app.cadernodigital.ui.versoes.NoteVersionsDialog

/** As ferramentas da nota abertas pelo menu dela no explorador. */
internal enum class NoteTool { VERSIONS, PRESENT }

/** Cadernos (páginas) e telas infinitas têm versões e apresentação (a tela infinita por visão geral e pontos de navegação). */
internal fun isPagedNote(e: BrowseEntry): Boolean = DocumentKind.ofName(e.name).let { it == DocumentKind.NOTE || it == DocumentKind.CANVAS }

/**
 * Abre a [tool] pedida para a nota [e]. Nota bloqueada pede o desbloqueio antes (nada dela aparece
 * sem ele). [onDone] é chamado quando a ferramenta fecha (ou nem abre).
 */
@Composable
internal fun NoteToolHost(editor: Editor, e: BrowseEntry, tool: NoteTool?, onRefresh: () -> Unit, onDone: () -> Unit) {
    val ctx = LocalContext.current
    var allowed by remember(tool) { mutableStateOf(false) }
    LaunchedEffect(tool) {
        if (tool == null) return@LaunchedEffect
        val ok = !AppLock.needsUnlock(ctx, e.documentUri) || AppLock.ask(e.name)
        if (!ok) {
            editor.message = ctx.getString(if (tool == NoteTool.VERSIONS) R.string.versions_locked else R.string.present_locked)
            onDone()
            return@LaunchedEffect
        }
        if (tool == NoteTool.PRESENT) {
            PresentationActivity.start(ctx, e.documentUri, canvas = DocumentKind.ofName(e.name) == DocumentKind.CANVAS)
            onDone()
        } else allowed = true
    }
    if (tool == NoteTool.VERSIONS && allowed) {
        NoteVersionsDialog(
            noteUri = e.documentUri,
            noteName = e.name,
            treeUri = editor.browseRoot,
            parentDocId = e.parentDocId,
            onMessage = { editor.message = it },
            onRestored = onRefresh,
            onClose = onDone,
        )
    }
}
