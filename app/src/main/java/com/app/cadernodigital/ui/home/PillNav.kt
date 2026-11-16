package com.app.cadernodigital.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin

/** Uma aba da barra inferior. */
class PillTab(val icon: ImageVector, val label: String)

private val NAV_BLUE_TOP = Color(0xFF4D8FF8)
private val NAV_BLUE_BOTTOM = Color(0xFF2F6FE6)

/**
 * Navegação inferior flutuante: pílula preta; o ícone ativo se expande num rótulo arredondado
 * azul iluminado, com mola, e solta faíscas quando a aba muda.
 */
@Composable
fun PillNav(tabs: List<PillTab>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .shadow(18.dp, CircleShape, ambientColor = Color(0x59000000), spotColor = Color(0x59000000))
            .clip(CircleShape)
            .background(Color(0xF2000000))
            .border(1.dp, Color(0x1AFFFFFF), CircleShape)
            .padding(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        tabs.forEachIndexed { i, tab ->
            val active = i == selected
            Box(
                Modifier.height(48.dp).clip(CircleShape)
                    .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Tab) { onSelect(i) },
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.animation.AnimatedVisibility(active, Modifier.matchParentSize(), enter = fadeIn(tween(160)), exit = fadeOut(tween(120))) {
                    Box(
                        Modifier.fillMaxSize()
                            .shadow(16.dp, CircleShape, ambientColor = Color(0x8C3B82F6), spotColor = Color(0x8C3B82F6))
                            .clip(CircleShape)
                            .background(Brush.verticalGradient(listOf(NAV_BLUE_TOP, NAV_BLUE_BOTTOM))),
                    )
                }
                if (active) Sparks(i)
                Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(tab.icon, tab.label, tint = if (active) Color.White else Color(0x8CFFFFFF), modifier = Modifier.size(21.dp))
                    AnimatedVisibility(
                        active,
                        enter = expandHorizontally(spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                        exit = shrinkHorizontally(spring(stiffness = Spring.StiffnessMedium)) + fadeOut(),
                    ) {
                        Row {
                            Spacer(Modifier.width(8.dp))
                            Text(tab.label, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

/** Faíscas que estouram em volta da aba recém-escolhida. */
@Composable
private fun Sparks(seed: Int) {
    val t = remember(seed) { Animatable(0f) }
    LaunchedEffect(seed) { t.animateTo(1f, tween(700)) }
    Canvas(Modifier.size(1.dp)) {
        val k = t.value
        if (k >= 1f) return@Canvas
        val alpha = if (k < 0.3f) k / 0.3f else 1f - (k - 0.3f) / 0.7f
        for (j in 0 until 10) {
            val a = j / 10f * 6.283f + seed
            val r = (34f + (j % 3) * 10f) * k * density
            val ry = (14f + (j % 2) * 8f) * k * density
            drawCircle(Color(0xFFBAE6FD).copy(alpha = alpha.coerceIn(0f, 1f)), radius = 1.6f * density, center = Offset(cos(a) * r, sin(a) * ry))
        }
    }
}
