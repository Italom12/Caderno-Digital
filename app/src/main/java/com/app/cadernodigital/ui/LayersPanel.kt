package com.app.cadernodigital.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.app.cadernodigital.R
import com.app.cadernodigital.core.history.PageLayersEdit
import com.app.cadernodigital.core.model.CanvasItem
import com.app.cadernodigital.core.model.Layering
import com.app.cadernodigital.core.model.Page
import com.app.cadernodigital.core.model.PageLayer
import com.app.cadernodigital.ui.theme.LocalPalette
import com.app.cadernodigital.ui.theme.toComposeColor
import kotlin.math.roundToInt

/**
 * Camadas por página (especificação 5.5): o painel flutuante, o "Mover para a camada…" do laço e as
 * confirmações. A regra mora em [Layering]; aqui cada ação vira um passo de desfazer
 * ([PageLayersEdit]) e a nota é repintada por [Editor.applyLayerEdit].
 */
object LayersUi {
    /** O editor com o painel aberto, ou null. */
    var panel by mutableStateOf<Editor?>(null)

    /** O editor cujo "Mover para a camada…" está aberto, com os itens e a página deles. */
    var moving by mutableStateOf<MoveRequest?>(null)

    /** Mexe quando a camada ativa muda (isso não é um passo de desfazer, então não passa pelo editor). */
    var version by mutableIntStateOf(0)

    class MoveRequest(val editor: Editor, val page: Page, val items: List<CanvasItem>)

    fun open(editor: Editor) {
        panel = editor
    }

    /** Faz [edit] na página como um passo de desfazer; devolve false quando nada mudou. */
    fun edit(editor: Editor, page: Page, edit: () -> Unit): Boolean {
        val cmd = PageLayersEdit.record(page, edit) ?: return false
        editor.applyLayerEdit(cmd)
        return true
    }

    /** Começa "Mover para a camada…" com a seleção do laço. */
    fun moveSelection(editor: Editor) {
        val items = editor.controller.selectedItems()
        editor.dismissSelectionMenu()
        if (items.isEmpty()) return
        val pages = editor.state.document.pages
        val on = pages.filter { p -> items.any { item -> p.items.any { it === item } } }
        val page = on.singleOrNull()
        if (page == null) {
            editor.message = editor.appCtx.getString(R.string.camadas_mover_uma_pagina)
            return
        }
        moving = MoveRequest(editor, page, items)
    }

    /** O nome de uma camada nova: "Camada N", o primeiro N livre. */
    fun freshName(page: Page, pattern: (Int) -> String): String {
        val used = page.layers.map { it.name }.toSet()
        var n = page.layers.size.coerceAtLeast(1) + 1
        while (pattern(n) in used) n++
        return pattern(n)
    }
}

/** O painel e os diálogos das camadas do [editor]; fica sobre a tela da nota. */
@Composable
fun LayersHost(editor: Editor) {
    androidx.compose.runtime.LaunchedEffect(editor) {
        editor.controller.onHiddenLayersBlock = { editor.message = editor.appCtx.getString(R.string.camadas_espaco_bloqueado) }
    }
    if (LayersUi.panel === editor) LayersPanel(editor)
    LayersUi.moving?.takeIf { it.editor === editor }?.let { MoveToLayerDialog(it) }
}

