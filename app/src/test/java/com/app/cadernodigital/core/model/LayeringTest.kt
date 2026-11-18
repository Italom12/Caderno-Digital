package com.app.cadernodigital.core.model

import com.app.cadernodigital.canvas.SelectionMath
import com.app.cadernodigital.core.FakeTextMeasurer
import com.app.cadernodigital.core.geometry.Rect
import com.app.cadernodigital.core.history.AddItem
import com.app.cadernodigital.core.history.EraseItems
import com.app.cadernodigital.core.history.History
import com.app.cadernodigital.core.history.PageLayersEdit
import com.app.cadernodigital.core.history.ReorderItems
import com.app.cadernodigital.core.stroke.Sample
import com.app.cadernodigital.core.tools.Tool
import com.app.cadernodigital.core.tools.ToolDefaults
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Camadas por página: em que camada entra cada item, ordem do desenho, ocultar, travar e desfazer. */
class LayeringTest {

    private fun dot(x: Double, y: Double = x): Stroke =
        Stroke(Tool.PEN, ToolDefaults.configFor(Tool.PEN), mutableListOf(Sample(x, y, 1.0)))

    private fun line(vararg xs: Double): Stroke =
        Stroke(Tool.PEN, ToolDefaults.configFor(Tool.PEN), xs.map { Sample(it, 0.0, 1.0) }.toMutableList())

    /** Uma página com [a] e [b] na camada de base e uma camada "Cima" (ativa) acima dela. */
    private fun twoLayers(a: CanvasItem, b: CanvasItem): Triple<Page, PageLayer, PageLayer> {
        val page = Page(100.0, 100.0)
        page.items.addAll(listOf(a, b))
        val top = Layering.addLayer(page, "Cima", "Base", now = 5L)
        return Triple(page, page.layers[0], top)
    }

    @Test fun `uma pagina sem camadas se comporta como antes`() {
        val page = Page(100.0, 100.0)
        val a = dot(1.0)
        val b = dot(2.0)
        page.items.add(a)
        page.items.add(0, b)
        assertEquals(listOf<CanvasItem>(b, a), page.items.toList())
        assertTrue(page.layers.isEmpty())
        assertEquals("", a.layer)
        assertFalse(a.pinned)
    }

    @Test fun `a primeira camada nova cria a de base com tudo que ja havia`() {
        val a = dot(1.0)
        val b = dot(2.0)
        val (page, base, top) = twoLayers(a, b)
        assertEquals(listOf("Base", "Cima"), page.layers.map { it.name })
        assertEquals(base.uuid, a.layer)
        assertEquals(base.uuid, b.layer)
        assertEquals(top.uuid, page.activeLayer)
        assertEquals(5L, top.lastModifiedAt)
    }

    @Test fun `o que se desenha entra na camada ativa e no topo dela`() {
        val a = dot(1.0)
        val b = dot(2.0)
        val (page, base, top) = twoLayers(a, b)
        val c = dot(3.0)
        page.items.add(c) // na ativa (a de cima)
        assertEquals(top.uuid, c.layer)
        page.activeLayer = base.uuid
        val d = dot(4.0)
        page.items.add(d) // na de base: fica abaixo de c, acima de a e b
        assertEquals(base.uuid, d.layer)
        assertEquals(listOf<CanvasItem>(a, b, d, c), page.items.toList())
    }

    @Test fun `inserir num lugar fora do bloco da camada vai para a borda dele`() {
        val a = dot(1.0)
        val (page, _, top) = twoLayers(a, dot(2.0))
        val c = dot(3.0).also { it.layer = top.uuid }
        page.items.add(0, c) // pediu o fundo, mas é da camada de cima
        assertSame(c, page.items[2])
    }

    @Test fun `ocultar tira os itens da lista visivel sem perder nada nem a ordem`() {
        val a = dot(1.0)
        val b = dot(2.0)
        val (page, base, top) = twoLayers(a, b)
        val c = dot(3.0)
        page.items.add(c)
        assertTrue(Layering.setVisible(page, base.uuid, false))
        assertEquals(listOf<CanvasItem>(c), page.items.toList())
        assertEquals(listOf<CanvasItem>(a, b), page.hiddenItems)
        assertEquals(listOf<CanvasItem>(a, b, c), Layering.allItems(page))
        // A exportação escolhe: só as visíveis (padrão) ou todas.
        assertEquals(listOf<CanvasItem>(c), Layering.exportItems(page, withHidden = false))
        assertEquals(listOf<CanvasItem>(a, b, c), Layering.exportItems(page, withHidden = true))
        // Oculta não é selecionada: a seleção só lê a lista visível.
        val members = SelectionMath.bandMembers(listOf(page), listOf(Rect(0.0, 0.0, 100.0, 100.0)), Rect(0.0, 0.0, 99.0, 99.0))
        assertEquals(listOf<CanvasItem>(c), members.map { it.item })
        assertTrue(Layering.setVisible(page, base.uuid, true))
        assertEquals(listOf<CanvasItem>(a, b, c), page.items.toList())
        assertTrue(page.hiddenItems.isEmpty())
        assertEquals(top.uuid, page.activeLayer)
    }

