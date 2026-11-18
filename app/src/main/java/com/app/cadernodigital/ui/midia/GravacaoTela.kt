package com.app.cadernodigital.ui.midia

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import com.app.cadernodigital.R
import com.app.cadernodigital.platform.midia.GravacaoTelaService
import com.app.cadernodigital.ui.InsertRow

/**
 * A opção "Gravar a tela" do menu Inserir: pede o microfone (se ainda não foi dado), depois a
 * permissão de captura do Android, e começa a gravação; com uma gravação em andamento, a mesma
 * linha a para. Null quando o aparelho não tem a função (Android 9 ou mais antigo).
 */
@Composable
fun rememberLinhaGravarTela(): InsertRow? {
    if (!GravacaoTelaService.disponivel) return null
    val ctx = LocalContext.current
    val consentimento = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val data = res.data
        if (res.resultCode == Activity.RESULT_OK && data != null) GravacaoTelaService.iniciar(ctx, res.resultCode, data)
    }
    fun pedirCaptura() {
        val mpm = ctx.getSystemService(MediaProjectionManager::class.java) ?: return
        runCatching { consentimento.launch(mpm.createScreenCaptureIntent()) }
    }
    // Com ou sem o microfone, a gravação segue (sem ele, só o vídeo).
    val microfone = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { pedirCaptura() }
    val gravando = GravacaoTelaService.gravando
    val icone: ImageVector = if (gravando) Icons.Rounded.StopCircle else Icons.Rounded.FiberManualRecord
    val texto = stringResource(if (gravando) R.string.midia_tela_parar_menu else R.string.midia_tela_menu)
    return remember(gravando, texto) {
        InsertRow(icone, texto) {
            when {
                GravacaoTelaService.gravando -> GravacaoTelaService.parar(ctx)
                ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED -> pedirCaptura()
                else -> microfone.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }
}
