package com.app.cadernodigital.ui.loja

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.cadernodigital.R
import com.app.cadernodigital.ui.theme.LocalPalette
import com.app.cadernodigital.ui.theme.toComposeColor

/** Uma tela cheia por cima do app, com voltar e título, no estilo das outras telas do Perfil. */
@Composable
internal fun TelaCheia(titulo: String, onClose: () -> Unit, podeFechar: Boolean = true, acoes: @Composable () -> Unit = {}, conteudo: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = { if (podeFechar) onClose() }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val palette = LocalPalette.current
        BackHandler(enabled = podeFechar, onBack = onClose)
        Column(Modifier.fillMaxSize().background(palette.bg.toComposeColor()).statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clip(CircleShape).clickable(enabled = podeFechar, onClick = onClose), contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back_to_home), tint = palette.text.toComposeColor())
                }
                Spacer(Modifier.width(8.dp))
                Text(titulo, color = palette.text.toComposeColor(), fontSize = 20.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                acoes()
            }
            conteudo()
        }
    }
}

/** Pílula de ação: cheia (principal) ou só com borda. */
@Composable
internal fun Pilula(texto: String, cheia: Boolean = false, ativo: Boolean = true, onClick: () -> Unit) {
    val palette = LocalPalette.current
    val fundo = if (cheia) palette.text.toComposeColor() else palette.surface.toComposeColor()
    val cor = if (cheia) palette.bg.toComposeColor() else palette.text.toComposeColor()
    Box(
        Modifier.clip(CircleShape).background(if (ativo) fundo else fundo.copy(alpha = 0.4f))
            .border(1.dp, if (cheia) Color.Transparent else palette.border.toComposeColor(), CircleShape)
            .clickable(enabled = ativo, onClick = onClick).padding(horizontal = 16.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) { Text(texto, color = if (ativo) cor else cor.copy(alpha = 0.5f), fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1) }
}

/** Escolha em pílula (filtro/aba): a escolhida fica preenchida. */
@Composable
internal fun Escolha(texto: String, marcada: Boolean, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Box(
        Modifier.clip(CircleShape).background(if (marcada) palette.text.toComposeColor() else palette.surface.toComposeColor())
            .border(1.dp, if (marcada) palette.text.toComposeColor() else palette.border.toComposeColor(), CircleShape)
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 7.dp),
    ) { Text(texto, color = if (marcada) palette.bg.toComposeColor() else palette.text.toComposeColor(), fontSize = 13.sp, maxLines = 1) }
}

/** Cartão com borda fina e cantos bem arredondados. */
@Composable
internal fun Cartao(modifier: Modifier = Modifier, conteudo: @Composable ColumnScope.() -> Unit) {
    val palette = LocalPalette.current
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(palette.surface.toComposeColor())
            .border(1.dp, palette.border.toComposeColor(), RoundedCornerShape(22.dp)).padding(16.dp),
        content = conteudo,
    )
}
