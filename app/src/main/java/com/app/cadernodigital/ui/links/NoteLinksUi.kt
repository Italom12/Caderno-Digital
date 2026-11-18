package com.app.cadernodigital.ui.links

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.cadernodigital.R
import com.app.cadernodigital.core.geometry.Pt
import com.app.cadernodigital.core.geometry.Rect
import com.app.cadernodigital.core.history.EditLinks
import com.app.cadernodigital.core.model.LinkTarget
import com.app.cadernodigital.core.model.NoteLinks
import com.app.cadernodigital.core.model.Page
import com.app.cadernodigital.core.model.PageLink
import com.app.cadernodigital.core.model.Rgba
import com.app.cadernodigital.core.pal.Pen
import com.app.cadernodigital.core.pal.Renderer
import com.app.cadernodigital.platform.LinkDelivery
import com.app.cadernodigital.platform.LinkInbox
import kotlinx.coroutines.launch
import com.app.cadernodigital.ui.AlertDialog
import com.app.cadernodigital.ui.Editor
import com.app.cadernodigital.ui.theme.LocalPalette
import com.app.cadernodigital.ui.theme.toComposeColor
import java.lang.ref.WeakReference

/** De onde sai uma ligação que está sendo criada: a área [area] (espaço da página) da página [pageIndex]. */
class LinkSource(val editor: Editor, val pageIndex: Int, val area: Rect, val suggestedName: String)

/** Uma ligação de página esperando o destino: o usuário navega e toca em "Ligar aqui". */
class ArmedLink(
    val noteUuid: String,
    val noteUri: String,
    val noteTitle: String,
    val pageId: String,
    val pageIndex: Int,
    val area: Rect,
    val name: String,
)

/** O cartão aberto ao tocar num ponto de ligação: as ligações daquele lugar. */
class LinkCard(val editor: Editor, val pageIndex: Int, val links: List<PageLink>, val at: Pt)

/** Uma ligação aberta para trocar o nome e a cor. */
class LinkEditing(val editor: Editor, val link: PageLink)

/** Para onde o botão "Voltar" leva depois de seguir uma ligação. */
class BackStep(val noteUuid: String, val noteUri: String?, val pageIndex: Int)

/** Um salto pedido para quando a nota [noteUuid] terminar de abrir. */
private class Jump(val noteUuid: String, val pageId: String?, val pageIndex: Int)

/**
 * Os pontos de ligação dentro das notas de páginas: criar a partir de uma seleção, ligar a uma página
 * (desta ou de outra nota, nos dois sentidos) ou a um site, desenhar os marcadores, seguir com um toque
 * e voltar. O estado vale para as duas metades da tela dividida.
 */
object LinksUi {
    var creating by mutableStateOf<LinkSource?>(null)
    var armed by mutableStateOf<ArmedLink?>(null)
    var card by mutableStateOf<LinkCard?>(null)
    var back by mutableStateOf<BackStep?>(null)
    var panel by mutableStateOf<Editor?>(null)
    var editing by mutableStateOf<LinkEditing?>(null)
    private var jump: Jump? = null
    private val editors = ArrayList<WeakReference<Editor>>()

    /** Liga os ganchos do toque e do desenho no [editor] (uma vez por editor). */
    fun install(editor: Editor) {
        editors.removeAll { it.get() == null }
        if (editors.none { it.get() === editor }) editors += WeakReference(editor)
        // As notas adesivas soltas usam os mesmos ganchos (toque e desenho por cima da página).
        editor.controller.onPageLinkTap = { page, local, viewport ->
            com.app.cadernodigital.ui.acabamentos.StickyNotesUi.onTap(editor, page, viewport) || onTap(editor, page, local, viewport)
        }
        editor.controller.drawPageLinks = { r ->
            draw(editor, r)
            com.app.cadernodigital.ui.acabamentos.StickyNotesUi.draw(editor, r)
        }
    }

    // --- criar ---

