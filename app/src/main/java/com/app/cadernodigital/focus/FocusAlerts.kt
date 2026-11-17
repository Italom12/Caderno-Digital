package com.app.cadernodigital.focus

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import androidx.core.app.NotificationCompat
import com.app.cadernodigital.R

/**
 * Os avisos do Foco: o som padrão de notificação e a vibração no fim de cada fase, a notificação
 * do aviso e o "Não perturbe" durante o foco (só com o acesso dado pelo usuário).
 */
object FocusAlerts {
    const val ALERT_CHANNEL = "foco_avisos"
    private const val ALERT_ID = 52
    private const val PREFS = "caderno_foco"
    private const val KEY_DND_BEFORE = "naoPerturbeAntes"

    /** Toca o som e vibra conforme [settings], e mostra [title]/[text] numa notificação. */
    fun phaseEnded(ctx: Context, settings: FocusSettings, title: String, text: String) {
        if (settings.sound) runCatching {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            RingtoneManager.getRingtone(ctx, uri)?.apply {
                audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
            }?.play()
        }
        if (settings.vibrate) runCatching { vibrator(ctx)?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 260, 140, 260, 140, 420), -1)) }
        runCatching {
            val nm = ctx.getSystemService(NotificationManager::class.java) ?: return@runCatching
            ensureChannel(ctx, nm)
            val open = ctx.packageManager.getLaunchIntentForPackage(ctx.packageName)
                ?.let { PendingIntent.getActivity(ctx, 1, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT) }
            val n = NotificationCompat.Builder(ctx, ALERT_CHANNEL)
                .setSmallIcon(R.drawable.ic_notification_focus)
                .setContentTitle(title)
                .setContentText(text)
                .setAutoCancel(true)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setContentIntent(open)
                .build()
            nm.notify(ALERT_ID, n)
        }
    }

    private fun vibrator(ctx: Context): Vibrator? =
        if (Build.VERSION.SDK_INT >= 31) ctx.getSystemService(VibratorManager::class.java)?.defaultVibrator
        else @Suppress("DEPRECATION") (ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator)

    /** O canal dos avisos é silencioso: o som e a vibração saem daqui, conforme as opções da tela. */
    private fun ensureChannel(ctx: Context, nm: NotificationManager) {
        if (nm.getNotificationChannel(ALERT_CHANNEL) != null) return
        val ch = NotificationChannel(ALERT_CHANNEL, ctx.getString(R.string.focus_channel_alerts), NotificationManager.IMPORTANCE_HIGH)
        ch.setSound(null, null)
        ch.enableVibration(false)
        ch.lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        nm.createNotificationChannel(ch)
    }

    /** O usuário deu ao app o acesso de "Não perturbe" nos ajustes do sistema. */
    fun dndAllowed(ctx: Context): Boolean =
        ctx.getSystemService(NotificationManager::class.java)?.isNotificationPolicyAccessGranted == true

    /** A tela do sistema onde se dá o acesso de "Não perturbe". */
    fun dndSettingsIntent(): Intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /**
     * Liga (só prioridade) ou devolve o "Não perturbe" como estava antes. Não faz nada sem o acesso
     * ou se o usuário já tinha ligado por conta própria.
     */
    fun dnd(ctx: Context, on: Boolean) {
        runCatching {
            val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
            if (!nm.isNotificationPolicyAccessGranted) return
            val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val before = prefs.getInt(KEY_DND_BEFORE, -1)
            if (on) {
                if (before != -1) return // já ligado pelo Foco
                val cur = nm.currentInterruptionFilter
                if (cur != NotificationManager.INTERRUPTION_FILTER_ALL) return // o usuário já está em outro modo: não mexe
                prefs.edit().putInt(KEY_DND_BEFORE, cur).apply()
                nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
            } else {
                if (before == -1) return
                prefs.edit().remove(KEY_DND_BEFORE).apply()
                // Só devolve se ainda estiver no modo que o Foco ligou (o usuário pode ter mudado no meio).
                if (nm.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_PRIORITY) nm.setInterruptionFilter(before)
            }
        }
    }
}
