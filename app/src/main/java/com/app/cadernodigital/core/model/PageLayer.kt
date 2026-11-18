package com.app.cadernodigital.core.model

import java.util.IdentityHashMap
import java.util.UUID

/**
 * Uma camada de uma página (especificação 5.5). A ordem é a posição em [Page.layers], de baixo
 * para cima. Imutável: uma mudança troca a lista inteira.
 */
data class PageLayer(
    val uuid: String,
    val name: String,
    val visible: Boolean = true,
    val locked: Boolean = false,
    val lastModifiedAt: Long = System.currentTimeMillis(),
)

/**
 * A lista de itens visíveis de uma página, que se mantém sozinha na ordem das camadas.
 *
 * É o ponto único por onde passa todo item que entra numa página (traço, forma, colagem, desfazer,
 * borracha, transferência entre páginas): quando a página tem camadas, [add] põe o item no topo da
 * camada dele (ou da camada ativa, se ele não tem uma desta página) e, se essa camada está oculta,
 * guarda-o em [Page.hiddenItems]. Assim quem desenha, exporta, seleciona, apaga ou busca só lê
 * [Page.items] e já segue as camadas, sem precisar saber delas.
 *
 * Sem camadas (toda nota antiga) se comporta exatamente como uma ArrayList.
 */
class PageItems internal constructor(private val page: Page, initial: List<CanvasItem>) : ArrayList<CanvasItem>(initial) {

    override fun add(element: CanvasItem): Boolean {
        if (page.layers.isEmpty()) return super.add(element)
        val rank = Layering.claim(page, element)
        if (rank < 0) return Layering.stashItem(page, element)
        var i = size
        while (i > 0 && Layering.rankOf(page, get(i - 1)) > rank) i--
        super.add(i, element)
        return true
    }

    override fun add(index: Int, element: CanvasItem) {
        if (page.layers.isEmpty()) return super.add(index, element)
        val rank = Layering.claim(page, element)
        if (rank < 0) {
            Layering.stashItem(page, element)
            return
        }
        // O lugar pedido, mas dentro do bloco da camada do item.
        var lo = 0
        while (lo < size && Layering.rankOf(page, get(lo)) < rank) lo++
        var hi = size
        while (hi > lo && Layering.rankOf(page, get(hi - 1)) > rank) hi--
        super.add(index.coerceIn(lo, hi), element)
    }

    override fun addAll(elements: Collection<CanvasItem>): Boolean {
        if (page.layers.isEmpty()) return super.addAll(elements)
        for (e in elements.toList()) add(e)
        return elements.isNotEmpty()
    }

    override fun addAll(index: Int, elements: Collection<CanvasItem>): Boolean {
        if (page.layers.isEmpty()) return super.addAll(index, elements)
        var at = index
        for (e in elements.toList()) {
            add(at.coerceIn(0, size), e)
            val landed = indexOfFirst { it === e }
            if (landed >= 0) at = landed + 1
        }
        return elements.isNotEmpty()
    }

    /** Põe sem regra nenhuma; só para [Layering], que já sabe a ordem. */
    internal fun putRaw(element: CanvasItem) {
        super.add(element)
    }

    internal fun clearRaw() = super.clear()
}

/**
 * As regras das camadas de uma página: em que camada um item entra, a ordem do desenho (as camadas
 * de baixo para cima, e dentro de cada uma a ordem dos itens), o que fica oculto e o que fica travado.
 * Tudo puro sobre o modelo, testado na JVM; a interface embrulha cada mudança num [LayerState] antes
 * e depois para o desfazer (ver `PageLayersEdit`).
 */
object Layering {

    /** Novo uuid de camada. */
    fun newId(): String = UUID.randomUUID().toString()

    /** A posição da camada de [item] em [page], ou -1 quando o item não é de nenhuma camada dela. */
    fun rankOf(page: Page, item: CanvasItem): Int = page.layerRanks[item.layer] ?: -1