    /** Começa uma ligação a partir da seleção do laço. */
    fun startFromSelection(editor: Editor) {
        val items = editor.controller.selectedItems()
        val first = items.firstOrNull()
        editor.dismissSelectionMenu()
        if (first == null) {
            editor.message = editor.appCtx.getString(R.string.link_no_selection)
            return
        }
        val pages = editor.state.document.pages
        val index = pages.indexOfFirst { p -> p.items.any { it === first } }.takeIf { it >= 0 } ?: return
        var box: Rect? = null
        for (it in items) if (pages[index].items.any { x -> x === it }) box = box?.union(it.bounds()) ?: it.bounds()
        val name = items.filterIsInstance<com.app.cadernodigital.core.model.TextItem>().joinToString(" ") { it.text }.trim().take(40)
        creating = LinkSource(editor, index, box ?: return, name)
    }

    /** Começa uma ligação a partir do texto selecionado no PDF (a caixa do menu, na tela). */
    fun startFromPdfText(editor: Editor) {
        val rect = editor.pdfTextMenu ?: return
        val state = editor.state
        val a = state.viewportToContent(Pt(rect.left, rect.top))
        val b = state.viewportToContent(Pt(rect.right, rect.bottom))
        val content = Rect(minOf(a.x, b.x), minOf(a.y, b.y), kotlin.math.abs(b.x - a.x), kotlin.math.abs(b.y - a.y))
        val index = state.pageIndexAtContent(content.center) ?: return
        val area = state.toPageSpaceRect(index, content)
        editor.dismissPdfTextMenu()
        creating = LinkSource(editor, index, area, "")
    }

    /** Guarda um link para site na área de [src]. */
    fun saveSite(src: LinkSource, url: String, name: String) {
        val page = src.editor.state.document.pages.getOrNull(src.pageIndex) ?: return
        val link = PageLink(PageLink.newId(), src.area, LinkTarget.Site(url), name.trim(), null, false, null, System.currentTimeMillis())
        src.editor.applyMarkupEdit(EditLinks.of(mapOf(page to page.links + link)))
        src.editor.message = src.editor.appCtx.getString(R.string.link_site_done)
        creating = null
    }

    /** Arma a ligação de página de [src]: agora o usuário navega até o destino. */
    fun arm(src: LinkSource, name: String) {
        val e = src.editor
        val page = e.state.document.pages.getOrNull(src.pageIndex) ?: return
        val hadId = page.linkId != null
        val id = NoteLinks.pageIdOf(page)
        if (!hadId) e.state.document.dirty = true
        armed = ArmedLink(e.state.document.uuid, e.currentUri ?: "", e.title, id, src.pageIndex, src.area, name.trim())
        creating = null
    }

    /** "Ligar aqui": liga a ligação armada à página que está na tela de [editor]. */
    fun linkHere(editor: Editor) {
        val a = armed ?: return
        armed = null
        val doc = editor.state.document
        if (doc.pages.isEmpty()) return
        val qIndex = editor.state.currentPageIndex().coerceIn(0, doc.pages.lastIndex)
        val target = doc.pages[qIndex]
        val now = System.currentTimeMillis()
        if (doc.uuid == a.noteUuid) {
            val srcIndex = NoteLinks.indexOf(doc, a.pageId).takeIf { it >= 0 } ?: a.pageIndex.coerceIn(0, doc.pages.lastIndex)
            val source = doc.pages[srcIndex]
            val (go, backLink) = NoteLinks.pairHere(NoteLinks.pageIdOf(source), a.area, NoteLinks.pageIdOf(target), a.name, null, now)
            val after = LinkedHashMap<Page, List<PageLink>>()
            after[source] = source.links + go
            after[target] = (after[target] ?: target.links) + backLink
            editor.applyMarkupEdit(EditLinks.of(after))
            editor.message = editor.appCtx.getString(R.string.link_done)
            return
        }
        // Entre notas: a volta entra aqui agora; a ida vai para a outra nota (aberta ao lado, ou quando abrir).
        val goId = PageLink.newId()
        val backId = PageLink.newId()
        val qId = NoteLinks.pageIdOf(target)
        val backLink = PageLink(backId, null, LinkTarget.Note(a.noteUuid, a.noteUri, a.noteTitle, a.pageId, a.pageIndex), a.name, null, true, goId, now)
        editor.applyMarkupEdit(EditLinks.of(mapOf(target to target.links + backLink)))
        val go = PageLink(goId, a.area, LinkTarget.Note(doc.uuid, editor.currentUri ?: "", editor.title, qId, qIndex), a.name, null, false, backId, now)
        val open = liveEditors().firstOrNull { it !== editor && it.noteOpen && it.state.document.uuid == a.noteUuid }
        if (open != null) {
            val d = open.state.document
            val src = d.pages.getOrNull(NoteLinks.indexOf(d, a.pageId).takeIf { it >= 0 } ?: a.pageIndex.coerceIn(0, (d.pages.size - 1).coerceAtLeast(0)))
            if (src != null) open.applyMarkupEdit(EditLinks.of(mapOf(src to src.links + go)))
            editor.message = editor.appCtx.getString(R.string.link_done)
        } else {
            // Fica guardada como reserva e, em seguida, é gravada direto no arquivo da outra nota.
            LinkInbox.put(editor.appCtx, a.noteUuid, a.pageId, a.pageIndex, go)
            editor.message = editor.appCtx.getString(R.string.link_done)
            deliverLater(editor, a, go)
        }
    }

