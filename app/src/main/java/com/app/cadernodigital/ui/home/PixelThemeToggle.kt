package com.app.cadernodigital.ui.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Sol em pixel art (9×9). */
private val SUN = listOf("000010000", "010000010", "000111000", "001111100", "101111101", "001111100", "000111000", "010000010", "000010000")

/** Lua crescente em pixel art (9×9). */
private val MOON = listOf("000111000", "001110000", "011100000", "011100000", "011100000", "011110000", "001111011", "000111110", "000011100")

@Composable
private fun PixelGlyph(grid: List<String>, color: Color, size: Dp) {
    Canvas(Modifier.size(size)) {
        val cell = this.size.width / 9f
        grid.forEachIndexed { y, row ->
            row.forEachIndexed { x, c -> if (c == '1') drawRect(color, Offset(x * cell, y * cell), Size(cell + 0.5f, cell + 0.5f)) }
        }
    }
}

/**
 * Alternador de tema tátil: botão quadrado arredondado, com brilho e relevo, que desliza entre o
 * claro e o escuro; a borda acende em amarelo quente no claro e azul frio no escuro.
 */
@Composable
fun PixelThemeToggle(dark: Boolean, label: String, onToggle: () -> Unit, big: Boolean = false) {
    val w = if (big) 120.dp else 84.dp
    val h = if (big) 64.dp else 46.dp
    val knob = h - 10.dp
    val x by animateDpAsState(if (dark) w - knob - 5.dp else 5.dp, spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow), label = "botão")
    val edge by animateColorAsState(if (dark) Color(0xF260A5FA) else Color(0xF2FBBF24), tween(450), label = "borda")
    val turn by animateFloatAsState(if (dark) 0f else 360f, spring(stiffness = Spring.StiffnessLow), label = "giro")
    val track = if (dark) Brush.verticalGradient(listOf(Color(0xFF0B0B0D), Color(0xFF1B1B20))) else Brush.verticalGradient(listOf(Color(0xFFE6E6EA), Color(0xFFFAFAFA)))
    val face = if (dark) Brush.linearGradient(listOf(Color(0xFF3A3A42), Color(0xFF141418))) else Brush.linearGradient(listOf(Color.White, Color(0xFFE2E2E6)))
    Box(
        Modifier.size(w, h).clip(RoundedCornerShape(16.dp)).background(track)
            .border(1.dp, if (dark) Color(0x14FFFFFF) else Color(0x14000000), RoundedCornerShape(16.dp))
            .toggleable(dark, remember { MutableInteractionSource() }, indication = null, role = Role.Switch) { onToggle() }
            .semantics { contentDescription = label },
    ) {
        Box(
            Modifier.offset(x = x, y = 5.dp).size(knob)
                .shadow(10.dp, RoundedCornerShape(13.dp), ambientColor = edge, spotColor = edge)
                .clip(RoundedCornerShape(13.dp)).background(face)
                .border(1.5.dp, edge, RoundedCornerShape(13.dp)),
            contentAlignment = Alignment.Center,
        ) {
            // Reflexo brilhante no topo.
            Box(Modifier.align(Alignment.TopCenter).padding(top = 3.dp).size(knob - 10.dp, knob / 3).clip(RoundedCornerShape(10.dp)).background(Brush.verticalGradient(listOf(Color(0x66FFFFFF), Color.Transparent))))
            Box(Modifier.rotate(turn)) {
                PixelGlyph(if (dark) MOON else SUN, if (dark) Color(0xFFBFDBFE) else Color(0xFFF59E0B), knob * 0.55f)
            }
        }
    }
}
