package com.app.cadernodigital.focus

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.app.cadernodigital.R

/**
 * Mantém o cronômetro de foco vivo com o app fora da tela: um serviço em primeiro plano (tipo
 * "uso especial", já que nenhum outro tipo do Android cobre um cronômetro de 25 minutos ou mais)
 * com a notificação do tempo, visível também na tela de bloqueio, e os botões Pausar/Retomar,
 * Pular e Parar. A contagem em si é do [FocusTimer]; aqui só se segura o processo e se repassam os botões.
 */
class FocusService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        FocusTimer.init(applicationContext)
        when (intent?.action) {
            ACTION_PAUSE -> FocusTimer.pause()
            ACTION_RESUME -> FocusTimer.resume()
            ACTION_SKIP -> FocusTimer.skip()
            ACTION_STOP -> FocusTimer.stop()
            else -> {
                val n = notice(this)
                if (n == null) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                if (Build.VERSION.SDK_INT >= 34) {
                    startForeground(NOTIFICATION_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
                } else {
                    startForeground(NOTIFICATION_ID, n)
                }
            }
        }
        return START_NOT_STICKY
    }

    companion object {
        private const val CHANNEL = "foco"
        private const val NOTIFICATION_ID = 51
        private const val ACTION_PAUSE = "com.app.cadernodigital.foco.PAUSAR"
        private const val ACTION_RESUME = "com.app.cadernodigital.foco.RETOMAR"
        private const val ACTION_SKIP = "com.app.cadernodigital.foco.PULAR"
        private const val ACTION_STOP = "com.app.cadernodigital.foco.PARAR"

        fun start(context: Context) {
            ensureChannel(context)
            runCatching { ContextCompat.startForegroundService(context, Intent(context, FocusService::class.java)) }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, FocusService::class.java))
            runCatching { context.getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID) }
        }

        /** Mostra o estado atual na notificação que o serviço já pôs. */
        fun update(context: Context) {
            val n = notice(context) ?: return
            runCatching { context.getSystemService(NotificationManager::class.java)?.notify(NOTIFICATION_ID, n) }
        }

        private fun ensureChannel(context: Context) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            if (nm.getNotificationChannel(CHANNEL) != null) return
            val channel = NotificationChannel(CHANNEL, context.getString(R.string.focus_channel), NotificationManager.IMPORTANCE_LOW)
            channel.setShowBadge(false)
            channel.lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            nm.createNotificationChannel(channel)
        }

        private fun notice(context: Context): Notification? {
            val run = FocusTimer.run ?: return null
            val now = System.currentTimeMillis()
            val open = context.packageManager.getLaunchIntentForPackage(context.packageName)
                ?.let { PendingIntent.getActivity(context, 0, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT) }
            fun action(name: String) = PendingIntent.getService(
                context, name.hashCode(), Intent(context, FocusService::class.java).setAction(name),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            val title = FocusTimer.phaseTitle(context, run)
            val link = FocusTimer.link
            val sub = link.taskTitle ?: link.noteName
            val b = NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_notification_focus)
                .setContentTitle(title)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
                .setContentIntent(open)
            val countsDown = run.durationMs > 0
            if (run.running) {
                // O cronômetro da notificação conta sozinho: não é preciso republicá-la a cada segundo.
                b.setUsesChronometer(true).setShowWhen(true)
                if (countsDown) {
                    b.setChronometerCountDown(true)
                    b.setWhen(run.endsAt() ?: now)
                } else {
                    b.setWhen(now - run.elapsed(now))
                }
                b.setContentText(sub ?: context.getString(R.string.focus_notif_running))
                b.addAction(0, context.getString(R.string.focus_pause), action(ACTION_PAUSE))
            } else {
                val shown = if (countsDown) run.remaining(now) else run.elapsed(now)
                b.setShowWhen(false)
                b.setContentText(
                    context.getString(if (run.started) R.string.focus_notif_paused else R.string.focus_notif_waiting, FocusEngine.clock(shown)),
                )
                b.addAction(0, context.getString(if (run.started) R.string.focus_resume else R.string.focus_start), action(ACTION_RESUME))
            }
            if (run.mode == FocusMode.POMODORO) b.addAction(0, context.getString(R.string.focus_skip), action(ACTION_SKIP))
            b.addAction(0, context.getString(R.string.focus_stop), action(ACTION_STOP))
            return b.build()
        }
    }
}