    /**
     * Grava [go] direto no arquivo da nota de [a], que não está aberta, depois que as gravações em curso
     * terminam (a troca de aba salva a nota que saiu). Se não der, a ponta entra quando a nota abrir.
     */
    private fun deliverLater(editor: Editor, a: ArmedLink, go: PageLink) {
        val ctx = editor.appCtx
        scope.launch {
            var waited = 0
            while (waited < 15_000 && liveEditors().any { it.savingNote }) {
                kotlinx.coroutines.delay(200)
                waited += 200
            }
            kotlinx.coroutines.delay(400)
            // A nota pode ter sido aberta nesse meio tempo: aí quem entrega é a abertura.
            if (liveEditors().any { it.noteOpen && it.state.document.uuid == a.noteUuid }) return@launch
            val ok = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                LinkDelivery.deliver(ctx, a.noteUuid, a.noteUri, a.pageId, a.pageIndex, go)
            }
            if (ok) LinkInbox.remove(ctx, a.noteUuid, go.uuid)
            else editor.message = ctx.getString(R.string.link_done_other)
        }
    }

    private val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Main)

    /** Põe na nota aberta em [editor] as pontas que esperavam por ela, e faz o salto pedido para ela. */
    fun onNoteOpened(editor: Editor) {
        val doc = editor.state.document
        if (doc.pages.isEmpty()) return
        val waiting = runCatching { LinkInbox.take(editor.appCtx, doc.uuid) }.getOrDefault(emptyList())
        if (waiting.isNotEmpty()) {
            val after = LinkedHashMap<Page, List<PageLink>>()
            for (w in waiting) {
                val i = NoteLinks.indexOf(doc, w.pageId).takeIf { it >= 0 } ?: w.pageIndex.coerceIn(0, doc.pages.lastIndex)
                val p = doc.pages[i]
                // A ponta pode já ter sido entregue direto no arquivo: não entra duas vezes.
                if (doc.pages.any { pg -> pg.links.any { it.uuid == w.link.uuid } }) continue
                if (w.pageId != null && p.linkId == null) p.linkId = w.pageId
                after[p] = (after[p] ?: p.links) + w.link
            }
            if (after.isNotEmpty()) editor.applyMarkupEdit(EditLinks.of(after))
        }
        val j = jump
        if (j != null && j.noteUuid == doc.uuid) {
            jump = null
            val i = NoteLinks.indexOf(doc, j.pageId).takeIf { it >= 0 } ?: j.pageIndex.coerceIn(0, doc.pages.lastIndex)
            editor.goToPage(i)
        }
    }

    // --- tocar e seguir ---

    private fun onTap(editor: Editor, pageIndex: Int, local: Pt, viewport: Pt): Boolean {
        val page = editor.state.document.pages.getOrNull(pageIndex) ?: return false
        if (page.links.isEmpty()) return false
        val dp = editor.state.devicePxPerDp
        val backs = NoteLinks.backs(page)
        val tr = backTopRight(editor, pageIndex)
        if (tr != null) {
            val hit = backs.withIndex().filter { (slot, _) -> NoteLinks.backMarker(tr, slot, dp).distanceTo(viewport) <= NoteLinks.MARKER_TOUCH_DP * dp }
            if (hit.isNotEmpty()) {
                card = LinkCard(editor, pageIndex, hit.map { it.value }, viewport)
                return true
            }
        }
        val slop = 6.0 * dp / editor.state.zoom
        val hits = NoteLinks.hits(page, local, slop)
        if (hits.isEmpty()) return false
        // Uma só ligação para um site ou página abre direto; várias no mesmo lugar abrem o cartão.
        if (hits.size == 1) follow(editor, pageIndex, hits[0]) else card = LinkCard(editor, pageIndex, hits, viewport)
        return true
    }

    /** Segue [link], que está na página [fromIndex] de [editor]. */
    fun follow(editor: Editor, fromIndex: Int, link: PageLink) {
        card = null
        panel = null
        val doc = editor.state.document
        when (val t = link.target) {
            is LinkTarget.Site -> openSite(editor, t.url)
            is LinkTarget.Here -> {
                val i = NoteLinks.indexOf(doc, t.pageId)
                if (i < 0) {
                    editor.message = editor.appCtx.getString(R.string.link_broken)
                    return
                }
                back = BackStep(doc.uuid, editor.currentUri, fromIndex)
                editor.goToPage(i)
            }
            is LinkTarget.Note -> {
                val here = doc.uuid == t.noteUuid || editor.currentUri?.let { editor.isSameDocument(it, t.noteUri) } == true
                back = BackStep(doc.uuid, editor.currentUri, fromIndex)
                if (here) {
                    val i = NoteLinks.indexOf(doc, t.pageId).takeIf { it >= 0 } ?: t.pageIndex.coerceIn(0, (doc.pages.size - 1).coerceAtLeast(0))
                    editor.goToPage(i)
                } else {
                    jump = Jump(t.noteUuid, t.pageId, t.pageIndex)
                    openNote(editor, t.noteUri)
                }
            }
        }
    }

    /** Volta para onde estava antes de seguir a última ligação. */
    fun goBack(editor: Editor) {
        val b = back ?: return
        back = null
        if (editor.state.document.uuid == b.noteUuid) {
            editor.goToPage(b.pageIndex.coerceIn(0, (editor.state.document.pages.size - 1).coerceAtLeast(0)))
            return
        }
        val uri = b.noteUri ?: return
        jump = Jump(b.noteUuid, null, b.pageIndex)
        openNote(editor, uri)
    }

    private fun openNote(editor: Editor, uri: String) {
        val opener = editor.onSwitchTab ?: liveEditors().firstNotNullOfOrNull { it.onSwitchTab }
        if (opener == null || uri.isBlank()) {
            jump = null
            editor.message = editor.appCtx.getString(R.string.link_open_failed)
            return
        }
        opener(uri)
    }

    private fun openSite(editor: Editor, url: String) {
        val ok = runCatching {
            editor.appCtx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.isSuccess
        if (!ok) editor.message = editor.appCtx.getString(R.string.link_open_failed)
    }

    /** Remove [link] da página [pageIndex] e, se for entre páginas desta nota, a outra ponta também (desfazível). */
    fun remove(editor: Editor, pageIndex: Int, link: PageLink) {
        card = null
        val doc = editor.state.document
        val gone = NoteLinks.withPair(link)
        val after = LinkedHashMap<Page, List<PageLink>>()
        for (p in doc.pages) if (p.links.any { it.uuid in gone }) after[p] = NoteLinks.without(p.links, gone)
        if (after.isEmpty()) return
        editor.applyMarkupEdit(EditLinks.of(after))
        editor.message = editor.appCtx.getString(R.string.link_removed)
    }

    /** Troca o nome e a cor de [link] e da outra ponta dela nesta nota (desfazível). */
    fun restyle(editor: Editor, link: PageLink, name: String, color: Rgba?) {
        editing = null
        val doc = editor.state.document
        val ids = NoteLinks.withPair(link)
        val now = System.currentTimeMillis()
        val after = LinkedHashMap<Page, List<PageLink>>()
        for (p in doc.pages) if (p.links.any { it.uuid in ids }) after[p] = com.app.cadernodigital.core.model.PageLinkEdit.restyled(p.links, ids, name, color, now)
        if (after.isEmpty()) return
        editor.applyMarkupEdit(EditLinks.of(after))
        editor.message = editor.appCtx.getString(R.string.acab_link_edited)
    }

    // --- desenhar ---

    private fun backTopRight(editor: Editor, pageIndex: Int): Pt? {
        val pr = editor.state.pageRects.getOrNull(pageIndex) ?: return null
        return editor.state.contentToViewport(Pt(pr.right, pr.top))
    }

    /** Os marcadores das ligações nas páginas à vista, em px da tela, por cima de tudo. */
    private fun draw(editor: Editor, r: Renderer) {
        val state = editor.state
        val doc = state.document
        val dp = state.devicePxPerDp
        val view = state.visibleContentRect()
        for (i in state.drawablePageRange()) {
            val pr = state.pageRects.getOrNull(i) ?: continue
            if (!pr.intersects(view)) continue
            val page = doc.pages.getOrNull(i) ?: continue
            if (page.links.isEmpty()) continue
            var slot = 0
            val tr = state.contentToViewport(Pt(pr.right, pr.top))
            for (l in page.links) {
                val c = if (NoteLinks.isBroken(doc, l)) GREY else (l.color ?: NoteLinks.DEFAULT_COLOR)
                val area = l.area
                if (area == null) {
                    val m = NoteLinks.backMarker(tr, slot++, dp)
                    r.fillCircle(m, NoteLinks.MARKER_RADIUS_DP * dp, c)
                    r.fillCircle(m, NoteLinks.MARKER_RADIUS_DP * 0.42 * dp, Rgba(255, 255, 255))
                    continue
                }
                val box = state.fromPageSpaceRect(i, area)
                val a = state.contentToViewport(Pt(box.left, box.top))
                val b = state.contentToViewport(Pt(box.right, box.bottom))
                val vr = Rect(minOf(a.x, b.x), minOf(a.y, b.y), kotlin.math.abs(b.x - a.x), kotlin.math.abs(b.y - a.y)).outset(3 * dp)
                r.fillRect(vr, c.withAlpha(26))
                r.strokeRect(vr, Pen(c.withAlpha(150), 1.5 * dp, dashed = l.target !is LinkTarget.Site))
                r.fillCircle(Pt(vr.left, vr.top), 4.5 * dp, c)
            }
        }
    }

    private fun liveEditors(): List<Editor> = editors.mapNotNull { it.get() }

    /** O que a linha do cartão diz sobre o destino de [link]. */
    fun describe(editor: Editor, link: PageLink): String {
        val ctx = editor.appCtx
        val doc = editor.state.document
        val dest = when (val t = link.target) {
            is LinkTarget.Site -> t.url
            is LinkTarget.Here -> NoteLinks.indexOf(doc, t.pageId).let { if (it < 0) ctx.getString(R.string.link_broken) else ctx.getString(R.string.link_page_n, it + 1) }
            is LinkTarget.Note -> ctx.getString(R.string.link_note_page, t.noteTitle, t.pageIndex + 1)
        }
        return if (link.back) ctx.getString(R.string.link_back_from, dest) else dest
    }

    private val GREY = Rgba(150, 150, 150)
}

