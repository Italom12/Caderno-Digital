package com.app.cadernodigital.homescreen

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.app.cadernodigital.R
import java.util.concurrent.TimeUnit

/**
 * Mantém atualizado o que mostra páginas fora do app: os widgets, o papel de parede (quando a nota
 * escolhida muda) e a notificação fixa. Roda de tempos em tempos pelo WorkManager e logo depois que
 * o app sai da tela.
 */
object HomeScreenRefresh {
    private const val PERIODIC = "caderno_tela_inicial"
    private const val NOW = "caderno_tela_inicial_agora"
    const val CHANNEL = "pagina_fixa"
    const val NOTIFICATION_ID = 7301

    /** Liga a atualização periódica (a cada 30 minutos) se houver algo para manter. */
    fun schedule(ctx: Context) {
        val wm = WorkManager.getInstance(ctx)
        if (!anythingPinned(ctx)) { wm.cancelUniqueWork(PERIODIC); return }
        wm.enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<HomeScreenWorker>(30, TimeUnit.MINUTES).build())
    }

    /** Atualiza tudo assim que possível (o app saiu da tela, uma nota pode ter mudado). */
    fun kick(ctx: Context) {
        if (!anythingPinned(ctx)) return
        WorkManager.getInstance(ctx).enqueueUniqueWork(NOW, ExistingWorkPolicy.REPLACE, OneTimeWorkRequestBuilder<HomeScreenWorker>().build())
    }

    private fun anythingPinned(ctx: Context) = hasAnyWidget(ctx) || PagePins.wallpaper(ctx) != null || PagePins.notification(ctx) != null

    /** O trabalho em si; IO. */
    suspend fun refreshAll(ctx: Context) {
        updateAllWidgets(ctx)
        PagePins.wallpaper(ctx)?.let { pin ->
            val stamp = PageImages.stamp(ctx, pin.uri)?.let { "${pin.uuid}#$it" }
            // Só reaplica quando a nota mudou desde a última vez (e nunca uma nota bloqueada).
            if (stamp != null && stamp != PagePins.wallpaperStamp(ctx) && !com.app.cadernodigital.security.AppLock.isMarked(ctx, pin.uri)) {
                if (applyWallpaper(ctx, pin)) PagePins.setWallpaperStamp(ctx, stamp)
            }
        }
        PagePins.notification(ctx)?.let { showNotification(ctx, it) }
        com.app.cadernodigital.platform.StoredNotes.purgeLeftovers(ctx)
    }

    // --- papel de parede ---

    /** Aplica a página de [pin] como papel de parede no alvo dele (1 inicial, 2 bloqueio, 3 as duas). IO. */
    fun applyWallpaper(ctx: Context, pin: PagePin): Boolean = runCatching {
        val wm = WallpaperManager.getInstance(ctx)
        val dm = ctx.resources.displayMetrics
        val w = maxOf(dm.widthPixels, 1)
        val h = maxOf(dm.heightPixels, 1)
        val page = PageImages.page(ctx, pin.uri, pin.page, maxOf(w, h)) ?: return false
        val out = fitOnScreen(page, w, h)
        val flags = when (pin.target) {
            1 -> WallpaperManager.FLAG_SYSTEM
            2 -> WallpaperManager.FLAG_LOCK
            else -> WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
        }
        wm.setBitmap(out, null, true, flags)
        true
    }.getOrDefault(false)

    /** A página inteira centralizada numa tela [w]x[h], com o resto na cor da borda da página. */
    private fun fitOnScreen(page: Bitmap, w: Int, h: Int): Bitmap {
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawColor(runCatching { page.getPixel(1, 1) }.getOrDefault(Color.WHITE))
        val s = minOf(w.toFloat() / page.width, h.toFloat() / page.height)
        val dw = (page.width * s).toInt()
        val dh = (page.height * s).toInt()
        val left = (w - dw) / 2
        val top = (h - dh) / 2
        c.drawBitmap(page, null, Rect(left, top, left + dw, top + dh), Paint(Paint.FILTER_BITMAP_FLAG))
        return out
    }

    // --- notificação fixa ---

    /** Mostra (ou atualiza) a notificação fixa com a página. Sem permissão de notificação, não faz nada. IO. */
    fun showNotification(ctx: Context, pin: PagePin) {
        val nm = NotificationManagerCompat.from(ctx)
        if (!nm.areNotificationsEnabled()) return
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            val ch = NotificationChannel(CHANNEL, ctx.getString(R.string.pin_notification_channel), NotificationManager.IMPORTANCE_LOW)
            ch.setShowBadge(false)
            ctx.getSystemService(NotificationManager::class.java)?.createNotificationChannel(ch)
        }
        val locked = com.app.cadernodigital.security.AppLock.isMarked(ctx, pin.uri)
        val bmp = if (locked) null else PageImages.page(ctx, pin.uri, pin.page, 1200)
        val open = PendingIntent.getActivity(ctx, NOTIFICATION_ID, OpenNoteRequest.intent(ctx, pin.uri, pin.page),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val b = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification_page)
            .setContentTitle(pin.name)
            .setContentText(if (locked) ctx.getString(R.string.widget_locked) else ctx.getString(R.string.pin_notification_text, pin.page + 1))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(open)
        if (bmp != null) {
            b.setLargeIcon(bmp).setStyle(NotificationCompat.BigPictureStyle().bigPicture(bmp).bigLargeIcon(null as Bitmap?))
        }
        runCatching { nm.notify(NOTIFICATION_ID, b.build()) }
    }

    fun hideNotification(ctx: Context) = NotificationManagerCompat.from(ctx).cancel(NOTIFICATION_ID)
}

class HomeScreenWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        runCatching { HomeScreenRefresh.refreshAll(applicationContext) }
        return Result.success()
    }
}
