package com.app.cadernodigital.ui.theme

import com.app.cadernodigital.core.model.AudioLook
import com.app.cadernodigital.core.model.Rgba
import com.app.cadernodigital.settings.Preferences
import kotlin.math.abs

/** The design tokens for one appearance (spec 11 §1), built from a Material 3 scheme. */
data class Palette(
    val bg: Rgba,
    val panel: Rgba,
    val paper: Rgba,
    val paperBorder: Rgba,
    val accent: Rgba,
    val border: Rgba,
    val text: Rgba,
    val textDim: Rgba,
    val surface: Rgba,
    val surfaceHi: Rgba,
    val menuBg: Rgba,
    val isDark: Boolean,
    val materialColors: MaterialColors,
) {
    fun accentAlpha(alpha: Int): Rgba = accent.withAlpha(alpha)

    val onAccent: Rgba get() = materialColors.onPrimary
    val selectionBackground: Rgba get() = materialColors.primaryContainer
    val selectionForeground: Rgba get() = materialColors.onPrimaryContainer

    /** Material's disabled content: onSurface at 38%. */
    val disabled: Rgba get() = materialColors.onSurface.withAlpha(97)

    /** The destructive tint, for delete actions sat among ordinary ones. */
    val danger: Rgba get() = materialColors.error

    companion object {
        /** Stands in wherever no theme is provided yet (and in tests). */
        val DEFAULT: Palette by lazy { materialDark(MaterialColors.seeded(Preferences.DEFAULT_MATERIAL_DUAL, dark = true)) }

        /** Build the full chrome from a Material 3 scheme's tonal surfaces. */
        fun material(appearance: String, m: MaterialColors): Palette = when (appearance) {
            "light" -> materialLight(m)
            "oled" -> materialOled(m)
            else -> materialDark(m)
        }

        /** Light sits a few tone steps below white so panels and the backstage keep visible
         *  depth against white paper instead of washing out near the top of the ladder. */
        fun materialLight(m: MaterialColors): Palette = Palette(
            bg = m.surfaceContainerHighest,
            panel = m.surfaceContainerHigh,
            paper = m.surfaceContainerLowest,
            paperBorder = m.outline,
            accent = m.primary,
            // Raw outlineVariant reads too hard against the chrome; sink it a third of the way in.
            border = ColorMath.mix(m.outlineVariant, m.surfaceContainer, 0.35),
            text = m.onSurface,
            textDim = m.onSurfaceVariant,
            surface = m.surfaceDim,
            surfaceHi = ColorMath.darken(m.surfaceDim, 0.06),
            menuBg = m.surfaceContainer,
            isDark = false,
            materialColors = m,
        )

        fun materialDark(m: MaterialColors): Palette = Palette(
            bg = m.surfaceContainerLowest,
            panel = m.surface,
            paper = m.surfaceContainerLow,
            paperBorder = m.outlineVariant,
            accent = m.primary,
            // Raw outlineVariant reads too hard against the chrome; sink it a third of the way in.
            border = ColorMath.mix(m.outlineVariant, m.surfaceContainerLowest, 0.35),
            text = m.onSurface,
            textDim = m.onSurfaceVariant,
            surface = m.surfaceContainerHigh,
            surfaceHi = m.surfaceContainerHighest,
            menuBg = m.surfaceContainerLow,
            isDark = true,
            materialColors = m,
        )

        /** Material OLED: the big surfaces drop to pure black, small lifts step down one slot. */
        fun materialOled(m: MaterialColors): Palette {
            val black = hex(0x000000)
            return materialDark(m).copy(
                bg = black,
                panel = black,
                paper = black,
                menuBg = black,
                surface = m.surfaceContainerLow,
                surfaceHi = m.surfaceContainer,
            )
        }

        /**
         * O visual padrão do Caderno Digital: preto e branco, sem tons coloridos. Claro = fundo
         * branco com cinzas muito suaves; escuro = fundo preto com superfícies grafite. Botões
         * principais e seleção forte são a cor oposta ao fundo (pílula preta no claro, branca no escuro).
         */
        fun neutral(appearance: String): Palette {
            val dark = appearance != "light"
            val base = MaterialColors.seeded(hex(0x808080), dark, com.app.cadernodigital.settings.MaterialStyle.MONOCHROME)
            return if (!dark) {
                val ink = hex(0x0B0B0C)
                val m = base.copy(
                    primary = ink, onPrimary = hex(0xFFFFFF),
                    primaryContainer = hex(0xEFEFF1), onPrimaryContainer = ink,
                    secondaryContainer = hex(0xEFEFF1), onSecondaryContainer = ink,
                    background = hex(0xFFFFFF), onBackground = ink,
                    surface = hex(0xFFFFFF), onSurface = ink, onSurfaceVariant = hex(0x6E6E73),
                    surfaceContainerLowest = hex(0xFFFFFF), surfaceContainerLow = hex(0xFAFAFA),
                    surfaceContainer = hex(0xF6F6F7), surfaceContainerHigh = hex(0xF1F1F3), surfaceContainerHighest = hex(0xEBEBED),
                    outline = hex(0xD4D4D8), outlineVariant = hex(0xE7E7EA),
                )
                Palette(
                    bg = hex(0xFFFFFF), panel = hex(0xFAFAFA), paper = hex(0xFFFFFF), paperBorder = hex(0xE4E4E7),
                    accent = ink, border = hex(0xECECEE), text = ink, textDim = hex(0x6E6E73),
                    surface = hex(0xF4F4F5), surfaceHi = hex(0xEBEBED), menuBg = hex(0xFFFFFF),
                    isDark = false, materialColors = m,
                )
            } else {
                val ink = hex(0xF5F5F7)
                val black = hex(0x000000)
                val m = base.copy(
                    primary = hex(0xFFFFFF), onPrimary = black,
                    primaryContainer = hex(0x1E1E21), onPrimaryContainer = ink,
                    secondaryContainer = hex(0x1E1E21), onSecondaryContainer = ink,
                    background = black, onBackground = ink,
                    surface = black, onSurface = ink, onSurfaceVariant = hex(0x8E8E93),
                    surfaceContainerLowest = black, surfaceContainerLow = hex(0x0B0B0C),
                    surfaceContainer = hex(0x111113), surfaceContainerHigh = hex(0x18181B), surfaceContainerHighest = hex(0x1F1F23),
                    outline = hex(0x3A3A3F), outlineVariant = hex(0x26262A),
                )
                Palette(
                    bg = black, panel = hex(0x0A0A0B), paper = hex(0x141416), paperBorder = hex(0x2A2A2E),
                    accent = hex(0xFFFFFF), border = hex(0x1F1F22), text = ink, textDim = hex(0x8E8E93),
                    surface = hex(0x141416), surfaceHi = hex(0x1C1C1F), menuBg = hex(0x111113),
                    isDark = true, materialColors = m,
                ).let { if (appearance == "oled") it.copy(panel = black, paper = black, menuBg = black) else it }
            }
        }

        private fun hex(rgb: Int): Rgba =
            Rgba((rgb shr 16) and 0xFF, (rgb shr 8) and 0xFF, rgb and 0xFF, 255)
    }
}