/** Os diálogos, o cartão, a faixa "Ligar aqui" e o botão "Voltar" dos pontos de ligação, sobre a área da nota de [editor]. */
@Composable
fun LinksHost(editor: Editor) {
    LaunchedEffect(editor) { LinksUi.install(editor) }
    // A nota terminou de abrir (ou trocou): entram as pontas pendentes e o salto pedido.
    LaunchedEffect(editor.noteOpen, editor.title, editor.pageCount) {
        if (editor.noteOpen && !editor.canvasOpen) {
            kotlinx.coroutines.delay(300)
            LinksUi.onNoteOpened(editor)
        }
    }
    if (!editor.noteOpen || editor.canvasOpen) return
    LinksUi.creating?.takeIf { it.editor === editor }?.let { CreateDialog(it) }
    LinksUi.card?.takeIf { it.editor === editor }?.let { LinkCardPopup(it) }
    if (LinksUi.panel === editor) LinksPanel(editor)
    LinksUi.editing?.takeIf { it.editor === editor }?.let { EditLinkDialog(it) }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Column(Modifier.padding(bottom = 96.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (LinksUi.armed != null) ArmedBar(editor)
            if (LinksUi.back != null && LinksUi.armed == null) BackPill(editor)
        }
    }
}

@Composable
private fun Pill(content: @Composable () -> Unit) {
    val palette = LocalPalette.current
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(palette.menuBg.toComposeColor())
            .border(1.dp, palette.border.toComposeColor(), RoundedCornerShape(50)).padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) { content() }
}