    /** A camada de [item] em [page], ou null. */
    fun layerOf(page: Page, item: CanvasItem): PageLayer? = page.layers.getOrNull(rankOf(page, item))

    /**
     * Onde entra o que se desenha agora: a camada ativa se está visível e destravada; senão a de
     * cima que esteja; senão a de cima visível; senão a de cima. Null sem camadas.
     */
    fun target(page: Page): PageLayer? {
        val layers = page.layers
        if (layers.isEmpty()) return null
        layers.firstOrNull { it.uuid == page.activeLayer }?.let { if (it.visible && !it.locked) return it }
        return layers.lastOrNull { it.visible && !it.locked } ?: layers.lastOrNull { it.visible } ?: layers.last()
    }

    /**
     * Dá a [item] a camada dele nesta página (a de [target] se ele não tem uma daqui), acerta a
     * trava e diz a posição da camada, ou -1 se ela está oculta.
     */
    internal fun claim(page: Page, item: CanvasItem): Int {
        var rank = rankOf(page, item)
        if (rank < 0) {
            val t = target(page) ?: return 0
            item.layer = t.uuid
            rank = page.layerRanks[t.uuid] ?: 0
        }
        val layer = page.layers[rank]
        item.layerLocked = layer.locked
        return if (layer.visible) rank else -1
    }

    internal fun stashItem(page: Page, item: CanvasItem): Boolean {
        if (page.stash.any { it === item }) return true
        val rank = rankOf(page, item)
        var i = page.stash.size
        while (i > 0 && rankOf(page, page.stash[i - 1]) > rank) i--
        page.stash.add(i, item)
        return true
    }

    /** Todos os itens da página, visíveis e ocultos, na ordem do desenho (de baixo para cima). */
    fun allItems(page: Page): List<CanvasItem> {
        val shown = page.items
        val hidden = page.stash
        if (hidden.isEmpty()) return ArrayList(shown)
        val out = ArrayList<CanvasItem>(shown.size + hidden.size)
        var a = 0
        var b = 0
        while (a < shown.size || b < hidden.size) {
            val takeShown = b >= hidden.size || (a < shown.size && rankOf(page, shown[a]) <= rankOf(page, hidden[b]))
            if (takeShown) out.add(shown[a++]) else out.add(hidden[b++])
        }
        return out
    }

    /** Se alguma camada de [page] está oculta. */
    fun anyHidden(page: Page): Boolean = page.layers.any { !it.visible }

    /** Se alguma página de [doc] tem camada oculta (a exportação pergunta se as inclui). */
    fun anyHidden(doc: Document): Boolean = doc.pages.any { anyHidden(it) }

    /**
     * Arruma a página: cada item na sua camada (o sem camada daqui vai para a de baixo), a ordem das
     * camadas e, dentro de cada uma, a ordem de [order]; os de camada oculta saem de [Page.items].
     */
    internal fun rebuild(page: Page, order: List<CanvasItem>) {
        val layers = page.layers
        val list = page.items
        list.clearRaw()
        page.stash.clear()
        if (layers.isEmpty()) {
            for (item in order) {
                item.layerLocked = false
                list.putRaw(item)
            }
            return
        }
        val bottom = layers.first().uuid
        for (item in order) if (rankOf(page, item) < 0) item.layer = bottom
        // Estável: dentro de uma camada fica a ordem que veio.
        val sorted = order.sortedBy { rankOf(page, it) }
        for (item in sorted) {
            val layer = layers[rankOf(page, item)]
            item.layerLocked = layer.locked
            if (layer.visible) list.putRaw(item) else page.stash.add(item)
        }
        if (layers.none { it.uuid == page.activeLayer }) page.activeLayer = target(page)?.uuid.orEmpty()
    }

    /** Põe [layers] na página (lidas do arquivo ou copiadas), arrumando os itens que ela já tem. */
    fun install(page: Page, layers: List<PageLayer>, active: String, items: List<CanvasItem> = allItems(page)) {
        page.layers = dedupe(layers)
        page.activeLayer = active
        rebuild(page, items)
    }

