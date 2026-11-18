package com.app.cadernodigital.ui.midia

import android.net.Uri
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.cadernodigital.R
import com.app.cadernodigital.core.geometry.Pt
import com.app.cadernodigital.core.geometry.Rect
import com.app.cadernodigital.core.midia.Videos
import com.app.cadernodigital.core.model.CanvasItem
import com.app.cadernodigital.core.model.ImageData
import com.app.cadernodigital.core.model.ImageItem
import com.app.cadernodigital.platform.midia.MidiaArquivos
import com.app.cadernodigital.ui.Editor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Vídeo na nota: o cartão (uma imagem com o vídeo junto, ver [com.app.cadernodigital.core.model.VideoData])
 * entra pela opção "Vídeo…" do menu Inserir e, tocado com o dedo, abre o player em tela cheia.
 */
object VideoNaNota {
    /** O vídeo aberto no player agora, ou null. */
    var aberto by mutableStateOf<File?>(null)

    private val scope = MainScope()

    /** O ícone da opção "Vídeo…" do menu Inserir. */
    val icone: androidx.compose.ui.graphics.vector.ImageVector get() = Icons.Rounded.Movie

    /** Um toque em [local] da página: se caiu num cartão de vídeo, abre o player. */
    fun tocar(items: List<CanvasItem>, local: Pt): Boolean {
        val card = items.lastOrNull { it is ImageItem && it.video != null && it.contains(local) } as? ImageItem ?: return false
        val f = card.video?.file?.takeIf { it.exists() } ?: return false
        aberto = f
        return true
    }

    /** Copia o vídeo de [uri] para a nota aberta em [editor] e põe o cartão no meio da vista. */
    fun inserir(editor: Editor, uri: Uri) {
        val ctx = editor.appCtx
        editor.say(ctx.getString(R.string.midia_video_preparando))
        scope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { MidiaArquivos.prepararVideo(ctx, uri, editor.recordingDir) }.getOrNull() }
            when (r) {
                is MidiaArquivos.Video.Ok -> {
                    val placed = editor.placeInView { page, centre ->
                        val (w, h) = Videos.cartao(r.w, r.h, page.width * 0.6, page.height * 0.45)
                        val x = (centre.x - w / 2).coerceIn(0.0, (page.width - w).coerceAtLeast(0.0))
                        val y = (centre.y - h / 2).coerceIn(0.0, (page.height - h).coerceAtLeast(0.0))
                        ImageItem(ImageData(r.poster, r.w, r.h), Rect(x, y, w, h)).also { it.video = r.video }
                    }
                    when {
                        placed == null -> { r.poster.delete(); r.video.file.delete() }
                        r.grande -> editor.say(ctx.getString(R.string.midia_video_grande))
                        else -> editor.say(ctx.getString(R.string.midia_video_inserido))
                    }
                }
                MidiaArquivos.Video.Demais -> editor.say(ctx.getString(R.string.midia_video_demais, Videos.MAX_BYTES / (1024 * 1024)))
                else -> editor.say(ctx.getString(R.string.midia_video_ilegivel))
            }
        }
    }

    /** O seletor de vídeo do sistema para a nota de [editor]; devolve o que abre o seletor. */
    @Composable
    fun rememberSeletor(editor: Editor): () -> Unit {
        val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) inserir(editor, uri)
        }
        return remember(launcher) { { launcher.launch(arrayOf("video/*")) } }
    }

    /** O player em tela cheia, por cima de tudo, enquanto há um vídeo [aberto]. */
    @Composable
    fun Player() {
        val f = aberto ?: return
        var falhou by remember(f) { mutableStateOf(false) }
        Dialog(
            onDismissRequest = { aberto = null },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        ) {
            Box(Modifier.fillMaxSize().background(Color.Black)) {
                AndroidView(
                    factory = { c ->
                        FrameLayout(c).apply {
                            val video = VideoView(c)
                            addView(video, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
                            val controles = MediaController(c)
                            controles.setAnchorView(video)
                            video.setMediaController(controles)
                            video.setOnPreparedListener { video.start(); controles.show(2500) }
                            video.setOnErrorListener { _, _, _ -> falhou = true; true }
                            video.setVideoPath(f.path)
                            tag = video
                        }
                    },
                    onRelease = { (it.tag as? VideoView)?.stopPlayback() },
                    modifier = Modifier.fillMaxSize(),
                )
                if (falhou) {
                    Text(stringResource(R.string.midia_video_nao_toca), color = Color.White, modifier = Modifier.align(Alignment.Center).padding(24.dp))
                }
                Box(
                    Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(14.dp).size(44.dp).clip(CircleShape)
                        .background(Color(0xCC1A1A1C)).clickable { aberto = null },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Close, stringResource(R.string.midia_fechar), tint = Color.White, modifier = Modifier.size(22.dp)) }
            }
        }
    }
}