@Composable
private fun ArmedBar(editor: Editor) {
    val palette = LocalPalette.current
    Pill {
        Icon(Icons.Rounded.Link, null, tint = palette.text.toComposeColor(), modifier = Modifier.padding(start = 8.dp).size(18.dp))
        Text(
            stringResource(R.string.link_armed), color = palette.text.toComposeColor(), fontSize = 13.sp,
            modifier = Modifier.padding(horizontal = 10.dp).widthIn(max = 360.dp),
        )
        TextButton(onClick = { LinksUi.linkHere(editor) }) { Text(stringResource(R.string.link_here), fontWeight = FontWeight.SemiBold) }
        TextButton(onClick = { LinksUi.armed = null }) { Text(stringResource(R.string.link_cancel), color = palette.textDim.toComposeColor()) }
    }
}

@Composable
private fun BackPill(editor: Editor) {
    val palette = LocalPalette.current
    Pill {
        Row(Modifier.clip(RoundedCornerShape(50)).clickable { LinksUi.goBack(editor) }.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Rounded.Undo, null, tint = palette.text.toComposeColor(), modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.link_back), color = palette.text.toComposeColor(), fontSize = 14.sp, fontWeight = FontWeight.Medium)
        }
        Box(Modifier.size(36.dp).clip(CircleShape).clickable { LinksUi.back = null }, contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Close, stringResource(R.string.link_close), tint = palette.textDim.toComposeColor(), modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun CreateDialog(src: LinkSource) {
    val palette = LocalPalette.current
    var name by remember(src) { mutableStateOf(src.suggestedName) }
    var site by remember(src) { mutableStateOf(false) }
    var url by remember(src) { mutableStateOf("") }
    var bad by remember(src) { mutableStateOf(false) }
    val close = { LinksUi.creating = null }
    AlertDialog(
        onDismissRequest = close,
        title = { Text(stringResource(R.string.link_create_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.link_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Option(Icons.Rounded.Link, stringResource(R.string.link_to_page), stringResource(R.string.link_to_page_sub), selected = !site) { site = false }
                Option(Icons.Rounded.Language, stringResource(R.string.link_to_site), null, selected = site) { site = true }
                if (site) {
                    OutlinedTextField(
                        url, { url = it; bad = false }, label = { Text(stringResource(R.string.link_url)) }, singleLine = true,
                        isError = bad, modifier = Modifier.fillMaxWidth(),
                    )
                    if (bad) Text(stringResource(R.string.link_url_invalid), color = androidx.compose.ui.graphics.Color(0xFFD33F3F), fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (site) {
                    val ok = NoteLinks.normalizeUrl(url)
                    if (ok == null) bad = true else LinksUi.saveSite(src, ok, name)
                } else {
                    LinksUi.arm(src, name)
                }
            }) { Text(stringResource(if (site) R.string.link_save else R.string.link_pick_dest)) }
        },
        dismissButton = { TextButton(onClick = close) { Text(stringResource(R.string.link_cancel), color = palette.textDim.toComposeColor()) } },
    )
}

@Composable
private fun Option(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, sub: String?, selected: Boolean, onClick: () -> Unit) {
    val palette = LocalPalette.current
    val edge = if (selected) palette.text else palette.border
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).border(if (selected) 1.5.dp else 1.dp, edge.toComposeColor(), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = palette.text.toComposeColor(), modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Column {
            Text(label, color = palette.text.toComposeColor(), fontSize = 15.sp, fontWeight = FontWeight.Medium)
            if (sub != null) Text(sub, color = palette.textDim.toComposeColor(), fontSize = 12.sp)
        }
    }
}

@Composable
private fun LinkCardPopup(c: LinkCard) {
    val palette = LocalPalette.current
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { LinksUi.card = null } }) {
        val wPx = with(density) { 300.dp.toPx() }
        val maxX = with(density) { maxWidth.toPx() } - wPx - with(density) { 8.dp.toPx() }
        val x = (c.at.x.toFloat() - wPx / 2f).coerceIn(with(density) { 8.dp.toPx() }, maxX.coerceAtLeast(0f))
        val y = c.at.y.toFloat() + with(density) { 16.dp.toPx() }
        Column(
            Modifier.offset(with(density) { x.toDp() }, with(density) { y.toDp() }).width(300.dp).heightIn(max = 320.dp)
                .clip(RoundedCornerShape(20.dp)).background(palette.menuBg.toComposeColor())
                .border(1.dp, palette.border.toComposeColor(), RoundedCornerShape(20.dp))
                .pointerInput(Unit) { detectTapGestures { } }
                .verticalScroll(rememberScrollState()).padding(vertical = 6.dp),
        ) {
            Text(stringResource(R.string.link_card_title), color = palette.textDim.toComposeColor(), fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
            for (l in c.links) LinkRow(c.editor, c.pageIndex, l)
        }
    }
}

@Composable
private fun LinkRow(editor: Editor, pageIndex: Int, l: PageLink, extra: String? = null) {
    val palette = LocalPalette.current
    val broken = NoteLinks.isBroken(editor.state.document, l)
    val color = if (broken) Rgba(150, 150, 150) else (l.color ?: NoteLinks.DEFAULT_COLOR)
    Row(Modifier.fillMaxWidth().clickable { LinksUi.follow(editor, pageIndex, l) }.padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(color.toComposeColor()))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(l.name.ifBlank { stringResource(R.string.link_unnamed) }, color = palette.text.toComposeColor(), fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(listOfNotNull(extra, LinksUi.describe(editor, l)).joinToString(" · "), color = palette.textDim.toComposeColor(), fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Box(Modifier.size(40.dp).clip(CircleShape).clickable { LinksUi.card = null; LinksUi.editing = LinkEditing(editor, l) }, contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Edit, stringResource(R.string.acab_link_edit), tint = palette.textDim.toComposeColor(), modifier = Modifier.size(18.dp))
        }
        Box(Modifier.size(40.dp).clip(CircleShape).clickable { LinksUi.remove(editor, pageIndex, l) }, contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Delete, stringResource(R.string.link_remove), tint = palette.textDim.toComposeColor(), modifier = Modifier.size(18.dp))
        }
    }
}

