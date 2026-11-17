package com.app.cadernodigital.ui.voz

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.cadernodigital.ui.theme.LocalPalette
import com.app.cadernodigital.ui.theme.toComposeColor

/** Cartão flutuante dos painéis de voz: fundo da página, borda fina, cantos bem redondos. */
@Composable
internal fun PainelFlutuante(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val p = LocalPalette.current
    Column(
        modifier.shadow(18.dp, RoundedCornerShape(26.dp)).clip(RoundedCornerShape(26.dp))
            .background(p.bg.toComposeColor()).border(1.dp, p.border.toComposeColor(), RoundedCornerShape(26.dp))
            .padding(16.dp),
        content = content,
    )
}

/** Cartão de conteúdo das telas cheias. */
@Composable
internal fun CartaoVoz(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val p = LocalPalette.current
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(p.surface.toComposeColor())
            .border(1.dp, p.border.toComposeColor(), RoundedCornerShape(22.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
    )
}

/** Botão em pílula: [principal] cheio (cor do texto), senão com borda. */
@Composable
internal fun Pilula(texto: String, icone: ImageVector? = null, principal: Boolean = false, ativo: Boolean = true, onClick: () -> Unit) {
    val p = LocalPalette.current
    val fundo = if (principal) p.text.toComposeColor() else p.surface.toComposeColor()
    val frente = if (principal) p.bg.toComposeColor() else p.text.toComposeColor()
    Row(
        Modifier.alpha(if (ativo) 1f else 0.45f).clip(CircleShape).background(fundo)
            .border(1.dp, if (principal) Color.Transparent else p.border.toComposeColor(), CircleShape)
            .clickable(enabled = ativo, onClick = onClick).padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icone != null) {
            Icon(icone, null, tint = frente, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(texto, color = frente, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

/** Botão redondo só com ícone. */
@Composable
internal fun BotaoRedondo(icone: ImageVector, descricao: String, principal: Boolean = false, tamanho: Int = 44, onClick: () -> Unit) {
    val p = LocalPalette.current
    Box(
        Modifier.size(tamanho.dp).clip(CircleShape)
            .background(if (principal) p.text.toComposeColor() else p.surface.toComposeColor())
            .border(1.dp, if (principal) Color.Transparent else p.border.toComposeColor(), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icone, descricao, tint = if (principal) p.bg.toComposeColor() else p.text.toComposeColor(), modifier = Modifier.size((tamanho * 0.5f).dp))
    }
}

/** Chip de escolha (ligado = cheio). */
@Composable
internal fun Escolha(texto: String, ligado: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    Box(
        Modifier.clip(CircleShape).background(if (ligado) p.text.toComposeColor() else p.surface.toComposeColor())
            .border(1.dp, if (ligado) Color.Transparent else p.border.toComposeColor(), CircleShape)
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(texto, color = if (ligado) p.bg.toComposeColor() else p.textDim.toComposeColor(), fontSize = 13.sp, maxLines = 1)
    }
}

/** Uma linha de menu com ícone. */
@Composable
internal fun ItemMenu(icone: ImageVector, texto: String, onClick: () -> Unit) {
    val p = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(34.dp).clip(CircleShape).background(p.surface.toComposeColor()).border(1.dp, p.border.toComposeColor(), CircleShape), contentAlignment = Alignment.Center) {
            Icon(icone, null, tint = p.text.toComposeColor(), modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Text(texto, color = p.text.toComposeColor(), fontSize = 15.sp)
    }
}
