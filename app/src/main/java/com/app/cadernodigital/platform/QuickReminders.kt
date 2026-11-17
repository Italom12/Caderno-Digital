package com.app.cadernodigital.platform

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.app.cadernodigital.R
import com.app.cadernodigital.core.quick.QuickLogic
import com.app.cadernodigital.core.quick.QuickNote
import com.app.cadernodigital.core.quick.Reminder
import com.app.cadernodigital.core.quick.Repeat
import com.app.cadernodigital.ui.quick.QuickNoteOpenActivity
import java.time.ZoneId

/**
 * Os lembretes das notas rápidas: um alarme do Android por lembrete, no horário exato quando o
 * usuário permite alarmes exatos (senão, um alarme aproximado, que o Android pode atrasar alguns
 * minutos). O disparo mostra uma notificação que abre a nota; um lembrete que repete já agenda
 * o próximo. Depois de reiniciar o aparelho, [QuickBootReceiver] agenda tudo de novo.
 */
object QuickReminders {
    private const val CHANNEL = "lembretes_rapidos"
    const val ACTION_FIRE = "com.app.cadernodigital.LEMBRETE_RAPIDO"
    const val EXTRA_REMINDER = "lembrete"
    const val EXTRA_NOTE = "nota"

    private fun alarms(ctx: Context) = ctx.getSystemService(AlarmManager::class.java)

    /** O app pode marcar alarmes no horário exato? (Android 12+ pede permissão ao usuário.) */
    fun canExact(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || runCatching { alarms(ctx).canScheduleExactAlarms() }.getOrDefault(false)

    /** A tela do sistema onde o usuário libera os alarmes exatos para o app (Android 12+). */
    fun exactSettingsIntent(ctx: Context): Intent? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
            Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, android.net.Uri.parse("package:" + ctx.packageName))
        else null

    /** As notificações estão liberadas? (Android 13+ pergunta ao usuário.) */
    fun canNotify(ctx: Context): Boolean =
        (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
            NotificationManagerCompat.from(ctx).areNotificationsEnabled()

    private fun firePending(ctx: Context, reminderUuid: String, flags: Int): PendingIntent? =
        PendingIntent.getBroadcast(
            ctx, reminderUuid.hashCode(),
            Intent(ctx, QuickReminderReceiver::class.java).setAction(ACTION_FIRE).putExtra(EXTRA_REMINDER, reminderUuid),
            flags or PendingIntent.FLAG_IMMUTABLE,
        )

    /** Agenda (ou reagenda) [r]; um lembrete concluído só é cancelado. Devolve se ficou no horário exato. */
    fun schedule(ctx: Context, r: Reminder): Boolean {
        if (r.done) { cancel(ctx, r.uuid); return true }
        val pi = firePending(ctx, r.uuid, PendingIntent.FLAG_UPDATE_CURRENT) ?: return false
        val am = alarms(ctx)
        val exact = canExact(ctx)
        runCatching {
            if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, r.at, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, r.at, pi)
        }.onFailure {
            // A permissão pode ter sido tirada agora há pouco: cai para o aproximado.
            runCatching { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, r.at, pi) }
            return false
        }
        return exact
    }

    fun cancel(ctx: Context, reminderUuid: String) {
        firePending(ctx, reminderUuid, PendingIntent.FLAG_NO_CREATE)?.let { alarms(ctx).cancel(it); it.cancel() }
    }

    /**
     * Agenda de novo todos os lembretes ativos (depois de reiniciar, trocar o fuso, restaurar um
     * backup ou liberar os alarmes exatos). Um lembrete sem repetição que passou com o aparelho
     * desligado é mostrado agora.
     */
    fun rescheduleAll(ctx: Context) {
        val d = QuickNotesStore.load(ctx)
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        for (r in d.reminders) {
            if (r.done) { cancel(ctx, r.uuid); continue }
            // O horário passou com o aparelho desligado: avisa agora (e uma repetição segue para o próximo).
            if (QuickLogic.nextFire(r.at, r.repeat, now, zone) != r.at) fire(ctx, r.uuid) else schedule(ctx, r)
        }
    }

    /** O alarme tocou: mostra a notificação e agenda o próximo (repetição) ou encerra o lembrete. */
    fun fire(ctx: Context, reminderUuid: String) {
        val d = QuickNotesStore.load(ctx)
        val r = d.reminders.firstOrNull { it.uuid == reminderUuid } ?: return
        if (r.done) return
        val note = d.note(r.noteUuid)
        if (note != null && !note.trashed) notify(ctx, note, r)
        val now = System.currentTimeMillis()
        val next = if (note == null || note.trashed) null else QuickLogic.nextFire(r.at, r.repeat, now + 1000, ZoneId.systemDefault())
        val updated = if (next != null && r.repeat != Repeat.NONE) r.copy(at = next, lastModifiedAt = now) else r.copy(done = true, lastModifiedAt = now)
        QuickNotesStore.update(ctx, now = true) { q -> q.copy(reminders = q.reminders.map { if (it.uuid == r.uuid) updated else it }) }
        schedule(ctx, updated)
    }

    private fun ensureChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) != null) return
        val ch = NotificationChannel(CHANNEL, ctx.getString(R.string.qn_channel), NotificationManager.IMPORTANCE_HIGH)
        ch.description = ctx.getString(R.string.qn_channel_desc)
        nm.createNotificationChannel(ch)
    }

    private fun notify(ctx: Context, note: QuickNote, r: Reminder) {
        if (!canNotify(ctx)) return
        ensureChannel(ctx)
        val open = PendingIntent.getActivity(
            ctx, note.uuid.hashCode(),
            Intent(ctx, QuickNoteOpenActivity::class.java).putExtra(EXTRA_NOTE, note.uuid).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val body = if (note.isList) {
            QuickLogic.orderedItems(note.items).filter { !it.checked && it.text.isNotBlank() }.joinToString("\n") { "☐ " + it.text }
        } else note.text.trim()
        val title = note.title.trim().ifEmpty { body.lineSequence().firstOrNull()?.removePrefix("☐ ")?.take(60).orEmpty() }
            .ifEmpty { ctx.getString(R.string.qn_reminder_default_title) }
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification_quick)
            .setContentTitle(title)
            .setContentText(body.ifEmpty { ctx.getString(R.string.qn_reminder_tap) })
            .setStyle(NotificationCompat.BigTextStyle().bigText(body.ifEmpty { ctx.getString(R.string.qn_reminder_tap) }))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setWhen(r.at)
            .setShowWhen(true)
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        runCatching { NotificationManagerCompat.from(ctx).notify(r.uuid.hashCode(), n) }
    }
}

/** O alarme de um lembrete tocou. */
class QuickReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != QuickReminders.ACTION_FIRE) return
        val id = intent.getStringExtra(QuickReminders.EXTRA_REMINDER) ?: return
        val result = goAsync()
        Thread {
            try { QuickReminders.fire(context.applicationContext, id) } finally { result.finish() }
        }.start()
    }
}

/** Aparelho reiniciado, app atualizado, relógio/fuso mudado ou alarme exato liberado: agenda tudo de novo. */
class QuickBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val result = goAsync()
        Thread {
            try { QuickReminders.rescheduleAll(context.applicationContext) } finally { result.finish() }
        }.start()
    }
}