    @Test fun `nao deixa ocultar a ultima camada visivel`() {
        val (page, base, top) = twoLayers(dot(1.0), dot(2.0))
        assertTrue(Layering.setVisible(page, top.uuid, false))
        assertFalse(Layering.setVisible(page, base.uuid, false))
        assertTrue(page.layers[0].visible)
    }

    @Test fun `ocultar a ativa manda o novo desenho para uma visivel`() {
        val (page, base, top) = twoLayers(dot(1.0), dot(2.0))
        Layering.setVisible(page, top.uuid, false)
        val c = dot(3.0)
        page.items.add(c)
        assertEquals(base.uuid, c.layer)
        assertTrue(page.items.any { it === c })
    }

    @Test fun `camada travada nao seleciona nem apaga`() {
        val a = dot(10.0)
        val b = dot(20.0)
        val (page, base, _) = twoLayers(a, b)
        Layering.setLocked(page, base.uuid, true)
        assertTrue(a.pinned)
        assertTrue(a.layerLocked)
        assertFalse(a.locked) // a trava do item continua dele
        assertFalse(EraseRule.erasable(a))
        val members = SelectionMath.bandMembers(listOf(page), listOf(Rect(0.0, 0.0, 100.0, 100.0)), Rect(0.0, 0.0, 99.0, 99.0))
        assertTrue(members.isEmpty())
        Layering.setLocked(page, base.uuid, false)
        assertFalse(a.pinned)
        assertTrue(EraseRule.erasable(a))
    }

    @Test fun `desenhar com a ativa travada vai para uma destravada`() {
        val (page, base, top) = twoLayers(dot(1.0), dot(2.0))
        Layering.setLocked(page, top.uuid, true)
        val c = dot(3.0)
        page.items.add(c)
        assertEquals(base.uuid, c.layer)
        assertFalse(c.pinned)
    }

    @Test fun `reordenar camadas muda a ordem do desenho`() {
        val a = dot(1.0)
        val b = dot(2.0)
        val (page, base, top) = twoLayers(a, b)
        val c = dot(3.0)
        page.items.add(c)
        Layering.move(page, from = 1, to = 0) // a de cima vai para baixo
        assertEquals(listOf(top.uuid, base.uuid), page.layers.map { it.uuid })
        assertEquals(listOf<CanvasItem>(c, a, b), page.items.toList())
    }

    @Test fun `apagar camada passa os itens para a de baixo sem apagar nada`() {
        val a = dot(1.0)
        val (page, base, top) = twoLayers(a, dot(2.0))
        val c = dot(3.0)
        page.items.add(c)
        assertSame(base, Layering.heir(page, top.uuid))
        assertTrue(Layering.delete(page, top.uuid))
        assertEquals(1, page.layers.size)
        assertEquals(3, page.items.size)
        assertEquals(base.uuid, c.layer)
        assertSame(c, page.items.last()) // por cima dos de lá, como era
        assertFalse(Layering.delete(page, base.uuid)) // a única não se apaga
    }

    @Test fun `apagar a camada de baixo passa os itens para a de cima, por baixo deles`() {
        val a = dot(1.0)
        val (page, base, top) = twoLayers(a, dot(2.0))
        val c = dot(3.0)
        page.items.add(c)
        assertSame(top, Layering.heir(page, base.uuid))
        assertTrue(Layering.delete(page, base.uuid))
        assertSame(a, page.items.first())
        assertSame(c, page.items.last())
        assertTrue(page.items.all { it.layer == top.uuid })
    }

    @Test fun `mover a selecao para outra camada poe no topo dela`() {
        val a = dot(1.0)
        val b = dot(2.0)
        val (page, _, top) = twoLayers(a, b)
        val c = dot(3.0)
        page.items.add(c)
        Layering.moveItems(page, listOf(a), top.uuid)
        assertEquals(top.uuid, a.layer)
        assertEquals(listOf<CanvasItem>(b, c, a), page.items.toList())
    }