@Composable
private fun LayersPanel(editor: Editor) {
    val palette = LocalPalette.current
    // Lidos para recompor quando a nota, a página em vista ou a camada ativa mudam.
    @Suppress("UNUSED_VARIABLE") val v = editor.contentVersion + LayersUi.version
    val pageIndex = editor.pageIndex.coerceIn(0, (editor.state.document.pages.size - 1).coerceAtLeast(0))
    val page = editor.state.document.pages.getOrNull(pageIndex) ?: return
    val baseName = stringResource(R.string.camadas_nome_padrao, 1)
    val nameOf: (Int) -> String = { n -> editor.appCtx.getString(R.string.camadas_nome_padrao, n) }
    // Sem camadas a página mostra a sua camada única, de base, que passa a existir na primeira edição.
    val layers = page.layers.ifEmpty { listOf(PageLayer("", baseName, lastModifiedAt = 0L)) }
    val active = Layering.target(page)?.uuid ?: ""
    var renaming by remember { mutableStateOf<PageLayer?>(null) }
    var deleting by remember { mutableStateOf<PageLayer?>(null) }

    fun ensure(): Unit = run { Layering.ensureLayers(page, baseName) }
    fun idOf(l: PageLayer): String = l.uuid.ifEmpty { page.layers.firstOrNull()?.uuid.orEmpty() }

    Box(Modifier.fillMaxSize().padding(top = 72.dp, end = 12.dp), contentAlignment = Alignment.TopEnd) {
        val shape = RoundedCornerShape(24.dp)
        Column(
            Modifier.width(300.dp).clip(shape)
                .background(palette.menuBg.toComposeColor())
                .border(1.dp, palette.border.toComposeColor(), shape)
                .padding(vertical = 10.dp),
        ) {
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Layers, null, tint = palette.text.toComposeColor(), modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.camadas), color = palette.text.toComposeColor(), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text(stringResource(R.string.camadas_da_pagina, pageIndex + 1), color = palette.textDim.toComposeColor(), fontSize = 12.sp)
                }
                IconButton(onClick = { LayersUi.panel = null }) {
                    Icon(Icons.Rounded.Close, stringResource(R.string.cancel), tint = palette.textDim.toComposeColor())
                }
            }
            if (page.layers.size <= 1) {
                Text(
                    stringResource(R.string.camadas_dica),
                    color = palette.textDim.toComposeColor(), fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
            } else {
                Text(
                    stringResource(R.string.camadas_ordem_dica),
                    color = palette.textDim.toComposeColor(), fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
            HorizontalDivider(color = palette.border.toComposeColor(), modifier = Modifier.padding(vertical = 6.dp))

            // De cima para baixo, como aparecem na página: a primeira linha é a camada de cima.
            val shown = layers.asReversed()
            val rowHeight = 60.dp
            val rowPx = with(LocalDensity.current) { rowHeight.toPx() }
            var dragging by remember { mutableStateOf<String?>(null) }
            var dragY by remember { mutableFloatStateOf(0f) }
            Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                shown.forEachIndexed { row, layer ->
                    val isDragged = dragging == layer.uuid && layer.uuid.isNotEmpty()
                    val lift by animateFloatAsState(if (isDragged) 1.03f else 1f, spring(), label = "camada")
                    LayerRow(
                        page = page,
                        layer = layer,
                        isActive = layer.uuid == active || (layer.uuid.isEmpty()),
                        canReorder = layers.size > 1,
                        height = rowHeight,
                        modifier = Modifier
                            .zIndex(if (isDragged) 1f else 0f)
                            .graphicsLayer {
                                translationY = if (isDragged) dragY else 0f
                                scaleX = lift
                                scaleY = lift
                            },
                        dragHandle = Modifier.pointerInput(layer.uuid, row, layers.size) {
                            detectDragGestures(
                                onDragStart = { dragging = layer.uuid; dragY = 0f },
                                onDrag = { change, amount -> change.consume(); dragY += amount.y },
                                onDragEnd = {
                                    val to = (row + (dragY / rowPx).roundToInt()).coerceIn(0, shown.size - 1)
                                    val last = layers.size - 1
                                    if (to != row) LayersUi.edit(editor, page) { Layering.move(page, last - row, last - to) }
                                    dragging = null
                                    dragY = 0f
                                },
                                onDragCancel = { dragging = null; dragY = 0f },
                            )
                        },
                        onActivate = {
                            if (layer.uuid.isNotEmpty() && layer.visible && !layer.locked) {
                                page.activeLayer = layer.uuid
                                LayersUi.version++
                            }
                        },
                        onToggleVisible = {
                            LayersUi.edit(editor, page) {
                                ensure()
                                if (!Layering.setVisible(page, idOf(layer), !layer.visible)) {
                                    editor.message = editor.appCtx.getString(R.string.camadas_ultima_visivel)
                                }
                            }
                        },
                        onToggleLock = { LayersUi.edit(editor, page) { ensure(); Layering.setLocked(page, idOf(layer), !layer.locked) } },
                        onRename = { renaming = layer },
                        onMove = { up ->
                            val i = layers.indexOf(layer)
                            val to = if (up) i + 1 else i - 1
                            if (to in layers.indices) LayersUi.edit(editor, page) { Layering.move(page, i, to) }
                        },
                        canMoveUp = layers.indexOf(layer) < layers.size - 1,
                        canMoveDown = layers.indexOf(layer) > 0,
                        onDelete = {
                            if (page.layers.size < 2) editor.message = editor.appCtx.getString(R.string.camadas_unica) else deleting = layer
                        },
                    )
                }
            }
            HorizontalDivider(color = palette.border.toComposeColor(), modifier = Modifier.padding(vertical = 6.dp))
            Row(
                Modifier.padding(horizontal = 12.dp).clip(RoundedCornerShape(50))
                    .background(palette.surface.toComposeColor())
                    .border(1.dp, palette.border.toComposeColor(), RoundedCornerShape(50))
                    .clickable(role = Role.Button) {
                        LayersUi.edit(editor, page) {
                            ensure()
                            Layering.addLayer(page, LayersUi.freshName(page, nameOf), baseName)
                        }
                    }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Add, null, tint = palette.text.toComposeColor(), modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.camadas_nova), color = palette.text.toComposeColor(), fontSize = 14.sp, fontWeight = FontWeight.Medium)
            }
        }
    }

    renaming?.let { layer ->
        var text by remember(layer.uuid) { mutableStateOf(layer.name) }
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text(stringResource(R.string.camadas_renomear_titulo)) },
            text = { OutlinedTextField(value = text, onValueChange = { text = it }, singleLine = true) },
            confirmButton = {
                TextButton(enabled = text.isNotBlank(), onClick = {
                    LayersUi.edit(editor, page) {
                        ensure()
                        Layering.rename(page, idOf(layer), text.trim())
                    }
                    renaming = null
                }) { Text(stringResource(R.string.camadas_salvar)) }
            },
            dismissButton = { TextButton(onClick = { renaming = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }

    deleting?.let { layer ->
        val heir = Layering.heir(page, layer.uuid)
        val count = Layering.count(page, layer.uuid)
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.camadas_apagar_titulo, layer.name)) },
            text = {
                Text(
                    if (count == 0 || heir == null) stringResource(R.string.camadas_apagar_texto_vazia)
                    else stringResource(R.string.camadas_apagar_texto, count, heir.name),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    LayersUi.edit(editor, page) { Layering.delete(page, layer.uuid) }
                    deleting = null
                }) { Text(stringResource(R.string.camadas_apagar_confirmar)) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun LayerRow(
    page: Page,
    layer: PageLayer,
    isActive: Boolean,
    canReorder: Boolean,
    height: androidx.compose.ui.unit.Dp,
    modifier: Modifier,
    dragHandle: Modifier,
    onActivate: () -> Unit,
    onToggleVisible: () -> Unit,
    onToggleLock: () -> Unit,
    onRename: () -> Unit,
    onMove: (up: Boolean) -> Unit,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onDelete: () -> Unit,
) {
    val palette = LocalPalette.current
    val shape = RoundedCornerShape(16.dp)
    val count = if (layer.uuid.isEmpty()) Layering.allItems(page).size else Layering.count(page, layer.uuid)
    val dim = !layer.visible
    Row(
        modifier.fillMaxWidth().height(height).padding(horizontal = 8.dp, vertical = 3.dp).clip(shape)
            .background((if (isActive) palette.surface else palette.menuBg).toComposeColor())
            .border(if (isActive) 1.5.dp else 0.dp, if (isActive) palette.text.toComposeColor() else palette.menuBg.toComposeColor(), shape)
            .selectable(isActive, role = Role.RadioButton, onClick = onActivate),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            (if (canReorder) dragHandle else Modifier).size(width = 32.dp, height = height),
            contentAlignment = Alignment.Center,
        ) {
            if (canReorder) {
                Icon(Icons.Rounded.DragIndicator, stringResource(R.string.camadas_arrastar), tint = palette.textDim.toComposeColor(), modifier = Modifier.size(18.dp))
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                layer.name,
                color = (if (dim) palette.textDim else palette.text).toComposeColor(),
                fontSize = 14.sp, fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            val parts = buildList {
                add(
                    when (count) {
                        0 -> stringResource(R.string.camadas_vazia)
                        1 -> stringResource(R.string.camadas_um_item)
                        else -> stringResource(R.string.camadas_itens, count)
                    },
                )
                if (!layer.visible) add(stringResource(R.string.camadas_oculta_marca))
                if (layer.locked) add(stringResource(R.string.camadas_travada_marca))
            }
            Text(parts.joinToString(" · "), color = palette.textDim.toComposeColor(), fontSize = 11.sp, maxLines = 1)
        }
        RowIcon(
            if (layer.visible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
            stringResource(if (layer.visible) R.string.camadas_ocultar else R.string.camadas_mostrar),
            on = layer.visible,
            onClick = onToggleVisible,
        )
        RowIcon(
            if (layer.locked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
            stringResource(if (layer.locked) R.string.camadas_destravar else R.string.camadas_travar),
            on = !layer.locked,
            onClick = onToggleLock,
        )
        Box {
            var open by remember { mutableStateOf(false) }
            IconButton(onClick = { open = true }, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Rounded.MoreVert, stringResource(R.string.camadas_mais), tint = palette.textDim.toComposeColor(), modifier = Modifier.size(18.dp))
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                DropdownMenuItem(text = { Text(stringResource(R.string.camadas_renomear)) }, onClick = { open = false; onRename() })
                if (canReorder) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.camadas_subir)) }, enabled = canMoveUp, onClick = { open = false; onMove(true) })
                    DropdownMenuItem(text = { Text(stringResource(R.string.camadas_descer)) }, enabled = canMoveDown, onClick = { open = false; onMove(false) })
                }
                DropdownMenuItem(text = { Text(stringResource(R.string.camadas_apagar)) }, enabled = canReorder, onClick = { open = false; onDelete() })
            }
        }
    }
}

