package com.app.cadernodigital.core.apresentacao

/**
 * O que se desenha por cima da página no modo apresentação, sem Android: o laser (um ponto com
 * rastro curto que some sozinho) e a caneta temporária (traços que somem pouco depois de a mão
 * sair da tela). As coordenadas são da página (0..1 na largura e na altura), para a tela do
 * tablet e a tela externa desenharem o mesmo traço cada uma no seu tamanho.
 */
class PresentationInk {

    enum class Mode { NAVIGATE, LASER, PEN }

    class Point(val x: Float, val y: Float, val t: Long)

    class Stroke(val points: MutableList<Point> = ArrayList())

    var mode: Mode = Mode.NAVIGATE
        set(value) {
            field = value
            clear()
        }

    /** O rastro do laser (os pontos mais novos no fim). */
    val laser = ArrayList<Point>()
    /** Quando o laser foi solto (null enquanto está na tela). */
    var laserUpAt: Long? = null
        private set

    val strokes = ArrayList<Stroke>()
    private var drawing: Stroke? = null
    /** Quando o último traço da caneta terminou (null enquanto desenha ou sem traços). */
    var penUpAt: Long? = null
        private set

    /** Muda a cada alteração, para as telas saberem que precisam redesenhar. */
    var version: Long = 0
        private set

    private val listeners = ArrayList<() -> Unit>()
    fun addListener(l: () -> Unit) { listeners += l }
    fun removeListener(l: () -> Unit) { listeners -= l }
    private fun changed() { version++; listeners.toList().forEach { it() } }

    fun down(x: Float, y: Float, t: Long) {
        when (mode) {
            Mode.LASER -> { laser.clear(); laser += Point(x, y, t); laserUpAt = null }
            Mode.PEN -> { val s = Stroke(); s.points += Point(x, y, t); strokes += s; drawing = s; penUpAt = null }
            Mode.NAVIGATE -> return
        }
        changed()
    }

    fun move(x: Float, y: Float, t: Long) {
        when (mode) {
            Mode.LASER -> { laser += Point(x, y, t); laserUpAt = null; trimLaser(t) }
            Mode.PEN -> drawing?.points?.add(Point(x, y, t)) ?: return
            Mode.NAVIGATE -> return
        }
        changed()
    }

    fun up(t: Long) {
        when (mode) {
            Mode.LASER -> laserUpAt = t
            Mode.PEN -> { if (drawing == null) return; drawing = null; penUpAt = t }
            Mode.NAVIGATE -> return
        }
        changed()
    }

    /** Apaga tudo (troca de página ou de modo). */
    fun clear() {
        laser.clear(); laserUpAt = null
        strokes.clear(); drawing = null; penUpAt = null
        changed()
    }

    private fun trimLaser(now: Long) {
        while (laser.size > 2 && now - laser[0].t > LASER_TRAIL_MS) laser.removeAt(0)
    }

    /** A força (0..1) de um ponto do rastro do laser com [now]. */
    fun trailAlpha(p: Point, now: Long): Float = (1f - (now - p.t).toFloat() / LASER_TRAIL_MS).coerceIn(0f, 1f)

    /** A força do ponto do laser: inteiro na tela, e some aos poucos depois de solto. */
    fun laserAlpha(now: Long): Float {
        if (laser.isEmpty()) return 0f
        val up = laserUpAt ?: return 1f
        return fade(now - up, LASER_HOLD_MS, LASER_FADE_MS)
    }

    /** A força dos traços da caneta: inteiros enquanto desenha e por um tempo depois, aí somem. */
    fun penAlpha(now: Long): Float {
        if (strokes.isEmpty()) return 0f
        val up = penUpAt ?: return 1f
        return fade(now - up, PEN_HOLD_MS, PEN_FADE_MS)
    }

    /** Ainda tem algo sumindo (as telas continuam redesenhando até acabar). */
    fun animating(now: Long): Boolean =
        (laser.isNotEmpty() && (laserUpAt == null || laserAlpha(now) > 0f)) || (strokes.isNotEmpty() && penAlpha(now) > 0f)

    /** Tira o que já sumiu de vez. Devolve true se algo saiu. */
    fun sweep(now: Long): Boolean {
        var out = false
        if (laser.isNotEmpty() && laserUpAt != null && laserAlpha(now) <= 0f) { laser.clear(); laserUpAt = null; out = true }
        if (strokes.isNotEmpty() && penUpAt != null && penAlpha(now) <= 0f) { strokes.clear(); penUpAt = null; out = true }
        if (out) version++
        return out
    }

    companion object {
        const val LASER_TRAIL_MS = 450L
        const val LASER_HOLD_MS = 250L
        const val LASER_FADE_MS = 500L
        const val PEN_HOLD_MS = 2200L
        const val PEN_FADE_MS = 700L

        internal fun fade(age: Long, hold: Long, fade: Long): Float = when {
            age <= hold -> 1f
            age >= hold + fade -> 0f
            else -> 1f - (age - hold).toFloat() / fade
        }

        /** A página depois de andar [delta] a partir de [index], presa entre a primeira e a última. */
        fun step(index: Int, delta: Int, count: Int): Int = if (count <= 0) 0 else (index + delta).coerceIn(0, count - 1)
    }
}
