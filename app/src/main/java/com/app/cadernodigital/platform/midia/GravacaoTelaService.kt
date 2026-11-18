package com.app.cadernodigital.platform.midia

import android.Manifest
import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.widget.Toast
import androidx.annotation.RequiresApi
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import com.app.cadernodigital.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Gravação da tela da nota (aula explicada): o Android pede a permissão de captura na hora, este
 * serviço em primeiro plano grava a tela (e o microfone, se permitido) com MediaProjection +
 * MediaRecorder e salva o vídeo em Filmes/Caderno Digital. Para pela notificação ou pelo menu.
 * Só no Android 10 ou mais novo (onde o vídeo vai para a galeria sem pedir acesso ao armazenamento).
 */
@RequiresApi(Build.VERSION_CODES.Q)
class GravacaoTelaService : Service() {

    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var recorder: MediaRecorder? = null
    private var pfd: ParcelFileDescriptor? = null
    private var saida: Uri? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACAO_PARAR) { parar(salvar = true); return START_NOT_STICKY }
        val code = intent?.getIntExtra(EXTRA_CODIGO, Activity.RESULT_CANCELED) ?: Activity.RESULT_CANCELED
        val data = intent?.let { IntentCompat.getParcelableExtra(it, EXTRA_DADOS, Intent::class.java) }
        if (code != Activity.RESULT_OK || data == null || projection != null) { if (projection == null) stopSelf(); return START_NOT_STICKY }
        val comAudio = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        // O serviço tem de estar em primeiro plano antes de pegar a captura (Android 14+).
        canal(this)
        val tipo = if (comAudio) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        else ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
        val ok = runCatching {
            ServiceCompat.startForeground(this, NOTIFICACAO, notificacao(), tipo)
            iniciar(code, data, comAudio)
        }.isSuccess
        if (!ok) {
            parar(salvar = false)
            Toast.makeText(this, R.string.midia_tela_falhou, Toast.LENGTH_LONG).show()
        } else if (!comAudio) {
            Toast.makeText(this, R.string.midia_tela_sem_microfone, Toast.LENGTH_LONG).show()
        }
        return START_NOT_STICKY
    }

    private fun iniciar(code: Int, data: Intent, comAudio: Boolean) {
        val mpm = getSystemService(MediaProjectionManager::class.java)
        val p = mpm.getMediaProjection(code, data) ?: error("sem captura")
        projection = p
        // Obrigatório antes da tela virtual; e se o sistema parar a captura, o vídeo é salvo.
        p.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() { parar(salvar = true) }
        }, Handler(Looper.getMainLooper()))

        val dm = resources.displayMetrics
        val (w, h) = tamanho(dm.widthPixels, dm.heightPixels)
        val nome = getString(R.string.midia_tela_nome, SimpleDateFormat("yyyy-MM-dd HH-mm-ss", Locale.ROOT).format(Date())) + ".mp4"
        val valores = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, nome)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/Caderno Digital")
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        val uri = contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, valores) ?: error("sem destino")
        saida = uri
        val fd = contentResolver.openFileDescriptor(uri, "w") ?: error("sem destino")
        pfd = fd
        val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(this) else @Suppress("DEPRECATION") MediaRecorder()
        recorder = r
        if (comAudio) r.setAudioSource(MediaRecorder.AudioSource.MIC)
        r.setVideoSource(MediaRecorder.VideoSource.SURFACE)
        r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        r.setOutputFile(fd.fileDescriptor)
        r.setVideoEncoder(MediaRecorder.VideoEncoder.H264)
        if (comAudio) {
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioSamplingRate(44_100)
            r.setAudioEncodingBitRate(128_000)
        }
        r.setVideoSize(w, h)
        r.setVideoFrameRate(30)
        r.setVideoEncodingBitRate(6_000_000)
        r.prepare()
        display = p.createVirtualDisplay("CadernoDigitalGravacao", w, h, dm.densityDpi, DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, r.surface, null, null)
        r.start()
        gravando = true
    }

    private fun parar(salvar: Boolean) {
        if (!gravando && projection == null && recorder == null) { stopSelf(); return }
        val gravou = gravando
        gravando = false
        val r = recorder
        recorder = null
        val parouBem = runCatching { if (gravou) r?.stop() }.isSuccess
        runCatching { r?.release() }
        runCatching { display?.release() }
        display = null
        val p = projection
        projection = null
        runCatching { p?.stop() }
        runCatching { pfd?.close() }
        pfd = null
        saida?.let { uri ->
            // O arquivo é nosso (criado agora): fica se gravou direito, sai se não sobrou nada útil.
            if (salvar && gravou && parouBem) {
                runCatching { contentResolver.update(uri, ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }, null, null) }
                Toast.makeText(this, R.string.midia_tela_salva, Toast.LENGTH_LONG).show()
            } else {
                runCatching { contentResolver.delete(uri, null, null) }
            }
        }
        saida = null
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        if (gravando || projection != null) parar(salvar = true)
        super.onDestroy()
    }

    private fun notificacao() = NotificationCompat.Builder(this, CANAL)
        .setSmallIcon(R.drawable.ic_notification_mic)
        .setContentTitle(getString(R.string.midia_tela_notificacao))
        .setContentText(getString(R.string.midia_tela_notificacao_sub))
        .setOngoing(true)
        .setSilent(true)
        .addAction(
            0, getString(R.string.midia_tela_parar),
            PendingIntent.getService(this, 1, Intent(this, GravacaoTelaService::class.java).setAction(ACAO_PARAR), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT),
        )
        .build()

    companion object {
        private const val CANAL = "gravacao_tela"
        private const val NOTIFICACAO = 4711
        private const val ACAO_PARAR = "com.app.cadernodigital.PARAR_GRAVACAO_TELA"
        private const val EXTRA_CODIGO = "codigo"
        private const val EXTRA_DADOS = "dados"

        /** Se há uma gravação de tela em andamento (estado do Compose: o menu se atualiza sozinho). */
        var gravando by mutableStateOf(false)
            private set

        /** A gravação de tela existe neste aparelho? */
        val disponivel: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

        /** O tamanho do vídeo: a tela, reduzida para no máximo 1920 no lado maior, em múltiplos de 16. */
        fun tamanho(w: Int, h: Int): Pair<Int, Int> {
            val s = minOf(1.0, 1920.0 / maxOf(w, h).coerceAtLeast(1))
            fun par(v: Double) = ((v / 16).toInt() * 16).coerceAtLeast(16)
            return par(w * s) to par(h * s)
        }

        /** Começa a gravar com a resposta da tela de permissão do sistema. */
        fun iniciar(ctx: Context, resultCode: Int, data: Intent) {
            ContextCompat.startForegroundService(
                ctx, Intent(ctx, GravacaoTelaService::class.java).putExtra(EXTRA_CODIGO, resultCode).putExtra(EXTRA_DADOS, data),
            )
        }

        fun parar(ctx: Context) {
            runCatching { ctx.startService(Intent(ctx, GravacaoTelaService::class.java).setAction(ACAO_PARAR)) }
        }

        private fun canal(ctx: Context) {
            val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
            if (nm.getNotificationChannel(CANAL) != null) return
            nm.createNotificationChannel(NotificationChannel(CANAL, ctx.getString(R.string.midia_tela_canal), NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) })
        }
    }
}