@Composable
private fun RowIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, on: Boolean, onClick: () -> Unit) {
    val palette = LocalPalette.current
    IconButton(onClick = onClick, modifier = Modifier.size(36.dp)) {
        Icon(icon, desc, tint = (if (on) palette.text else palette.textDim).toComposeColor(), modifier = Modifier.size(19.dp))
    }
}

/** "Mover para a camada…": as camadas da página dos itens; tocar numa move tudo para o topo dela. */
@Composable
private fun MoveToLayerDialog(req: LayersUi.MoveRequest) {
    val palette = LocalPalette.current
    val editor = req.editor
    val page = req.page
    val baseName = stringResource(R.string.camadas_nome_padrao, 1)
    val nameOf: (Int) -> String = { n -> editor.appCtx.getString(R.string.camadas_nome_padrao, n) }
    val close = { LayersUi.moving = null }
    // Itens de uma camada só (a de todos) deixam essa marcada.
    val current = req.items.map { it.layer }.distinct().singleOrNull()
    AlertDialog(
        onDismissRequest = close,
        title = { Text(stringResource(R.string.camadas_mover_titulo)) },
        text = {
            Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val layers = page.layers.ifEmpty { listOf(PageLayer("", baseName, lastModifiedAt = 0L)) }
                for (layer in layers.asReversed()) {
                    val here = layer.uuid == current || (layer.uuid.isEmpty())
                    val shape = RoundedCornerShape(16.dp)
                    Row(
                        Modifier.fillMaxWidth().clip(shape)
                            .background((if (here) palette.surface else palette.menuBg).toComposeColor())
                            .border(1.dp, (if (here) palette.text else palette.border).toComposeColor(), shape)
                            .clickable(enabled = !here && layer.uuid.isNotEmpty()) {
                                LayersUi.edit(editor, page) { Layering.moveItems(page, req.items, layer.uuid) }
                                editor.message = editor.appCtx.getString(R.string.camadas_movidos, layer.name)
                                close()
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(layer.name, color = palette.text.toComposeColor(), fontSize = 14.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (!layer.visible) Icon(Icons.Rounded.VisibilityOff, null, tint = palette.textDim.toComposeColor(), modifier = Modifier.size(16.dp))
                        if (layer.locked) Icon(Icons.Rounded.Lock, null, tint = palette.textDim.toComposeColor(), modifier = Modifier.size(16.dp))
                    }
                }
                // Atalho: criar uma camada nova já com a seleção.
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                        .border(1.dp, palette.border.toComposeColor(), RoundedCornerShape(16.dp))
                        .clickable {
                            var name = ""
                            LayersUi.edit(editor, page) {
                                Layering.ensureLayers(page, baseName)
                                val made = Layering.addLayer(page, LayersUi.freshName(page, nameOf), baseName)
                                name = made.name
                                Layering.moveItems(page, req.items, made.uuid)
                            }
                            editor.message = editor.appCtx.getString(R.string.camadas_movidos, name)
                            close()
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Add, null, tint = palette.text.toComposeColor(), modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.camadas_nova), color = palette.text.toComposeColor(), fontSize = 14.sp)
                }
            }
        },
        confirmButton = { TextButton(onClick = close) { Text(stringResource(R.string.cancel)) } },
    )
}