/** The audio pill's colours: this theme's accent over its paper. */
fun Palette.audioLook(): AudioLook = with(materialColors) {
    AudioLook.of(primary, onPrimary, primaryContainer, onPrimaryContainer, paper)
}

/** Small pure colour math for accent derivations (spec 11 §1). */
object ColorMath {

    /**
     * Cap an accent's perceived luminance for the light theme. Colours brighter
     * than [maxLuminance] are scaled down in place (hue and saturation kept),
     * so a bright yellow deepens to gold; colours already dark enough pass through.
     */
    fun darkenForLight(c: Rgba, maxLuminance: Double = 0.35): Rgba {
        val lum = (0.299 * c.r + 0.587 * c.g + 0.114 * c.b) / 255.0
        if (lum <= maxLuminance) return c
        val k = maxLuminance / lum
        fun ch(v: Int) = (v * k).toInt().coerceIn(0, 255)
        return Rgba(ch(c.r), ch(c.g), ch(c.b), c.a)
    }


    /** Darken toward black by [amount] (0..1). */
    fun darken(c: Rgba, amount: Double): Rgba {
        val a = amount.coerceIn(0.0, 1.0)
        fun mix(v: Int) = (v * (1 - a)).toInt().coerceIn(0, 255)
        return Rgba(mix(c.r), mix(c.g), mix(c.b), c.a)
    }

    /** Linear mix of [a] toward [b] by [t] (0..1). */
    fun mix(a: Rgba, b: Rgba, t: Double): Rgba {
        val k = t.coerceIn(0.0, 1.0)
        fun ch(x: Int, y: Int) = (x + (y - x) * k).toInt().coerceIn(0, 255)
        return Rgba(ch(a.r, b.r), ch(a.g, b.g), ch(a.b, b.b), ch(a.a, b.a))
    }

    fun rgbToHsv(c: Rgba): DoubleArray {
        val r = c.r / 255.0
        val g = c.g / 255.0
        val b = c.b / 255.0
        val max = maxOf(r, g, b)
        val min = minOf(r, g, b)
        val delta = max - min
        var h = when {
            delta < 1e-9 -> 0.0
            max == r -> 60.0 * (((g - b) / delta) % 6.0)
            max == g -> 60.0 * (((b - r) / delta) + 2.0)
            else -> 60.0 * (((r - g) / delta) + 4.0)
        }
        if (h < 0) h += 360.0
        val s = if (max < 1e-9) 0.0 else delta / max
        return doubleArrayOf(h, s, max)
    }

    fun hsvToRgb(h: Double, s: Double, v: Double, alpha: Int = 255): Rgba {
        val c = v * s
        val x = c * (1 - abs((h / 60.0) % 2 - 1))
        val m = v - c
        val (r1, g1, b1) = when {
            h < 60 -> Triple(c, x, 0.0)
            h < 120 -> Triple(x, c, 0.0)
            h < 180 -> Triple(0.0, c, x)
            h < 240 -> Triple(0.0, x, c)
            h < 300 -> Triple(x, 0.0, c)
            else -> Triple(c, 0.0, x)
        }
        fun ch(v0: Double) = ((v0 + m) * 255).toInt().coerceIn(0, 255)
        return Rgba(ch(r1), ch(g1), ch(b1), alpha)
    }
}