    @Test fun `desfazer e refazer uma edicao de camadas volta a ordem e a visibilidade`() {
        val a = dot(1.0)
        val b = dot(2.0)
        val (page, base, top) = twoLayers(a, b)
        val c = dot(3.0)
        page.items.add(c)
        val history = History()
        history.push(PageLayersEdit.record(page) { Layering.move(page, 1, 0) }!!)
        history.push(PageLayersEdit.record(page) { Layering.setVisible(page, base.uuid, false) }!!)
        assertEquals(listOf<CanvasItem>(c), page.items.toList())
        history.undo()
        assertEquals(listOf<CanvasItem>(c, a, b), page.items.toList())
        history.undo()
        assertEquals(listOf(base.uuid, top.uuid), page.layers.map { it.uuid })
        assertEquals(listOf<CanvasItem>(a, b, c), page.items.toList())
        history.redo()
        history.redo()
        assertEquals(listOf<CanvasItem>(c), page.items.toList())
        assertEquals(listOf<CanvasItem>(a, b), page.hiddenItems)
    }

    @Test fun `nada mudou nao vira passo de desfazer`() {
        val (page, base, _) = twoLayers(dot(1.0), dot(2.0))
        assertNull(PageLayersEdit.record(page) { Layering.setLocked(page, base.uuid, false) })
    }

    @Test fun `desfazer um apagar feito antes de ocultar devolve o item ao lugar certo`() {
        val a = dot(1.0)
        val b = dot(2.0)
        val (page, base, _) = twoLayers(a, b)
        val c = dot(3.0)
        page.items.add(c)
        val history = History()
        page.items.remove(a)
        history.push(EraseItems(listOf(page to a)))
        history.push(PageLayersEdit.record(page) { Layering.setVisible(page, base.uuid, false) }!!)
        history.undo() // a camada volta
        history.undo() // e o traço volta para ela, abaixo de c
        assertEquals(listOf<CanvasItem>(b, a, c), page.items.toList())
        assertEquals(base.uuid, a.layer)
    }

    @Test fun `um item que volta para uma camada oculta fica oculto`() {
        val a = dot(1.0)
        val (page, base, _) = twoLayers(a, dot(2.0))
        page.items.remove(a)
        Layering.setVisible(page, base.uuid, false)
        AddItem(page, a).redo()
        assertFalse(page.items.any { it === a })
        assertTrue(page.hiddenItems.any { it === a })
    }

    @Test fun `trazer para frente fica dentro da camada`() {
        val a = dot(1.0)
        val b = dot(2.0)
        val (page, _, _) = twoLayers(a, b)
        val c = dot(3.0)
        page.items.add(c)
        val old = page.items.toList()
        val new = arrangeOrder(old, { it === a }, Arrange.FRONT) { it.paintBounds() }
        ReorderItems(page, old, new).redo()
        assertEquals(listOf<CanvasItem>(b, a, c), page.items.toList())
    }

    @Test fun `os pedacos da borracha ficam na camada do traco`() {
        val s = line(0.0, 10.0, 20.0, 30.0, 40.0, 50.0)
        val (page, base, top) = twoLayers(s, dot(70.0))
        assertEquals(top.uuid, page.activeLayer)
        val frags = s.erasedBy(25.0, 0.0, 6.0)
        assertNotNull(frags)
        assertTrue(frags!!.isNotEmpty())
        assertTrue(frags.all { it.layer == base.uuid })
        val i = page.items.indexOf(s)
        page.items.removeAt(i)
        page.items.addAll(i, frags)
        assertEquals(frags, page.items.subList(0, frags.size).toList())
    }

    @Test fun `copiar a pagina leva as camadas e os itens ocultos`() {
        val a = dot(1.0)
        val (page, base, top) = twoLayers(a, dot(2.0))
        page.items.add(dot(3.0))
        Layering.setVisible(page, base.uuid, false)
        Layering.setLocked(page, top.uuid, true)
        val copy = page.deepCopy(FakeTextMeasurer())
        assertEquals(page.layers, copy.layers)
        assertEquals(2, copy.hiddenItems.size)
        assertEquals(1, copy.items.size)
        assertTrue(copy.items[0].layerLocked)
        assertFalse(copy.hiddenItems.any { it === a })
    }

    @Test fun `o retrato para salvar leva as camadas e os itens ocultos`() {
        val doc = Document(dpi = 150)
        val (page, base, _) = twoLayers(dot(1.0), dot(2.0))
        page.items.add(dot(3.0))
        Layering.setVisible(page, base.uuid, false)
        doc.pages.add(page)
        val snap = doc.snapshot().pages[0]
        assertEquals(page.layers, snap.layers)
        assertEquals(Layering.allItems(page), Layering.allItems(snap))
    }

    @Test fun `itens sem camada de uma nota antiga vao para a de base ao instalar`() {
        val page = Page(100.0, 100.0, listOf(dot(1.0), dot(2.0)))
        val l1 = PageLayer("u1", "Um")
        val l2 = PageLayer("u2", "Dois", visible = false)
        page.items[1].layer = "u2"
        Layering.install(page, listOf(l1, l2), "u1")
        assertEquals("u1", page.items[0].layer)
        assertEquals(1, page.items.size)
        assertEquals(1, page.hiddenItems.size)
    }
}