/** O painel "Ligações": todas as ligações da nota, página por página. */
@Composable
private fun LinksPanel(editor: Editor) {
    val palette = LocalPalette.current
    val close = { LinksUi.panel = null }
    val pages = editor.state.document.pages
    AlertDialog(
        onDismissRequest = close,
        title = { Text(stringResource(R.string.link_panel)) },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                var any = false
                pages.forEachIndexed { i, p ->
                    for (l in p.links) {
                        any = true
                        LinkRow(editor, i, l, extra = stringResource(R.string.link_from_page, i + 1))
                    }
                }
                if (!any) Text(stringResource(R.string.link_panel_empty), color = palette.textDim.toComposeColor())
            }
        },
        confirmButton = { TextButton(onClick = close) { Text(stringResource(R.string.link_close)) } },
    )
}

/** Trocar o nome e a cor de uma ligação já criada. */
@Composable
private fun EditLinkDialog(e: LinkEditing) {
    val palette = LocalPalette.current
    var name by remember(e) { mutableStateOf(e.link.name) }
    var color by remember(e) { mutableStateOf(e.link.color) }
    val close = { LinksUi.editing = null }
    AlertDialog(
        onDismissRequest = close,
        title = { Text(stringResource(R.string.acab_link_edit)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.link_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text(stringResource(R.string.acab_link_color), color = palette.textDim.toComposeColor(), fontSize = 12.sp)
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (c in com.app.cadernodigital.core.model.PageLinkEdit.COLORS) {
                        val on = c == color
                        Box(
                            Modifier.size(28.dp).clip(CircleShape).background((c ?: NoteLinks.DEFAULT_COLOR).toComposeColor())
                                .border(if (on) 2.5.dp else 0.dp, palette.text.toComposeColor(), CircleShape)
                                .clickable { color = c },
                        )
                    }
                }
                if (e.link.target is LinkTarget.Note) {
                    Text(stringResource(R.string.acab_link_edit_other_note), color = palette.textDim.toComposeColor(), fontSize = 12.sp)
                }
            }
        },
        confirmButton = { TextButton(onClick = { LinksUi.restyle(e.editor, e.link, name, color) }) { Text(stringResource(R.string.link_save)) } },
        dismissButton = { TextButton(onClick = close) { Text(stringResource(R.string.link_cancel), color = palette.textDim.toComposeColor()) } },
    )
}
