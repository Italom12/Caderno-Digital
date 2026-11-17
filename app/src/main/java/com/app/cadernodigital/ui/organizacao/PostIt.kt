package com.app.cadernodigital.ui.organizacao

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.cadernodigital.R
import com.app.cadernodigital.ui.Editor
import com.app.cadernodigital.ui.theme.LocalPalette
import com.app.cadernodigital.ui.theme.toComposeColor
import java.io.ByteArrayOutputStream

/**
 * Post-its: um bloquinho colorido posto na página como imagem, por cima do qual se escreve com a
 * caneta. Como é um elemento comum, pode ser movido, redimensionado, travado e apagado como os outros.
 */
object PostIt {
    /** Cores próprias, suaves, que funcionam no papel claro e no escuro. */
    val COLORS = listOf(0xFFFFE680.toInt(), 0xFFFFB8C9.toInt(), 0xFFBDEFC0.toInt(), 0xFFB9DDFF.toInt(), 0xFFFFCF99.toInt(), 0xFFD9C6FF.toInt())

    /** Lado em mm de cada tamanho (pequeno, médio, grande). */
    val SIZES_MM = listOf(50.0, 76.0, 100.0)

    /** O post-it desenhado em PNG, com [px] de lado (já com a margem da sombra). */
    fun render(color: Int, px: Int): ByteArray {
        val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val pad = px * 0.035f
        val body = RectF(pad, pad * 0.6f, px - pad, px - pad * 1.4f)
        val r = px * 0.012f
        // Sombra macia, um pouco mais forte embaixo, como papel levemente descolado.
        val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            setShadowLayer(pad * 0.7f, 0f, pad * 0.35f, 0x40000000)
        }
        c.drawRoundRect(body, r, r, shadow)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        c.drawRoundRect(body, r, r, fill)
        // Faixa adesiva no alto, um tom mais escuro.
        val band = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, body.top, 0f, body.top + body.height() * 0.14f, 0x1A000000, 0x00000000, Shader.TileMode.CLAMP)
        }
        c.drawRect(body.left, body.top, body.right, body.top + body.height() * 0.14f, band)
        // Canto de baixo levemente dobrado.
        val fold = px * 0.07f
        val corner = Path().apply {
            moveTo(body.right - fold, body.bottom)
            lineTo(body.right, body.bottom - fold)
            lineTo(body.right, body.bottom)
            close()
        }
        c.drawPath(corner, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = 0x22000000 })
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        bmp.recycle()
        return out.toByteArray()
    }

    /** Põe na página atual um post-it de [sizeMm] mm na cor [color]. */
    fun insert(editor: Editor, color: Int, sizeMm: Double) {
        val dpi = editor.state.document.dpi
        val px = (sizeMm / 25.4 * dpi).coerceAtLeast(40.0)
        // Desenhado com o dobro da resolução, para ficar nítido com zoom.
        val bytes = render(color, (px * 2).toInt())
        editor.insertImageAt(bytes, null, displayScale = 0.5)
    }
}

/** Escolha da cor e do tamanho do post-it, aberta pelo menu Inserir. */
@Composable
fun PostItMenu(editor: Editor, onDismiss: () -> Unit) {
    val palette = LocalPalette.current
    var size by remember { mutableIntStateOf(1) }
    DropdownMenu(expanded = true, onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.org_postit_title), color = palette.text.toComposeColor(), fontSize = 15.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(R.string.org_size_small, R.string.org_size_medium, R.string.org_size_large).forEachIndexed { i, res ->
                    val on = i == size
                    Box(
                        Modifier.clip(CircleShape).background(if (on) palette.text.toComposeColor() else palette.surface.toComposeColor())
                            .border(1.dp, if (on) palette.text.toComposeColor() else palette.border.toComposeColor(), CircleShape)
                            .clickable { size = i }.padding(horizontal = 12.dp, vertical = 6.dp),
                    ) { Text(stringResource(res), color = if (on) palette.bg.toComposeColor() else palette.text.toComposeColor(), fontSize = 13.sp) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PostIt.COLORS.forEach { c ->
                    Box(
                        Modifier.size(34.dp).clip(RoundedCornerShape(8.dp)).background(Color(c))
                            .border(1.dp, palette.border.toComposeColor(), RoundedCornerShape(8.dp))
                            .clickable { PostIt.insert(editor, c, PostIt.SIZES_MM[size]); onDismiss() },
                    )
                }
            }
            Text(stringResource(R.string.org_postit_hint), color = palette.textDim.toComposeColor(), fontSize = 11.sp)
        }
    }
}