    /** Copia as camadas de [from] para [to], uma cópia rasa feita por quem salva: mesmos itens, mesmas listas. */
    fun copyShallow(from: Page, to: Page) {
        if (from.layers.isEmpty() && from.stash.isEmpty()) return
        to.layers = from.layers
        to.activeLayer = from.activeLayer
        to.stash.clear()
        to.stash.addAll(from.stash)
    }

    private fun dedupe(layers: List<PageLayer>): List<PageLayer> {
        val seen = HashSet<String>()
        return layers.filter { it.uuid.isNotEmpty() && seen.add(it.uuid) }
    }

    // --- edições (a interface embrulha cada uma em LayerState antes/depois para o desfazer) ---

    /**
     * Dá à página a camada de base, quando ainda não tem nenhuma: todos os itens passam a ser dela.
     * Toda edição de camadas começa por aqui.
     */
    fun ensureLayers(page: Page, baseName: String, now: Long = System.currentTimeMillis()): PageLayer {
        page.layers.firstOrNull()?.let { return it }
        val base = PageLayer(newId(), baseName, lastModifiedAt = now)
        val all = allItems(page)
        for (item in all) item.layer = base.uuid
        page.layers = listOf(base)
        page.activeLayer = base.uuid
        rebuild(page, all)
        return base
    }

    /** Uma camada nova logo acima da ativa (ou no topo), que passa a ser a ativa. */
    fun addLayer(page: Page, name: String, baseName: String, now: Long = System.currentTimeMillis()): PageLayer {
        ensureLayers(page, baseName, now)
        val layer = PageLayer(newId(), name, lastModifiedAt = now)
        val at = page.layers.indexOfFirst { it.uuid == page.activeLayer }.let { if (it < 0) page.layers.size else it + 1 }
        val all = allItems(page)
        page.layers = page.layers.toMutableList().also { it.add(at, layer) }
        page.activeLayer = layer.uuid
        rebuild(page, all)
        return layer
    }

    fun rename(page: Page, uuid: String, name: String, now: Long = System.currentTimeMillis()) {
        if (page.layers.none { it.uuid == uuid && it.name != name }) return
        page.layers = page.layers.map { if (it.uuid == uuid) it.copy(name = name, lastModifiedAt = now) else it }
    }

    /**
     * Mostra ou oculta. Não deixa ocultar a última visível (o que se desenhasse sumiria); devolve
     * false quando recusou.
     */
    fun setVisible(page: Page, uuid: String, visible: Boolean, now: Long = System.currentTimeMillis()): Boolean {
        val layer = page.layers.firstOrNull { it.uuid == uuid } ?: return false
        if (layer.visible == visible) return true
        if (!visible && page.layers.count { it.visible } <= 1) return false
        val all = allItems(page)
        page.layers = page.layers.map { if (it.uuid == uuid) it.copy(visible = visible, lastModifiedAt = now) else it }
        rebuild(page, all)
        return true
    }

    fun setLocked(page: Page, uuid: String, locked: Boolean, now: Long = System.currentTimeMillis()) {
        if (page.layers.none { it.uuid == uuid && it.locked != locked }) return
        val all = allItems(page)
        page.layers = page.layers.map { if (it.uuid == uuid) it.copy(locked = locked, lastModifiedAt = now) else it }
        rebuild(page, all)
    }

    /** Leva a camada da posição [from] para [to] (de baixo para cima): o desenho segue a nova ordem. */
    fun move(page: Page, from: Int, to: Int, now: Long = System.currentTimeMillis()) {
        val layers = page.layers
        if (from !in layers.indices || to !in layers.indices || from == to) return
        val all = allItems(page)
        page.layers = layers.toMutableList().also { val l = it.removeAt(from); it.add(to, l.copy(lastModifiedAt = now)) }
        rebuild(page, all)
    }

