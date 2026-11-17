package com.app.cadernodigital.ui.voz

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.automirrored.rounded.NoteAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.cadernodigital.R
import com.app.cadernodigital.core.ia.FuncaoIa
import com.app.cadernodigital.core.voz.Aula
import com.app.cadernodigital.core.voz.Tempo
import com.app.cadernodigital.core.voz.Transcricoes
import com.app.cadernodigital.platform.voz.TranscricoesStore
import com.app.cadernodigital.ui.Editor
import com.app.cadernodigital.ui.ai.AssistenteIa
import com.app.cadernodigital.ui.theme.LocalPalette
import com.app.cadernodigital.ui.theme.toComposeColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

/** As aulas transcritas desta nota: ler, copiar, inserir na página, resumir com a IA ou apagar. */
@Composable
fun TranscricoesScreen(ed: Editor, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    BackHandler(onBack = onClose)
    var recarregar by remember { mutableIntStateOf(0) }
    val chave = ed.recordingKey
    // Relê a cada frase nova da aula ao vivo, para a tela acompanhar.
    val dados by produceState<Transcricoes?>(null, chave, recarregar, VozNaNota.aulaFrases) {
        value = withContext(Dispatchers.IO) { TranscricoesStore.ler(ctx, chave) }
    }
    var apagar by remember { mutableStateOf<Aula?>(null) }
    val copiado = stringResource(R.string.voz_copiado)

    Column(Modifier.fillMaxSize().background(p.bg.toComposeColor())) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onClose), contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.voz_voltar), tint = p.text.toComposeColor())
            }
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.voz_transcricoes_titulo), color = p.text.toComposeColor(), fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.widthIn(max = 760.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                val aulas = dados?.aulas.orEmpty().sortedByDescending { it.inicio }
                if (dados != null && aulas.isEmpty()) Text(stringResource(R.string.voz_transcricoes_vazio), color = p.textDim.toComposeColor(), fontSize = 14.sp)
                for (aula in aulas) {
                    CartaoVoz {
                        Text(aula.titulo.ifEmpty { DateFormat.getDateTimeInstance().format(Date(aula.inicio)) }, color = p.text.toComposeColor(), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Text(stringResource(R.string.voz_frases, aula.segmentos.size), color = p.textDim.toComposeColor(), fontSize = 12.sp)
                        SelectionContainer {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                for (s in aula.segmentos) {
                                    Row {
                                        Text(Tempo.formatar(s.ms), color = p.textDim.toComposeColor(), fontSize = 12.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.width(58.dp).padding(top = 2.dp))
                                        Text(s.texto, color = p.text.toComposeColor(), fontSize = 14.sp)
                                    }
                                }
                            }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Pilula(stringResource(R.string.voz_copiar), Icons.Rounded.ContentCopy) {
                                copiar(ctx, aula.textoComTempo())
                                ed.message = copiado
                            }
                            Pilula(stringResource(R.string.voz_inserir), Icons.AutoMirrored.Rounded.NoteAdd, ativo = !ed.canvasOpen && aula.segmentos.isNotEmpty()) {
                                if (ed.vozInserirTexto(aula.texto())) {
                                    ed.message = ctx.getString(R.string.voz_inserido)
                                    onClose()
                                }
                            }
                            Pilula(stringResource(R.string.voz_resumir), Icons.Rounded.AutoAwesome, ativo = aula.segmentos.isNotEmpty()) {
                                AssistenteIa.aberto = AssistenteIa.Pedido(texto = aula.texto(), tituloTexto = aula.titulo, funcao = FuncaoIa.RESUMIR)
                            }
                            if (VozNaNota.aula?.uuid != aula.uuid) Pilula(stringResource(R.string.voz_apagar), Icons.Rounded.DeleteOutline) { apagar = aula }
                        }
                    }
                }
            }
        }
    }

    apagar?.let { alvo ->
        AlertDialog(
            onDismissRequest = { apagar = null },
            title = { Text(stringResource(R.string.voz_apagar_aula_pergunta)) },
            text = { Text(stringResource(R.string.voz_apagar_aula_texto)) },
            confirmButton = {
                TextButton(onClick = {
                    apagar = null
                    val app = ctx.applicationContext
                    Thread {
                        val t = TranscricoesStore.ler(app, chave)
                        t.aulas.removeAll { it.uuid == alvo.uuid }
                        TranscricoesStore.salvar(app, t)
                    }.start()
                    // Relê depois de apagar (uma volta curta basta para o arquivo estar gravado).
                    ed.view.postDelayed({ recarregar++ }, 300)
                }) { Text(stringResource(R.string.voz_apagar)) }
            },
            dismissButton = { TextButton(onClick = { apagar = null }) { Text(stringResource(R.string.voz_cancelar)) } },
        )
    }
}

internal fun copiar(ctx: Context, texto: String) {
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("texto", texto))
}
