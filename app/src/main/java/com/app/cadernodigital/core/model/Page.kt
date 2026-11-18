package com.app.cadernodigital.core.model

/**
 * A single page (spec 02 §4). Z-order is list order: `items[0]` is at the back,
 * `items.last()` is on top. Pages are mutable and compared by **identity**.
 */
class Page(
    var width: Double,
    var height: Double,
    items: List<CanvasItem> = emptyList(),
    /** Index of the source-PDF page drawn as this page's background, or null. */
    var pdfPage: Int? = null,
    /** Per-page style override (paper colour + ruling); null fields inherit. See [PageStyle]. */
    var style: PageStyle = PageStyle(),
    /** Per-page margin override (extra paper outside the content box); null fields inherit. */
    var margins: PageMargins = PageMargins(),
    /** The marks on its PDF text, bottom first. Replaced whole, never mutated, so any thread can read it. */
    @Volatile var markups: List<TextMarkup> = emptyList(),
    /** Quarter turns clockwise its PDF page is shown at past the PDF's own /Rotate, 0 to 3. */
    var pdfTurn: Int = 0,
    /** The room Insert space opened on it, sorted (see [Rooms]). Replaced whole, never mutated, so any thread can read it. */
    @Volatile var rooms: List<Room> = emptyList(),
) {
    /**
     * Os itens **visíveis** da página, de baixo para cima, já na ordem das camadas. Quem desenha,
     * exporta, seleciona, apaga ou busca lê só esta lista, então uma camada oculta some de todos
     * esses caminhos de uma vez: os itens dela ficam em [hiddenItems]. Ver [PageItems] e [Layering].
     */
    val items: PageItems = PageItems(this, items)

    /** As camadas, de baixo para cima; vazia = uma camada só (toda nota antiga). Trocada inteira. */
    @Volatile var layers: List<PageLayer> = emptyList()
        internal set(value) {
            field = value
            layerRanks = HashMap<String, Int>(value.size * 2).also { m -> value.forEachIndexed { i, l -> m[l.uuid] = i } }
        }

    /** A posição de cada camada em [layers], pelo uuid. */
    internal var layerRanks: Map<String, Int> = emptyMap()
        private set

    /** A camada onde entra o que se desenha (uuid); vazio ou desconhecido = a de cima disponível. */
    var activeLayer: String = ""

    /** Os itens das camadas ocultas, de baixo para cima; fora de [items] até a camada voltar. */
    internal val stash: ArrayList<CanvasItem> = ArrayList()

    /** Os itens das camadas ocultas (só leitura). */
    val hiddenItems: List<CanvasItem> get() = stash

    /**
     * A process-unique, stable id (not persisted). Pages compare by identity, but Compose list keys
     * must be a Bundle-storable type, so the side panel keys its thumbnail rows by this — it stays
     * the same when a page is reordered, and a clone gets a fresh one.
     */
    val uid: Long = nextUid()

    /** Whether this is the note's cover. Only the first page can be one, and a copied page never is. */
    var cover: Boolean = false

    /** Identidade da página para os pontos de ligação, criada quando a primeira ligação aponta para ela; null antes. */
    var linkId: String? = null

    /** Os pontos de ligação da página (ver [PageLink]). Trocada inteira, nunca mudada no lugar. */
    @Volatile var links: List<PageLink> = emptyList()

    /** As notas adesivas soltas na página (ver [PageSticky]). Trocada inteira, nunca mudada no lugar. */
    @Volatile var stickies: List<PageSticky> = emptyList()

    /** The [PdfKey] its PDF background is read by, or null without one. */
    val pdfKey: Int? get() = pdfPage?.let { PdfKey.of(it, pdfTurn) }

    companion object {
        private val uidCounter = java.util.concurrent.atomic.AtomicLong(0L)
        private fun nextUid(): Long = uidCounter.incrementAndGet()

        /** A blank page sized from a named size and orientation at [dpi]. */
        fun blank(size: PageSize, orientation: Orientation, dpi: Int): Page {
            val (w, h) = size.pixels(orientation, dpi)
            return Page(w, h)
        }
    }
}

/**
 * A PDF page index and the quarter turns it is shown at, packed in one Int, so whatever reads or
 * holds a PDF page by number tells a turned copy of a page from the page itself.
 */
object PdfKey {
    private const val TURN_SHIFT = 28
    private const val INDEX_MASK = (1 shl TURN_SHIFT) - 1

    fun of(index: Int, turn: Int): Int = (index and INDEX_MASK) or (PageTurn.normalize(turn) shl TURN_SHIFT)

    fun index(key: Int): Int = key and INDEX_MASK

    fun turn(key: Int): Int = (key ushr TURN_SHIFT) and 3
}