    /** Para onde vão os itens de uma camada apagada: a de baixo, ou a de cima se ela é a primeira. */
    fun heir(page: Page, uuid: String): PageLayer? {
        val i = page.layers.indexOfFirst { it.uuid == uuid }
        if (i < 0 || page.layers.size < 2) return null
        return page.layers[if (i > 0) i - 1 else 1]
    }

    /**
     * Apaga a camada sem apagar nada escrito: os itens dela vão para [heir] (por cima dos de lá se
     * ela estava abaixo, por baixo se estava acima, de modo que o desenho não muda de ordem).
     * Não apaga a única camada; devolve false quando recusou.
     */
    fun delete(page: Page, uuid: String): Boolean {
        val heir = heir(page, uuid) ?: return false
        val all = allItems(page)
        for (item in all) if (item.layer == uuid) item.layer = heir.uuid
        page.layers = page.layers.filter { it.uuid != uuid }
        if (page.activeLayer == uuid) page.activeLayer = heir.uuid
        rebuild(page, all)
        return true
    }

    /** Passa [moving] para a camada [uuid], no topo dela. */
    fun moveItems(page: Page, moving: Collection<CanvasItem>, uuid: String) {
        if (page.layers.none { it.uuid == uuid }) return
        val picked = IdentityHashMap<CanvasItem, Boolean>().also { m -> moving.forEach { m[it] = true } }
        val all = allItems(page)
        val kept = all.filter { it !in picked }
        val moved = all.filter { it in picked }
        for (item in moved) item.layer = uuid
        rebuild(page, kept + moved)
    }

    /** Quantos itens a camada tem (visíveis ou não). */
    fun count(page: Page, uuid: String): Int = allItems(page).count { it.layer == uuid }

    /**
     * Os itens que a exportação em PDF desenha: só os das camadas visíveis (o padrão) ou, com
     * [withHidden], todos, cada um na ordem das camadas. Não muda a página.
     */
    fun exportItems(page: Page, withHidden: Boolean): List<CanvasItem> =
        if (withHidden && page.stash.isNotEmpty()) allItems(page) else page.items

    /** Torna todas as camadas visíveis numa cópia rasa feita para exportar; a nota em si não muda. */
    fun revealAll(page: Page) {
        if (!anyHidden(page)) return
        val all = allItems(page)
        page.layers = page.layers.map { if (it.visible) it else it.copy(visible = true) }
        rebuild(page, all)
    }
}

/**
 * Tudo das camadas de uma página num instante: as camadas, a ordem de todos os itens e a camada de
 * cada um. O desfazer de uma edição de camadas troca um pelo outro.
 */
class LayerState private constructor(
    val layers: List<PageLayer>,
    private val order: List<CanvasItem>,
    private val tags: List<String>,
) {
    /** Volta a página a este instante. Só mexe nos itens que ainda estão nela; os que entraram depois ficam. */
    fun restore(page: Page) {
        val current = Layering.allItems(page)
        val present = IdentityHashMap<CanvasItem, Boolean>().also { m -> current.forEach { m[it] = true } }
        val known = IdentityHashMap<CanvasItem, Boolean>()
        val out = ArrayList<CanvasItem>(current.size)
        for ((i, item) in order.withIndex()) {
            if (item !in present) continue
            item.layer = tags[i]
            known[item] = true
            out.add(item)
        }
        for (item in current) if (item !in known) out.add(item)
        page.layers = layers
        Layering.rebuild(page, out)
    }

    /** Se nada mudou entre este instante e [other]. */
    fun sameAs(other: LayerState): Boolean =
        layers == other.layers && tags == other.tags && order.size == other.order.size &&
            order.indices.all { order[it] === other.order[it] }

    companion object {
        fun capture(page: Page): LayerState {
            val all = Layering.allItems(page)
            return LayerState(page.layers, all, all.map { it.layer })
        }
    }
}
